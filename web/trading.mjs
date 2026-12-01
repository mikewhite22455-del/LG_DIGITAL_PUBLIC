export const INITIAL_CASH = 100_000;
export const HISTORY_DAYS = 30;
export const MAX_HISTORY_DAYS = 90;
export const ALLOWED_RANGES = [7, 30, 90];
const DAY_MS = 86_400_000;

export function initialAccount() {
  return { cash: INITIAL_CASH, holdings: {}, orders: [] };
}

export function extractExecutionTrend(coin) {
  if (!coin || !Number.isFinite(coin.price) || coin.price <= 0) return [];
  const raw = Array.isArray(coin.sparkline)
    ? coin.sparkline.filter(v => Number.isFinite(v) && v > 0)
    : [];
  if (raw.length >= 2) {
    const tail = raw.slice(-24);
    if (tail[tail.length - 1] !== coin.price) tail.push(coin.price);
    return tail.slice(-24).map(v => Number(v.toPrecision(7)));
  }
  if (Number.isFinite(coin.change) && coin.change > -99 && coin.change < 500) {
    const startPrice = coin.price / (1 + coin.change / 100);
    if (Number.isFinite(startPrice) && startPrice > 0) {
      return [Number(startPrice.toPrecision(7)), Number(coin.price.toPrecision(7))];
    }
  }
  return [];
}

/**
 * Computes Wilder's Relative Strength Index (RSI) from an ordered price array.
 * Falls back cleanly to the available lookback window when fewer than (period + 1)
 * points exist so execution modals always display a grounded momentum reading.
 */
export function computeRsi(prices = [], period = 14) {
  const clean = (Array.isArray(prices) ? prices : []).filter(v => Number.isFinite(v) && v > 0);
  if (clean.length < 2) return null;
  const diffs = [];
  for (let i = 1; i < clean.length; i++) {
    diffs.push(clean[i] - clean[i - 1]);
  }
  const win = Math.min(period, diffs.length);
  let avgGain = 0;
  let avgLoss = 0;
  for (let i = 0; i < win; i++) {
    if (diffs[i] > 0) avgGain += diffs[i];
    else avgLoss += Math.abs(diffs[i]);
  }
  avgGain /= win;
  avgLoss /= win;

  for (let i = win; i < diffs.length; i++) {
    const gain = diffs[i] > 0 ? diffs[i] : 0;
    const loss = diffs[i] < 0 ? Math.abs(diffs[i]) : 0;
    avgGain = (avgGain * (win - 1) + gain) / win;
    avgLoss = (avgLoss * (win - 1) + loss) / win;
  }

  if (avgGain === 0 && avgLoss === 0) return 50;
  if (avgLoss === 0) return 100;
  const rs = avgGain / avgLoss;
  return Math.round((100 - 100 / (1 + rs)) * 10) / 10;
}

export function classifyRsi(rsi) {
  if (!Number.isFinite(rsi)) return { label: "Unavailable", tone: "neutral" };
  if (rsi >= 70) return { label: "Overbought", tone: "down" };
  if (rsi <= 30) return { label: "Oversold", tone: "up" };
  if (rsi >= 55) return { label: "Bullish Momentum", tone: "up" };
  if (rsi <= 45) return { label: "Bearish Momentum", tone: "down" };
  return { label: "Neutral", tone: "neutral" };
}

/**
 * Computes a point-by-point Wilder's Relative Strength Index (0-100) overlay
 * series aligned to a portfolio value history array so charts can plot
 * overbought (>= 70) and oversold (<= 30) momentum regimes across any window.
 */
export function computeRsiSeries(series = [], period = 14) {
  const pts = Array.isArray(series) ? series : [];
  if (!pts.length) return [];
  const win = Math.max(2, Math.min(50, Math.round(Number(period) || 14)));

  let avgGain = 0;
  let avgLoss = 0;
  let sumGain = 0;
  let sumLoss = 0;

  return pts.map((pt, idx) => {
    const val = Number.isFinite(pt?.value) ? pt.value : INITIAL_CASH;
    let prevVal = Number.isFinite(pt?.previousValue) && pt.previousValue > 0 ? pt.previousValue : null;
    if (prevVal === null) {
      prevVal = idx > 0 && Number.isFinite(pts[idx - 1]?.value) ? pts[idx - 1].value : val;
    }
    const diff = val - prevVal;
    const gain = diff > 0 ? diff : 0;
    const loss = diff < 0 ? -diff : 0;

    if (idx < win) {
      sumGain += gain;
      sumLoss += loss;
      avgGain = sumGain / (idx + 1);
      avgLoss = sumLoss / (idx + 1);
    } else {
      avgGain = (avgGain * (win - 1) + gain) / win;
      avgLoss = (avgLoss * (win - 1) + loss) / win;
    }

    let rsi = 50;
    if (avgGain === 0 && avgLoss === 0) {
      rsi = 50;
    } else if (avgLoss === 0) {
      rsi = 100;
    } else {
      const rs = avgGain / avgLoss;
      rsi = Math.round((100 - 100 / (1 + rs)) * 10) / 10;
    }

    const status = classifyRsi(rsi);
    const rsiZone = rsi >= 70 ? "overbought" : rsi <= 30 ? "oversold" : "neutral";
    return {
      ...pt,
      rsi,
      rsiZone,
      rsiLabel: status.label,
    };
  });
}

/**
 * Summarizes an RSI-enriched portfolio series for quick header/badge readouts.
 */
export function summarizeRsiSeries(rsiSeries = [], period = 14) {
  const pts = Array.isArray(rsiSeries) ? rsiSeries : [];
  const valid = pts.map(p => p?.rsi).filter(Number.isFinite);
  if (!valid.length) {
    return {
      period,
      latestRsi: null,
      status: classifyRsi(null),
      minRsi: null,
      maxRsi: null,
      overboughtDays: 0,
      oversoldDays: 0,
    };
  }
  const latestRsi = valid[valid.length - 1];
  let overboughtDays = 0;
  let oversoldDays = 0;
  for (const r of valid) {
    if (r >= 70) overboughtDays++;
    else if (r <= 30) oversoldDays++;
  }
  return {
    period,
    latestRsi,
    status: classifyRsi(latestRsi),
    minRsi: Math.min(...valid),
    maxRsi: Math.max(...valid),
    overboughtDays,
    oversoldDays,
  };
}

export function captureMarketSnapshot(coin, trend = [], meta = {}) {
  const safeTrend = Array.isArray(trend) && trend.length >= 2 ? trend : extractExecutionTrend(coin);
  const rsi = computeRsi(safeTrend, 14);
  const volume24h = Number.isFinite(coin?.volume24h) && coin.volume24h > 0
    ? Math.round(coin.volume24h)
    : (Number.isFinite(meta.volume24h) && meta.volume24h > 0 ? Math.round(meta.volume24h) : null);
  const high24h = Number.isFinite(coin?.high24h) && coin.high24h > 0
    ? coin.high24h
    : (safeTrend.length ? Math.max(...safeTrend) : null);
  const low24h = Number.isFinite(coin?.low24h) && coin.low24h > 0
    ? coin.low24h
    : (safeTrend.length ? Math.min(...safeTrend) : null);
  const change24h = Number.isFinite(coin?.change)
    ? Math.round(coin.change * 100) / 100
    : (safeTrend.length >= 2 ? Math.round(((safeTrend[safeTrend.length - 1] - safeTrend[0]) / safeTrend[0]) * 10_000) / 100 : null);
  const source = typeof meta.source === "string" && meta.source.trim()
    ? meta.source.trim()
    : (typeof coin?.source === "string" && coin.source.trim() ? coin.source.trim() : "Live Spot");
  const coinbasePrice = Number.isFinite(meta.coinbasePrice) && meta.coinbasePrice > 0
    ? meta.coinbasePrice
    : (Number.isFinite(coin?.coinbasePrice) && coin.coinbasePrice > 0 ? coin.coinbasePrice : null);
  const kucoinPrice = Number.isFinite(meta.kucoinPrice) && meta.kucoinPrice > 0
    ? meta.kucoinPrice
    : (Number.isFinite(coin?.kucoinPrice) && coin.kucoinPrice > 0 ? coin.kucoinPrice : null);

  return {
    rsi,
    volume24h,
    change24h,
    high24h,
    low24h,
    source,
    ...(coinbasePrice !== null ? { coinbasePrice } : {}),
    ...(kucoinPrice !== null ? { kucoinPrice } : {}),
  };
}

function isValidMarketSnapshot(market) {
  if (market === undefined || market === null) return true;
  if (typeof market !== "object" || Array.isArray(market)) return false;
  const optFinite = v => v === undefined || v === null || Number.isFinite(v);
  const optPositive = v => v === undefined || v === null || (Number.isFinite(v) && v >= 0);
  return (
    (market.rsi === undefined || market.rsi === null || (Number.isFinite(market.rsi) && market.rsi >= 0 && market.rsi <= 100)) &&
    optPositive(market.volume24h) &&
    optFinite(market.change24h) &&
    optPositive(market.high24h) &&
    optPositive(market.low24h) &&
    optPositive(market.coinbasePrice) &&
    optPositive(market.kucoinPrice) &&
    (market.source === undefined || typeof market.source === "string")
  );
}

export function validateAccount(account) {
  if (!account || !Number.isFinite(account.cash) || account.cash < 0 ||
      !account.holdings || typeof account.holdings !== "object" || Array.isArray(account.holdings) ||
      !Object.values(account.holdings).every(value => Number.isSafeInteger(value) && value >= 0) ||
      !Array.isArray(account.orders) || account.orders.length > 100 ||
      !account.orders.every(order => order && typeof order.symbol === "string" &&
        (order.side === "BUY" || order.side === "SELL") &&
        Number.isFinite(order.amount) && order.amount > 0 &&
        Number.isFinite(order.price) && order.price > 0 &&
        typeof order.time === "string" && !Number.isNaN(Date.parse(order.time)) &&
        (order.trend === undefined || (Array.isArray(order.trend) && order.trend.length <= 48 &&
          order.trend.every(v => Number.isFinite(v) && v > 0))) &&
        (order.trendChange === undefined || order.trendChange === null || Number.isFinite(order.trendChange)) &&
        isValidMarketSnapshot(order.market))) {
    throw new Error("Saved paper account is invalid. Reset it to continue.");
  }
  return account;
}

