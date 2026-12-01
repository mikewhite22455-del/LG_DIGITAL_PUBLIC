import test from "node:test";
import assert from "node:assert/strict";
import {
  DEFAULT_VOLATILITY_ALERT_CONFIG,
  HISTORY_DAYS,
  INITIAL_CASH,
  buildPerformanceReportText,
  buildPortfolioHistory,
  buildPortfolioHistory30d,
  buildTradeLedgerCsv,
  buildVolatilityHeatmap,
  buildVolumeByAsset,
  classifyRsi,
  clearTriggeredAlerts,
  computeAdjustedReturn,
  computeCorrelationMatrix,
  computeDrawdownAndRatios,
  computeOverlayIndicators,
  computeProfitLoss,
  computeRebalancePlan,
  computeRsi,
  computeRsiSeries,
  computeVolatilityScore,
  createPriceAlert,
  evaluatePriceAlerts,
  evaluateVolatilityAlert,
  executeRebalancePlan,
  initialAccount,
  rearmPriceAlert,
  recordPortfolioSnapshot,
  removePriceAlert,
  simulateDcaAndTrailingStop,
  summarizeRsiSeries,
  trade,
  updateVolatilityAlertConfig,
  validateAccount,
  validateVolatilityAlertConfig,
} from "./trading.mjs";

const bitcoin = { id: "bitcoin", symbol: "BTC", price: 50_000 };

test("paper buys and sells update cash and holdings without mutating the old account", () => {
  const start = initialAccount();
  const bought = trade(start, bitcoin, "BUY", "100.00");
  assert.equal(start.cash, 100_000);
  assert.equal(bought.cash, 99_900);
  assert.equal(bought.holdings.bitcoin, 200_000);
  const sold = trade(bought, bitcoin, "SELL", "50");
  assert.equal(sold.cash, 99_950);
  assert.equal(sold.holdings.bitcoin, 100_000);
  assert.deepEqual(sold.orders.map(order => order.side), ["SELL", "BUY"]);
  validateAccount(JSON.parse(JSON.stringify(sold)));
});

test("rejects invalid or unaffordable orders and malformed accounts", () => {
  assert.throws(() => trade(initialAccount(), bitcoin, "SELL", "1"), /Not enough/);
  assert.throws(() => trade(initialAccount(), bitcoin, "BUY", "100001"), /Not enough/);
  assert.throws(() => trade(initialAccount(), bitcoin, "BUY", "1.001"), /two decimal/);
  assert.throws(() => trade(initialAccount(), { ...bitcoin, price: NaN }, "BUY", "1"), /valid live price/);
  assert.throws(() => validateAccount({ cash: -1, holdings: {}, orders: [] }), /invalid/);
  assert.throws(() => validateAccount({
    cash: 100_000,
    holdings: {},
    orders: [{ symbol: "BTC", side: "BUY", amount: 100, price: 50_000, time: new Date().toISOString(), trend: [-5, 10] }],
  }), /invalid/);
});

test("paper orders capture asset price trend sparkline snapshot at execution time", () => {
  const btcWithSpark = {
    id: "bitcoin",
    symbol: "BTC",
    price: 52_000,
    change: 4.0,
    sparkline: [49_800, 50_400, 51_100, 51_600, 52_000],
  };
  const bought = trade(initialAccount(), btcWithSpark, "BUY", "500.00");
  assert.deepEqual(bought.orders[0].trend, [49_800, 50_400, 51_100, 51_600, 52_000]);
  assert.equal(bought.orders[0].trendChange, 4);
  validateAccount(bought);
});

