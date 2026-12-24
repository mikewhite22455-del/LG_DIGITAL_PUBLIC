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
  await assertFails(
    anonDb.collection("users").doc("alice").collection("watchlists").get()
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

  await assertSucceeds(
    userRef.update({
      displayName: "Alice Pro",
      platform: "web",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    userRef.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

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

  await assertSucceeds(
    docRef.update({
      cashUsd: 8000.0,
      totalEquityUsd: 10610.25,
      volatilityThreshold: 60,
      sourceDevice: "web",
      updatedAt: pastDate(1000),
    })
  );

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

test("owner can CRUD price, pct, RSI alerts, strategies, and custom watchlists with strict validation", async () => {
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

  const rsiAlertRef = aliceDb.collection("users").doc("alice").collection("alerts").doc("SOL_RSI_BELOW");
  await assertSucceeds(
    rsiAlertRef.set({
      userId: "alice",
      symbol: "SOL",
      direction: "RSI_BELOW",
      targetPriceUsd: 30,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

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

  const wlRef = aliceDb.collection("users").doc("alice").collection("watchlists").doc("core_kraken");
  await assertSucceeds(
    wlRef.set({
      userId: "alice",
      name: "Core Kraken",
      symbolsCsv: "BTC,ETH,SOL,LINK",
      pinnedToWidget: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    wlRef.update({
      symbolsCsv: "BTC,ETH,SOL,LINK,XRP",
      pinnedToWidget: false,
      updatedAt: pastDate(1000),
    })
  );
  // Empty watchlist name must fail
  await assertFails(
    aliceDb.collection("users").doc("alice").collection("watchlists").doc("bad_wl").set({
      userId: "alice",
      name: "",
      symbolsCsv: "BTC",
      pinnedToWidget: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  // Future timestamp must fail
  await assertFails(
    aliceDb.collection("users").doc("alice").collection("watchlists").doc("future_wl").set({
      userId: "alice",
      name: "Future",
      symbolsCsv: "BTC",
      pinnedToWidget: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Query list by owner succeeds; cross-user list fails
  await assertSucceeds(aliceDb.collection("users").doc("alice").collection("alerts").get());
  await assertSucceeds(aliceDb.collection("users").doc("alice").collection("strategies").get());
  await assertSucceeds(aliceDb.collection("users").doc("alice").collection("watchlists").get());
  await assertFails(bobDb.collection("users").doc("alice").collection("alerts").get());
  await assertFails(bobDb.collection("users").doc("alice").collection("strategies").get());
  await assertFails(bobDb.collection("users").doc("alice").collection("watchlists").get());

  // Delete succeeds for owner, fails for other user
  await assertFails(bobDb.collection("users").doc("alice").collection("watchlists").doc("core_kraken").delete());
  await assertSucceeds(wlRef.delete());
  await assertSucceeds(alertRef.delete());
  await assertSucceeds(rsiAlertRef.delete());
  await assertSucceeds(stratRef.delete());
});

test("stripeMemberships allows verified owner to read active entitlement only; denies client writes, list, expired/canceled, and cross-user access", async () => {
  const futureEnd = new Date(Date.now() + 86400 * 30 * 1000);
  const expiredEnd = new Date(Date.now() - 60_000);
  const now = pastDate(1000);

  await testEnv.withSecurityRulesDisabled(async ctx => {
    const adminDb = ctx.firestore({ databaseId: DATABASE_ID });
    await adminDb.collection("stripeMemberships").doc("alice").set({
      uid: "alice",
      tier: "elite",
      status: "active",
      currentPeriodEnd: futureEnd,
      cancelAtPeriodEnd: false,
      source: "stripe",
      lastEventCreated: 1766300000,
      updatedAt: now,
    });
    await adminDb.collection("stripeMemberships").doc("carol").set({
      uid: "carol",
      tier: "pro",
      status: "canceled",
      currentPeriodEnd: futureEnd,
      cancelAtPeriodEnd: true,
      source: "stripe",
      lastEventCreated: 1766300000,
      updatedAt: now,
    });
    await adminDb.collection("stripeMemberships").doc("dave").set({
      uid: "dave",
      tier: "pro",
      status: "active",
      currentPeriodEnd: expiredEnd,
      cancelAtPeriodEnd: false,
      source: "stripe",
      lastEventCreated: 1766300000,
      updatedAt: now,
    });
    await adminDb.collection("stripeCustomers").doc("alice").set({
      uid: "alice",
      stripeCustomerId: "cus_secret_123",
      updatedAt: now,
    });
    await adminDb.collection("stripeEvents").doc("evt_secret_123").set({
      uid: "alice",
      eventCreated: 1766300000,
      processedAt: now,
    });
  });

  const aliceVerifiedDb = testEnv
    .authenticatedContext("alice", { email_verified: true })
    .firestore({ databaseId: DATABASE_ID });
  const aliceUnverifiedDb = testEnv
    .authenticatedContext("alice", { email_verified: false })
    .firestore({ databaseId: DATABASE_ID });
  const bobVerifiedDb = testEnv
    .authenticatedContext("bob", { email_verified: true })
    .firestore({ databaseId: DATABASE_ID });
  const carolVerifiedDb = testEnv
    .authenticatedContext("carol", { email_verified: true })
    .firestore({ databaseId: DATABASE_ID });
  const daveVerifiedDb = testEnv
    .authenticatedContext("dave", { email_verified: true })
    .firestore({ databaseId: DATABASE_ID });

  // Verified owner can read active, unexpired Stripe entitlement
  const snap = await assertSucceeds(aliceVerifiedDb.collection("stripeMemberships").doc("alice").get());
  assert.equal(snap.data().tier, "elite");

  // Unverified email, cross-user, list, canceled, and expired must fail
  await assertFails(aliceUnverifiedDb.collection("stripeMemberships").doc("alice").get());
  await assertFails(bobVerifiedDb.collection("stripeMemberships").doc("alice").get());
  await assertFails(aliceVerifiedDb.collection("stripeMemberships").get());
  await assertFails(carolVerifiedDb.collection("stripeMemberships").doc("carol").get());
  await assertFails(daveVerifiedDb.collection("stripeMemberships").doc("dave").get());

  // Clients can never forge/create/update stripeMemberships
  await assertFails(
    bobVerifiedDb.collection("stripeMemberships").doc("bob").set({
      uid: "bob",
      tier: "elite",
      status: "active",
      currentPeriodEnd: futureEnd,
      source: "stripe",
      updatedAt: now,
    })
  );
  await assertFails(
    aliceVerifiedDb.collection("stripeMemberships").doc("alice").update({ tier: "pro" })
  );

  // Server-only collections are completely unreadable/unwritable by clients
  await assertFails(aliceVerifiedDb.collection("stripeCustomers").doc("alice").get());
  await assertFails(aliceVerifiedDb.collection("stripeCustomers").doc("alice").set({ uid: "alice", stripeCustomerId: "cus_fake" }));
  await assertFails(aliceVerifiedDb.collection("stripeEvents").doc("evt_secret_123").get());

  // Owner delete allowed for account deletion cleanup; cross-user delete denied
  await assertFails(bobVerifiedDb.collection("stripeMemberships").doc("alice").delete());
  await assertSucceeds(aliceVerifiedDb.collection("stripeMemberships").doc("alice").delete());
});

