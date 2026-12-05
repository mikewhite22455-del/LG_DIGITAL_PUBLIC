import test from "node:test";
import assert from "node:assert/strict";
import { estimateBuyerFees, buildAlgoCompare } from "../web/hashrate-lab.mjs";
import { scoreBuyerOpportunity } from "../web/nicehash-public.mjs";
const defaults = { marketPrice: 0.001, poolRevenue: 0.00104, orderSpent: 0.001, poolFeeRate: 0.01, otherFees: 0.00001 };
test("a positive gross margin can be a loss after all fees", () => {
  const r = estimateBuyerFees(defaults);
  assert.ok(Math.abs(r.buyerFee - 0.00003) < 1e-12);
  assert.ok(Math.abs(r.poolFee - 0.0000104) < 1e-12);
  assert.ok(Math.abs(r.allInCost - 0.00105) < 1e-12);
  assert.ok(Math.abs(r.profit + 0.0000204) < 1e-12);
  assert.ok(r.netPct < 0);
});
test("missing quotes and negative fees are not taken as zero", () => {
  for (const change of [{ marketPrice: null }, { poolRevenue: NaN }, { orderSpent: 0 }, { otherFees: -1 }, {poolFeeRate: 1.1}]) {
    assert.equal(estimateBuyerFees({ ...defaults, ...change }), null);
  }
});
test("only compatible sample rate pairs are marked for fee estimates, and never recommended", () => {
  const row = { name: "SCRYPT", min_price: 0.001, speed_text: "MH/s" };
  const scored = scoreBuyerOpportunity(row, { marketPrice: 0.000001, marketUnit: "MH/s" });
  assert.equal(scored.buyerRevenueBasis, "normalized-sample");
  assert.ok(Math.abs(scored.poolRevenue - 0.000002) < 1e-15);
  assert.equal(scored.worthIt, false);
  assert.equal(scoreBuyerOpportunity(row, { marketPrice: 0.01, marketUnit: "Sol/s" }).buyerRevenueBasis, null);
  assert.ok(buildAlgoCompare().every(x => x.worthIt === false));
});