test("builds a 30-day portfolio progression series reflecting trades, live prices, and snapshots", () => {
  const nowMs = Date.parse("2026-11-29T12:00:00Z");
  const fiveDaysAgo = "2026-11-24T12:00:00Z";
  const account = {
    cash: 90_000,
    holdings: { bitcoin: 20_000_000 }, // 0.2 BTC bought at $50,000 ($10,000)
    orders: [
      { symbol: "BTC", side: "BUY", amount: 10_000, price: 50_000, time: fiveDaysAgo },
    ],
  };
  const liveCoins = [{ id: "bitcoin", name: "Bitcoin", symbol: "BTC", price: 60_000, change: 4 }];
  const snapshots = recordPortfolioSnapshot({ "2026-11-26": { value: 101_250, cash: 90_000 } }, 102_000, 90_000, nowMs);

  const series = buildPortfolioHistory30d(account, liveCoins, snapshots, nowMs);
  assert.equal(series.length, HISTORY_DAYS);
  assert.equal(series[0].date, "2026-10-31");
  assert.equal(series[HISTORY_DAYS - 1].date, "2026-11-29");
  // Before the buy order, account was 100% starting cash ($100,000)
  assert.equal(series[0].value, INITIAL_CASH);
  // Persisted historical snapshot on 2026-11-26 is honored
  assert.equal(series.find(p => p.date === "2026-11-26").value, 101_250);
  // Trade day records the trade count and buy/sell volume breakdown
  const tradeDay = series.find(p => p.date === "2026-11-24");
  assert.equal(tradeDay.tradesCount, 1);
  assert.equal(tradeDay.buyCount, 1);
  assert.equal(tradeDay.sellCount, 0);
  assert.equal(tradeDay.buyVolume, 10_000);
  assert.equal(tradeDay.sellVolume, 0);
  assert.equal(tradeDay.volume, 10_000);
  // Non-trade days report zero volume
  assert.equal(series[0].volume, 0);
  // Today reflects live mark-to-market: $90,000 cash + 0.2 * $60,000 = $102,000
  const todayPt = series[HISTORY_DAYS - 1];
  const yesterdayPt = series[HISTORY_DAYS - 2];
  assert.equal(todayPt.value, 102_000);
  assert.equal(todayPt.deltaFromStart, 2_000);
  assert.equal(todayPt.fullDate, "Sun, Nov 29, 2026");
  assert.equal(todayPt.previousValue, yesterdayPt.value);
  assert.equal(todayPt.dailyPnl, Math.round((todayPt.value - yesterdayPt.value) * 100) / 100);
  assert.equal(
    todayPt.dailyPnlPct,
    Math.round(((todayPt.value - yesterdayPt.value) / yesterdayPt.value) * 10_000) / 100
  );
  // Snapshot jump on 2026-11-26 records exact day-over-day P&L against 2026-11-25
  const nov25 = series.find(p => p.date === "2026-11-25");
  const nov26 = series.find(p => p.date === "2026-11-26");
  assert.equal(nov26.previousValue, nov25.value);
  assert.equal(nov26.dailyPnl, Math.round((101_250 - nov25.value) * 100) / 100);
});

test("computes accurate Day-0 daily P&L across 7D window using prior-day lookback", () => {
  const nowMs = Date.parse("2026-11-29T12:00:00Z");
  const account = initialAccount();
  // 7D window starts on 2026-11-23; lookback day is 2026-11-22
  const snapshots = {
    "2026-11-22": { value: 100_000, cash: 100_000 },
    "2026-11-23": { value: 102_500, cash: 100_000 },
    "2026-11-24": { value: 101_475, cash: 100_000 },
  };
  const s7 = buildPortfolioHistory(account, [], snapshots, 7, nowMs);
  assert.equal(s7[0].date, "2026-11-23");
  assert.equal(s7[0].fullDate, "Mon, Nov 23, 2026");
  assert.equal(s7[0].previousValue, 100_000);
  assert.equal(s7[0].dailyPnl, 2_500);
  assert.equal(s7[0].dailyPnlPct, 2.5);

  assert.equal(s7[1].date, "2026-11-24");
  assert.equal(s7[1].previousValue, 102_500);
  assert.equal(s7[1].dailyPnl, -1_025);
  assert.equal(s7[1].dailyPnlPct, -1);
});

test("filters portfolio progression and trading volume across 7-day, 30-day, and 90-day time ranges", () => {
  const nowMs = Date.parse("2026-11-29T12:00:00Z");
  const account = {
    cash: 97_500,
    holdings: { bitcoin: 5_000_000 },
    orders: [
      { symbol: "BTC", side: "SELL", amount: 2_500, price: 50_000, time: "2026-11-28T15:00:00Z" },
      { symbol: "BTC", side: "BUY", amount: 5_000, price: 50_000, time: "2026-11-28T10:00:00Z" },
    ],
  };
  const snapshots = recordPortfolioSnapshot({ "2026-09-15": { value: 104_500, cash: 100_000 } }, 100_000, 97_500, nowMs);

  const s7 = buildPortfolioHistory(account, [], snapshots, 7, nowMs);
  const s30 = buildPortfolioHistory(account, [], snapshots, 30, nowMs);
  const s90 = buildPortfolioHistory(account, [], snapshots, 90, nowMs);

  const nov28 = s7.find(p => p.date === "2026-11-28");
  assert.equal(nov28.buyVolume, 5_000);
  assert.equal(nov28.sellVolume, 2_500);
  assert.equal(nov28.volume, 7_500);
  assert.equal(nov28.buyCount, 1);
  assert.equal(nov28.sellCount, 1);

  assert.equal(s7.length, 7);
  assert.equal(s7[0].date, "2026-11-23");
  assert.equal(s7[6].date, "2026-11-29");

  assert.equal(s30.length, 30);
  assert.equal(s90.length, 90);
  assert.equal(s90[0].date, "2026-09-01");
  assert.equal(s90.find(p => p.date === "2026-09-15").value, 104_500);
});

