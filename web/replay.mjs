const DAY_MS = 86_400_000;
const HOUR_MS = 3_600_000;

export const REPLAY_ASSETS = [
  { id: "bitcoin", name: "Bitcoin", symbol: "BTC", baseVolumeUsd: 38_500_000_000 },
  { id: "ethereum", name: "Ethereum", symbol: "ETH", baseVolumeUsd: 19_200_000_000 },
  { id: "solana", name: "Solana", symbol: "SOL", baseVolumeUsd: 5_400_000_000 },
  { id: "kaspa", name: "Kaspa", symbol: "KAS", baseVolumeUsd: 165_000_000 },
  { id: "litecoin", name: "Litecoin", symbol: "LTC", baseVolumeUsd: 820_000_000 },
  { id: "dogecoin", name: "Dogecoin", symbol: "DOGE", baseVolumeUsd: 2_900_000_000 },
  { id: "cardano", name: "Cardano", symbol: "ADA", baseVolumeUsd: 1_150_000_000 },
  { id: "ripple", name: "XRP", symbol: "XRP", baseVolumeUsd: 3_400_000_000 },
];

/**
 * Curated historical crypto market regimes with anchored multi-day checkpoints
 * so users can replay bull breakouts, bear drawdowns, and whipsaw volatility.
 */
const SCENARIO_BLUEPRINTS = [
  {
    id: "2024-q4-breakout",
    name: "2024 Q4 Bull Breakout",
    subtitle: "Oct 26 – Nov 24, 2024 · Post-election momentum breakout",
    startDateIso: "2024-10-26T12:00:00Z",
    days: 30,
    // 7 normalized checkpoints (day 0, 5, 10, 15, 20, 25, 29) per asset in USD
    anchors: {
      bitcoin:  [67200, 72300, 69100, 76500, 89800, 91400, 97800],
      ethereum: [2480,  2640,  2450,  2960,  3240,  3120,  3410],
      solana:   [168,   176,   162,   201,   216,   239,   254],
      kaspa:    [0.118, 0.114, 0.109, 0.129, 0.141, 0.158, 0.164],
      litecoin: [68.4,  70.2,  66.5,  74.1,  82.5,  88.9,  99.4],
      dogecoin: [0.136, 0.168, 0.159, 0.214, 0.388, 0.394, 0.432],
      cardano:  [0.335, 0.352, 0.331, 0.442, 0.618, 0.785, 1.04],
      ripple:   [0.514, 0.522, 0.506, 0.558, 0.725, 1.12,  1.47],
    },
  },
  {
    id: "2022-bear-drawdown",
    name: "2022 Bear Drawdown",
    subtitle: "May 5 – Jun 3, 2022 · Sharp deleveraging & relief bounce",
    startDateIso: "2022-05-05T12:00:00Z",
    days: 30,
    anchors: {
      bitcoin:  [39400, 31100, 29200, 30300, 29500, 31700, 29800],
      ethereum: [2930,  2340,  2010,  2040,  1980,  1940,  1785],
      solana:   [91.5,  64.2,  48.6,  54.1,  50.2,  46.8,  39.4],
      kaspa:    [0.00052, 0.00041, 0.00033, 0.00036, 0.00031, 0.00029, 0.00026],
      litecoin: [104.0, 81.2,  66.8,  70.5,  69.1,  68.4,  62.9],
      dogecoin: [0.134, 0.105, 0.086, 0.089, 0.084, 0.087, 0.081],
      cardano:  [0.88,  0.64,  0.52,  0.57,  0.52,  0.63,  0.56],
      ripple:   [0.64,  0.50,  0.42,  0.43,  0.41,  0.42,  0.39],
    },
  },
  {
    id: "2021-volatility-whipsaw",
    name: "2021 Volatility Whipsaw",
    subtitle: "Apr 26 – May 25, 2021 · Altcoin surge & May flash crash",
    startDateIso: "2021-04-26T12:00:00Z",
    days: 30,
    anchors: {
      bitcoin:  [54000, 57800, 58200, 55800, 46700, 37200, 38400],
      ethereum: [2530,  2950,  3910,  4160,  3580,  2440,  2710],
      solana:   [43.2,  46.8,  44.1,  48.9,  47.5,  31.2,  34.6],
      kaspa:    [0.00018, 0.00021, 0.00026, 0.00029, 0.00022, 0.00015, 0.00017],
      litecoin: [248,   272,   346,   386,   302,   178,   194],
      dogecoin: [0.27,  0.39,  0.68,  0.49,  0.51,  0.34,  0.35],
      cardano:  [1.24,  1.35,  1.65,  1.78,  2.18,  1.49,  1.56],
      ripple:   [1.36,  1.61,  1.57,  1.45,  1.52,  0.94,  0.96],
    },
  },
];

function interpolateSeries(anchors, totalPoints, seedOffset) {
  const result = [];
  const segCount = anchors.length - 1;
  for (let i = 0; i < totalPoints; i++) {
    const pos = totalPoints > 1 ? (i / (totalPoints - 1)) * segCount : 0;
    const segIdx = Math.min(segCount - 1, Math.floor(pos));
    const t = pos - segIdx;
    const p0 = anchors[segIdx];
    const p1 = anchors[segIdx + 1];
    // Smooth cosine easing plus tiny deterministic intra-segment oscillation (0 at exact anchors)
    const smoothT = (1 - Math.cos(t * Math.PI)) / 2;
    const base = p0 + (p1 - p0) * smoothT;
    const wave = Math.sin(t * Math.PI) * Math.sin((i + 1) * 1.9 + seedOffset) * 0.018;
    const price = Math.max(0.00001, base * (1 + wave));
    result.push(Number(price.toPrecision(6)));
  }
  return result;
}

