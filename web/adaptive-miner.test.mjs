import test from "node:test";
import assert from "node:assert/strict";
import { compareMiningStrategy, snapshotStatus } from "./adaptive-miner.mjs";

const baseline = {
  hours: 48, grossPerDay: 20, watts: 2000, peakHours: 8, peakRate: 0.2,
  offPeakRate: 0.1, rentalPerDay: 10, setupFee: 1, poolFeePercent: 2,
  payoutThreshold: 100, spendingCap: 21,
};
test("compares the same hashpower over the same term including tariffs and fees", () => {
  const result = compareMiningStrategy(baseline);
  assert.equal(result.gross, 40);
  assert.equal(result.poolFee, 0.8);
  assert.ok(Math.abs(result.power - 12.8) < 1e-9);
  assert.ok(Math.abs(result.physicalNet - 26.4) < 1e-9);
  assert.ok(Math.abs(result.rentalNet - 17.6) < 1e-9);
  assert.ok(Math.abs(result.payoutDays - 100 / 19.6) < 1e-9);
  assert.equal(result.withinCap, false);
  assert.equal(compareMiningStrategy({ ...baseline, spendingCap: result.rental }).withinCap, true);
});
test("handles zero payout, invalid range, and non-finite calculations", () => {
  assert.equal(compareMiningStrategy({ ...baseline, grossPerDay: 0 }).payoutDays, null);
  assert.equal(compareMiningStrategy({ ...baseline, poolFeePercent: 100 }).payoutDays, null);
  for (const change of [{ hours: 0 }, { hours: 241 }, { peakHours: 25 },
    { poolFeePercent: 101 }, { watts: NaN }, { grossPerDay: Number.MAX_VALUE },
    { setupFee: -1 }]) assert.equal(compareMiningStrategy({ ...baseline, ...change }), null);
});
test("classifies recent, stale, absent and future quotes", () => {
  const now = 900000;
  assert.equal(snapshotStatus(now - 300000, now), "Recent");
  assert.equal(snapshotStatus(now - 300001, now), "Stale");
  for (const time of [NaN, 0, now + 1]) assert.equal(snapshotStatus(time, now), "Unavailable");
});