export function trade(account, coin, side, input, nowMs = Date.now(), meta = {}) {
  validateAccount(account);
  const text = String(input).trim();
  if (!/^\d+(?:\.\d{1,2})?$/.test(text)) throw new Error("Enter a USD amount with up to two decimal places.");
  const amount = Number(text);
  if (!Number.isFinite(amount) || amount < 1 || amount > 1_000_000) throw new Error("Enter an amount between $1 and $1,000,000.");
  if (!coin || typeof coin.id !== "string" || typeof coin.symbol !== "string" ||
      !Number.isFinite(coin.price) || coin.price <= 0) throw new Error("A valid live price is required.");
  if (side !== "BUY" && side !== "SELL") throw new Error("Invalid order type.");
  const units = Math.floor((amount / coin.price) * 100_000_000);
  if (!Number.isSafeInteger(units) || units < 1) throw new Error("Amount is too small for this asset.");
  const available = account.holdings[coin.id] || 0;
  if (side === "BUY" && amount > account.cash) throw new Error("Not enough paper cash.");
  if (side === "SELL" && units > available) throw new Error("Not enough of this asset to sell.");
  const nextUnits = side === "BUY" ? available + units : available - units;
  if (!Number.isSafeInteger(nextUnits)) throw new Error("Position is too large.");
  const trend = extractExecutionTrend(coin);
  const trendChange = Number.isFinite(coin.change)
    ? Math.round(coin.change * 100) / 100
    : (trend.length >= 2 ? Math.round(((trend[trend.length - 1] - trend[0]) / trend[0]) * 10_000) / 100 : null);
  const market = captureMarketSnapshot(coin, trend, meta);
  const safeTime = new Date(Number.isFinite(nowMs) ? nowMs : Date.now()).toISOString();
  return {
    cash: Math.round((account.cash + (side === "BUY" ? -amount : amount)) * 100) / 100,
    holdings: { ...account.holdings, [coin.id]: nextUnits },
    orders: [{
      symbol: coin.symbol,
      side,
      amount,
      price: coin.price,
      time: safeTime,
      ...(trend.length >= 2 ? { trend } : {}),
      ...(trendChange !== null ? { trendChange } : {}),
      market,
    }, ...account.orders].slice(0, 100),
  };
}

export function toUtcDateKey(ms) {
  const d = new Date(ms);
  const y = d.getUTCFullYear();
  const m = String(d.getUTCMonth() + 1).padStart(2, "0");
  const day = String(d.getUTCDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

function formatShortDate(dateKey) {
  const [y, m, d] = dateKey.split("-").map(Number);
  return new Date(Date.UTC(y, m - 1, d)).toLocaleDateString("en-US", {
    month: "short",
    day: "numeric",
    timeZone: "UTC",
  });
}

export function validateSnapshots(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) return {};
  const clean = {};
  for (const [key, entry] of Object.entries(raw)) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(key)) continue;
    if (entry && Number.isFinite(entry.value) && entry.value >= 0) {
      clean[key] = {
        value: Math.round(entry.value * 100) / 100,
        cash: Number.isFinite(entry.cash) ? Math.round(entry.cash * 100) / 100 : undefined,
      };
    }
  }
  return clean;
}

export function recordPortfolioSnapshot(snapshots, value, cash, nowMs = Date.now()) {
  const clean = validateSnapshots(snapshots);
  if (!Number.isFinite(value) || value < 0) return clean;
  const todayKey = toUtcDateKey(nowMs);
  clean[todayKey] = {
    value: Math.round(value * 100) / 100,
    cash: Number.isFinite(cash) ? Math.round(cash * 100) / 100 : undefined,
  };
  const cutoffMs = Date.UTC(
    new Date(nowMs).getUTCFullYear(),
    new Date(nowMs).getUTCMonth(),
    new Date(nowMs).getUTCDate()
  ) - (MAX_HISTORY_DAYS + 5) * DAY_MS;

  const pruned = {};
  for (const [key, entry] of Object.entries(clean)) {
    const t = Date.parse(`${key}T00:00:00Z`);
    if (Number.isFinite(t) && t >= cutoffMs) pruned[key] = entry;
  }
  return pruned;
}

function formatFullDate(dateKey) {
  const [y, m, d] = dateKey.split("-").map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d));
  return dt.toLocaleDateString("en-US", {
    weekday: "short",
    month: "short",
    day: "numeric",
    year: "numeric",
    timeZone: "UTC",
  });
}

/**
 * Builds an exact N-day daily portfolio value series (oldest -> today) from
 * the user's simulated paper account, order history, live spot prices, and
 * persisted daily mark-to-market snapshots. Includes daily P&L change against
 * the prior day's closing value.
 */
export function buildPortfolioHistory(account, coins = [], snapshots = {}, days = HISTORY_DAYS, nowMs = Date.now()) {
  const numDays = ALLOWED_RANGES.includes(days) ? days : HISTORY_DAYS;
  const totalDays = numDays + 1; // 1 extra lookback day for accurate Day-0 daily P&L
  const safeNow = Number.isFinite(nowMs) ? nowMs : Date.now();
  const todayUtcStart = Date.UTC(
    new Date(safeNow).getUTCFullYear(),
    new Date(safeNow).getUTCMonth(),
    new Date(safeNow).getUTCDate()
  );

  const dayKeys = [];
  for (let i = totalDays - 1; i >= 0; i--) {
    dayKeys.push(toUtcDateKey(todayUtcStart - i * DAY_MS));
  }

  const validSnaps = validateSnapshots(snapshots);

  if (!account) {
    return dayKeys.slice(1).map(date => ({
      date,
      fullDate: formatFullDate(date),
      label: formatShortDate(date),
      value: INITIAL_CASH,
      previousValue: INITIAL_CASH,
      dailyPnl: 0,
      dailyPnlPct: 0,
      cash: INITIAL_CASH,
      holdingsValue: 0,
      tradesCount: 0,
      buyCount: 0,
      sellCount: 0,
      buyVolume: 0,
      sellVolume: 0,
      volume: 0,
      deltaFromStart: 0,
    }));
  }

  const symbolToId = new Map();
  const livePriceById = new Map();
  const change24hById = new Map();

  for (const coin of Array.isArray(coins) ? coins : []) {
    if (!coin || typeof coin.id !== "string" || typeof coin.symbol !== "string") continue;
    const sym = coin.symbol.toUpperCase();
    symbolToId.set(sym, coin.id);
    if (Number.isFinite(coin.price) && coin.price > 0) {
      livePriceById.set(coin.id, coin.price);
    }
    if (Number.isFinite(coin.change)) {
      change24hById.set(coin.id, coin.change);
    }
  }

  // Group orders by UTC date key and collect anchor prices per coin & day
  const ordersByDate = new Map();
  const priceAnchorsById = new Map();

  for (const order of Array.isArray(account.orders) ? account.orders : []) {
    const ts = Date.parse(order.time);
    if (Number.isNaN(ts)) continue;
    const key = toUtcDateKey(ts);
    const sym = String(order.symbol || "").toUpperCase();
    const coinId = symbolToId.get(sym) || sym.toLowerCase();
    if (!ordersByDate.has(key)) ordersByDate.set(key, []);
    ordersByDate.get(key).push({ ...order, coinId, ts });

    if (Number.isFinite(order.price) && order.price > 0) {
      if (!priceAnchorsById.has(coinId)) priceAnchorsById.set(coinId, []);
      priceAnchorsById.get(coinId).push({ date: key, price: order.price, ts });
    }
  }

  // Walk backward from current end-of-day account state to reconstruct each day's cash & holdings
  let runningCash = Number.isFinite(account.cash) ? account.cash : INITIAL_CASH;
  const runningHoldings = {};
  for (const [id, units] of Object.entries(account.holdings || {})) {
    if (Number.isSafeInteger(units) && units > 0) runningHoldings[id] = units;
  }

  const statesByIndex = new Array(totalDays);
  for (let idx = totalDays - 1; idx >= 0; idx--) {
    const key = dayKeys[idx];
    const dayOrders = ordersByDate.get(key) || [];
    let buyVolume = 0;
    let sellVolume = 0;
    let buyCount = 0;
    let sellCount = 0;
    for (const ord of dayOrders) {
      if (ord.side === "BUY") {
        buyVolume += ord.amount;
        buyCount++;
      } else if (ord.side === "SELL") {
        sellVolume += ord.amount;
        sellCount++;
      }
    }
    buyVolume = Math.round(buyVolume * 100) / 100;
    sellVolume = Math.round(sellVolume * 100) / 100;
    statesByIndex[idx] = {
      date: key,
      cash: Math.max(0, Math.round(runningCash * 100) / 100),
      holdings: { ...runningHoldings },
      tradesCount: dayOrders.length,
      buyCount,
      sellCount,
      buyVolume,
      sellVolume,
      volume: Math.round((buyVolume + sellVolume) * 100) / 100,
    };

    // Undo this day's orders to obtain prior end-of-day state
    for (const order of dayOrders) {
      const units = Math.floor((order.amount / order.price) * 100_000_000);
      if (order.side === "BUY") {
        runningCash += order.amount;
        runningHoldings[order.coinId] = Math.max(0, (runningHoldings[order.coinId] || 0) - units);
      } else if (order.side === "SELL") {
        runningCash = Math.max(0, runningCash - order.amount);
        runningHoldings[order.coinId] = (runningHoldings[order.coinId] || 0) + units;
      }
    }
  }

  function estimateCoinPriceOnDay(coinId, idx) {
    const live = livePriceById.get(coinId);
    const anchors = priceAnchorsById.get(coinId) || [];
    const lastIdx = totalDays - 1;

    if (idx === lastIdx && Number.isFinite(live) && live > 0) return live;

    // Build sorted anchor points by day index (0..totalDays-1)
    const points = [];
    for (const anchor of anchors) {
      const aIdx = dayKeys.indexOf(anchor.date);
      if (aIdx >= 0) points.push({ idx: aIdx, price: anchor.price });
    }
    if (Number.isFinite(live) && live > 0) {
      const chg = change24hById.get(coinId);
      if (Number.isFinite(chg) && chg > -99 && chg < 500) {
        const yesterdayPrice = live / (1 + chg / 100);
        if (!points.some(p => p.idx === lastIdx - 1)) {
          points.push({ idx: lastIdx - 1, price: yesterdayPrice });
        }
      }
      points.push({ idx: lastIdx, price: live });
    } else if (anchors.length > 0) {
      return anchors[0].price;
    }

    if (!points.length) return 0;
    points.sort((a, b) => a.idx - b.idx);

    // Exact match or linear interpolation between neighboring anchors
    if (idx <= points[0].idx) return points[0].price;
    if (idx >= points[points.length - 1].idx) return points[points.length - 1].price;
    for (let i = 0; i < points.length - 1; i++) {
      const p0 = points[i];
      const p1 = points[i + 1];
      if (idx === p0.idx) return p0.price;
      if (idx === p1.idx) return p1.price;
      if (idx > p0.idx && idx < p1.idx) {
        const ratio = (idx - p0.idx) / (p1.idx - p0.idx);
        return p0.price + (p1.price - p0.price) * ratio;
      }
    }
    return points[points.length - 1].price;
  }

  const fullSeries = statesByIndex.map((dayState, idx) => {
    let holdingsValue = 0;
    for (const [coinId, units] of Object.entries(dayState.holdings)) {
      if (!units) continue;
      const price = estimateCoinPriceOnDay(coinId, idx);
      holdingsValue += (units / 100_000_000) * price;
    }

    const computedValue = Math.round((dayState.cash + holdingsValue) * 100) / 100;
    const savedSnap = validSnaps[dayState.date];
    const isToday = idx === totalDays - 1;

    // For historical days with a saved mark-to-market snapshot, prefer the persisted value;
    // for today, always reflect the live computed portfolio value.
    const value = (!isToday && savedSnap && Number.isFinite(savedSnap.value))
      ? savedSnap.value
      : computedValue;

    const finalHoldingsValue = Math.max(0, Math.round((value - dayState.cash) * 100) / 100);
    return {
      date: dayState.date,
      fullDate: formatFullDate(dayState.date),
      label: formatShortDate(dayState.date),
      value,
      cash: dayState.cash,
      holdingsValue: finalHoldingsValue,
      tradesCount: dayState.tradesCount,
      buyCount: dayState.buyCount,
      sellCount: dayState.sellCount,
      buyVolume: dayState.buyVolume,
      sellVolume: dayState.sellVolume,
      volume: dayState.volume,
      deltaFromStart: Math.round((value - INITIAL_CASH) * 100) / 100,
    };
  });

  // Attach day-over-day P&L change using the lookback day for Day 0
  return fullSeries.slice(1).map((point, idx) => {
    const prev = fullSeries[idx];
    const previousValue = prev && Number.isFinite(prev.value) ? prev.value : INITIAL_CASH;
    const dailyPnl = Math.round((point.value - previousValue) * 100) / 100;
    const dailyPnlPct = previousValue > 0
      ? Math.round(((point.value - previousValue) / previousValue) * 10_000) / 100
      : 0;
    return {
      ...point,
      previousValue,
      dailyPnl,
      dailyPnlPct,
    };
  });
}