function formatReplayDate(ms, includeTime = false) {
  const d = new Date(ms);
  return includeTime
    ? d.toLocaleString("en-US", { month: "short", day: "numeric", hour: "2-digit", minute: "2-digit", timeZone: "UTC" }) + " UTC"
    : d.toLocaleDateString("en-US", { month: "short", day: "numeric", year: "numeric", timeZone: "UTC" });
}

function buildCuratedScenario(blueprint) {
  const startMs = Date.parse(blueprint.startDateIso);
  const perCoinSeries = {};
  REPLAY_ASSETS.forEach((asset, idx) => {
    const anchors = blueprint.anchors[asset.id];
    perCoinSeries[asset.id] = interpolateSeries(anchors, blueprint.days, idx * 1.37);
  });

  const frames = [];
  for (let day = 0; day < blueprint.days; day++) {
    const tsMs = startMs + day * DAY_MS;
    const coins = REPLAY_ASSETS.map((asset, assetIdx) => {
      const series = perCoinSeries[asset.id];
      const price = series[day];
      const prevPrice = day > 0 ? series[day - 1] : series[0];
      const change = prevPrice > 0 ? Math.round(((price - prevPrice) / prevPrice) * 10_000) / 100 : 0;
      const sparkStart = Math.max(0, day - 15);
      const sparkline = series.slice(sparkStart, day + 1);
      const volatilityBoost = 1 + Math.min(1.4, Math.abs(change) / 6);
      const waveFactor = 0.85 + 0.3 * Math.abs(Math.sin((day + 1) * 0.9 + assetIdx));
      const volume24h = Math.round(asset.baseVolumeUsd * volatilityBoost * waveFactor);
      const pad = Math.max(0.012, Math.abs(change) / 200);
      const high24h = Number((Math.max(price, prevPrice) * (1 + pad)).toPrecision(6));
      const low24h = Number((Math.min(price, prevPrice) * (1 - pad)).toPrecision(6));
      return {
        id: asset.id,
        name: asset.name,
        symbol: asset.symbol,
        price,
        change,
        volume24h,
        high24h,
        low24h,
        sparkline: sparkline.length >= 2 ? sparkline : [prevPrice, price],
      };
    });

    frames.push({
      index: day,
      timestamp: new Date(tsMs).toISOString(),
      timestampMs: tsMs,
      label: formatReplayDate(tsMs, false),
      stepLabel: `Day ${day + 1} / ${blueprint.days}`,
      coins,
    });
  }

  return {
    id: blueprint.id,
    name: blueprint.name,
    subtitle: blueprint.subtitle,
    stepUnit: "day",
    frames,
  };
}

export const HISTORIC_SCENARIOS = SCENARIO_BLUEPRINTS.map(buildCuratedScenario);

/**
 * Optionally builds a replay scenario from live CoinGecko 7-day hourly sparkline
 * arrays when available so users can also step through the latest real market tape.
 */
export function buildLiveTapeScenario(liveCoins = [], fetchedAt = Date.now()) {
  const usable = (Array.isArray(liveCoins) ? liveCoins : []).filter(
    c => c && typeof c.id === "string" && Array.isArray(c.sparkline) && c.sparkline.length >= 6
  );
  if (!usable.length) return null;

  const length = Math.min(...usable.map(c => c.sparkline.length));
  if (length < 6) return null;

  const endMs = Number.isFinite(fetchedAt) ? fetchedAt : Date.now();
  const startMs = endMs - (length - 1) * HOUR_MS;
  const frames = [];

  for (let idx = 0; idx < length; idx++) {
    const tsMs = startMs + idx * HOUR_MS;
    const coins = usable.map(c => {
      const tail = c.sparkline.slice(-length);
      const price = tail[idx];
      const prev = idx > 0 ? tail[idx - 1] : tail[0];
      const change = prev > 0 ? Math.round(((price - prev) / prev) * 10_000) / 100 : 0;
      const spark = tail.slice(Math.max(0, idx - 15), idx + 1);
      return {
        id: c.id,
        name: c.name,
        symbol: c.symbol,
        price,
        change,
        ...(Number.isFinite(c.volume24h) && c.volume24h > 0 ? { volume24h: c.volume24h } : {}),
        high24h: Math.max(...spark),
        low24h: Math.min(...spark),
        sparkline: spark.length >= 2 ? spark : [prev, price],
      };
    });

    frames.push({
      index: idx,
      timestamp: new Date(tsMs).toISOString(),
      timestampMs: tsMs,
      label: formatReplayDate(tsMs, true),
      stepLabel: `Bar ${idx + 1} / ${length}`,
      coins,
    });
  }

  return {
    id: "recent-live-tape",
    name: "Recent 24H Live Tape",
    subtitle: "Real hourly CoinGecko market tape replay",
    stepUnit: "hour",
    frames,
  };
}

export function getReplayScenario(scenarioId, liveCoins = [], fetchedAt = Date.now()) {
  if (scenarioId === "recent-live-tape") {
    const tape = buildLiveTapeScenario(liveCoins, fetchedAt);
    if (tape) return tape;
  }
  return HISTORIC_SCENARIOS.find(s => s.id === scenarioId) || HISTORIC_SCENARIOS[0];
}

export function getReplayFrame(scenario, stepIndex = 0) {
  if (!scenario || !Array.isArray(scenario.frames) || !scenario.frames.length) return null;
  const clamped = Math.max(0, Math.min(scenario.frames.length - 1, Math.floor(stepIndex)));
  return scenario.frames[clamped];
}
