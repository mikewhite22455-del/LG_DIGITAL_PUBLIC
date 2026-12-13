/** NiceHash public API helpers — fixed URLs only (no user-controlled fetch targets). */

export const NICEHASH_PUBLIC = {
  apiVersion: "https://api2.nicehash.com/main/public/apiVersion",
  simpleMultiAlgo: "https://api2.nicehash.com/main/api/v2/public/simplemultialgo/info/",
  miningAlgorithms: "https://api2.nicehash.com/main/api/v2/mining/algorithms",
  buyInfo: "https://api2.nicehash.com/main/api/v2/public/buy/info/",
  statsCurrent: "https://api2.nicehash.com/main/api/v2/public/stats/global/current/",
  stats24h: "https://api2.nicehash.com/main/api/v2/public/stats/global/24h/",
};

const UNIT_SCALE = {
  H: 1,
  KH: 1e3,
  MH: 1e6,
  GH: 1e9,
  TH: 1e12,
  PH: 1e15,
  EH: 1e18,
  SOL: 1, KSOL: 1e3, MSOL: 1e6, GSOL: 1e9,
};

export function normalizePaying(raw) {
  const n = Number(raw);
  return Number.isFinite(n) ? n : 0;
}

export function normalizeSpeed(raw) {
  const n = Number(raw);
  return Number.isFinite(n) ? n : 0;
}

export function normalizeUnit(unit) {
  return String(unit || "")
    .trim()
    .toUpperCase()
    .replace(/\/S$/, "");
}

/** Convert BTC/fromUnit/day → BTC/toUnit/day. null when units incompatible. */
export function convertRate(rate, fromUnit, toUnit) {
  const src = normalizeUnit(fromUnit);
  const dst = normalizeUnit(toUnit);
  if (!src || !dst) return null;
  if (!Number.isFinite(rate) || rate < 0) return null;
  const srcScale = UNIT_SCALE[src];
  const dstScale = UNIT_SCALE[dst];
  if (srcScale == null || dstScale == null) return null;
  if (src.endsWith("SOL") !== dst.endsWith("SOL")) return null;
  const converted = rate * (dstScale / srcScale);
  return Number.isFinite(converted) ? converted : null;
}

/** SMA paying (sat / base-hash / day) × marketFactor → BTC / display unit / day. */
export function liveMarketPriceBtc(paying, marketFactor) {
  const p = Number(paying);
  const f = Number(marketFactor);
  if (!(p > 0) || !(f > 0)) return null;
  const price = (p * f) / 1e8;
  return Number.isFinite(price) && price > 0 ? price : null;
}

// Keep market information separate from independently costed estimates.
export function scoreSellerOpportunity(algo) {
  return {
    algorithm: algo.algorithm, title: algo.title || algo.algorithm, side: "seller",
    paying: normalizePaying(algo.paying), speed: normalizeSpeed(algo.speed),
    profitScore: null, worthIt: false,
  };
}

export function scoreBuyerOpportunity(buyRow, meta = {}) {
  const unit = normalizeUnit(buyRow.speed_text || meta.marketUnit);
  const price = convertRate(meta.marketPrice, meta.marketUnit, unit);
  return {
    algorithm: meta.algorithm || buyRow.name, title: buyRow.name,
    unit, minPrice: normalizePaying(buyRow.min_price),
    marketPrice: price > 0 ? price : null,
    maxPrice: normalizePaying(buyRow.max_price),
    minAmount: normalizePaying(buyRow.min_amount),
    minLimit: normalizePaying(buyRow.min_limit),
    maxLimit: normalizeSpeed(buyRow.max_limit),
    poolRevenue: null, edgePct: null, side: "buyer", profitScore: null,
    buyerRevenueBasis: null, worthIt: false,
  };
}

function marketRows(items, limit) {
  return items.filter(row => {
    if (typeof row.algorithm !== "string" || !row.algorithm.trim()) return false;
    if (row.side === "seller") return row.paying > 0 && row.speed >= 0;
    if (!Object.hasOwn(UNIT_SCALE, row.unit) || row.minPrice <= 0 || row.maxLimit < 0 ||
        (row.maxPrice !== 0 && row.maxPrice < row.minPrice)) return false;
    const code = row.algorithm.trim().toUpperCase();
    if (["EQUIHASH", "EQUIHASH125_4", "ZHASH"].includes(code)) return row.unit.endsWith("SOL");
    if (["SHA256", "SHA256ASICBOOST", "SCRYPT", "KAWPOW", "RANDOMX", "KHEAVYHASH"].includes(code))
      return !row.unit.endsWith("SOL");
    return true;
  }).sort((a,b) => a.algorithm.localeCompare(b.algorithm))
    .slice(0, Math.max(0, limit)).map((row, i) => ({...row, rank: i + 1}));
}

