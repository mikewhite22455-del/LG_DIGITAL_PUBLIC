/** Dual-mode NiceHash virtual mining package scanner (read-only). */

import { NICEHASH_PUBLIC, buildBuyerLeaderboard } from "./nicehash-public.mjs";

export const MODES = {
  rentals: "Hashpower Rentals",
  easymining: "EasyMining Packages",
};

export const EASYMINING_URLS = {
  solo: "https://api2.nicehash.com/main/api/v2/public/solo/package",
  shared: "https://api2.nicehash.com/main/api/v2/public/solo/shared/order",
};

export function rankRentals(buyInfo, algorithms, simple, limit = 10) {
  return buildBuyerLeaderboard(buyInfo, algorithms, simple, limit).map(row => ({
    mode: "rentals", title: row.title, algorithm: row.algorithm, rank: row.rank,
    detail: `Minimum bid ${row.minPrice} BTC/${row.unit}/day`,
    costBtc: null, marketPrice: row.marketPrice, unit: row.unit,
    expectedRevenueBtc: null, expectedEdgePct: null, profitScore: null, worthIt: false,
    disclaimer: "Quote only. Pool revenue and all-in rental costs are unverified.",
  }));
}

function positive(value) {
  if (typeof value !== "string" && typeof value !== "number") return null;
  const n = Number(value);
  return Number.isFinite(n) && n > 0 ? n : null;
}

// A team ticket needs the participant's verified share, not a whole block reward.
export function rankEasyMining(soloList, _sharedList, limit = 10) {
  const solo = Array.isArray(soloList) ? soloList : soloList?.list;
  if (!Array.isArray(solo)) throw new Error("Invalid solo package feed");
  const scored = [];
  for (const row of solo) {
    const ca = row?.currencyAlgo;
    if (row?.available !== true || row.status !== "A" || ca?.currency !== "BTC" ||
        typeof ca.miningAlgorithm !== "string" || !ca.miningAlgorithm.trim()) continue;
    const price = positive(row.price);
    const denom = positive(row.probability);
    const reward = positive(ca.blockRewardWithNhFee);
    const seconds = positive(row.duration);
    if (!price || !reward || denom < 1 || !Number.isSafeInteger(seconds)) continue;
    const expected = reward / denom;
    const edge = (expected / price - 1) * 100;
    if (!Number.isFinite(edge)) continue;
    scored.push({
      mode: "easymining", title: `${row.name || "Solo"} · BTC`, algorithm: ca.miningAlgorithm,
      detail: `1 in ${denom} · ${seconds / 3600}h · fee-adjusted reward ${reward} BTC`,
      costBtc: price, expectedRevenueBtc: expected, expectedEdgePct: edge,
      profitScore: edge, worthIt: false, disclaimer: "Estimated solo expected value. Actual payouts vary.",
    });
  }
  return rankTop(scored, limit);
}

export function rankTop(items, limit = 10) {
  return items.filter(x => Number.isFinite(x.profitScore))
    .sort((a,b) => b.profitScore - a.profitScore)
    .slice(0, Math.max(0, limit)).map((row, i) => ({...row, rank: i + 1}));
}

export async function scanVirtualPackages(mode = "rentals", { fetchImpl = fetch, limit = 10 } = {}) {
  const scannedAtMs = Date.now();
  const basis = "quotes-and-solo-ev";
  if (mode === "easymining") {
    const response = await fetchImpl(EASYMINING_URLS.solo);
    if (!response.ok) throw new Error(`solo HTTP ${response.status}`);
    return { mode, modeLabel: MODES.easymining, basis, scannedAtMs,
      offers: rankEasyMining(await response.json(), null, limit) };
  }
  if (mode !== "rentals") throw new Error("Unknown package mode");
  const getRentalFeed = async (url) => {
    const response = await fetchImpl(url);
    if (!response.ok) throw new Error(`Rental feed HTTP ${response.status}`);
    const data = await response.json();
    if (!Array.isArray(data?.miningAlgorithms)) throw new Error("Invalid rental feed");
    return data;
  };
  const [buy, algorithms, simple] = await Promise.all([
    getRentalFeed(NICEHASH_PUBLIC.buyInfo),
    getRentalFeed(NICEHASH_PUBLIC.miningAlgorithms),
    getRentalFeed(NICEHASH_PUBLIC.simpleMultiAlgo),
  ]);
  return {
    mode: "rentals",
    modeLabel: MODES.rentals,
    offers: rankRentals(buy, algorithms, simple, limit),
    scannedAtMs, basis,
  };
}