export function buildPortfolioHistory30d(account, coins = [], snapshots = {}, nowMs = Date.now()) {
  return buildPortfolioHistory(account, coins, snapshots, HISTORY_DAYS, nowMs);
}

/**
 * Aggregates total simulated trading volume per asset symbol, split into buy
 * and sell volume and order counts, over the selected N-day UTC window.
 */
export function buildVolumeByAsset(account, days = HISTORY_DAYS, nowMs = Date.now()) {
  const numDays = ALLOWED_RANGES.includes(days) ? days : HISTORY_DAYS;
  const safeNow = Number.isFinite(nowMs) ? nowMs : Date.now();
  const todayUtcStart = Date.UTC(
    new Date(safeNow).getUTCFullYear(),
    new Date(safeNow).getUTCMonth(),
    new Date(safeNow).getUTCDate()
  );
  const windowStartKey = toUtcDateKey(todayUtcStart - (numDays - 1) * DAY_MS);
  const windowEndKey = toUtcDateKey(todayUtcStart);

  if (!account || !Array.isArray(account.orders) || !account.orders.length) {
    return [];
  }

  const bySymbol = new Map();
  for (const order of account.orders) {
    if (!order || !Number.isFinite(order.amount) || order.amount <= 0) continue;
    const ts = Date.parse(order.time);
    if (Number.isNaN(ts)) continue;
    const dateKey = toUtcDateKey(ts);
    if (dateKey < windowStartKey || dateKey > windowEndKey) continue;

    const symbol = String(order.symbol || "").trim().toUpperCase();
    if (!symbol) continue;

    if (!bySymbol.has(symbol)) {
      bySymbol.set(symbol, {
        symbol,
        buyVolume: 0,
        sellVolume: 0,
        buyCount: 0,
        sellCount: 0,
      });
    }
    const entry = bySymbol.get(symbol);
    if (order.side === "BUY") {
      entry.buyVolume += order.amount;
      entry.buyCount++;
    } else if (order.side === "SELL") {
      entry.sellVolume += order.amount;
      entry.sellCount++;
    }
  }

  return Array.from(bySymbol.values())
    .map(entry => {
      const buyVolume = Math.round(entry.buyVolume * 100) / 100;
      const sellVolume = Math.round(entry.sellVolume * 100) / 100;
      const volume = Math.round((buyVolume + sellVolume) * 100) / 100;
      const netFlow = Math.round((buyVolume - sellVolume) * 100) / 100;
      return {
        symbol: entry.symbol,
        buyVolume,
        sellVolume,
        volume,
        netFlow,
        buyCount: entry.buyCount,
        sellCount: entry.sellCount,
        tradesCount: entry.buyCount + entry.sellCount,
      };
    })
    .filter(item => item.volume > 0)
    .sort((a, b) => (b.volume - a.volume) || a.symbol.localeCompare(b.symbol));
}

/**
 * Calculates a Volatility Score (0-100) from the sample standard deviation
 * of daily portfolio returns over the supplied history series (e.g. 30D window).
 */
export function computeVolatilityScore(series = []) {
  const pts = Array.isArray(series) ? series : [];
  const dailyReturns = [];

  for (let i = 0; i < pts.length; i++) {
    const pt = pts[i];
    if (!pt || !Number.isFinite(pt.value)) continue;
    let prevVal = Number.isFinite(pt.previousValue) && pt.previousValue > 0 ? pt.previousValue : null;
    if (prevVal === null && i > 0 && pts[i - 1] && Number.isFinite(pts[i - 1].value) && pts[i - 1].value > 0) {
      prevVal = pts[i - 1].value;
    }
    if (prevVal !== null && prevVal > 0) {
      dailyReturns.push((pt.value - prevVal) / prevVal);
    }
  }

  const n = dailyReturns.length;
  if (n < 2) {
    return {
      score: 0,
      dailyStdDevPct: 0,
      annualizedPct: 0,
      meanDailyReturnPct: 0,
      sampleDays: n,
      label: "Flat",
      tone: "low",
    };
  }

  const mean = dailyReturns.reduce((sum, r) => sum + r, 0) / n;
  const sumSqDiff = dailyReturns.reduce((sum, r) => {
    const diff = r - mean;
    return sum + diff * diff;
  }, 0);
  // Sample standard deviation (Bessel's correction: n - 1)
  const sampleStdDev = Math.sqrt(sumSqDiff / (n - 1));
  const dailyStdDevPct = Math.round(sampleStdDev * 10_000) / 100;
  const annualizedPct = Math.round(sampleStdDev * Math.sqrt(365) * 1_000) / 10;
  const meanDailyReturnPct = Math.round(mean * 10_000) / 100;

  // Map 0%..5%+ daily return std dev onto an intuitive 0..100 crypto Volatility Score
  const score = Math.min(100, Math.round(sampleStdDev * 100 * 20));

  let label = "Low";
  let tone = "low";
  if (dailyStdDevPct < 0.01) {
    label = "Flat";
    tone = "low";
  } else if (score < 25) {
    label = "Low";
    tone = "low";
  } else if (score < 55) {
    label = "Moderate";
    tone = "moderate";
  } else if (score < 80) {
    label = "Elevated";
    tone = "elevated";
  } else {
    label = "High";
    tone = "high";
  }

  return {
    score,
    dailyStdDevPct,
    annualizedPct,
    meanDailyReturnPct,
    sampleDays: n,
    label,
    tone,
  };
}

/**
 * Builds a 30-day Volatility Heatmap dataset by computing a trailing rolling
 * sample standard deviation of daily portfolio returns for each of the last 30 days.
 * Risk tiers align directly with the 0..100 Volatility Score thresholds.
 */
