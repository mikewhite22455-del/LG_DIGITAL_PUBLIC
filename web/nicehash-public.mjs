/** NiceHash public API helpers — fixed URLs only (no user-controlled fetch targets). */

export const NICEHASH_PUBLIC = {
  apiVersion: "https://api2.nicehash.com/main/public/apiVersion",
  simpleMultiAlgo: "https://api2.nicehash.com/main/api/v2/public/simplemultialgo/info/",
  miningAlgorithms: "https://api2.nicehash.com/main/api/v2/public/mining/algorithms/",
  buyInfo: "https://api2.nicehash.com/main/api/v2/public/buy/info/",
  statsCurrent: "https://api2.nicehash.com/main/api/v2/public/stats/global/current/",
  stats24h: "https://api2.nicehash.com/main/api/v2/public/stats/global/24h/",
};

/** Known buyer-side sample pool revenue (BTC / unitHint / day) for edge scoring */
export const BUYER_POOL_HINTS = {
  SHA256ASICBOOST: { ticker: "BTC", unitHint: "PH", poolRevenue: 0.000445 },
  SHA256: { ticker: "BTC", unitHint: "PH", poolRevenue: 0.000445 },
  SCRYPT: { ticker: "LTC/DOGE", unitHint: "GH", poolRevenue: 0.002 },
  KAWPOW: { ticker: "RVN", unitHint: "MH", poolRevenue: 0.000041 },
  RANDOMX: { ticker: "XMR", unitHint: "MH", poolRevenue: 0.000101 },
  KHEAVYHASH: { ticker: "KAS", unitHint: "TH", poolRevenue: 0.000171 },
  DAGGERHASHIMOTO: { ticker: "ETC", unitHint: "MH", poolRevenue: 0.000055 },
  AUTOLYKOS: { ticker: "ERG", unitHint: "MH", poolRevenue: 0.000048 },
  OCTOPUS: { ticker: "CFX", unitHint: "MH", poolRevenue: 0.000036 },
  ZELHASH: { ticker: "FLUX", unitHint: "Sol", poolRevenue: 0.000029 },
};

const UNIT_SCALE = {
  H: 1,
  KH: 1e3,
  MH: 1e6,
  GH: 1e9,
  TH: 1e12,
  PH: 1e15,
  EH: 1e18,
  SOL: 1,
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
    .replace("/S", "");
}

/** Convert BTC/fromUnit/day → BTC/toUnit/day. null when units incompatible. */
export function convertRate(rate, fromUnit, toUnit) {
  const src = normalizeUnit(fromUnit);
  const dst = normalizeUnit(toUnit);
  if (!src || !dst) return null;
  if (src === dst) return rate;
  const srcScale = UNIT_SCALE[src];
  const dstScale = UNIT_SCALE[dst];
  if (srcScale == null || dstScale == null) return null;
  if ((src === "SOL") !== (dst === "SOL")) return null;
  return rate * (dstScale / srcScale);
}

/** SMA paying (sat / base-hash / day) × marketFactor → BTC / display unit / day. */
export function liveMarketPriceBtc(paying, marketFactor) {
  const p = Number(paying);
  const f = Number(marketFactor);
  if (!(p > 0) || !(f > 0)) return null;
  const price = (p * f) / 1e8;
  return Number.isFinite(price) && price > 0 ? price : null;
}

/**
 * Score seller-side opportunities: higher paying + meaningful available speed wins.
 * profitScore is 0–100 style for UI parity with LG Digital Exchange Profit Optimizer.
 */
export function scoreSellerOpportunity(algo) {
  const paying = normalizePaying(algo.paying);
  const speed = normalizeSpeed(algo.speed);
  const logSpeed = Math.log10(Math.max(speed, 1));
  const raw = paying * 1e12 * (1 + logSpeed / 10);
  return {
    ...algo,
    side: "seller",
    paying,
    speed,
    profitScore: raw,
  };
}

/**
 * Score buyer-side opportunities using live marketplace price (not buy/info min_price floor)
 * vs sample pool revenue hints, with unit conversion between hint and order speed_text.
 */
export function scoreBuyerOpportunity(buyRow, meta = {}) {
  const minPrice = normalizePaying(buyRow.min_price);
  const algoKey = String(meta.algorithm || buyRow.name || "")
    .toUpperCase()
    .replace(/\s+/g, "");
  const hint =
    BUYER_POOL_HINTS[algoKey] ||
    BUYER_POOL_HINTS[String(buyRow.name || "").toUpperCase().replace(/\s+/g, "")] ||
    null;
  const unit =
    meta.marketUnit ||
    buyRow.speed_text ||
    hint?.unitHint ||
    null;

  let livePrice = null;
  if (meta.marketPrice != null) {
    const mp = Number(meta.marketPrice);
    livePrice = Number.isFinite(mp) && mp > 0 ? mp : null;
  }

  const poolRevenue =
    hint != null ? convertRate(hint.poolRevenue, hint.unitHint, unit) : null;

  const edgePct =
    poolRevenue != null && livePrice != null && livePrice > 0
      ? ((poolRevenue - livePrice) / livePrice) * 100
      : null;

  const availability = normalizeSpeed(buyRow.max_limit);
  const edgeScore = edgePct == null ? 0 : Math.max(edgePct, -50) + 50;
  const liqBoost = Math.log10(Math.max(availability, 1)) * 2;
  return {
    algorithm: meta.algorithm || buyRow.name,
    title: buyRow.name,
    ticker: hint?.ticker || "—",
    unit: unit || "—",
    minPrice,
    marketPrice: livePrice,
    maxPrice: normalizePaying(buyRow.max_price),
    minAmount: normalizePaying(buyRow.min_amount),
    minLimit: normalizePaying(buyRow.min_limit),
    maxLimit: availability,
    poolRevenue,
    edgePct,
    side: "buyer",
    profitScore: edgeScore * 10 + liqBoost,
    buyerRevenueBasis: poolRevenue != null && livePrice != null ? "normalized-sample" : null,
    worthIt: false, // A sample payout is never a buy recommendation.
  };
}

export function rankTopOpportunities(items, limit = 10) {
  const cleaned = [];
  for (const item of items) {
    let score;
    try {
      score = Number(item?.profitScore);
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
  return rankTopOpportunities(scored, limit);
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
      row.speed_text || meta.displayMarketFactor || meta.displayPriceFactor || null;
    return scoreBuyerOpportunity(row, {
      algorithm,
      marketPrice,
      marketUnit,
    });
  });
  return rankTopOpportunities(scored, limit);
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
 * Scan NiceHash public endpoints and return top-10 seller + buyer profit-optimized deals.
 */
export async function scanNiceHashProfitOptimizer(fetchFn = fetch, { limit = 10 } = {}) {
  const [simple, buyInfo, algorithms, stats] = await Promise.all([
    fetchNiceHashJson(fetchFn, NICEHASH_PUBLIC.simpleMultiAlgo),
    fetchNiceHashJson(fetchFn, NICEHASH_PUBLIC.buyInfo),
    fetchNiceHashJson(fetchFn, NICEHASH_PUBLIC.miningAlgorithms),
    fetchNiceHashJson(fetchFn, NICEHASH_PUBLIC.statsCurrent).catch(() => null),
  ]);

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
    scannedAt: new Date().toISOString(),
    marketsScanned: {
      sellerAlgorithms: (simple?.miningAlgorithms || []).length,
      buyerAlgorithms: (buyInfo?.miningAlgorithms || []).length,
    },
    sellerTop10: sellerEnriched,
    buyerTop10: buyerTop,
  };
}
