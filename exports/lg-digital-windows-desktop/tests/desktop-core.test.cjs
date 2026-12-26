"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");

const { DeviceKeyVault } = require("../src/main/key-vault.cjs");
const {
  verifyMembershipServerSide,
  assertSafeStripeUrl,
} = require("../src/main/entitlement-service.cjs");
const {
  LIVE_NETWORK_DISPATCH_LOCKED,
  evaluateLiveTradingGate,
} = require("../src/main/exchange-adapters.cjs");
const { runAllExchangeVerifications } = require("../src/main/exchange-verification.cjs");
const {
  RIG_PRESETS,
  calculateAnyRigEconomics,
  resolveNiceHashReferralUrl,
} = require("../src/main/mining-lab.cjs");

test("DeviceKeyVault enforces Withdrawals OFF, encrypts secrets on disk, and masks summaries", () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "lg-vault-test-"));
  try {
    const vault = new DeviceKeyVault({ baseDir: tmpDir });

    assert.throws(
      () =>
        vault.saveCredentials({
          exchangeId: "kraken",
          apiKey: "KRAKEN_KEY_12345678",
          apiSecret: "SUPER_SECRET_NEVER_PLAINTEXT_9999",
          withdrawalsOffConfirmed: false,
        }),
      /Withdrawals/i
    );

    assert.throws(
      () =>
        vault.saveCredentials({
          exchangeId: "ndax",
          apiKey: "NDAX_KEY_12345678",
          apiSecret: "NDAX_SECRET_12345678",
          userId: "not-a-number",
          withdrawalsOffConfirmed: true,
        }),
      /numeric NDAX User ID/i
    );

    const summary = vault.saveCredentials({
      exchangeId: "kraken",
      apiKey: "KRAKEN_KEY_12345678",
      apiSecret: "SUPER_SECRET_NEVER_PLAINTEXT_9999",
      withdrawalsOffConfirmed: true,
    });
    assert.equal(summary.configured, true);
    assert.equal(summary.withdrawalsOffConfirmed, true);
    assert.equal(summary.maskedKey.endsWith("5678"), true);
    assert.equal("apiSecret" in summary, false);

    // Ensure raw secret never touches disk in plaintext
    const rawDisk = fs.readFileSync(path.join(tmpDir, "exchange-keys.vault.json"), "utf8");
    assert.equal(rawDisk.includes("SUPER_SECRET_NEVER_PLAINTEXT_9999"), false);
    assert.equal(rawDisk.includes("KRAKEN_KEY_12345678"), false);

    // Round-trip main-process decryption works
    const decrypted = vault.getDecryptedCredentials("kraken");
    assert.equal(decrypted.apiSecret, "SUPER_SECRET_NEVER_PLAINTEXT_9999");

    // OS safeStorage DPAPI path
    const mockSafeStorage = {
      isEncryptionAvailable: () => true,
      encryptString: (str) => Buffer.from(`DPAPI:${str}`, "utf8"),
      decryptString: (buf) => buf.toString("utf8").replace(/^DPAPI:/, ""),
    };
    const dpapiVault = new DeviceKeyVault({ baseDir: path.join(tmpDir, "dpapi"), safeStorage: mockSafeStorage });
    const dpapiSummary = dpapiVault.saveCredentials({
      exchangeId: "ndax",
      userId: "424242",
      apiKey: "NDAX_TRADE_ONLY_8888",
      apiSecret: "NDAX_SECRET_DPAPI_7777",
      withdrawalsOffConfirmed: true,
    });
    assert.equal(dpapiSummary.encryptionMode, "os-safeStorage");
    assert.equal(dpapiVault.getDecryptedCredentials("ndax").userId, "424242");
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});

