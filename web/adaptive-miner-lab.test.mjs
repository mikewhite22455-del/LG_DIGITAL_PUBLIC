import test from "node:test";
import assert from "node:assert/strict";
import {
  LIVE_PURCHASES_ENABLED,
  classifyProvenance,
  comparePhysicalVsRental,
  createMiningOrderQuote,
  estimateTouDailyCost,
  executeMiningOrderQuote,
  getAuditLog,
  resetQuoteStoreForTests,
  spentTodayUsd,
} from "./adaptive-miner-lab.mjs";

test("live purchases are enabled for authorized checkout", () => {
  assert.equal(LIVE_PURCHASES_ENABLED, true);
});

test("TOU schedule blends off/on peak rates", () => {
  const tou = estimateTouDailyCost(3000);
  assert.ok(tou);
  assert.ok(tou.energyKwh > 70 && tou.energyKwh < 75);
  assert.ok(tou.blendedRateUsdPerKwh > 0.08 && tou.blendedRateUsdPerKwh < 0.15);
  assert.ok(tou.costUsd > 5);
});

test("provenance marks expired quotes stale", () => {
  const now = 1_000_000;
  const stale = classifyProvenance(now - 200_000, now);
  assert.equal(stale.quality, "STALE");
  const estimate = classifyProvenance(now - 10_000, now);
  assert.equal(estimate.quality, "ESTIMATE");
  const actual = classifyProvenance(now - 10_000, now, 120_000, true);
  assert.equal(actual.quality, "ACTUAL");
});

test("physical vs rental strategy lab ranks advisory plans", () => {
  const plan = comparePhysicalVsRental({
    physical: {
      profileId: "antminer-s21-pro",
      name: "Antminer S21 Pro",
      algorithm: "SHA256",
      hashrate: 234,
      hashrateUnit: "TH/s",
      powerWatts: 3510,
      grossRevenueUsdPerDay: 18,
      poolFeePercent: 2,
    },
    rental: {
      label: "NiceHash SHA256 rent",
      algorithm: "SHA256",
      units: 1,
      unitLabel: "PH/s",
      marketPriceBtcPerUnitDay: 0.000412,
      poolRevenueBtcPerUnitDay: 0.000445,
      durationHours: 24,
      isEasyMining: false,
    },
    btcUsd: 100000,
  });
  assert.equal(plan.advisoryOnly, true);
  assert.equal(plan.livePurchasesEnabled, true);
  assert.ok(plan.ranked.length >= 2);
  assert.ok(plan.recommended);
  assert.match(plan.disclaimer, /official NiceHash/i);
  assert.match(plan.disclaimer, /private order/i);
});

test("quote service is idempotent and authorizes checkout", () => {
  resetQuoteStoreForTests();
  const req = {
    accountId: "acct_public_1",
    algorithm: "SHA256",
    packageOrMarketId: "marketplace",
    spendUsd: 25,
    idempotencyKey: "idem-1",
  };
  const first = createMiningOrderQuote(req);
  assert.equal(first.status, "QUOTED");
  const dup = createMiningOrderQuote(req);
  assert.equal(dup.status, "DUPLICATE_IDEMPOTENCY");
  assert.equal(dup.quoteId, first.quoteId);
  const exec = executeMiningOrderQuote(first.quoteId, "acct_public_1");
  assert.equal(exec.status, "CHECKOUT_READY");
  assert.equal(exec.livePurchasesEnabled, true);
  assert.match(exec.officialBuyUrl, /nicehash\.com/);
  assert.equal(spentTodayUsd("acct_public_1"), 25);
  const replay = executeMiningOrderQuote(first.quoteId, "acct_public_1");
  assert.equal(replay.status, "CHECKOUT_READY");
  assert.equal(spentTodayUsd("acct_public_1"), 25);
  const actions = getAuditLog().map((e) => e.action);
  assert.ok(actions.includes("QUOTED"));
  assert.ok(actions.includes("CHECKOUT_READY"));
});

test("quote keys are isolated by account and expired or cross-account quotes cannot be reused", () => {
  resetQuoteStoreForTests();
  const req = { accountId: "alpha", algorithm: "SHA256", spendUsd: 25, idempotencyKey: "key" };
  const first = createMiningOrderQuote(req, 100);
  const other = createMiningOrderQuote({ ...req, accountId: "beta" }, 100);
  assert.notEqual(first.quoteId, other.quoteId);
  assert.equal(createMiningOrderQuote(req, 101).quoteId, first.quoteId);
  assert.equal(createMiningOrderQuote({ ...req, spendUsd: 80 }, 101).status, "REJECTED_INVALID");
  assert.equal(executeMiningOrderQuote(first.quoteId, "beta", 101).status, "REJECTED_INVALID");
  assert.equal(executeMiningOrderQuote(first.quoteId, "alpha", first.expiresAtMs).status, "REJECTED_INVALID");
  resetQuoteStoreForTests();
  assert.equal(executeMiningOrderQuote(first.quoteId, "alpha", 102).status, "REJECTED_INVALID");
});