export function buildVolatilityHeatmap(series = [], rollingWindow = 5) {
  const pts = Array.isArray(series) ? series : [];
  const win = Math.max(2, Math.min(14, Math.round(Number(rollingWindow) || 5)));
  if (!pts.length) {
    return {
      days: [],
      peakDay: null,
      avgStdDevPct: 0,
      highRiskDays: 0,
      calmDays: 0,
      rollingWindow: win,
    };
  }

  const returns = pts.map((pt, idx) => {
    const val = Number.isFinite(pt?.value) ? pt.value : INITIAL_CASH;
    let prevVal = Number.isFinite(pt?.previousValue) && pt.previousValue > 0 ? pt.previousValue : null;
    if (prevVal === null && idx > 0 && Number.isFinite(pts[idx - 1]?.value) && pts[idx - 1].value > 0) {
      prevVal = pts[idx - 1].value;
    }
    return prevVal && prevVal > 0 ? (val - prevVal) / prevVal : 0;
  });

  const allDays = pts.map((pt, idx) => {
    const startIdx = Math.max(0, idx - win + 1);
    const slice = returns.slice(startIdx, idx + 1);
    let stdDev = 0;
    if (slice.length >= 2) {
      const mean = slice.reduce((sum, r) => sum + r, 0) / slice.length;
      const sumSq = slice.reduce((sum, r) => {
        const diff = r - mean;
        return sum + diff * diff;
      }, 0);
      stdDev = Math.sqrt(sumSq / (slice.length - 1));
    } else if (slice.length === 1) {
      stdDev = Math.abs(slice[0]);
    }

    const dailyStdDevPct = Math.round(stdDev * 10_000) / 100;
    const dailyReturnPct = Math.round(returns[idx] * 10_000) / 100;
    const score = Math.min(100, Math.round(stdDev * 100 * 20));

    let level = 0;
    let tier = "Flat";
    let tone = "flat";
    if (dailyStdDevPct < 0.01) {
      level = 0;
      tier = "Flat";
      tone = "flat";
    } else if (score < 25) {
      level = 1;
      tier = "Low";
      tone = "low";
    } else if (score < 55) {
      level = 2;
      tier = "Moderate";
      tone = "moderate";
    } else if (score < 80) {
      level = 3;
      tier = "Elevated";
      tone = "elevated";
    } else {
      level = 4;
      tier = "High";
      tone = "high";
    }

    const dateKey = typeof pt?.date === "string" ? pt.date : "";
    const parts = /^\d{4}-\d{2}-\d{2}$/.test(dateKey) ? dateKey.split("-").map(Number) : null;
    const weekday = parts
      ? new Date(Date.UTC(parts[0], parts[1] - 1, parts[2])).toLocaleDateString("en-US", {
          weekday: "short",
          timeZone: "UTC",
        })
      : "";
    const dayNum = parts ? parts[2] : idx + 1;

    return {
      date: dateKey,
      fullDate: pt?.fullDate || dateKey,
      label: pt?.label || dateKey,
      weekday,
      dayNum,
      value: Number.isFinite(pt?.value) ? pt.value : INITIAL_CASH,
      dailyReturnPct,
      dailyStdDevPct,
      score,
      level,
      tier,
      tone,
      tradesCount: Number.isFinite(pt?.tradesCount) ? pt.tradesCount : 0,
    };
  });

  const days = allDays.slice(-HISTORY_DAYS);
  let peakDay = days[0] || null;
  let stdSum = 0;
  let highRiskDays = 0;
  let calmDays = 0;

  for (const d of days) {
    stdSum += d.dailyStdDevPct;
    if (!peakDay || d.dailyStdDevPct > peakDay.dailyStdDevPct) {
      peakDay = d;
    }
    if (d.tone === "elevated" || d.tone === "high") highRiskDays++;
    if (d.tone === "flat" || d.tone === "low") calmDays++;
  }

  return {
    days,
    peakDay,
    avgStdDevPct: days.length ? Math.round((stdSum / days.length) * 100) / 100 : 0,
    highRiskDays,
    calmDays,
    rollingWindow: win,
  };
}

export const DEFAULT_VOLATILITY_ALERT_CONFIG = Object.freeze({
  enabled: true,
  threshold: 55,
  armed: true,
  lastTriggeredScore: null,
  lastTriggeredAt: null,
});

/**
 * Validates and normalizes user-defined Volatility Score alert settings.
 */
export function validateVolatilityAlertConfig(raw) {
  if (!raw || typeof raw !== "object") {
    return { ...DEFAULT_VOLATILITY_ALERT_CONFIG };
  }
  const parsedThreshold = Number(raw.threshold);
  const threshold = Number.isFinite(parsedThreshold)
    ? Math.max(1, Math.min(99, Math.round(parsedThreshold)))
    : DEFAULT_VOLATILITY_ALERT_CONFIG.threshold;
  const enabled = typeof raw.enabled === "boolean" ? raw.enabled : DEFAULT_VOLATILITY_ALERT_CONFIG.enabled;
  const armed = typeof raw.armed === "boolean" ? raw.armed : true;
  const lastTriggeredScore = Number.isFinite(Number(raw.lastTriggeredScore))
    ? Math.max(0, Math.min(100, Math.round(Number(raw.lastTriggeredScore))))
    : null;
  const lastTriggeredAt = typeof raw.lastTriggeredAt === "string" && !Number.isNaN(Date.parse(raw.lastTriggeredAt))
    ? raw.lastTriggeredAt
    : null;
  return {
    enabled,
    threshold,
    armed,
    lastTriggeredScore,
    lastTriggeredAt,
  };
}

/**
 * Applies user updates to the Volatility Score alert config, automatically
 * re-arming when the threshold changes or notifications are re-enabled.
 */
export function updateVolatilityAlertConfig(config, updates = {}) {
  const current = validateVolatilityAlertConfig(config);
  const next = validateVolatilityAlertConfig({ ...current, ...updates });
  const thresholdChanged = next.threshold !== current.threshold;
  const justEnabled = !current.enabled && next.enabled;
  if (thresholdChanged || justEnabled) {
    next.armed = true;
  }
  return next;
}

/**
 * Evaluates a computed Volatility Score against the user's risk threshold.
 * Triggers once when score strictly exceeds threshold while armed, then
 * auto-rearms once volatility drops back at or below the threshold.
 */
export function evaluateVolatilityAlert(config, volatility, nowMs = Date.now()) {
  const current = validateVolatilityAlertConfig(config);
  if (!current.enabled || !volatility || !Number.isFinite(volatility.score)) {
    return { config: current, triggered: false, event: null };
  }

  const score = Math.max(0, Math.min(100, Math.round(volatility.score)));
  const breached = score > current.threshold;

  if (breached && current.armed) {
    const triggeredAt = new Date(Number.isFinite(nowMs) ? nowMs : Date.now()).toISOString();
    const nextConfig = {
      ...current,
      armed: false,
      lastTriggeredScore: score,
      lastTriggeredAt: triggeredAt,
    };
    return {
      config: nextConfig,
      triggered: true,
      event: {
        score,
        threshold: current.threshold,
        dailyStdDevPct: Number.isFinite(volatility.dailyStdDevPct) ? volatility.dailyStdDevPct : 0,
        annualizedPct: Number.isFinite(volatility.annualizedPct) ? volatility.annualizedPct : 0,
        label: typeof volatility.label === "string" ? volatility.label : "High",
        tone: typeof volatility.tone === "string" ? volatility.tone : "high",
        triggeredAt,
      },
    };
  }

  if (!breached && !current.armed) {
    return {
      config: { ...current, armed: true },
      triggered: false,
      event: null,
    };
  }

  return { config: current, triggered: false, event: null };
}

/**
 * Computes a basic risk-adjusted performance return by taking the ratio of
 * total net P&L relative to the current Volatility Score (0-100), along with
 * a dimensionless Return-to-Volatility (Ret / daily σ) ratio.
 */
export function computeAdjustedReturn(totalPnlUsd = 0, totalReturnPct = 0, volatility = null) {
  const netPnl = Number.isFinite(totalPnlUsd) ? totalPnlUsd : 0;
  const netRetPct = Number.isFinite(totalReturnPct) ? totalReturnPct : 0;
  const volScore = volatility && Number.isFinite(volatility.score) ? volatility.score : 0;
  const dailyStdPct = volatility && Number.isFinite(volatility.dailyStdDevPct) ? volatility.dailyStdDevPct : 0;

  if (volScore <= 0) {
    return {
      available: false,
      pnlPerVolPointUsd: 0,
      returnToVolRatio: 0,
      volatilityScore: 0,
      label: "Neutral",
      tone: "neutral",
    };
  }

  const pnlPerVolPointUsd = Math.round((netPnl / volScore) * 100) / 100;
  const sigmaDenom = dailyStdPct > 0 ? dailyStdPct : volScore / 20;
  const returnToVolRatio = sigmaDenom > 0
    ? Math.round((netRetPct / sigmaDenom) * 100) / 100
    : 0;

  let label = "Balanced";
  let tone = "neutral";
  if (returnToVolRatio >= 1.5 && netPnl > 0) {
    label = "Strong";
    tone = "strong";
  } else if (returnToVolRatio >= 0.5 && netPnl > 0) {
    label = "Favorable";
    tone = "favorable";
  } else if (returnToVolRatio <= -0.25 || netPnl < 0) {
    label = "Lagging";
    tone = "lagging";
  }

  return {
    available: true,
    pnlPerVolPointUsd,
    returnToVolRatio,
    volatilityScore: volScore,
    label,
    tone,
  };
}

/**
 * Calculates target USD allocations and suggested Buy/Sell paper orders
 * (with SELL orders prioritized ahead of BUY orders to free up cash).
 */
export function computeRebalancePlan(account, coins = [], targetPercents = {}) {
  validateAccount(account);
  const validCoins = (Array.isArray(coins) ? coins : []).filter(
    c => c && typeof c.id === "string" && typeof c.symbol === "string" && Number.isFinite(c.price) && c.price > 0
  );

  let holdingsTotalUsd = 0;
  const rows = validCoins.map(coin => {
    const units = account.holdings[coin.id] || 0;
    const currentUsd = (units / 100_000_000) * coin.price;
    holdingsTotalUsd += currentUsd;
    return { coin, units, currentUsd };
  });

  const totalPortfolioUsd = Math.round((account.cash + holdingsTotalUsd) * 100) / 100;
  let totalTargetPct = 0;

  const allocations = rows.map(row => {
    const rawTarget = Number(targetPercents[row.coin.id] ?? 0);
    const targetPct = Number.isFinite(rawTarget) ? Math.max(0, Math.min(100, Math.round(rawTarget * 100) / 100)) : 0;
    totalTargetPct += targetPct;
    const currentPct = totalPortfolioUsd > 0 ? Math.round((row.currentUsd / totalPortfolioUsd) * 10_000) / 100 : 0;
    const targetUsd = Math.round((totalPortfolioUsd * (targetPct / 100)) * 100) / 100;
    const deltaUsd = Math.round((targetUsd - row.currentUsd) * 100) / 100;
    return {
      coin: row.coin,
      currentUsd: Math.round(row.currentUsd * 100) / 100,
      currentPct,
      targetPct,
      targetUsd,
      deltaUsd,
    };
  });

  totalTargetPct = Math.round(totalTargetPct * 100) / 100;
  const targetCashPct = Math.round((100 - totalTargetPct) * 100) / 100;

  if (totalTargetPct > 100.001) {
    return {
      valid: false,
      error: `Target allocations sum to ${totalTargetPct.toFixed(1)}%. Reduce allocations to 100% or less.`,
      totalPortfolioUsd,
      totalTargetPct,
      targetCashPct,
      allocations,
      orders: [],
    };
  }

  const orders = allocations
    .filter(item => Math.abs(item.deltaUsd) >= 1)
    .map(item => {
      const side = item.deltaUsd > 0 ? "BUY" : "SELL";
      const amountUsd = Math.round(Math.abs(item.deltaUsd) * 100) / 100;
      const estQuantity = amountUsd / item.coin.price;
      return {
        coinId: item.coin.id,
        symbol: item.coin.symbol,
        name: item.coin.name,
        price: item.coin.price,
        side,
        amountUsd,
        estQuantity,
        currentPct: item.currentPct,
        targetPct: item.targetPct,
      };
    })
    .sort((a, b) => {
      if (a.side !== b.side) return a.side === "SELL" ? -1 : 1;
      return b.amountUsd - a.amountUsd;
    });

  return {
    valid: true,
    error: null,
    totalPortfolioUsd,
    totalTargetPct,
    targetCashPct,
    allocations,
    orders,
  };
}