test("Server-side Stripe verification fails closed and accepts only active verified server entitlements", async () => {
  const now = Date.parse("2026-12-22T12:00:00Z");

  // Unverified email -> fail closed
  const unverified = await verifyMembershipServerSide({
    uid: "user_1",
    emailVerified: false,
    idToken: "tok",
    nowMs: now,
  });
  assert.equal(unverified.active, false);
  assert.equal(unverified.tier, "free");

  // Active server-written Stripe Pro membership -> unlocked
  const activeFetch = async (url) => {
    if (url.includes("/stripeMemberships/user_1")) {
      return {
        ok: true,
        async json() {
          return {
            fields: {
              uid: { stringValue: "user_1" },
              tier: { stringValue: "pro" },
              status: { stringValue: "active" },
              currentPeriodEnd: { timestampValue: "2027-01-22T12:00:00Z" },
              cancelAtPeriodEnd: { booleanValue: false },
            },
          };
        },
      };
    }
    return { ok: false, status: 404, async json() { return {}; } };
  };

  const verifiedPro = await verifyMembershipServerSide({
    uid: "user_1",
    emailVerified: true,
    idToken: "valid_id_token",
    nowMs: now,
    fetchImpl: activeFetch,
  });
  assert.equal(verifiedPro.active, true);
  assert.equal(verifiedPro.tier, "pro");
  assert.equal(verifiedPro.verifiedServerSide, true);

  // Expired Stripe membership -> fail closed
  const expiredFetch = async (url) => {
    if (url.includes("/stripeMemberships/user_1")) {
      return {
        ok: true,
        async json() {
          return {
            fields: {
              uid: { stringValue: "user_1" },
              tier: { stringValue: "elite" },
              status: { stringValue: "active" },
              currentPeriodEnd: { timestampValue: "2026-12-01T00:00:00Z" },
            },
          };
        },
      };
    }
    return { ok: false, status: 404, async json() { return {}; } };
  };

  const expired = await verifyMembershipServerSide({
    uid: "user_1",
    emailVerified: true,
    idToken: "valid_id_token",
    nowMs: now,
    fetchImpl: expiredFetch,
  });
  assert.equal(expired.active, false);
  assert.equal(expired.tier, "free");

  // URL host safety
  assert.equal(assertSafeStripeUrl("https://checkout.stripe.com/c/pay/cs_test_123").startsWith("https://checkout.stripe.com"), true);
  assert.throws(() => assertSafeStripeUrl("https://evil.example.com/phish"), /Blocked non-Stripe/i);
});

test("Kraken Pro, Coinbase Advanced, NDAX, and Gemini pass zero-funds USD+CAD order, fill, cancel, recovery, and withdrawal-block checks", async () => {
  const report = await runAllExchangeVerifications();
  assert.equal(report.mode, "ZERO_REAL_FUNDS_SIMULATION");
  assert.equal(report.allPassed, true);
  assert.equal(report.exchanges.length, 4);
  assert.deepEqual(
    report.exchanges.map((e) => e.exchangeId),
    ["kraken", "coinbase", "ndax", "gemini"]
  );
  for (const ex of report.exchanges) {
    assert.equal(ex.passed, true, `${ex.displayName} failed verification`);
    assert.equal(ex.checks.order.passed, true);
    assert.equal(ex.checks.fill.passed, true);
    assert.equal(ex.checks.cancel.passed, true);
    assert.equal(ex.checks.recovery.passed, true);
    assert.equal(ex.checks.withdrawalBlock.passed, true);
  }
});

