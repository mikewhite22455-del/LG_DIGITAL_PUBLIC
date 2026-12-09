import test from "node:test";
import assert from "node:assert/strict";
import {
  BUYER_FEE_RATE,
  BUYING_STEPS,
  COINS,
  COMPARE_ROWS,
  MARKETPLACE_RULES,
  ORDER_CREATE_FEE,
  buildAlgoCompare,
  buildRivalBook,
  calcOrderEconomics,
  calcProfit,
  coinEdgePct,
  compareHashBudget,
  sampleVarianceOutcomes,
  sortOrderBook,
} from "./hashrate-lab.mjs";

test("algo compare ranks by edge and never marks sample rows as verified buy calls", () => {
  const rows = buildAlgoCompare();
  assert.equal(rows.length, COINS.length);
  for (let i = 1; i < rows.length; i += 1) {
    assert.ok(rows[i - 1].edgePct >= rows[i].edgePct);
  }
  const btc = rows.find((r) => r.id === "btc");
  assert.ok(btc);
  assert.ok(coinEdgePct(btc) > 3);
  assert.equal(btc.worthIt, false);
});

test("compareHashBudget applies buyer fee and caps to available hashrate", () => {
  const coin = COINS[0];
  const over = compareHashBudget(coin, coin.available + 500);
  assert.equal(over.capped, coin.available);
  const expectedCost = coin.marketPrice * coin.available * (1 + BUYER_FEE_RATE);
  assert.ok(Math.abs(over.cost - expectedCost) < 1e-12);
  assert.ok(over.revenue > over.cost);
});

test("calcOrderEconomics respects amount, price, and limit", () => {
  const eco = calcOrderEconomics({
    amountBtc: 0.0024,
    pricePerUnitDay: 0.000412,
    limit: 12,
  });
  assert.ok(eco.durationHours > 0);
  assert.ok(eco.projectedSpend <= 0.0024);
  assert.ok(Math.abs(eco.buyerFee - eco.projectedSpend * BUYER_FEE_RATE) < 1e-12);
});

test("calcProfit matches NiceHash-style fee stack from the buying guide example", () => {
  const result = calcProfit({
    orderSpent: 0.0016,
    poolPayoutBtc: 0.001685,
    poolFeeRate: 0.01,
    otherFees: 0.000005,
  });
  assert.ok(Math.abs(result.buyerFee - 0.000048) < 1e-12);
  assert.ok(Math.abs(result.totalCost - (0.0016 + 0.000048 + ORDER_CREATE_FEE)) < 1e-12);
  assert.ok(result.profit > 0);
});

test("buyer lab howto copy stays complete", () => {
  assert.equal(BUYING_STEPS.length, 6);
  assert.equal(COMPARE_ROWS.length, 6);
  assert.equal(MARKETPLACE_RULES.length, 3);
});

test("rival book ranks fixed orders first then higher price", () => {
  const coin = COINS[0];
  const yourPrice = coin.marketPrice;
  const ranked = sortOrderBook(buildRivalBook(coin, yourPrice));
  assert.equal(ranked[0].kind, "fixed");
  const you = ranked.find((o) => o.id === "you");
  assert.ok(you);
  assert.equal(you.price, yourPrice);
  for (let i = 1; i < ranked.length; i += 1) {
    const prev = ranked[i - 1];
    const cur = ranked[i];
    if (prev.kind === cur.kind) {
      assert.ok(prev.price >= cur.price);
    }
  }
});

test("variance samples widen for short orders", () => {
  const short = sampleVarianceOutcomes(0.001, 2);
  const long = sampleVarianceOutcomes(0.001, 48);
  const shortSpan = Math.max(...short) - Math.min(...short);
  const longSpan = Math.max(...long) - Math.min(...long);
  assert.ok(shortSpan > longSpan);
  assert.equal(short.length, 40);
});
