const { test } = require("node:test");
const assert = require("node:assert/strict");
const { randomBytes } = require("node:crypto");
const { initializeApp, deleteApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

const demoProject = "demo-lg-memberships";
const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
const storeHost = process.env.FIRESTORE_EMULATOR_HOST;
if (authHost !== "127.0.0.1:9099" || storeHost !== "127.0.0.1:8085" ||
    (process.env.GCLOUD_PROJECT && process.env.GCLOUD_PROJECT !== demoProject)) {
  throw new Error("This test is permitted only against the isolated localhost Firebase demo emulators.");
}

const documentUrl = (collection, uid) =>
  `http://${storeHost}/v1/projects/${demoProject}/databases/(default)/documents/${collection}/${encodeURIComponent(uid)}`;
const read = (collection, uid, token) => fetch(documentUrl(collection, uid), {
  headers: { Authorization: `Bearer ${token}` }
});
const signIn = (email, password) => fetch(
  `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=emulator-placeholder`, {
    method: "POST", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password, returnSecureToken: true })
  });
async function tokenFor(email, password) {
  const response = await signIn(email, password);
  assert.equal(response.status, 200);
  const { idToken } = await response.json();
  assert.equal(typeof idToken, "string");
  return idToken;
}

test("dedicated reviewer reuses password, gets only their Elite grant, and loses it after revocation", async () => {
  const app = initializeApp({ projectId: demoProject }, "isolated-reviewer-test");
  try {
    const auth = getAuth(app), db = getFirestore(app);
    const suffix = randomBytes(6).toString("hex");
    const email = `review-${suffix}@example.invalid`, otherEmail = `ordinary-${suffix}@example.invalid`;
    const password = randomBytes(32).toString("base64url");
    const reviewer = await auth.createUser({ email, password, emailVerified: true });
    const ordinary = await auth.createUser({ email: otherEmail, password, emailVerified: true });
    await auth.setCustomUserClaims(reviewer.uid, { lgPlayReviewer: true });
    await db.collection("users").doc(reviewer.uid).set({ userId: reviewer.uid, displayName: "Synthetic review workspace" });
    await db.collection("users").doc(ordinary.uid).set({ userId: ordinary.uid, displayName: "Synthetic account" });
    const grant = db.collection("complimentaryMemberships").doc(reviewer.uid);
    await grant.set({ uid: reviewer.uid, tier: "elite", expiresAt: Timestamp.fromMillis(Date.now()+180_000) });

    assert.equal((await signIn(email, "not-the-password")).status, 400);
    const first = await tokenFor(email, password);
    const second = await tokenFor(email, password);
    const claims = await auth.verifyIdToken(second);
    assert.equal(claims.uid, reviewer.uid);
    assert.equal(claims.firebase.sign_in_provider, "password");
    assert.equal(claims.email_verified, true);
    assert.equal(claims.lgPlayReviewer, true);
    assert.equal((await read("users", reviewer.uid, first)).status, 200);
    const full = await read("complimentaryMemberships", reviewer.uid, second);
    assert.equal(full.status, 200);
    assert.equal((await full.json()).fields.tier.stringValue, "elite");
    assert.equal((await read("users", ordinary.uid, second)).status, 403);

    const ordinaryToken = await tokenFor(otherEmail, password);
    assert.equal((await read("users", ordinary.uid, ordinaryToken)).status, 403);
    assert.equal((await read("complimentaryMemberships", reviewer.uid, ordinaryToken)).status, 403);
    await grant.delete();
    assert.equal((await read("complimentaryMemberships", reviewer.uid, second)).status, 403);
    await auth.setCustomUserClaims(reviewer.uid, {});
    assert.equal((await read("users", reviewer.uid, await tokenFor(email, password))).status, 403);
  } finally {
    await deleteApp(app);
  }
});
