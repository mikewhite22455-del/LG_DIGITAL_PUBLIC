/** Dual-mode NiceHash virtual mining package scanner (read-only). */

import {
  BUYER_POOL_HINTS,
  NICEHASH_PUBLIC,
  convertRate,
  liveMarketPriceBtc,
} from "./nicehash-public.mjs";

export const MODES = {
  rentals: "Hashpower Rentals",
  easymining: "EasyMining Packages",
};

export const EASYMINING_URLS = {
  solo: "https://api2.nicehash.com/main/api/v2/public/solo/package",
  shared: "https://api2.nicehash.com/main/api/v2/public/solo/shared/order",
};

export function rankRentals(buyInfo, algorithms, simple, limit = 10) {
  const metaByTitle = new Map((algorithms?.miningAlgorithms || []).map((a) => [a.title, a]));
  const paying = new Map(
    (simple?.miningAlgorithms || []).map((r) => [
      String(r.algorithm).toUpperCase(),
      Number(r.paying) || 0,
    ]),
  );
  const scored = (buyInfo?.miningAlgorithms || []).map((row) => {
    const meta = metaByTitle.get(row.name) || {};
    const algorithm = meta.algorithm || String(row.name || "").toUpperCase();
    const algoKey = String(algorithm).toUpperCase().replace(/\s+/g, "");
    const marketFactor = Number(meta.marketFactor || meta.priceFactor) || 0;
    const pay = paying.get(algoKey) || 0;
    const marketPrice = liveMarketPriceBtc(pay, marketFactor);
    const unit =
      row.speed_text || meta.displayMarketFactor || meta.displayPriceFactor || null;
    const hint = BUYER_POOL_HINTS[algoKey] || null;
    const poolRevenue =
      hint != null && unit
        ? convertRate(hint.poolRevenue, hint.unitHint, unit)
        : hint?.poolRevenue ?? null;
    const edge =
      poolRevenue != null && marketPrice != null && marketPrice > 0
        ? ((poolRevenue - marketPrice) / marketPrice) * 100
        : null;
    const score =
      edge == null
        ? Math.log10(Math.max(Number(row.max_limit) || 1, 1))
        : Math.max(edge, -50) + 50;
    return {
      mode: "rentals",
      title: row.name || algorithm,
      algorithm,
      detail: marketPrice
        ? `Market ${marketPrice} BTC/${unit || "unit"}/day`
        : "Live market price unavailable",
      costBtc: marketPrice ?? 0,
      expectedRevenueBtc: poolRevenue,
      expectedEdgePct: edge,
      profitScore: score,
      worthIt: edge != null && edge > 3,
      disclaimer: "Educational buyer-edge estimate using live paying × marketFactor. Not an order.",
    };
  });
  return rankTop(scored, limit);
}

export function rankEasyMining(soloList, sharedList, limit = 10) {
  const sharedTickets = (sharedList?.list || []).map((row) => row.currencyAlgoTicket || row);
  const all = [...(soloList || []), ...sharedTickets];
  const scored = all
    .filter((row) => row && row.available !== false && row.status !== "D")
    .map((row) => {
      const ca = row.currencyAlgo || {};
      const price = Number(row.price) || 0;
      const denom = Math.max(Number(row.probability) || 1, 1e-9);
      const winChance = Math.min(1, 1 / denom);
      const reward = Number(ca.blockRewardWithNhFee || ca.blockReward) || 0;
      const expectedCoin = winChance * reward;
      const currency = ca.currency || "BTC";
      const expectedBtc = currency === "BTC" ? expectedCoin : null;
      const edge =
        expectedBtc != null && price > 0 ? ((expectedBtc - price) / price) * 100 : null;
      const score = edge != null ? Math.max(edge, -80) + 50 : expectedCoin / Math.max(price, 1e-12);
      return {
        mode: "easymining",
        title: `${row.name || "Package"} · ${currency}`,
        algorithm: ca.miningAlgorithm || "UNKNOWN",
        detail: `1 in ${denom.toFixed(0)} · ${(Number(row.duration) || 0) / 3600}h · reward ${reward}`,
        costBtc: price,
        expectedRevenueBtc: expectedBtc,
        expectedEdgePct: edge,
        profitScore: score,
        worthIt: edge != null && edge > 0,
        disclaimer: "Chance-based EasyMining EV. LG Digital never buys tickets.",
      };
    });
  return rankTop(scored, limit);
}

export function rankTop(items, limit = 10) {
  const cleaned = [];
  for (const item of items) {
    const score = Number(item?.profitScore);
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

export async function scanVirtualPackages(mode = "rentals", { fetchImpl = fetch, limit = 10 } = {}) {
  if (mode === "easymining") {
    const [solo, shared] = await Promise.all([
      fetchImpl(EASYMINING_URLS.solo).then((r) => {
        if (!r.ok) throw new Error(`solo HTTP ${r.status}`);
        return r.json();
      }),
      fetchImpl(EASYMINING_URLS.shared).then((r) => {
        if (!r.ok) throw new Error(`shared HTTP ${r.status}`);
        return r.json();
      }),
    ]);
    return {
      mode,
      modeLabel: MODES.easymining,
      offers: rankEasyMining(solo, shared, limit),
      scannedAtMs: Date.now(),
    };
  }
  const [buy, algorithms, simple] = await Promise.all([
    fetchImpl(NICEHASH_PUBLIC.buyInfo).then((r) => r.json()),
    fetchImpl(NICEHASH_PUBLIC.miningAlgorithms).then((r) => r.json()),
    fetchImpl(NICEHASH_PUBLIC.simpleMultiAlgo).then((r) => r.json()),
  ]);
  return {
    mode: "rentals",
    modeLabel: MODES.rentals,
    offers: rankRentals(buy, algorithms, simple, limit),
    scannedAtMs: Date.now(),
  };
}