test("buildVolumeByAsset aggregates buy and sell volume per asset within the selected date range", () => {
  const nowMs = Date.parse("2026-11-29T18:00:00Z");
  const account = {
    cash: 85_000,
    holdings: { bitcoin: 10_000_000 },
    orders: [
      { symbol: "BTC", side: "BUY", amount: 8_000, price: 80_000, time: "2026-11-28T10:00:00Z" },
      { symbol: "BTC", side: "SELL", amount: 3_000, price: 82_000, time: "2026-11-29T09:00:00Z" },
      { symbol: "ETH", side: "BUY", amount: 12_500, price: 3_000, time: "2026-11-25T14:00:00Z" },
      // Older than 7D window (Nov 23..Nov 29), included in 30D window
      { symbol: "SOL", side: "BUY", amount: 4_500, price: 180, time: "2026-11-12T12:00:00Z" },
      { symbol: "SOL", side: "SELL", amount: 2_000, price: 190, time: "2026-11-14T12:00:00Z" },
    ],
  };

  const v7 = buildVolumeByAsset(account, 7, nowMs);
  assert.equal(v7.length, 2);
  // Sorted descending by total volume: ETH ($12,500) before BTC ($11,000)
  assert.equal(v7[0].symbol, "ETH");
  assert.equal(v7[0].buyVolume, 12_500);
  assert.equal(v7[0].sellVolume, 0);
  assert.equal(v7[0].volume, 12_500);
  assert.equal(v7[0].netFlow, 12_500);
  assert.equal(v7[0].tradesCount, 1);

  assert.equal(v7[1].symbol, "BTC");
  assert.equal(v7[1].buyVolume, 8_000);
  assert.equal(v7[1].sellVolume, 3_000);
  assert.equal(v7[1].volume, 11_000);
  assert.equal(v7[1].netFlow, 5_000);
  assert.equal(v7[1].buyCount, 1);
  assert.equal(v7[1].sellCount, 1);

  // 30D window includes SOL ($6,500) sorted third
  const v30 = buildVolumeByAsset(account, 30, nowMs);
  assert.equal(v30.length, 3);
  assert.equal(v30[2].symbol, "SOL");
  assert.equal(v30[2].buyVolume, 4_500);
  assert.equal(v30[2].sellVolume, 2_000);
  assert.equal(v30[2].volume, 6_500);
});

test("computeVolatilityScore calculates sample standard deviation of daily returns over 30-day window", () => {
  const nowMs = Date.parse("2026-11-29T12:00:00Z");
  // Flat 30-day portfolio produces 0 volatility score
  const flatSeries = buildPortfolioHistory(initialAccount(), [], {}, 30, nowMs);
  const flatVol = computeVolatilityScore(flatSeries);
  assert.equal(flatVol.score, 0);
  assert.equal(flatVol.dailyStdDevPct, 0);
  assert.equal(flatVol.annualizedPct, 0);
  assert.equal(flatVol.sampleDays, 30);
  assert.equal(flatVol.label, "Flat");

  // Alternating +2% / -2% daily returns over 30 days -> mean = 0, sample std dev = sqrt(30/29) * 2% ≈ 2.03%
  const synthetic30d = [];
  for (let i = 0; i < 30; i++) {
    const r = i % 2 === 0 ? 0.02 : -0.02;
    synthetic30d.push({ previousValue: 100_000, value: 100_000 * (1 + r) });
  }
  const vol = computeVolatilityScore(synthetic30d);
  const expectedStd = Math.sqrt((30 * (0.02 * 0.02)) / 29);
  assert.equal(vol.sampleDays, 30);
  assert.equal(vol.dailyStdDevPct, Math.round(expectedStd * 10_000) / 100);
  assert.equal(vol.annualizedPct, Math.round(expectedStd * Math.sqrt(365) * 1_000) / 10);
  assert.equal(vol.score, Math.min(100, Math.round(expectedStd * 100 * 20)));
  assert.equal(vol.label, "Moderate");
  assert.equal(vol.tone, "moderate");

  // High-volatility 30D swing (±6%/day) caps score at 100 with High risk tier
  const highVolSeries = Array.from({ length: 30 }, (_, i) => ({
    previousValue: 100_000,
    value: 100_000 * (i % 2 === 0 ? 1.06 : 0.94),
  }));
  const highVol = computeVolatilityScore(highVolSeries);
  assert.equal(highVol.score, 100);
  assert.equal(highVol.label, "High");
  assert.equal(highVol.tone, "high");
});