export function rankTopOpportunities(items, limit = 10) {
  const cleaned = [];
  for (const item of items) {
    let score;
    try {
      score = item?.profitScore;
    } catch {
      continue;
    }
    if (!Number.isFinite(score)) continue;
    cleaned.push({ ...item, profitScore: score });
  }
  return cleaned
    .sort((a, b) => b.profitScore - a.profitScore)
    .slice(0, limit)
    .map((item, idx) => ({
      ...item,
      rank: idx + 1,
      profitScore: Number(item.profitScore.toFixed(2)),
    }));
}

export function buildSellerLeaderboard(simpleMultiPayload, limit = 10) {
  const list = simpleMultiPayload?.miningAlgorithms || [];
  const scored = list.map((row) =>
    scoreSellerOpportunity({
      algorithm: row.algorithm,
      title: row.title || row.algorithm,
      paying: row.paying,
      speed: row.speed,
    }),
  );
  return marketRows(scored, limit);
}

export function buildBuyerLeaderboard(
  buyInfoPayload,
  algorithmsPayload,
  simpleMultiPayload = null,
  limit = 10,
) {
  // Back-compat: older callers passed (buy, algorithms, limit)
  if (typeof simpleMultiPayload === "number") {
    limit = simpleMultiPayload;
    simpleMultiPayload = null;
  }
  const buyList = buyInfoPayload?.miningAlgorithms || [];
  const metaByTitle = new Map(
    (algorithmsPayload?.miningAlgorithms || []).map((a) => [a.title, a]),
  );
  const payingByAlgo = new Map(
    (simpleMultiPayload?.miningAlgorithms || []).map((r) => [
      r.algorithm,
      Number(r.paying) || 0,
    ]),
  );
  const scored = buyList.map((row) => {
    const meta = metaByTitle.get(row.name) || {};
    const algorithm = meta.algorithm || String(row.name || "").toUpperCase();
    const marketFactor = Number(meta.marketFactor || meta.priceFactor) || 0;
    const paying = payingByAlgo.get(algorithm) || 0;
    const marketPrice = liveMarketPriceBtc(paying, marketFactor);
    const marketUnit =
      meta.displayMarketFactor || meta.displayPriceFactor || null;
    return scoreBuyerOpportunity(row, {
      algorithm,
      marketPrice,
      marketUnit,
    });
  });
  return marketRows(scored, limit);
}

export async function fetchNiceHashJson(fetchFn, url) {
  const response = await fetchFn(url, {
    headers: { Accept: "application/json" },
  });
  if (!response.ok) {
    throw new Error(`NiceHash public API returned HTTP ${response.status}`);
  }
  return response.json();
}

/**
 * Public listings, in algorithm order. No net earnings are implied.
 */
export async function scanNiceHashProfitOptimizer(fetchFn = fetch, { limit = 10 } = {}) {
  const scannedAt = new Date().toISOString();
  const [simple, buyInfo, algorithms, stats] = await Promise.all([
    fetchNiceHashJson(fetchFn, NICEHASH_PUBLIC.simpleMultiAlgo),
    fetchNiceHashJson(fetchFn, NICEHASH_PUBLIC.buyInfo),
    fetchNiceHashJson(fetchFn, NICEHASH_PUBLIC.miningAlgorithms),
    fetchNiceHashJson(fetchFn, NICEHASH_PUBLIC.statsCurrent).catch(() => null),
  ]);

  if (![simple,buyInfo,algorithms].every(feed => Array.isArray(feed?.miningAlgorithms)))
    throw new Error("Invalid NiceHash market feed");
  const sellerTop = buildSellerLeaderboard(simple, limit);
  const buyerTop = buildBuyerLeaderboard(buyInfo, algorithms, simple, limit);

  const statsByAlgoId = new Map((stats?.algos || []).map((row) => [row.a, row]));
  const algoOrder = new Map(
    (algorithms?.miningAlgorithms || []).map((a) => [a.algorithm, a.order]),
  );

  const sellerEnriched = sellerTop.map((row) => {
    const order = algoOrder.get(row.algorithm);
    const st = order == null ? null : statsByAlgoId.get(order);
    return {
      ...row,
      rigs: st?.r ?? null,
      orders: st?.o ?? null,
      paying5m: st?.p ?? null,
      speed5m: st?.s ?? null,
    };
  });

  return {
    source: "nicehash-public",
    docs: "https://www.nicehash.com/software-developers",
    scannedAt, basis: "quotes-only",
    marketsScanned: {
      sellerAlgorithms: (simple?.miningAlgorithms || []).length,
      buyerAlgorithms: (buyInfo?.miningAlgorithms || []).length,
    },
    sellerTop10: sellerEnriched,
    buyerTop10: buyerTop,
  };
}