/**
 * Executes a list of suggested rebalance orders sequentially (SELLs first, then BUYs),
 * clamping final BUY rounding differences cleanly against available paper cash.
 */
export function executeRebalancePlan(account, coins = [], suggestedOrders = [], nowMs = Date.now(), meta = {}) {
  validateAccount(account);
  const coinMap = new Map(
    (Array.isArray(coins) ? coins : []).filter(c => c && typeof c.id === "string").map(c => [c.id, c])
  );

  const ordered = [...suggestedOrders].sort((a, b) => (a.side === b.side ? 0 : a.side === "SELL" ? -1 : 1));
  let next = account;
  let executedCount = 0;

  for (const ord of ordered) {
    const coin = coinMap.get(ord.coinId);
    if (!coin || !Number.isFinite(coin.price) || coin.price <= 0) continue;
    let amount = Math.round(Number(ord.amountUsd) * 100) / 100;
    if (!Number.isFinite(amount) || amount < 1) continue;

    if (ord.side === "SELL") {
      const heldUnits = next.holdings[coin.id] || 0;
      const maxSellUsd = Math.floor(((heldUnits / 100_000_000) * coin.price) * 100) / 100;
      amount = Math.min(amount, maxSellUsd);
    } else {
      amount = Math.min(amount, Math.floor(next.cash * 100) / 100);
    }

    if (amount < 1) continue;
    next = trade(next, coin, ord.side, amount.toFixed(2), nowMs, meta);
    executedCount++;
  }

  return { account: next, executedCount };
}

export const MAX_PRICE_ALERTS = 30;

export function validatePriceAlerts(raw) {
  if (!Array.isArray(raw)) return [];
  const valid = [];
  for (const item of raw) {
    if (!item || typeof item !== "object") continue;
    if (typeof item.id !== "string" || !item.id) continue;
    if (typeof item.coinId !== "string" || !item.coinId) continue;
    if (typeof item.symbol !== "string" || !item.symbol) continue;
    if (item.direction !== "ABOVE" && item.direction !== "BELOW") continue;
    if (!Number.isFinite(item.targetPrice) || item.targetPrice <= 0) continue;
    valid.push({
      id: item.id,
      coinId: item.coinId,
      symbol: item.symbol.toUpperCase(),
      name: typeof item.name === "string" && item.name ? item.name : item.symbol.toUpperCase(),
      direction: item.direction,
      targetPrice: Number(item.targetPrice),
      referencePrice: Number.isFinite(item.referencePrice) && item.referencePrice > 0 ? Number(item.referencePrice) : null,
      active: Boolean(item.active),
      createdAt: typeof item.createdAt === "string" && !Number.isNaN(Date.parse(item.createdAt))
        ? item.createdAt
        : new Date().toISOString(),
      triggeredAt: typeof item.triggeredAt === "string" && !Number.isNaN(Date.parse(item.triggeredAt))
        ? item.triggeredAt
        : null,
      triggeredPrice: Number.isFinite(item.triggeredPrice) && item.triggeredPrice > 0 ? Number(item.triggeredPrice) : null,
    });
    if (valid.length >= MAX_PRICE_ALERTS) break;
  }
  return valid;
}

export function createPriceAlert(alerts, coin, direction, targetInput, nowMs = Date.now()) {
  const clean = validatePriceAlerts(alerts);
  if (clean.length >= MAX_PRICE_ALERTS) {
    throw new Error(`Maximum of ${MAX_PRICE_ALERTS} price alerts reached. Remove an alert to add another.`);
  }
  if (!coin || typeof coin.id !== "string" || typeof coin.symbol !== "string" ||
      !Number.isFinite(coin.price) || coin.price <= 0) {
    throw new Error("A valid live asset price is required to set an alert.");
  }
  if (direction !== "ABOVE" && direction !== "BELOW") {
    throw new Error("Alert condition must be Rises Above or Drops Below.");
  }
  const text = String(targetInput).trim();
  if (!/^\d+(?:\.\d{1,6})?$/.test(text)) {
    throw new Error("Enter a valid USD target price (up to 6 decimal places).");
  }
  const targetPrice = Number(text);
  if (!Number.isFinite(targetPrice) || targetPrice <= 0 || targetPrice > 100_000_000) {
    throw new Error("Enter a target price greater than $0.");
  }
  if (direction === "ABOVE" && targetPrice <= coin.price) {
    throw new Error("For a 'Rises Above' alert, target price must be higher than the current live price.");
  }
  if (direction === "BELOW" && targetPrice >= coin.price) {
    throw new Error("For a 'Drops Below' alert, target price must be lower than the current live price.");
  }
  const duplicate = clean.some(
    a => a.active && a.coinId === coin.id && a.direction === direction && Math.abs(a.targetPrice - targetPrice) < 1e-9
  );
  if (duplicate) {
    throw new Error("An identical active price alert already exists for this asset.");
  }

  const created = {
    id: `alert-${nowMs}-${Math.random().toString(36).slice(2, 7)}`,
    coinId: coin.id,
    symbol: coin.symbol.toUpperCase(),
    name: coin.name || coin.symbol.toUpperCase(),
    direction,
    targetPrice,
    referencePrice: coin.price,
    active: true,
    createdAt: new Date(nowMs).toISOString(),
    triggeredAt: null,
    triggeredPrice: null,
  };

  return { alerts: [created, ...clean], created };
}

/**
 * Evaluates active price alerts against the latest live market prices.
 * Returns updated alerts list and the subset of alerts newly triggered on this tick.
 */
export function evaluatePriceAlerts(alerts, coins = [], nowMs = Date.now()) {
  const clean = validatePriceAlerts(alerts);
  const priceById = new Map();
  for (const coin of Array.isArray(coins) ? coins : []) {
    if (coin && typeof coin.id === "string" && Number.isFinite(coin.price) && coin.price > 0) {
      priceById.set(coin.id, coin.price);
    }
  }

  const triggered = [];
  const next = clean.map(alert => {
    if (!alert.active) return alert;
    const livePrice = priceById.get(alert.coinId);
    if (!Number.isFinite(livePrice) || livePrice <= 0) return alert;

    const crossed = alert.direction === "ABOVE"
      ? livePrice >= alert.targetPrice
      : livePrice <= alert.targetPrice;

    if (!crossed) return alert;

    const updated = {
      ...alert,
      active: false,
      triggeredAt: new Date(nowMs).toISOString(),
      triggeredPrice: livePrice,
    };
    triggered.push(updated);
    return updated;
  });

  return { alerts: next, triggered };
}

export function rearmPriceAlert(alerts, alertId, coins = []) {
  const clean = validatePriceAlerts(alerts);
  const coinMap = new Map(
    (Array.isArray(coins) ? coins : []).filter(c => c && typeof c.id === "string").map(c => [c.id, c])
  );
  const target = clean.find(a => a.id === alertId);
  if (!target) throw new Error("Price alert not found.");
  const coin = coinMap.get(target.coinId);
  if (!coin || !Number.isFinite(coin.price) || coin.price <= 0) {
    throw new Error("Live price unavailable to re-arm this alert.");
  }
  if (target.direction === "ABOVE" && coin.price >= target.targetPrice) {
    throw new Error(`${target.symbol} is still at or above your target price.`);
  }
  if (target.direction === "BELOW" && coin.price <= target.targetPrice) {
    throw new Error(`${target.symbol} is still at or below your target price.`);
  }
  return clean.map(a => (a.id === alertId
    ? { ...a, active: true, referencePrice: coin.price, triggeredAt: null, triggeredPrice: null }
    : a));
}

export function removePriceAlert(alerts, alertId) {
  return validatePriceAlerts(alerts).filter(a => a.id !== alertId);
}

export function clearTriggeredAlerts(alerts) {
  return validatePriceAlerts(alerts).filter(a => a.active);
}

/**
 * Computes realized vs. unrealized Profit/Loss for a paper account over an
 * optional inclusive UTC date range [startDate, endDate] ("YYYY-MM-DD") using
 * weighted-average cost basis accounting.
 */
