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
test("only the verified recipient reads an active complimentary membership; no clients create, update or list", async () => {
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
  await assertFails(other.collection(grants).doc("bob").set({
    uid: "bob", tier: "elite", expiresAt: new Date(Date.now() + 60_000)
  }));
});

test("account owners can delete their own active, expired, or absent grants only", async () => {
  const grants = "complimentaryMemberships";
  const owner = testEnv.authenticatedContext("delete-owner", { email_verified: true }).firestore();
  const other = testEnv.authenticatedContext("delete-other", { email_verified: true }).firestore();
  const guest = testEnv.unauthenticatedContext().firestore();
  const target = owner.collection(grants).doc("delete-owner");

  for (const expiresAt of [new Date(Date.now() + 60_000), pastDate()]) {
    await testEnv.withSecurityRulesDisabled(async ctx => {
      await ctx.firestore().collection(grants).doc("delete-owner").set({
        uid: "delete-owner", tier: "elite", expiresAt
      });
    });
    await assertFails(other.collection(grants).doc("delete-owner").delete());
    await assertFails(guest.collection(grants).doc("delete-owner").delete());
    await assertSucceeds(target.delete());
    await testEnv.withSecurityRulesDisabled(async ctx => {
      const deleted = await ctx.firestore().collection(grants).doc("delete-owner").get();
      require("node:assert/strict").equal(deleted.exists, false);
    });
  }
  // Retrying a partially completed deletion must not require the grant to exist.
  await assertSucceeds(target.delete());
  await assertFails(target.set({
    uid: "delete-owner", tier: "elite", expiresAt: new Date(Date.now() + 60_000)
  }));
});

test("unapproved password accounts cannot delete grants; approved reviewer owners can", async () => {
  const grants = "complimentaryMemberships";
  const passwordClaims = { firebase: { sign_in_provider: "password" }, email_verified: true };
  const unapproved = testEnv.authenticatedContext("review-delete", passwordClaims).firestore();
  const reviewer = testEnv.authenticatedContext("review-delete", {
    ...passwordClaims, lgPlayReviewer: true
  }).firestore();
  await testEnv.withSecurityRulesDisabled(async ctx => {
    await ctx.firestore().collection(grants).doc("review-delete").set({
      uid: "review-delete", tier: "elite", expiresAt: pastDate()
    });
  });
  await assertFails(unapproved.collection(grants).doc("review-delete").delete());
  await assertSucceeds(reviewer.collection(grants).doc("review-delete").delete());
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
