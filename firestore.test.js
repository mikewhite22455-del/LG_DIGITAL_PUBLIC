const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "gen-lang-client-0651956804";
const DATABASE_ID = "ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df";
const RULES = fs.readFileSync("firestore.rules", "utf8");

let testEnv;

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules: RULES,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function getDbFor(uid) {
  const ctx = uid
    ? testEnv.authenticatedContext(uid)
    : testEnv.unauthenticatedContext();
  return ctx.firestore({ databaseId: DATABASE_ID });
}

test("unauthenticated users cannot read or write any user collections", async () => {
  const anonDb = getDbFor(null);
  const now = pastDate();

  await assertFails(anonDb.collection("users").doc("alice").get());
  await assertFails(
    anonDb.collection("users").doc("alice").set({
      userId: "alice",
      displayName: "Alice",
      platform: "android",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    anonDb.collection("users").doc("alice").collection("portfolios").doc("paper_main").get()
  );
  await assertFails(
    anonDb.collection("users").doc("alice").collection("alerts").get()
  );
  await assertFails(
    anonDb.collection("users").doc("alice").collection("strategies").get()
  );
});

test("owner can create, read, and partially update user profile while preserving createdAt", async () => {
  const aliceDb = getDbFor("alice");
  const created = pastDate(5000);
  const userRef = aliceDb.collection("users").doc("alice");

  await assertSucceeds(
    userRef.set({
      userId: "alice",
      displayName: "Alice Trader",
      email: "alice@example.com",
      platform: "android",
      createdAt: created,
      updatedAt: created,
    })
  );

  const snap = await assertSucceeds(userRef.get());
  assert.equal(snap.exists, true);
  assert.equal(snap.data().displayName, "Alice Trader");

  // Partial update preserves immutable createdAt & userId
  await assertSucceeds(
    userRef.update({
      displayName: "Alice Pro",
      platform: "web",
      updatedAt: pastDate(1000),
    })
  );

  // Attempting to mutate createdAt must fail
  await assertFails(
    userRef.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Listing /users is denied
  await assertFails(aliceDb.collection("users").get());
});

test("owner can sync paper portfolio snapshot and cross-user access is denied", async () => {
  const aliceDb = getDbFor("alice");
  const bobDb = getDbFor("bob");
  const created = pastDate(4000);
  const docRef = aliceDb
    .collection("users")
    .doc("alice")
    .collection("portfolios")
    .doc("paper_main");

  await assertSucceeds(
    docRef.set({
      userId: "alice",
      cashUsd: 8250.5,
      totalEquityUsd: 10420.75,
      holdingsJson: JSON.stringify([{ symbol: "BTC", quantity: 0.02, avgEntryPrice: 91000 }]),
      ordersJson: JSON.stringify([{ symbol: "BTC", side: "BUY", amount: 1820 }]),
      volatilityThreshold: 55,
      volatilityAlertEnabled: true,
      sourceDevice: "android",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update matching Kotlin CloudSyncRepository.pushPortfolioSync
  await assertSucceeds(
    docRef.update({
      cashUsd: 8000.0,
      totalEquityUsd: 10610.25,
      volatilityThreshold: 60,
      sourceDevice: "web",
      updatedAt: pastDate(1000),
    })
  );

  // Invalid negative cash or out-of-range volatilityThreshold rejected
  await assertFails(
    docRef.update({
      cashUsd: -50,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    docRef.update({
      volatilityThreshold: 120,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & write rejected
  const bobRef = bobDb
    .collection("users")
    .doc("alice")
    .collection("portfolios")
    .doc("paper_main");
  await assertFails(bobRef.get());
  await assertFails(
    bobRef.update({
      cashUsd: 999999,
      updatedAt: pastDate(500),
    })
  );
});

test("owner can CRUD price alerts and DCA/trailing-stop strategies with strict validation", async () => {
  const aliceDb = getDbFor("alice");
  const bobDb = getDbFor("bob");
  const created = pastDate(3000);

  const alertRef = aliceDb.collection("users").doc("alice").collection("alerts").doc("BTC_ABOVE");
  await assertSucceeds(
    alertRef.set({
      userId: "alice",
      symbol: "BTC",
      direction: "ABOVE",
      targetPriceUsd: 105000,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid direction rejected
  await assertFails(
    aliceDb.collection("users").doc("alice").collection("alerts").doc("BAD").set({
      userId: "alice",
      symbol: "BTC",
      direction: "SIDEWAYS",
      targetPriceUsd: 100000,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  const stratRef = aliceDb.collection("users").doc("alice").collection("strategies").doc("btc_dca");
  await assertSucceeds(
    stratRef.set({
      userId: "alice",
      symbol: "BTC",
      dcaAmountUsd: 250,
      cadenceDays: 7,
      trailingStopPct: 8.5,
      takeProfitPct: 25.0,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Query list by owner succeeds; cross-user list fails
  await assertSucceeds(aliceDb.collection("users").doc("alice").collection("alerts").get());
  await assertSucceeds(aliceDb.collection("users").doc("alice").collection("strategies").get());
  await assertFails(bobDb.collection("users").doc("alice").collection("alerts").get());
  await assertFails(bobDb.collection("users").doc("alice").collection("strategies").get());

  // Delete succeeds for owner, fails for other user
  await assertFails(bobDb.collection("users").doc("alice").collection("alerts").doc("BTC_ABOVE").delete());
  await assertSucceeds(alertRef.delete());
  await assertSucceeds(stratRef.delete());
});