export function computeProfitLoss(account, coins = [], { startDate = "", endDate = "", nowMs = Date.now() } = {}) {
  const safeNow = Number.isFinite(nowMs) ? nowMs : Date.now();
  const todayKey = toUtcDateKey(safeNow);
  const validStart = /^\d{4}-\d{2}-\d{2}$/.test(startDate) ? startDate : "";
  const validEnd = /^\d{4}-\d{2}-\d{2}$/.test(endDate) ? endDate : todayKey;

  if (!account) {
    return {
      startDate: validStart,
      endDate: validEnd,
      realizedUsd: 0,
      unrealizedUsd: 0,
      totalPnlUsd: 0,
      totalCostBasisUsd: 0,
      openMarketValueUsd: 0,
      unrealizedPct: 0,
      totalReturnPct: 0,
      tradesInRange: 0,
      closedSellsInRange: 0,
      winRatePct: null,
      breakdown: [],
    };
  }

  const coinById = new Map();
  const coinBySymbol = new Map();
  for (const c of Array.isArray(coins) ? coins : []) {
    if (!c || typeof c.id !== "string" || typeof c.symbol !== "string") continue;
    coinById.set(c.id, c);
    coinBySymbol.set(c.symbol.toUpperCase(), c);
  }

  const positions = new Map();
  const ensurePos = (coinId, symbol, name) => {
    if (!positions.has(coinId)) {
      positions.set(coinId, {
        coinId,
        symbol,
        name,
        units: 0,
        costBasisUsd: 0,
        realizedUsd: 0,
        lastPrice: 0,
        hadActivityInRange: false,
      });
    }
    return positions.get(coinId);
  };

  // Sort orders chronologically (oldest -> newest)
  const chronological = (Array.isArray(account.orders) ? account.orders : [])
    .map((order, idx) => ({ order, idx, ts: Date.parse(order.time) }))
    .filter(item => !Number.isNaN(item.ts))
    .sort((a, b) => (a.ts !== b.ts ? a.ts - b.ts : b.idx - a.idx));

  let realizedUsd = 0;
  let tradesInRange = 0;
  let closedSellsInRange = 0;
  let winningSells = 0;

  for (const { order, ts } of chronological) {
    const dateKey = toUtcDateKey(ts);
    if (validEnd && dateKey > validEnd) continue;

    const sym = String(order.symbol || "").toUpperCase();
    const matchedCoin = coinBySymbol.get(sym);
    const coinId = matchedCoin ? matchedCoin.id : sym.toLowerCase();
    const pos = ensurePos(coinId, sym, matchedCoin ? matchedCoin.name : sym);
    pos.lastPrice = order.price;

    const inRange = (!validStart || dateKey >= validStart) && (!validEnd || dateKey <= validEnd);
    if (inRange) {
      tradesInRange++;
      pos.hadActivityInRange = true;
    }

    const orderUnits = Math.floor((order.amount / order.price) * 100_000_000);
    if (order.side === "BUY") {
      pos.units += orderUnits;
      pos.costBasisUsd += order.amount;
    } else if (order.side === "SELL") {
      const sellUnits = Math.min(orderUnits, pos.units);
      const costRemoved = pos.units > 0 ? (sellUnits / pos.units) * pos.costBasisUsd : order.amount;
      const gain = order.amount - costRemoved;
      pos.units = Math.max(0, pos.units - sellUnits);
      pos.costBasisUsd = pos.units === 0 ? 0 : Math.max(0, pos.costBasisUsd - costRemoved);
      if (inRange) {
        realizedUsd += gain;
        pos.realizedUsd += gain;
        closedSellsInRange++;
        if (gain > 0) winningSells++;
      }
    }
  }

  // Reconcile any directly held units when endDate includes today
  const includesToday = !validEnd || validEnd >= todayKey;
  if (includesToday && account.holdings && typeof account.holdings === "object") {
    for (const [coinId, heldUnits] of Object.entries(account.holdings)) {
      if (!Number.isSafeInteger(heldUnits) || heldUnits <= 0) continue;
      const coin = coinById.get(coinId);
      const symbol = coin ? coin.symbol : coinId.toUpperCase();
      const name = coin ? coin.name : symbol;
      const pos = ensurePos(coinId, symbol, name);
      if (pos.units < heldUnits) {
        const extraUnits = heldUnits - pos.units;
        const refPrice = (coin && Number.isFinite(coin.price) && coin.price > 0) ? coin.price : pos.lastPrice;
        pos.units = heldUnits;
        if (refPrice > 0) {
          pos.costBasisUsd += (extraUnits / 100_000_000) * refPrice;
        }
      }
    }
  }

  let unrealizedUsd = 0;
  let totalCostBasisUsd = 0;
  let openMarketValueUsd = 0;
  const breakdown = [];

  for (const pos of positions.values()) {
    const coin = coinById.get(pos.coinId);
    const currentPrice = includesToday && coin && Number.isFinite(coin.price) && coin.price > 0
      ? coin.price
      : (pos.lastPrice > 0 ? pos.lastPrice : (coin?.price || 0));
    const openQty = pos.units / 100_000_000;
    const marketValueUsd = openQty * currentPrice;
    const posUnrealized = pos.units > 0 ? marketValueUsd - pos.costBasisUsd : 0;
    const avgEntryPrice = openQty > 0 ? pos.costBasisUsd / openQty : 0;

    if (pos.units > 0) {
      unrealizedUsd += posUnrealized;
      totalCostBasisUsd += pos.costBasisUsd;
      openMarketValueUsd += marketValueUsd;
    }

    if (pos.units > 0 || pos.hadActivityInRange || Math.abs(pos.realizedUsd) >= 0.01) {
      breakdown.push({
        coinId: pos.coinId,
        symbol: pos.symbol,
        name: pos.name,
        openQty,
        avgEntryPrice: Math.round(avgEntryPrice * 10000) / 10000,
        currentPrice,
        costBasisUsd: Math.round(pos.costBasisUsd * 100) / 100,
        marketValueUsd: Math.round(marketValueUsd * 100) / 100,
        realizedUsd: Math.round(pos.realizedUsd * 100) / 100,
        unrealizedUsd: Math.round(posUnrealized * 100) / 100,
        totalPnlUsd: Math.round((pos.realizedUsd + posUnrealized) * 100) / 100,
      });
    }
  }

  breakdown.sort((a, b) => Math.abs(b.totalPnlUsd) - Math.abs(a.totalPnlUsd));

  const roundedRealized = Math.round(realizedUsd * 100) / 100;
  const roundedUnrealized = Math.round(unrealizedUsd * 100) / 100;
  const totalPnlUsd = Math.round((roundedRealized + roundedUnrealized) * 100) / 100;
  const roundedBasis = Math.round(totalCostBasisUsd * 100) / 100;
  const roundedMarketVal = Math.round(openMarketValueUsd * 100) / 100;
  const unrealizedPct = roundedBasis > 0 ? Math.round((roundedUnrealized / roundedBasis) * 10_000) / 100 : 0;
  const totalReturnPct = Math.round((totalPnlUsd / INITIAL_CASH) * 10_000) / 100;
  const winRatePct = closedSellsInRange > 0 ? Math.round((winningSells / closedSellsInRange) * 10_000) / 100 : null;

  return {
    startDate: validStart,
    endDate: validEnd,
    realizedUsd: roundedRealized,
    unrealizedUsd: roundedUnrealized,
    totalPnlUsd,
    totalCostBasisUsd: roundedBasis,
    openMarketValueUsd: roundedMarketVal,
    unrealizedPct,
    totalReturnPct,
    tradesInRange,
    closedSellsInRange,
    winRatePct,
    breakdown,
  };
}

/**
 * Attaches SMA(10), EMA(12), and Bollinger Bands (20, 2σ) overlay series
 * onto a portfolio equity progression array for interactive charting.
 */
export function computeOverlayIndicators(
  series = [],
  { smaPeriod = 10, emaPeriod = 12, bbPeriod = 20, bbStd = 2 } = {}
) {
  const pts = Array.isArray(series) ? series : [];
  if (!pts.length) return [];

  const smaWin = Math.max(2, Math.min(60, Math.round(Number(smaPeriod) || 10)));
  const emaWin = Math.max(2, Math.min(60, Math.round(Number(emaPeriod) || 12)));
  const bbWin = Math.max(2, Math.min(60, Math.round(Number(bbPeriod) || 20)));
  const mult = Number.isFinite(Number(bbStd)) && Number(bbStd) > 0 ? Number(bbStd) : 2;
  const k = 2 / (emaWin + 1);

  const values = pts.map(pt => (Number.isFinite(pt?.value) ? pt.value : INITIAL_CASH));
  let emaPrev = values[0];

  return pts.map((pt, idx) => {
    const val = values[idx];
    const smaSlice = values.slice(Math.max(0, idx - smaWin + 1), idx + 1);
    const sma = smaSlice.reduce((s, v) => s + v, 0) / smaSlice.length;

    emaPrev = idx === 0 ? val : val * k + emaPrev * (1 - k);

    const bbSlice = values.slice(Math.max(0, idx - bbWin + 1), idx + 1);
    const bbMid = bbSlice.reduce((s, v) => s + v, 0) / bbSlice.length;
    const variance = bbSlice.length >= 2
      ? bbSlice.reduce((s, v) => s + (v - bbMid) * (v - bbMid), 0) / bbSlice.length
      : 0;
    const sd = Math.sqrt(variance);
    const bbUpper = bbMid + mult * sd;
    const bbLower = Math.max(0, bbMid - mult * sd);

    return {
      ...pt,
      sma10: Math.round(sma * 100) / 100,
      ema12: Math.round(emaPrev * 100) / 100,
      bbMid: Math.round(bbMid * 100) / 100,
      bbUpper: Math.round(bbUpper * 100) / 100,
      bbLower: Math.round(bbLower * 100) / 100,
    };
  });
}

/**
 * Computes historical equity drawdown curve (<= 0%), Maximum Drawdown,
 * Current Drawdown, annualized Sharpe Ratio, Sortino Ratio, and Calmar Ratio.
 */