test("computeAdjustedReturn computes risk-adjusted P&L ratio relative to Volatility Score", () => {
  // Zero volatility returns unavailable/neutral without NaN or Infinity
  const flat = computeAdjustedReturn(0, 0, { score: 0, dailyStdDevPct: 0 });
  assert.equal(flat.available, false);
  assert.equal(flat.pnlPerVolPointUsd, 0);
  assert.equal(flat.returnToVolRatio, 0);
  assert.equal(flat.label, "Neutral");

  // Strong positive return: +$4,000 (+4.0%) at Volatility Score 40 (daily std dev 2.0%) -> +$100/pt, 2.00x Ret/σ
  const strong = computeAdjustedReturn(4_000, 4.0, { score: 40, dailyStdDevPct: 2.0 });
  assert.equal(strong.available, true);
  assert.equal(strong.pnlPerVolPointUsd, 100);
  assert.equal(strong.returnToVolRatio, 2);
  assert.equal(strong.label, "Strong");
  assert.equal(strong.tone, "strong");

  // Favorable return: +$1,500 (+1.5%) at Volatility Score 40 (daily std dev 2.0%) -> +$37.50/pt, 0.75x Ret/σ
  const fav = computeAdjustedReturn(1_500, 1.5, { score: 40, dailyStdDevPct: 2.0 });
  assert.equal(fav.pnlPerVolPointUsd, 37.5);
  assert.equal(fav.returnToVolRatio, 0.75);
  assert.equal(fav.label, "Favorable");

  // Negative return: -$1,200 (-1.2%) at Volatility Score 60 (daily std dev 3.0%) -> -$20/pt, -0.40x Ret/σ
  const lag = computeAdjustedReturn(-1_200, -1.2, { score: 60, dailyStdDevPct: 3.0 });
  assert.equal(lag.pnlPerVolPointUsd, -20);
  assert.equal(lag.returnToVolRatio, -0.4);
  assert.equal(lag.label, "Lagging");
  assert.equal(lag.tone, "lagging");
});

test("evaluateVolatilityAlert triggers toast event once on threshold breach, avoids spam, and auto-rearms on cooldown", () => {
  const base = validateVolatilityAlertConfig({ enabled: true, threshold: 50, armed: true });
  assert.equal(base.threshold, 50);
  assert.equal(base.armed, true);

  // Clamps out-of-range thresholds safely
  assert.equal(validateVolatilityAlertConfig({ threshold: 250 }).threshold, 99);
  assert.equal(validateVolatilityAlertConfig({ threshold: -10 }).threshold, 1);

  // At or below threshold -> no trigger
  const safeRes = evaluateVolatilityAlert(base, { score: 50, dailyStdDevPct: 2.5, annualizedPct: 47.8, label: "Moderate", tone: "moderate" }, 1000);
  assert.equal(safeRes.triggered, false);
  assert.equal(safeRes.config.armed, true);

  // Exceeds threshold (68 > 50) -> triggers once and disarms
  const breachRes = evaluateVolatilityAlert(safeRes.config, { score: 68, dailyStdDevPct: 3.4, annualizedPct: 65.0, label: "Elevated", tone: "elevated" }, 2000);
  assert.equal(breachRes.triggered, true);
  assert.equal(breachRes.event.score, 68);
  assert.equal(breachRes.event.threshold, 50);
  assert.equal(breachRes.config.armed, false);
  assert.equal(breachRes.config.lastTriggeredScore, 68);

  // Subsequent high tick (74 > 50) while disarmed does not spam another toast
  const secondHigh = evaluateVolatilityAlert(breachRes.config, { score: 74, dailyStdDevPct: 3.7, annualizedPct: 70.7, label: "Elevated", tone: "elevated" }, 3000);
  assert.equal(secondHigh.triggered, false);
  assert.equal(secondHigh.config.armed, false);

  // Drops back to <= threshold (42 <= 50) -> auto-rearms
  const cooled = evaluateVolatilityAlert(secondHigh.config, { score: 42, dailyStdDevPct: 2.1, annualizedPct: 40.1, label: "Moderate", tone: "moderate" }, 4000);
  assert.equal(cooled.triggered, false);
  assert.equal(cooled.config.armed, true);

  // Next spike (82 > 50) triggers cleanly again
  const nextSpike = evaluateVolatilityAlert(cooled.config, { score: 82, dailyStdDevPct: 4.1, annualizedPct: 78.3, label: "High", tone: "high" }, 5000);
  assert.equal(nextSpike.triggered, true);
  assert.equal(nextSpike.event.score, 82);

  // Lowering threshold re-arms immediately; muting disables notifications
  const lowered = updateVolatilityAlertConfig(nextSpike.config, { threshold: 35 });
  assert.equal(lowered.armed, true);
  assert.equal(lowered.threshold, 35);
  const muted = updateVolatilityAlertConfig(lowered, { enabled: false });
  const mutedEval = evaluateVolatilityAlert(muted, { score: 95, dailyStdDevPct: 4.8, annualizedPct: 91.7, label: "High", tone: "high" }, 6000);
  assert.equal(mutedEval.triggered, false);
  assert.equal(DEFAULT_VOLATILITY_ALERT_CONFIG.threshold, 55);
});

