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
} from "./adaptive-miner-lab.mjs";

test("live purchases are disabled", () => {
  assert.equal(LIVE_PURCHASES_ENABLED, false);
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
  assert.equal(plan.livePurchasesEnabled, false);
  assert.ok(plan.ranked.length >= 2);
  assert.ok(plan.recommended);
  assert.match(plan.disclaimer, /does not place NiceHash orders/i);
  assert.match(plan.disclaimer, /disabled pending business approval/i);
});

test("quote service is idempotent and refuses execution", () => {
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
  assert.equal(exec.status, "EXECUTE_DISABLED");
  assert.equal(exec.livePurchasesEnabled, false);
  assert.match(exec.officialBuyUrl, /nicehash\.com/);
  const foreign = executeMiningOrderQuote(first.quoteId, "another_account");
  assert.equal(foreign.status, "REJECTED_INVALID");
  const replay = executeMiningOrderQuote(first.quoteId, "acct_public_1");
  assert.equal(replay.status, "EXECUTE_DISABLED");
  const actions = getAuditLog().map((e) => e.action);
  assert.ok(actions.includes("QUOTED"));
  assert.ok(actions.includes("EXECUTE_DISABLED"));
});