test("Live Trading Gate enforces STOP ALL, opt-in, 4-exchange verification, Stripe, vault, RC1 lock, and Private Owner unlock", async () => {
  assert.equal(LIVE_NETWORK_DISPATCH_LOCKED, true);
  const report = await runAllExchangeVerifications();

  const lockedByRc1 = evaluateLiveTradingGate({
    verificationReport: report,
    entitlement: { active: true, verifiedServerSide: true, tier: "pro" },
    vaultSummaries: [{ exchangeId: "kraken", configured: true, withdrawalsOffConfirmed: true }],
    liveOptIn: { riskAccepted: true, typedPhrase: "START LIVE", preflightFresh: true },
    stopAllTripped: false,
  });
  assert.equal(lockedByRc1.unlocked, false);
  assert.equal(lockedByRc1.blockers.length, 1);
  assert.match(lockedByRc1.blockers[0], /RC1 Build Safety Lock/);

  const unlockedWhenReleaseFlipEnabled = evaluateLiveTradingGate({
    verificationReport: report,
    entitlement: { active: true, verifiedServerSide: true, tier: "pro" },
    vaultSummaries: [{ exchangeId: "kraken", configured: true, withdrawalsOffConfirmed: true }],
    liveOptIn: { riskAccepted: true, typedPhrase: "START LIVE", preflightFresh: true },
    stopAllTripped: false,
    liveNetworkDispatchLocked: false,
  });
  assert.equal(unlockedWhenReleaseFlipEnabled.unlocked, true);

  const unlockedInPrivateOwnerBuild = evaluateLiveTradingGate({
    verificationReport: report,
    entitlement: { active: false, verifiedServerSide: false, tier: "free" },
    vaultSummaries: [{ exchangeId: "gemini", configured: true, withdrawalsOffConfirmed: true }],
    liveOptIn: { riskAccepted: true, typedPhrase: "START LIVE", preflightFresh: true },
    stopAllTripped: false,
    privateOwnerBuild: true,
  });
  assert.equal(unlockedInPrivateOwnerBuild.unlocked, true);
  assert.equal(unlockedInPrivateOwnerBuild.privateOwnerBuild, true);

  const haltedByStopAll = evaluateLiveTradingGate({
    verificationReport: report,
    entitlement: { active: true, verifiedServerSide: true, tier: "pro" },
    vaultSummaries: [{ exchangeId: "kraken", configured: true, withdrawalsOffConfirmed: true }],
    liveOptIn: { riskAccepted: true, typedPhrase: "START LIVE", preflightFresh: true },
    stopAllTripped: true,
    liveNetworkDispatchLocked: false,
    privateOwnerBuild: true,
  });
  assert.equal(haltedByStopAll.unlocked, false);
  assert.match(haltedByStopAll.blockers[0], /STOP ALL/);
});

test("Any-Rig Mining Lab calculates ASIC, GPU, CPU, and custom rigs plus NiceHash referral URLs", () => {
  assert.equal(RIG_PRESETS.length >= 10, true);

  const customRig = calculateAnyRigEconomics({
    name: "Basement 4x Custom Rig",
    algorithm: "SHA-256",
    hashrate: 150,
    unit: "TH/s",
    watts: 3000,
    rigCount: 4,
    electricityRate: 0.076,
    poolFeePct: 1.5,
    hardwareCostUsd: 1800,
  });
  assert.equal(customRig.totalHashrateDisplay, "600 TH/s");
  assert.equal(customRig.totalWatts, 12000);
  assert.equal(customRig.dailyKwh, 288);
  assert.equal(customRig.profitable, true);

  const fallbackRef = resolveNiceHashReferralUrl({ NICEHASH_AFFILIATE_URL: "NICEHASH_AFFILIATE_URL_PLACEHOLDER" });
  assert.equal(fallbackRef.referralActive, false);

  const activeRef = resolveNiceHashReferralUrl({ NICEHASH_REFERRAL_CODE: "LGDIGITAL15" });
  assert.equal(activeRef.referralActive, true);
  assert.equal(activeRef.url.includes("LGDIGITAL15"), true);
});

test("HASHCADE free-play arcade is wired into Desktop renderer, main IPC, and carries ViaBTC referral", () => {
  const desktopRoot = path.join(__dirname, "..");
  const indexHtml = fs.readFileSync(path.join(desktopRoot, "src", "renderer", "index.html"), "utf8");
  const mainCjs = fs.readFileSync(path.join(desktopRoot, "src", "main", "main.cjs"), "utf8");
  const preloadCjs = fs.readFileSync(path.join(desktopRoot, "src", "main", "preload.cjs"), "utf8");
  const hashcadeHtml = fs.readFileSync(path.join(desktopRoot, "src", "renderer", "hashcade.html"), "utf8");

  assert.equal(indexHtml.includes('data-view="hashcade"'), true);
  assert.equal(indexHtml.includes('id="view-hashcade"'), true);
  assert.equal(indexHtml.includes('src="./hashcade.html"'), true);
  assert.equal(mainCjs.includes('lg:openHashcadeWindow'), true);
  assert.equal(mainCjs.includes('"www.viabtc.com"'), true);
  assert.equal(preloadCjs.includes('openHashcadeWindow'), true);
  assert.equal(hashcadeHtml.includes("https://www.viabtc.com/signup?refer=2383321"), true);
});