test("rebalancer suggests SELLs before BUYs, rejects >100% allocations, and executes cleanly", () => {
  const coins = [
    { id: "bitcoin", name: "Bitcoin", symbol: "BTC", price: 50_000 },
    { id: "ethereum", name: "Ethereum", symbol: "ETH", price: 2_500 },
  ];
  // Portfolio = $20,000 cash + $80,000 BTC (80%) + $0 ETH (0%) = $100,000
  const account = {
    cash: 20_000,
    holdings: { bitcoin: 160_000_000 },
    orders: [],
  };

  const invalid = computeRebalancePlan(account, coins, { bitcoin: 70, ethereum: 40 });
  assert.equal(invalid.valid, false);
  assert.equal(invalid.orders.length, 0);

  // Target: 50% BTC ($50k -> SELL $30k), 40% ETH ($40k -> BUY $40k), 10% Cash ($10k)
  const plan = computeRebalancePlan(account, coins, { bitcoin: 50, ethereum: 40 });
  assert.equal(plan.valid, true);
  assert.equal(plan.targetCashPct, 10);
  assert.equal(plan.orders.length, 2);
  assert.equal(plan.orders[0].side, "SELL");
  assert.equal(plan.orders[0].symbol, "BTC");
  assert.equal(plan.orders[0].amountUsd, 30_000);
  assert.equal(plan.orders[1].side, "BUY");
  assert.equal(plan.orders[1].symbol, "ETH");
  assert.equal(plan.orders[1].amountUsd, 40_000);

  const { account: rebalanced, executedCount } = executeRebalancePlan(account, coins, plan.orders);
  assert.equal(executedCount, 2);
  assert.equal(rebalanced.cash, 10_000);
  assert.equal(rebalanced.holdings.bitcoin, 100_000_000);
  assert.equal(rebalanced.holdings.ethereum, 1_600_000_000);
  validateAccount(rebalanced);
});

test("price alerts validate thresholds, trigger once on crossing, and support re-arm and removal", () => {
  const btc = { id: "bitcoin", name: "Bitcoin", symbol: "BTC", price: 50_000 };
  const eth = { id: "ethereum", name: "Ethereum", symbol: "ETH", price: 3_000 };

  // Rejects invalid or already-crossed thresholds on creation
  assert.throws(() => createPriceAlert([], btc, "ABOVE", "49000"), /higher than/);
  assert.throws(() => createPriceAlert([], eth, "BELOW", "3100"), /lower than/);
  assert.throws(() => createPriceAlert([], btc, "ABOVE", "-10"), /valid USD target/);

  // Create one ABOVE alert for BTC and one BELOW alert for ETH
  let { alerts } = createPriceAlert([], btc, "ABOVE", "52000", 1_000);
  ({ alerts } = createPriceAlert(alerts, eth, "BELOW", "2800", 2_000));
  assert.equal(alerts.length, 2);

  // Rejects duplicate active alert
  assert.throws(() => createPriceAlert(alerts, btc, "ABOVE", "52000", 3_000), /already exists/);

  // Prices haven't crossed yet -> 0 triggered
  let evalRes = evaluatePriceAlerts(alerts, [
    { ...btc, price: 51_500 },
    { ...eth, price: 2_850 },
  ], 4_000);
  assert.equal(evalRes.triggered.length, 0);

  // BTC crosses above $52,000 and ETH drops below $2,800 -> both trigger
  evalRes = evaluatePriceAlerts(evalRes.alerts, [
    { ...btc, price: 52_400 },
    { ...eth, price: 2_750 },
  ], 5_000);
  assert.equal(evalRes.triggered.length, 2);
  assert.equal(evalRes.alerts.every(a => !a.active), true);

  // Subsequent tick does not double-trigger already fired alerts
  const secondTick = evaluatePriceAlerts(evalRes.alerts, [
    { ...btc, price: 53_000 },
    { ...eth, price: 2_700 },
  ], 6_000);
  assert.equal(secondTick.triggered.length, 0);

  // Cannot re-arm BTC alert while price is still above target, succeeds once price drops back below
  const btcAlert = evalRes.alerts.find(a => a.coinId === "bitcoin");
  assert.throws(() => rearmPriceAlert(evalRes.alerts, btcAlert.id, [{ ...btc, price: 52_500 }]), /still at or above/);
  const rearmed = rearmPriceAlert(evalRes.alerts, btcAlert.id, [{ ...btc, price: 51_000 }]);
  assert.equal(rearmed.find(a => a.id === btcAlert.id).active, true);

  // Clear triggered leaves only the re-armed active alert; remove deletes it
  const activeOnly = clearTriggeredAlerts(rearmed);
  assert.equal(activeOnly.length, 1);
  assert.equal(activeOnly[0].coinId, "bitcoin");
  assert.equal(removePriceAlert(activeOnly, btcAlert.id).length, 0);
});