export function computeDrawdownAndRatios(series = [], riskFreeAnnualPct = 4) {
  const pts = Array.isArray(series) ? series : [];
  if (!pts.length) {
    return {
      points: [],
      maxDrawdownPct: 0,
      currentDrawdownPct: 0,
      peakEquityUsd: INITIAL_CASH,
      peakDate: "",
      troughDate: "",
      sharpeRatio: 0,
      sortinoRatio: 0,
      calmarRatio: 0,
      riskGrade: "Neutral",
    };
  }

  let runningPeak = 0;
  let maxDd = 0;
  let peakDate = pts[0]?.date || "";
  let currentPeakDate = pts[0]?.date || "";
  let troughDate = pts[0]?.date || "";
  const dailyReturns = [];

  const points = pts.map((pt, idx) => {
    const val = Number.isFinite(pt?.value) && pt.value > 0 ? pt.value : INITIAL_CASH;
    if (idx === 0 || val >= runningPeak) {
      runningPeak = val;
      currentPeakDate = pt?.date || "";
    }
    const ddPct = runningPeak > 0 ? ((val - runningPeak) / runningPeak) * 100 : 0;
    const roundedDd = Math.round(ddPct * 100) / 100;
    if (ddPct < maxDd) {
      maxDd = ddPct;
      peakDate = currentPeakDate;
      troughDate = pt?.date || "";
    }

    let prevVal = Number.isFinite(pt?.previousValue) && pt.previousValue > 0 ? pt.previousValue : null;
    if (prevVal === null && idx > 0 && Number.isFinite(pts[idx - 1]?.value) && pts[idx - 1].value > 0) {
      prevVal = pts[idx - 1].value;
    }
    if (prevVal !== null && prevVal > 0) {
      dailyReturns.push((val - prevVal) / prevVal);
    }

    return {
      date: pt?.date || "",
      label: pt?.label || pt?.date || "",
      fullDate: pt?.fullDate || pt?.date || "",
      value: Math.round(val * 100) / 100,
      peakValue: Math.round(runningPeak * 100) / 100,
      drawdownPct: roundedDd,
    };
  });

  const rfDaily = (Number(riskFreeAnnualPct) || 0) / 100 / 365;
  const n = dailyReturns.length;
  let sharpeRatio = 0;
  let sortinoRatio = 0;

  if (n >= 2) {
    const mean = dailyReturns.reduce((s, r) => s + r, 0) / n;
    const variance = dailyReturns.reduce((s, r) => s + (r - mean) * (r - mean), 0) / (n - 1);
    const stdDev = Math.sqrt(variance);
    if (stdDev > 1e-9) {
      sharpeRatio = Math.round((((mean - rfDaily) / stdDev) * Math.sqrt(365)) * 100) / 100;
    }

    const downsideSq = dailyReturns.reduce((s, r) => {
      const diff = Math.min(0, r - rfDaily);
      return s + diff * diff;
    }, 0);
    const downsideDev = Math.sqrt(downsideSq / n);
    if (downsideDev > 1e-9) {
      sortinoRatio = Math.round((((mean - rfDaily) / downsideDev) * Math.sqrt(365)) * 100) / 100;
    } else if (mean > rfDaily) {
      sortinoRatio = Math.min(9.99, Math.max(0, sharpeRatio));
    }
  }

  const firstVal = points[0].value;
  const lastVal = points[points.length - 1].value;
  const periodRet = firstVal > 0 ? (lastVal - firstVal) / firstVal : 0;
  const annRetPct = pts.length >= 2 ? (periodRet * (365 / pts.length)) * 100 : 0;
  const maxDdAbs = Math.abs(maxDd);
  const calmarRatio = maxDdAbs > 0.05 ? Math.round((annRetPct / maxDdAbs) * 100) / 100 : 0;

  let riskGrade = "Neutral";
  if (sharpeRatio >= 1.5 && maxDdAbs <= 10) riskGrade = "Elite";
  else if (sharpeRatio >= 0.75 && maxDdAbs <= 20) riskGrade = "Strong";
  else if (sharpeRatio >= 0 && maxDdAbs <= 30) riskGrade = "Moderate";
  else if (sharpeRatio < 0 || maxDdAbs > 30) riskGrade = "Defensive";

  return {
    points,
    maxDrawdownPct: Math.round(maxDd * 100) / 100,
    currentDrawdownPct: points[points.length - 1].drawdownPct,
    peakEquityUsd: Math.round(runningPeak * 100) / 100,
    peakDate,
    troughDate,
    sharpeRatio,
    sortinoRatio,
    calmarRatio,
    riskGrade,
  };
}

function buildCoinReturnVector(coin, targetLen = 20) {
  const raw = Array.isArray(coin?.sparkline)
    ? coin.sparkline.filter(v => Number.isFinite(v) && v > 0)
    : [];
  let prices = raw;
  if (prices.length < 4) {
    const p = Number.isFinite(coin?.price) && coin.price > 0 ? coin.price : 100;
    const chg = Number.isFinite(coin?.change) ? coin.change / 100 : 0;
    const start = p / (1 + Math.max(-0.85, Math.min(4, chg)));
    const seed = String(coin?.symbol || "BTC")
      .split("")
      .reduce((acc, ch) => acc + ch.charCodeAt(0), 0);
    prices = Array.from({ length: targetLen + 1 }, (_, i) => {
      const t = i / targetLen;
      const base = start + (p - start) * t;
      const wave = Math.sin(t * Math.PI * 3 + (seed % 7)) * 0.008 * p;
      return Math.max(0.000001, base + wave);
    });
  }
  const sliced = prices.slice(-(targetLen + 1));
  const returns = [];
  for (let i = 1; i < sliced.length; i++) {
    returns.push((sliced[i] - sliced[i - 1]) / sliced[i - 1]);
  }
  return returns;
}

function pearsonCorrelation(xs, ys) {
  const n = Math.min(xs.length, ys.length);
  if (n < 2) return 0;
  const a = xs.slice(-n);
  const b = ys.slice(-n);
  const meanA = a.reduce((s, v) => s + v, 0) / n;
  const meanB = b.reduce((s, v) => s + v, 0) / n;
  let num = 0;
  let denA = 0;
  let denB = 0;
  for (let i = 0; i < n; i++) {
    const da = a[i] - meanA;
    const db = b[i] - meanB;
    num += da * db;
    denA += da * da;
    denB += db * db;
  }
  const denom = Math.sqrt(denA * denB);
  if (denom <= 1e-12) return 0;
  return Math.max(-1, Math.min(1, Math.round((num / denom) * 100) / 100));
}

/**
 * Computes an N×N Pearson correlation matrix across active coins plus a
 * portfolio diversification score (0-100) and strongest/weakest pairs.
 */
export function computeCorrelationMatrix(coins = []) {
  const valid = (Array.isArray(coins) ? coins : [])
    .filter(c => c && typeof c.symbol === "string" && Number.isFinite(c.price) && c.price > 0)
    .slice(0, 8);
  if (valid.length < 2) {
    return {
      symbols: valid.map(c => c.symbol.toUpperCase()),
      matrix: valid.length === 1 ? [[1]] : [],
      avgPairwiseCorrelation: 0,
      diversificationScore: valid.length === 1 ? 0 : 100,
      highestPair: null,
      lowestPair: null,
    };
  }

  const symbols = valid.map(c => c.symbol.toUpperCase());
  const vectors = valid.map(c => buildCoinReturnVector(c, 20));
  const n = symbols.length;
  const matrix = Array.from({ length: n }, () => Array(n).fill(0));

  let pairSum = 0;
  let pairCount = 0;
  let highestPair = null;
  let lowestPair = null;

  for (let i = 0; i < n; i++) {
    matrix[i][i] = 1;
    for (let j = i + 1; j < n; j++) {
      const r = pearsonCorrelation(vectors[i], vectors[j]);
      matrix[i][j] = r;
      matrix[j][i] = r;
      pairSum += r;
      pairCount++;
      const pairObj = { a: symbols[i], b: symbols[j], r };
      if (!highestPair || r > highestPair.r) highestPair = pairObj;
      if (!lowestPair || r < lowestPair.r) lowestPair = pairObj;
    }
  }

  const avg = pairCount > 0 ? Math.round((pairSum / pairCount) * 100) / 100 : 0;
  const diversificationScore = Math.max(0, Math.min(100, Math.round((1 - Math.max(0, avg)) * 100)));

  return {
    symbols,
    matrix,
    avgPairwiseCorrelation: avg,
    diversificationScore,
    highestPair,
    lowestPair,
  };
}

/**
 * Simulates a recurring Dollar-Cost Averaging (DCA) + Trailing Stop-Loss /
 * Take-Profit strategy vs. plain DCA on an asset's price path.
 */
