const { test, before, after } = require("node:test");
const { readFileSync } = require("node:fs");
const { initializeTestEnvironment, assertSucceeds, assertFails } = require("@firebase/rules-unit-testing");
let testEnv;
const pastDate = () => new Date(Date.now() - 2_000);
before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: "demo-lg-memberships",
    firestore: { rules: readFileSync("firestore.rules", "utf8") }
  });
});
after(async () => { if (testEnv) await testEnv.cleanup(); });
function getDbFor(uid) {
  return (uid ? testEnv.authenticatedContext(uid) : testEnv.unauthenticatedContext()).firestore();
}
test("verified recipients read and delete their own membership; no clients create, update or list", async () => {
  const grants = "complimentaryMemberships";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection(grants).doc("alice").set({
      uid: "alice", tier: "elite", expiresAt: new Date(Date.now() + 60_000)
    });
  });
  const verified = testEnv.authenticatedContext("alice", { email_verified: true }).firestore();
  const other = testEnv.authenticatedContext("bob", { email_verified: true }).firestore();
  const target = verified.collection(grants).doc("alice");
  await assertSucceeds(target.get());
  await assertFails(other.collection(grants).doc("alice").get());
  await assertFails(getDbFor("alice").collection(grants).doc("alice").get());
  await assertFails(getDbFor(null).collection(grants).doc("alice").get());
  await assertFails(verified.collection(grants).get());
  await assertFails(target.update({ tier: "pro" }));
  await assertFails(other.collection(grants).doc("alice").delete());
  await assertFails(getDbFor(null).collection(grants).doc("alice").delete());
  await assertSucceeds(target.delete());
  await assertFails(other.collection(grants).doc("bob").set({
    uid: "bob", tier: "elite", expiresAt: new Date(Date.now() + 60_000)
  }));
});

test("expired, invalid-tier, and mismatched complimentary grants cannot be read", async () => {
  for (const [uid, data] of [
    ["expired", { uid: "expired", tier: "pro", expiresAt: pastDate() }],
    ["bad-tier", { uid: "bad-tier", tier: "founder", expiresAt: new Date(Date.now() + 60_000) }],
    ["mismatch", { uid: "another", tier: "elite", expiresAt: new Date(Date.now() + 60_000) }]
  ]) {
    await testEnv.withSecurityRulesDisabled(async ctx => {
      await ctx.firestore().collection("complimentaryMemberships").doc(uid).set(data);
    });
    const db = testEnv.authenticatedContext(uid, { email_verified: true }).firestore();
    await assertFails(db.collection("complimentaryMemberships").doc(uid).get());
  }
});

test("password sign-ins must be verified and have a server-granted reviewer claim", async () => {
  const uid = "dedicated-reviewer";
  const provider = { firebase: { sign_in_provider: "password" } };
  const dbFor = (id, token) => testEnv.authenticatedContext(id, token).firestore();
  const token = { ...provider, email_verified: true, lgPlayReviewer: true };
  const ref = (db, id = uid) => db.collection("users").doc(id);
  const grantRef = db => db.collection("complimentaryMemberships").doc(uid);
  await testEnv.withSecurityRulesDisabled(async ctx => {
    const db = ctx.firestore();
    await ref(db).set({ userId: uid, displayName: "Test reviewer" });
    await ref(db, "ordinary").set({ userId: "ordinary", displayName: "Ordinary test user" });
    await grantRef(db).set({ uid, tier: "elite", expiresAt: new Date(Date.now() + 60_000) });
  });
  await assertSucceeds(ref(dbFor(uid, token)).get());
  await assertSucceeds(grantRef(dbFor(uid, token)).get());
  await assertFails(ref(dbFor(uid, { ...token, lgPlayReviewer: false })).get());
  await assertFails(ref(dbFor(uid, { ...token, email_verified: false })).get());
  await assertFails(grantRef(dbFor(uid, { ...token, lgPlayReviewer: false })).get());
  await assertFails(ref(dbFor(uid, token), "ordinary").get());
  await assertFails(grantRef(dbFor(uid, token)).update({ tier: "pro" }));
  await assertSucceeds(ref(dbFor("ordinary", { firebase: { sign_in_provider: "google.com" } }), "ordinary").get());
});