test("profit/loss calculator accurately separates realized vs unrealized gains across date ranges", () => {
  const nowMs = Date.parse("2026-11-29T18:00:00Z");
  // Chronological trades:
  // 1) Nov 10: BUY $10,000 BTC @ $50,000 -> 0.20 BTC (cost basis $10,000)
  // 2) Nov 15: SELL $6,000 BTC @ $60,000 -> sells 0.10 BTC (cost basis $5,000) -> +$1,000 realized gain
  //    Remaining: 0.10 BTC with $5,000 cost basis
  // 3) Nov 25: BUY $3,000 ETH @ $3,000 -> 1.00 ETH (cost basis $3,000)
  // Live on Nov 29: BTC = $65,000 (0.10 BTC = $6,500 -> +$1,500 unrealized), ETH = $2,700 (1.00 ETH = $2,700 -> -$300 unrealized)
  // Total open unrealized = +$1,200; Total realized (full range) = +$1,000; Total Net P&L = +$2,200
  const account = {
    cash: 93_000,
    holdings: { bitcoin: 10_000_000, ethereum: 100_000_000 },
    orders: [
      { symbol: "ETH", side: "BUY", amount: 3_000, price: 3_000, time: "2026-11-25T12:00:00Z" },
      { symbol: "BTC", side: "SELL", amount: 6_000, price: 60_000, time: "2026-11-15T12:00:00Z" },
      { symbol: "BTC", side: "BUY", amount: 10_000, price: 50_000, time: "2026-11-10T12:00:00Z" },
    ],
  };
  const liveCoins = [
    { id: "bitcoin", name: "Bitcoin", symbol: "BTC", price: 65_000 },
    { id: "ethereum", name: "Ethereum", symbol: "ETH", price: 2_700 },
  ];

  // Full 30-day window includes the Nov 15 realized sell + live open unrealized gains
  const full = computeProfitLoss(account, liveCoins, {
    startDate: "2026-11-01",
    endDate: "2026-11-29",
    nowMs,
  });
  assert.equal(full.realizedUsd, 1_000);
  assert.equal(full.unrealizedUsd, 1_200);
  assert.equal(full.totalPnlUsd, 2_200);
  assert.equal(full.closedSellsInRange, 1);
  assert.equal(full.winRatePct, 100);
  assert.equal(full.breakdown.length, 2);

  // Narrower window (Nov 20 - Nov 29) excludes Nov 15 realized sell ($0 realized) while still tracking live unrealized gains
  const recentOnly = computeProfitLoss(account, liveCoins, {
    startDate: "2026-11-20",
    endDate: "2026-11-29",
    nowMs,
  });
  assert.equal(recentOnly.realizedUsd, 0);
  assert.equal(recentOnly.unrealizedUsd, 1_200);
  assert.equal(recentOnly.totalPnlUsd, 1_200);
  assert.equal(recentOnly.closedSellsInRange, 0);
  assert.equal(recentOnly.winRatePct, null);
});

test("order execution captures market conditions snapshot (RSI, execution price, 24h volume, and exchange quotes)", () => {
  // Strongly rising series -> RSI near 100 (Overbought)
  const risingSeries = [90, 91, 92, 93, 94, 95, 96, 97, 98, 99, 100, 101, 102, 103, 104];
  const highRsi = computeRsi(risingSeries, 14);
  assert.equal(highRsi, 100);
  assert.equal(classifyRsi(highRsi).label, "Overbought");

  // Falling series -> RSI near 0 (Oversold)
  const fallingSeries = [104, 103, 102, 101, 100, 99, 98, 97, 96, 95, 94, 93, 92, 91, 90];
  const lowRsi = computeRsi(fallingSeries, 14);
  assert.equal(lowRsi, 0);
  assert.equal(classifyRsi(lowRsi).label, "Oversold");

  const coin = {
    id: "bitcoin",
    name: "Bitcoin",
    symbol: "BTC",
    price: 95_250,
    change: 3.25,
    volume24h: 34_800_000_000,
    high24h: 96_100,
    low24h: 91_900,
    sparkline: [92_000, 92_400, 92_100, 92_900, 93_300, 93_100, 93_800, 94_200, 94_050, 94_600, 94_900, 95_100, 95_250],
  };

  const next = trade(initialAccount(), coin, "BUY", "2500.00", Date.parse("2026-11-29T22:00:00Z"), {
    source: "Coinbase API",
    coinbasePrice: 95_250,
    kucoinPrice: 95_190,
  });

  const ord = next.orders[0];
  assert.ok(ord.market);
  assert.ok(Number.isFinite(ord.market.rsi) && ord.market.rsi > 60 && ord.market.rsi <= 100);
  assert.equal(ord.market.volume24h, 34_800_000_000);
  assert.equal(ord.market.high24h, 96_100);
  assert.equal(ord.market.low24h, 91_900);
  assert.equal(ord.market.source, "Coinbase API");
  assert.equal(ord.market.coinbasePrice, 95_250);
  assert.equal(ord.market.kucoinPrice, 95_190);
  validateAccount(next);

  // Invalid RSI (>100) is rejected by validateAccount
  assert.throws(() => validateAccount({
    ...next,
    orders: [{ ...ord, market: { ...ord.market, rsi: 145 } }],
  }), /invalid/);
});