export function simulateDcaAndTrailingStop(
  coinOrPrices,
  {
    symbol = "BTC",
    dcaAmountUsd = 250,
    cadenceDays = 7,
    trailingStopPct = 8,
    takeProfitPct = 25,
    horizonDays = 60,
  } = {}
) {
  const dca = Math.max(10, Math.min(100_000, Number(dcaAmountUsd) || 250));
  const cadence = Math.max(1, Math.min(30, Math.round(Number(cadenceDays) || 7)));
  const trailPct = Math.max(0.5, Math.min(80, Number(trailingStopPct) || 8));
  const tpPct = Math.max(1, Math.min(500, Number(takeProfitPct) || 25));

  let resolvedSymbol = String(symbol || "BTC").toUpperCase();
  let prices = [];
  if (Array.isArray(coinOrPrices)) {
    prices = coinOrPrices.filter(v => Number.isFinite(v) && v > 0);
  } else if (coinOrPrices && typeof coinOrPrices === "object") {
    resolvedSymbol = String(coinOrPrices.symbol || resolvedSymbol).toUpperCase();
    const spark = Array.isArray(coinOrPrices.sparkline)
      ? coinOrPrices.sparkline.filter(v => Number.isFinite(v) && v > 0)
      : [];
    if (spark.length >= 6) {
      prices = spark;
    } else if (Number.isFinite(coinOrPrices.price) && coinOrPrices.price > 0) {
      const spot = coinOrPrices.price;
      const chg = Number.isFinite(coinOrPrices.change) ? coinOrPrices.change / 100 : 0.02;
      const len = Math.max(24, Math.min(90, Math.round(Number(horizonDays) || 60)));
      const start = spot / (1 + Math.max(-0.7, Math.min(3, chg * 2)));
      prices = Array.from({ length: len }, (_, i) => {
        const t = i / (len - 1);
        const trend = start + (spot - start) * t;
        const cycle = Math.sin(t * Math.PI * 5) * 0.065 * trend + Math.cos(t * Math.PI * 11) * 0.025 * trend;
        return Math.max(0.000001, trend + cycle);
      });
    }
  }

  if (prices.length < 2) {
    return {
      symbol: resolvedSymbol,
      totalInvestedUsd: 0,
      strategyFinalUsd: 0,
      strategyRoiPct: 0,
      buyAndHoldFinalUsd: 0,
      buyAndHoldRoiPct: 0,
      alphaPct: 0,
      dcaBuysExecuted: 0,
      trailingStopTriggers: 0,
      takeProfitTriggers: 0,
      maxDrawdownPct: 0,
      strategyEquityCurve: [],
      benchmarkEquityCurve: [],
    };
  }

  let totalInvested = 0;
  let stratCash = 0;
  let stratQty = 0;
  let stratCostBasis = 0;
  let peakPriceSinceEntry = 0;
  let cooldownSteps = 0;

  let benchQty = 0;
  let dcaBuysExecuted = 0;
  let trailingStopTriggers = 0;
  let takeProfitTriggers = 0;

  let peakEquity = 0;
  let maxDrawdownPct = 0;
  const strategyEquityCurve = [];
  const benchmarkEquityCurve = [];

  for (let i = 0; i < prices.length; i++) {
    const price = prices[i];

    // Recurring DCA contribution
    if (i % cadence === 0) {
      totalInvested += dca;
      benchQty += dca / price;
      dcaBuysExecuted++;

      if (cooldownSteps === 0) {
        const deploy = dca + stratCash;
        stratCash = 0;
        stratQty += deploy / price;
        stratCostBasis += deploy;
        peakPriceSinceEntry = Math.max(peakPriceSinceEntry, price);
      } else {
        stratCash += dca;
      }
    }

    if (cooldownSteps > 0) cooldownSteps--;

    if (stratQty > 0) {
      if (price > peakPriceSinceEntry) peakPriceSinceEntry = price;
      const drawdownFromPeakPct = peakPriceSinceEntry > 0
        ? ((peakPriceSinceEntry - price) / peakPriceSinceEntry) * 100
        : 0;
      const avgEntry = stratCostBasis / stratQty;
      const gainPct = avgEntry > 0 ? ((price - avgEntry) / avgEntry) * 100 : 0;

      if (gainPct >= tpPct) {
        stratCash += stratQty * price;
        stratQty = 0;
        stratCostBasis = 0;
        peakPriceSinceEntry = 0;
        takeProfitTriggers++;
        cooldownSteps = Math.max(1, Math.min(2, cadence));
      } else if (drawdownFromPeakPct >= trailPct) {
        stratCash += stratQty * price;
        stratQty = 0;
        stratCostBasis = 0;
        peakPriceSinceEntry = 0;
        trailingStopTriggers++;
        cooldownSteps = Math.max(1, Math.min(3, cadence));
      }
    }

    const stratEquity = stratCash + stratQty * price;
    const benchEquity = benchQty * price;
    if (stratEquity > peakEquity) peakEquity = stratEquity;
    if (peakEquity > 0) {
      const dd = ((stratEquity - peakEquity) / peakEquity) * 100;
      if (dd < maxDrawdownPct) maxDrawdownPct = dd;
    }

    strategyEquityCurve.push(Math.round(stratEquity * 100) / 100);
    benchmarkEquityCurve.push(Math.round(benchEquity * 100) / 100);
  }

  const strategyFinalUsd = strategyEquityCurve[strategyEquityCurve.length - 1] || 0;
  const buyAndHoldFinalUsd = benchmarkEquityCurve[benchmarkEquityCurve.length - 1] || 0;
  const strategyRoiPct = totalInvested > 0
    ? Math.round(((strategyFinalUsd - totalInvested) / totalInvested) * 10_000) / 100
    : 0;
  const buyAndHoldRoiPct = totalInvested > 0
    ? Math.round(((buyAndHoldFinalUsd - totalInvested) / totalInvested) * 10_000) / 100
    : 0;

  return {
    symbol: resolvedSymbol,
    totalInvestedUsd: Math.round(totalInvested * 100) / 100,
    strategyFinalUsd,
    strategyRoiPct,
    buyAndHoldFinalUsd,
    buyAndHoldRoiPct,
    alphaPct: Math.round((strategyRoiPct - buyAndHoldRoiPct) * 100) / 100,
    dcaBuysExecuted,
    trailingStopTriggers,
    takeProfitTriggers,
    maxDrawdownPct: Math.round(maxDrawdownPct * 100) / 100,
    strategyEquityCurve,
    benchmarkEquityCurve,
  };
}

function escapeCsvCell(val) {
  const str = String(val ?? "");
  if (/[",\r\n]/.test(str)) {
    return `"${str.replace(/"/g, '""')}"`;
  }
  return str;
}

/**
 * Generates an RFC-4180 CSV ledger of all paper/replay trades plus risk KPIs.
 */
export function buildTradeLedgerCsv(account, pnl = null, volatility = null, drawdown = null) {
  const lines = [
    ["TimestampUTC", "Symbol", "Side", "AmountUSD", "FillPriceUSD", "EstQuantity", "ExecutionRSI14", "Source"].join(","),
  ];
  const orders = Array.isArray(account?.orders) ? account.orders : [];
  for (const ord of orders) {
    const qty = Number.isFinite(ord.price) && ord.price > 0
      ? (ord.amount / ord.price).toFixed(8)
      : "0";
    lines.push([
      escapeCsvCell(ord.time || ""),
      escapeCsvCell(ord.symbol || ""),
      escapeCsvCell(ord.side || ""),
      escapeCsvCell(Number(ord.amount || 0).toFixed(2)),
      escapeCsvCell(Number(ord.price || 0).toFixed(6)),
      escapeCsvCell(qty),
      escapeCsvCell(Number.isFinite(ord.market?.rsi) ? ord.market.rsi.toFixed(1) : ""),
      escapeCsvCell(ord.market?.source || "LG Digital Desk"),
    ].join(","));
  }
  lines.push("");
  lines.push("SummaryMetric,Value");
  lines.push(`CashUSD,${escapeCsvCell(Number(account?.cash ?? INITIAL_CASH).toFixed(2))}`);
  if (pnl) {
    lines.push(`NetPnlUSD,${escapeCsvCell(Number(pnl.totalPnlUsd || 0).toFixed(2))}`);
    lines.push(`RealizedPnlUSD,${escapeCsvCell(Number(pnl.realizedUsd || 0).toFixed(2))}`);
    lines.push(`UnrealizedPnlUSD,${escapeCsvCell(Number(pnl.unrealizedUsd || 0).toFixed(2))}`);
    lines.push(`WinRatePct,${escapeCsvCell(pnl.winRatePct === null ? "N/A" : pnl.winRatePct.toFixed(2))}`);
  }
  if (volatility) {
    lines.push(`VolatilityScore,${escapeCsvCell(volatility.score)}`);
    lines.push(`DailyStdDevPct,${escapeCsvCell(volatility.dailyStdDevPct)}`);
  }
  if (drawdown) {
    lines.push(`MaxDrawdownPct,${escapeCsvCell(drawdown.maxDrawdownPct)}`);
    lines.push(`CurrentDrawdownPct,${escapeCsvCell(drawdown.currentDrawdownPct)}`);
    lines.push(`SharpeRatio,${escapeCsvCell(drawdown.sharpeRatio)}`);
    lines.push(`SortinoRatio,${escapeCsvCell(drawdown.sortinoRatio)}`);
  }
  return lines.join("\n");
}

/**
 * Generates an executive text performance & risk report ready for download,
 * printing, or sharing.
 */
export function buildPerformanceReportText(
  account,
  pnl = null,
  volatility = null,
  drawdown = null,
  { modeLabel = "Live Paper", generatedAt = new Date().toISOString() } = {}
) {
  const orders = Array.isArray(account?.orders) ? account.orders : [];
  const lines = [
    "================================================================",
    "  LG DIGITAL — PORTFOLIO PERFORMANCE & RISK ANALYTICS REPORT",
    "================================================================",
    `Generated UTC : ${generatedAt}`,
    `Execution Mode: ${modeLabel}`,
    `Available Cash: $${Number(account?.cash ?? INITIAL_CASH).toFixed(2)}`,
    `Total Orders  : ${orders.length}`,
    "",
    "--- PROFIT & LOSS SUMMARY ---",
    `Net P&L       : $${Number(pnl?.totalPnlUsd || 0).toFixed(2)} (${Number(pnl?.totalReturnPct || 0).toFixed(2)}%)`,
    `Realized P&L  : $${Number(pnl?.realizedUsd || 0).toFixed(2)} (${pnl?.closedSellsInRange || 0} closed sells)`,
    `Unrealized P&L: $${Number(pnl?.unrealizedUsd || 0).toFixed(2)} (Basis: $${Number(pnl?.totalCostBasisUsd || 0).toFixed(2)})`,
    `Win Rate      : ${pnl?.winRatePct === null || pnl?.winRatePct === undefined ? "N/A" : `${pnl.winRatePct.toFixed(1)}%`}`,
    "",
    "--- RISK & DRAWDOWN TELEMETRY ---",
    `Volatility    : ${volatility?.score ?? 0}/100 (${volatility?.label || "Flat"}) · σ ${Number(volatility?.dailyStdDevPct || 0).toFixed(2)}%/day`,
    `Max Drawdown  : ${Number(drawdown?.maxDrawdownPct || 0).toFixed(2)}% (Peak ${drawdown?.peakDate || "—"} -> Trough ${drawdown?.troughDate || "—"})`,
    `Current DD    : ${Number(drawdown?.currentDrawdownPct || 0).toFixed(2)}%`,
    `Sharpe Ratio  : ${Number(drawdown?.sharpeRatio || 0).toFixed(2)}`,
    `Sortino Ratio : ${Number(drawdown?.sortinoRatio || 0).toFixed(2)}`,
    `Calmar Ratio  : ${Number(drawdown?.calmarRatio || 0).toFixed(2)} · Risk Grade: ${drawdown?.riskGrade || "Neutral"}`,
    "",
    "--- RECENT TRADES (UP TO 20) ---",
  ];

  if (!orders.length) {
    lines.push("No executed orders recorded yet.");
  } else {
    for (const ord of orders.slice(0, 20)) {
      const rsiText = Number.isFinite(ord.market?.rsi) ? ` | RSI ${ord.market.rsi.toFixed(1)}` : "";
      lines.push(
        `${ord.time} | ${ord.side.padEnd(4)} ${String(ord.symbol).padEnd(5)} | $${Number(ord.amount).toFixed(2)} @ $${Number(ord.price).toFixed(4)}${rsiText}`
      );
    }
  }
  lines.push("================================================================");
  return lines.join("\n");
}



