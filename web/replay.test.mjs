import test from "node:test";
import assert from "node:assert/strict";
import {
  HISTORIC_SCENARIOS,
  buildLiveTapeScenario,
  getReplayFrame,
  getReplayScenario,
} from "./replay.mjs";
import {
  buildPortfolioHistory,
  createPriceAlert,
  evaluatePriceAlerts,
  initialAccount,
  trade,
} from "./trading.mjs";

test("historic replay scenarios expose 30 valid frames with prices, 24h changes, and sparklines", () => {
  assert.ok(HISTORIC_SCENARIOS.length >= 3);
  for (const scenario of HISTORIC_SCENARIOS) {
    assert.equal(scenario.frames.length, 30);
    const first = getReplayFrame(scenario, 0);
    const last = getReplayFrame(scenario, 29);
    assert.equal(first.index, 0);
    assert.equal(last.index, 29);
    assert.ok(last.timestampMs > first.timestampMs);
    for (const coin of last.coins) {
      assert.ok(Number.isFinite(coin.price) && coin.price > 0);
      assert.ok(Array.isArray(coin.sparkline) && coin.sparkline.length >= 2);
    }
  }
});

test("historic replay supports trading with historic timestamps, equity tracking, and price alerts", () => {
  const bull = getReplayScenario("2024-q4-breakout");
  const day0 = getReplayFrame(bull, 0);
  const day29 = getReplayFrame(bull, 29);
  const btcStart = day0.coins.find(c => c.id === "bitcoin");
  const btcEnd = day29.coins.find(c => c.id === "bitcoin");
  assert.ok(btcEnd.price > btcStart.price);

  // Execute a $50,000 BTC buy on Day 0 of the 2024 Q4 Bull Breakout
  const afterBuy = trade(initialAccount(), btcStart, "BUY", "50000.00", day0.timestampMs);
  assert.equal(afterBuy.orders[0].time, day0.timestamp);
  assert.ok(Array.isArray(afterBuy.orders[0].trend) && afterBuy.orders[0].trend.length >= 2);

  // Set a price alert at $80,000 on Day 0 and evaluate on Day 29
  const { alerts } = createPriceAlert([], btcStart, "ABOVE", "80000", day0.timestampMs);
  const { triggered } = evaluatePriceAlerts(alerts, day29.coins, day29.timestampMs);
  assert.equal(triggered.length, 1);
  assert.equal(triggered[0].symbol, "BTC");

  // Equity curve evaluated on Day 29 reflects strong positive P&L
  const series = buildPortfolioHistory(afterBuy, day29.coins, {}, 30, day29.timestampMs);
  assert.equal(series.length, 30);
  assert.ok(series[29].value > 115_000);
});

test("live tape scenario builds hourly replay frames from live sparklines when available", () => {
  const liveCoins = [
    { id: "bitcoin", name: "Bitcoin", symbol: "BTC", price: 95_000, sparkline: [91_000, 92_000, 93_000, 94_000, 94_500, 95_000] },
    { id: "ethereum", name: "Ethereum", symbol: "ETH", price: 3_400, sparkline: [3_200, 3_250, 3_300, 3_320, 3_360, 3_400] },
  ];
  const tape = buildLiveTapeScenario(liveCoins, Date.parse("2026-11-29T20:00:00Z"));
  assert.ok(tape);
  assert.equal(tape.frames.length, 6);
  assert.equal(tape.frames[5].coins[0].price, 95_000);
  assert.equal(buildLiveTapeScenario([], Date.now()), null);
});