test("computeRsiSeries and summarizeRsiSeries identify overbought, oversold, and neutral portfolio regimes", () => {
  // Flat portfolio stays strictly neutral at RSI 50
  const flatInput = Array.from({ length: 15 }, (_, i) => ({
    date: `2026-11-${String(i + 1).padStart(2, "0")}`,
    value: 100_000,
    previousValue: 100_000,
  }));
  const flatRsi = computeRsiSeries(flatInput, 14);
  assert.equal(flatRsi.length, 15);
  assert.equal(flatRsi.every(pt => pt.rsi === 50 && pt.rsiZone === "neutral"), true);
  const flatSummary = summarizeRsiSeries(flatRsi, 14);
  assert.equal(flatSummary.latestRsi, 50);
  assert.equal(flatSummary.overboughtDays, 0);
  assert.equal(flatSummary.oversoldDays, 0);

  // Sustained uptrend enters Overbought (>= 70)
  const risingInput = Array.from({ length: 16 }, (_, i) => ({
    date: `2026-11-${String(i + 1).padStart(2, "0")}`,
    previousValue: 100_000 + i * 600,
    value: 100_000 + (i + 1) * 600,
  }));
  const risingRsi = computeRsiSeries(risingInput, 14);
  const risingSummary = summarizeRsiSeries(risingRsi, 14);
  assert.ok(risingSummary.latestRsi >= 70);
  assert.equal(risingSummary.status.label, "Overbought");
  assert.ok(risingSummary.overboughtDays >= 1);
  assert.equal(risingSummary.oversoldDays, 0);

  // Sustained downtrend enters Oversold (<= 30)
  const fallingInput = Array.from({ length: 16 }, (_, i) => ({
    date: `2026-11-${String(i + 1).padStart(2, "0")}`,
    previousValue: 100_000 - i * 500,
    value: 100_000 - (i + 1) * 500,
  }));
  const fallingRsi = computeRsiSeries(fallingInput, 14);
  const fallingSummary = summarizeRsiSeries(fallingRsi, 14);
  assert.ok(fallingSummary.latestRsi <= 30);
  assert.equal(fallingSummary.status.label, "Oversold");
  assert.ok(fallingSummary.oversoldDays >= 1);
  assert.equal(fallingSummary.overboughtDays, 0);

  // Alternating gains and losses oscillate in mid-range (30 < RSI < 70)
  const mixedValues = [100_000, 101_000, 100_200, 101_300, 100_400, 101_100, 100_300, 101_200, 100_500, 101_000, 100_600, 101_100, 100_500, 101_000, 100_700];
  const mixedInput = mixedValues.map((val, i) => ({
    date: `2026-11-${String(i + 1).padStart(2, "0")}`,
    previousValue: i === 0 ? 100_000 : mixedValues[i - 1],
    value: val,
  }));
  const mixedRsi = computeRsiSeries(mixedInput, 14);
  const mixedSummary = summarizeRsiSeries(mixedRsi, 14);
  assert.ok(mixedSummary.latestRsi > 30 && mixedSummary.latestRsi < 70);
});

test("buildVolatilityHeatmap color-codes the last 30 days by rolling daily standard deviation and summarizes peak risk", () => {
  // 1) Flat 30-day portfolio produces 30 flat calm tiles with 0% std dev
  const flatSeries = Array.from({ length: 30 }, (_, i) => ({
    date: `2026-11-${String(i + 1).padStart(2, "0")}`,
    label: `Nov ${i + 1}`,
    fullDate: `Nov ${i + 1}, 2026`,
    value: 100_000,
    previousValue: 100_000,
    tradesCount: 0,
  }));
  const flatMap = buildVolatilityHeatmap(flatSeries, 5);
  assert.equal(flatMap.days.length, 30);
  assert.equal(flatMap.avgStdDevPct, 0);
  assert.equal(flatMap.highRiskDays, 0);
  assert.equal(flatMap.calmDays, 30);
  assert.equal(flatMap.days.every(d => d.tone === "flat" && d.level === 0), true);

  // 2) Mixed regime: calm first 15 days followed by sharp high-volatility swings in final 15 days
  let cur = 100_000;
  const swings = [
    ...Array(15).fill(0),
    0.015, -0.012, 0.022, -0.018, 0.03,
    0.055, -0.052, 0.064, -0.058, 0.062,
    -0.048, 0.042, -0.02, 0.01, -0.005,
  ];
  const swingSeries = swings.map((ret, i) => {
    const prev = cur;
    cur = Math.round(prev * (1 + ret) * 100) / 100;
    return {
      date: `2026-11-${String(i + 1).padStart(2, "0")}`,
      label: `Nov ${i + 1}`,
      fullDate: `Nov ${i + 1}, 2026`,
      value: cur,
      previousValue: prev,
      tradesCount: i === 20 ? 2 : 0,
    };
  });
  const swingMap = buildVolatilityHeatmap(swingSeries, 5);
  assert.equal(swingMap.days.length, 30);
  assert.ok(swingMap.avgStdDevPct > 1.0);
  assert.ok(swingMap.highRiskDays >= 4);
  assert.ok(swingMap.peakDay && swingMap.peakDay.dailyStdDevPct >= 4.0);
  assert.equal(swingMap.peakDay.tone, "high");
  assert.equal(swingMap.days[0].tone, "flat");
  assert.equal(swingMap.days[20].tradesCount, 2);
});

test("computeOverlayIndicators attaches SMA(10), EMA(12), and Bollinger Bands (20, 2σ)", () => {
  const input = Array.from({ length: 25 }, (_, i) => ({
    date: `2026-11-${String(i + 1).padStart(2, "0")}`,
    value: 100_000 + i * 400 + (i % 2 === 0 ? 600 : -600),
  }));
  const out = computeOverlayIndicators(input);
  assert.equal(out.length, 25);
  const last = out[out.length - 1];
  assert.ok(Number.isFinite(last.sma10) && last.sma10 > 100_000);
  assert.ok(Number.isFinite(last.ema12) && last.ema12 > 100_000);
  assert.ok(last.bbUpper > last.bbMid && last.bbMid > last.bbLower);
});

test("computeDrawdownAndRatios computes peak-to-trough max drawdown, Sharpe, and Sortino ratios", () => {
  const values = [100_000, 105_000, 110_000, 104_500, 99_000, 102_000, 108_000];
  const series = values.map((v, i) => ({
    date: `2026-11-0${i + 1}`,
    value: v,
    previousValue: i === 0 ? 100_000 : values[i - 1],
  }));
  const dd = computeDrawdownAndRatios(series, 4);
  assert.equal(dd.points.length, values.length);
  // Peak 110,000 -> Trough 99,000 = -10.00%
  assert.equal(dd.maxDrawdownPct, -10);
  assert.equal(dd.peakDate, "2026-11-03");
  assert.equal(dd.troughDate, "2026-11-05");
  assert.ok(dd.currentDrawdownPct < 0 && dd.currentDrawdownPct > -2);
  assert.ok(Number.isFinite(dd.sharpeRatio));
  assert.ok(Number.isFinite(dd.sortinoRatio));
});

test("computeCorrelationMatrix distinguishes positively vs negatively correlated assets", () => {
  const up = [100, 102, 101, 104, 103, 106, 108, 107, 111, 113];
  const mirror = [100, 98, 99, 96, 97, 94, 92, 93, 89, 87];
  const coins = [
    { id: "bitcoin", symbol: "BTC", price: 113, sparkline: up },
    { id: "ethereum", symbol: "ETH", price: 226, sparkline: up.map(v => v * 2) },
    { id: "hedge", symbol: "HDG", price: 87, sparkline: mirror },
  ];
  const corr = computeCorrelationMatrix(coins);
  assert.deepEqual(corr.symbols, ["BTC", "ETH", "HDG"]);
  assert.equal(corr.matrix[0][1], 1);
  assert.ok(corr.matrix[0][2] < -0.9);
  assert.equal(corr.highestPair.a, "BTC");
  assert.equal(corr.highestPair.b, "ETH");
  assert.ok(corr.diversificationScore >= 50);
});

test("simulateDcaAndTrailingStop protects gains during sharp drawdowns compared to plain DCA", () => {
  // Rally then sharp -35% crash: trailing stop (8%) exits near peak and outperforms plain DCA
  const crashPrices = [
    100, 105, 112, 120, 130, 140, 148, 155, 160, 142,
    130, 118, 110, 104, 98, 95, 92, 90,
  ];
  const sim = simulateDcaAndTrailingStop(crashPrices, {
    symbol: "BTC",
    dcaAmountUsd: 500,
    cadenceDays: 3,
    trailingStopPct: 8,
    takeProfitPct: 90,
  });
  assert.equal(sim.symbol, "BTC");
  assert.equal(sim.dcaBuysExecuted, 6);
  assert.equal(sim.totalInvestedUsd, 3_000);
  assert.ok(sim.trailingStopTriggers >= 1);
  assert.ok(sim.strategyFinalUsd > sim.buyAndHoldFinalUsd);
  assert.ok(sim.alphaPct > 0);
});

test("buildTradeLedgerCsv and buildPerformanceReportText format trade and risk summaries cleanly", () => {
  const account = trade(initialAccount(), { id: "bitcoin", symbol: "BTC", price: 80_000, change: 2.5 }, "BUY", "1000.00");
  const pnl = { totalPnlUsd: 420, realizedUsd: 120, unrealizedUsd: 300, totalCostBasisUsd: 1000, totalReturnPct: 0.42, closedSellsInRange: 1, winRatePct: 100 };
  const vol = { score: 28, label: "Moderate", dailyStdDevPct: 1.4 };
  const dd = { maxDrawdownPct: -4.2, currentDrawdownPct: -1.1, peakDate: "2026-11-10", troughDate: "2026-11-14", sharpeRatio: 1.35, sortinoRatio: 1.82, calmarRatio: 2.1, riskGrade: "Strong" };

  const csv = buildTradeLedgerCsv(account, pnl, vol, dd);
  assert.match(csv, /TimestampUTC,Symbol,Side,AmountUSD/);
  assert.match(csv, /BTC,BUY,1000\.00/);
  assert.match(csv, /SharpeRatio,1\.35/);

  const report = buildPerformanceReportText(account, pnl, vol, dd, { modeLabel: "Live Paper" });
  assert.match(report, /LG DIGITAL — PORTFOLIO PERFORMANCE/);
  assert.match(report, /Max Drawdown\s+: -4\.20%/);
  assert.match(report, /Sortino Ratio : 1\.82/);
});



