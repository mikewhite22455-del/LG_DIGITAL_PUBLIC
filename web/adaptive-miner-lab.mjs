/** Adaptive Miner strategy lab + TOU electricity + authorized NiceHash checkout quotes (Issue #18). */

export const BUYER_FEE_RATE = 0.03;
export const ORDER_CREATE_FEE_BTC = 0.00001;
/** Authorized external checkout to NiceHash (caps + audit). No private order API posts. */
export const LIVE_PURCHASES_ENABLED = true;
export const DEFAULT_DAILY_SPEND_CAP_USD = 250;
export const QUOTE_TTL_MS = 5 * 60_000;
export const NICEHASH_MARKETPLACE_URL = "https://www.nicehash.com/my/marketplace";
export const NICEHASH_EASYMINING_URL = "https://www.nicehash.com/my/easymining";

export const DEFAULT_TOU_WEEKDAY = [
  { name: "off_peak", startHourInclusive: 19, endHourExclusive: 24, rateUsdPerKwh: 0.087 },
  { name: "off_peak_am", startHourInclusive: 0, endHourExclusive: 7, rateUsdPerKwh: 0.087 },
  { name: "mid_peak", startHourInclusive: 7, endHourExclusive: 11, rateUsdPerKwh: 0.122 },
  { name: "on_peak", startHourInclusive: 11, endHourExclusive: 17, rateUsdPerKwh: 0.182 },
  { name: "mid_peak_eve", startHourInclusive: 17, endHourExclusive: 19, rateUsdPerKwh: 0.122 },
];

export function hoursInWindow(window) {
  const start = Math.min(24, Math.max(0, Number(window.startHourInclusive) || 0));
  const end = Math.min(24, Math.max(0, Number(window.endHourExclusive) || 0));
  return end >= start ? end - start : 0;
}

export function estimateTouDailyCost(powerWatts, windows = DEFAULT_TOU_WEEKDAY, hoursOnline = 24) {
  const watts = Number(powerWatts);
  const hours = Number(hoursOnline);
  if (!Number.isFinite(watts) || watts < 0) return null;
  if (!Number.isFinite(hours) || hours <= 0 || hours > 24) return null;
  if (!Array.isArray(windows) || windows.length === 0) return null;

  const totalWindowHours = windows.reduce((sum, w) => sum + hoursInWindow(w), 0);
  if (totalWindowHours <= 0) return null;
  const scale = hours / 24;
  const kw = watts / 1000;
  let energy = 0;
  let cost = 0;
  const hoursByWindow = {};

  for (const window of windows) {
    const rate = Number(window.rateUsdPerKwh);
    if (!Number.isFinite(rate) || rate < 0) return null;
    const effectiveHrs =
      totalWindowHours >= 23.5 && totalWindowHours <= 24.5
        ? hoursInWindow(window) * scale
        : hoursInWindow(window) * scale * Math.min(1, 24 / totalWindowHours);
    const kwh = kw * effectiveHrs;
    energy += kwh;
    cost += kwh * rate;
    hoursByWindow[window.name] = (hoursByWindow[window.name] || 0) + effectiveHrs;
  }
  if (!Number.isFinite(energy) || !Number.isFinite(cost) || energy <= 0) return null;
  return {
    energyKwh: energy,
    costUsd: cost,
    blendedRateUsdPerKwh: cost / energy,
    hoursByWindow,
  };
}

export function classifyProvenance(fetchedAtMs, nowMs = Date.now(), ttlMs = 120_000, isActual = false) {
  if (!fetchedAtMs || fetchedAtMs <= 0) {
    return { quality: "ESTIMATE", label: "ESTIMATE", note: "No fetch timestamp — treat as estimate", fetchedAtMs: 0 };
  }
  if (nowMs - fetchedAtMs > ttlMs) {
    return { quality: "STALE", label: "STALE", note: "Quote expired — refresh required", fetchedAtMs };
  }
  return isActual
    ? { quality: "ACTUAL", label: "ACTUAL", note: "Recorded payout or live worker", fetchedAtMs }
    : { quality: "ESTIMATE", label: "ESTIMATE", note: "Public market estimate", fetchedAtMs };
}

export function scorePhysical(physical, windows = DEFAULT_TOU_WEEKDAY, nowMs = Date.now()) {
  const tou = estimateTouDailyCost(physical.powerWatts, windows);
  if (!tou) return null;
  const gross = Number(physical.grossRevenueUsdPerDay);
  const feePct = Number(physical.poolFeePercent ?? 2);
  const other = Number(physical.otherDailyCostsUsd ?? 0);
  if (![gross, feePct, other].every((v) => Number.isFinite(v) && v >= 0) || feePct > 100) return null;
  const fee = gross * (feePct / 100);
  const cost = tou.costUsd + fee + other;
  const net = gross - cost;
  return {
    kind: "RUN_OWNED_HARDWARE",
    title: physical.name || physical.profileId || "Owned hardware",
    dailyNetUsd: net,
    dailyGrossUsd: gross,
    dailyCostUsd: cost,
    edgePct: cost > 0 ? (net / cost) * 100 : 0,
    provenance: classifyProvenance(nowMs, nowMs, 120_000, false),
    notes: `${physical.algorithm || "?"} · ${physical.hashrate || "?"} ${physical.hashrateUnit || ""} · ${Math.round(physical.powerWatts || 0)}W`,
  };
}

export function scoreRental(rental, btcUsd, nowMs = Date.now(), quoteFetchedAtMs = nowMs) {
  const units = Number(rental.units);
  const market = Number(rental.marketPriceBtcPerUnitDay);
  const pool = Number(rental.poolRevenueBtcPerUnitDay);
  const hours = Math.min(24 * 10, Math.max(0.25, Number(rental.durationHours ?? 24)));
  const safeBtc = Number.isFinite(btcUsd) && btcUsd > 1000 ? btcUsd : 95000;
  if (!Number.isFinite(units) || units <= 0 || !Number.isFinite(market) || market < 0 || !Number.isFinite(pool)) {
    return null;
  }
  const dayFraction = hours / 24;
  const spendBtc = market * units * dayFraction;
  const feeBtc = spendBtc * BUYER_FEE_RATE;
  const totalCostBtc = spendBtc + feeBtc + ORDER_CREATE_FEE_BTC;
  const revenueBtc = pool * units * dayFraction;
  const netBtc = revenueBtc - totalCostBtc;
  const edge = market > 0 ? ((pool - market) / market) * 100 : 0;
  return {
    kind: rental.isEasyMining ? "EASYMINING_PACKAGE" : "RENT_HASHPOWER",
    title: rental.label || (rental.isEasyMining ? "EasyMining package" : "Hashpower rental"),
    dailyNetUsd: netBtc * safeBtc,
    dailyGrossUsd: revenueBtc * safeBtc,
    dailyCostUsd: totalCostBtc * safeBtc,
    edgePct: edge,
    provenance: classifyProvenance(quoteFetchedAtMs, nowMs),
    notes: `${rental.algorithm || "?"} · ${units} ${rental.unitLabel || "units"} · ${hours.toFixed(1)}h · fees included`,
  };
}

export function comparePhysicalVsRental({ physical, rental, btcUsd, windows = DEFAULT_TOU_WEEKDAY, nowMs = Date.now(), quoteFetchedAtMs = nowMs }) {
  const physicalSide = scorePhysical(physical, windows, nowMs);
  const rentalSide = scoreRental(rental, btcUsd, nowMs, quoteFetchedAtMs);
  const ranked = [physicalSide, rentalSide].filter(Boolean).sort((a, b) => b.dailyNetUsd - a.dailyNetUsd);
  const delta = (physicalSide?.dailyNetUsd || 0) - (rentalSide?.dailyNetUsd || 0);
  let hybrid = null;
  if (physicalSide && rentalSide) {
    const preferPhysical = physicalSide.dailyNetUsd >= rentalSide.dailyNetUsd;
    hybrid = {
      kind: "HYBRID_ADVISORY",
      title: "Hybrid advisory",
      dailyNetUsd: Math.max(physicalSide.dailyNetUsd, rentalSide.dailyNetUsd),
      dailyGrossUsd: Math.max(physicalSide.dailyGrossUsd, rentalSide.dailyGrossUsd),
      dailyCostUsd: preferPhysical ? physicalSide.dailyCostUsd : rentalSide.dailyCostUsd,
      edgePct: Math.abs(delta) < 0.01 ? 0 : (delta / Math.max(Math.abs(rentalSide.dailyNetUsd), 0.01)) * 100,
      provenance: classifyProvenance(nowMs, nowMs, 120_000, false),
      notes: preferPhysical
        ? "Prefer owned hardware on this TOU schedule; rent only for burst capacity."
        : "Rental / EasyMining estimate beats owned hardware today — still advisory only.",
    };
  }
  const all = [...ranked, ...(hybrid ? [hybrid] : [])].sort((a, b) => b.dailyNetUsd - a.dailyNetUsd);
  return {
    ranked: all,
    recommended: all[0] || null,
    physicalVsRentalDeltaUsd: delta,
    advisoryOnly: true,
    livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
    disclaimer:
      "Advisory estimates only. Adaptive Miner authorizes checkout via official NiceHash links after quote + spend-cap checks — LG never calls NiceHash private order, pool-switch, or withdrawal APIs.",
  };
}

const quoteStore = new Map();
const spentToday = new Map();
const auditLog = [];

export function resetQuoteStoreForTests() {
  quoteStore.clear();
  spentToday.clear();
  auditLog.length = 0;
}

export function getAuditLog() {
  return [...auditLog];
}

export function spentTodayUsd(accountId) {
  return spentToday.get(String(accountId || "").trim()) || 0;
}

function audit(accountId, quoteId, action, detail, nowMs) {
  auditLog.push({ atMs: nowMs, accountId, quoteId, action, detail });
  if (auditLog.length > 500) auditLog.shift();
}

function marketplaceUrlForAlgo(algorithm) {
  const slug = String(algorithm || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "");
  return slug ? `https://www.nicehash.com/marketplace/${slug}` : NICEHASH_MARKETPLACE_URL;
}

function quoteKey(accountId, idempotencyKey) {
  return JSON.stringify([accountId, idempotencyKey]);
}

export function createMiningOrderQuote(request, nowMs = Date.now(), dailySpendCapUsd = DEFAULT_DAILY_SPEND_CAP_USD) {
  const accountId = String(request?.accountId || "").trim();
  const idempotencyKey = String(request?.idempotencyKey || "").trim();
  const algorithm = String(request?.algorithm || "").trim();
  const spendUsd = Number(request?.spendUsd);
  const packageOrMarketId = String(request?.packageOrMarketId || "marketplace").trim();
  const currency = String(request?.currency || "USD").trim().toUpperCase() || "USD";

  if (!accountId || !idempotencyKey || !algorithm || !Number.isFinite(spendUsd) || spendUsd <= 0) {
    const rejected = {
      quoteId: `mq_reject_${nowMs}`,
      accountId,
      algorithm,
      packageOrMarketId,
      spendUsd,
      currency,
      idempotencyKey,
      status: "REJECTED_INVALID",
      createdAtMs: nowMs,
      expiresAtMs: nowMs,
      message: "Invalid quote request",
      officialBuyUrl: NICEHASH_MARKETPLACE_URL,
      livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
    };
    audit(accountId, rejected.quoteId, "REJECTED_INVALID", rejected.message, nowMs);
    return rejected;
  }

  for (const [storedKey, quote] of quoteStore) {
    if (quote.expiresAtMs <= nowMs && quote.status !== "CHECKOUT_READY") quoteStore.delete(storedKey);
  }

  const key = quoteKey(accountId, idempotencyKey);
  const existing = quoteStore.get(key);
  if (existing) {
    if (
      existing.algorithm !== algorithm ||
      existing.packageOrMarketId !== packageOrMarketId ||
      existing.spendUsd !== spendUsd ||
      existing.currency !== currency
    ) {
      return {
        status: "REJECTED_INVALID",
        message: "Quote inputs changed",
        livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
      };
    }
    audit(accountId, existing.quoteId, "DUPLICATE_IDEMPOTENCY", "Returned existing quote", nowMs);
    return { ...existing, status: "DUPLICATE_IDEMPOTENCY", livePurchasesEnabled: LIVE_PURCHASES_ENABLED };
  }

  const spent = spentToday.get(accountId) || 0;
  if (spent + spendUsd > dailySpendCapUsd) {
    const capped = {
      quoteId: `mq_reject_${nowMs}`,
      accountId,
      algorithm,
      packageOrMarketId,
      spendUsd,
      currency,
      idempotencyKey,
      status: "REJECTED_CAP",
      createdAtMs: nowMs,
      expiresAtMs: nowMs,
      message: `Spend cap exceeded (cap $${dailySpendCapUsd} / day)`,
      officialBuyUrl: NICEHASH_MARKETPLACE_URL,
      livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
    };
    audit(accountId, capped.quoteId, "REJECTED_CAP", capped.message, nowMs);
    return capped;
  }

  const officialBuyUrl = /easy/i.test(packageOrMarketId)
    ? NICEHASH_EASYMINING_URL
    : marketplaceUrlForAlgo(algorithm);

  const quote = {
    quoteId: `mq_${Math.random().toString(16).slice(2)}${nowMs.toString(16)}`.slice(0, 20),
    accountId,
    algorithm,
    packageOrMarketId,
    spendUsd,
    currency,
    idempotencyKey,
    status: "QUOTED",
    createdAtMs: nowMs,
    expiresAtMs: nowMs + QUOTE_TTL_MS,
    message: LIVE_PURCHASES_ENABLED
      ? "Quote reserved. Execute to open authorized NiceHash checkout (spend caps apply)."
      : "Quote reserved. Live purchases disabled — open NiceHash officially to buy.",
    officialBuyUrl,
    livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
    dailySpendCapUsd,
  };
  quoteStore.set(key, quote);
  audit(accountId, quote.quoteId, "QUOTED", `spend=${spendUsd} ${currency}`, nowMs);
  return quote;
}

export function executeMiningOrderQuote(quoteId, accountId, nowMs = Date.now(), dailySpendCapUsd = DEFAULT_DAILY_SPEND_CAP_USD) {
  const account = String(accountId || "").trim();

  for (const [storedKey, quote] of quoteStore) {
    if (quote.expiresAtMs <= nowMs && quote.status !== "CHECKOUT_READY") quoteStore.delete(storedKey);
  }

  let found = null;
  for (const q of quoteStore.values()) {
    if (q.quoteId === quoteId && q.accountId === account) {
      found = q;
      break;
    }
  }
  if (!found) {
    return {
      quoteId,
      accountId: account,
      status: "REJECTED_INVALID",
      message: "Unknown quote",
      officialBuyUrl: NICEHASH_MARKETPLACE_URL,
      livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
    };
  }
  if (found.status === "CHECKOUT_READY") {
    audit(account, quoteId, "DUPLICATE_EXECUTE", "Idempotent checkout replay", nowMs);
    return { ...found, livePurchasesEnabled: LIVE_PURCHASES_ENABLED };
  }
  if (!LIVE_PURCHASES_ENABLED) {
    const disabled = {
      ...found,
      status: "EXECUTE_DISABLED",
      message:
        "Live hashpower purchases disabled pending business approval. Use official NiceHash links.",
      livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
    };
    audit(account, quoteId, "EXECUTE_DISABLED", disabled.message, nowMs);
    return disabled;
  }
  if (nowMs >= found.expiresAtMs) {
    const expired = {
      ...found,
      status: "REJECTED_EXPIRED",
      message: "Quote expired — create a fresh quote before checkout",
      livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
    };
    quoteStore.set(quoteKey(found.accountId, found.idempotencyKey), expired);
    audit(account, quoteId, "REJECTED_EXPIRED", expired.message, nowMs);
    return expired;
  }
  const spent = spentToday.get(account) || 0;
  if (spent + found.spendUsd > dailySpendCapUsd) {
    const capped = {
      ...found,
      status: "REJECTED_CAP",
      message: `Spend cap exceeded (cap $${dailySpendCapUsd} / day)`,
      livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
    };
    audit(account, quoteId, "REJECTED_CAP", capped.message, nowMs);
    return capped;
  }
  spentToday.set(account, spent + found.spendUsd);
  const ready = {
    ...found,
    status: "CHECKOUT_READY",
    message:
      "Checkout authorized. Complete purchase on official NiceHash — LG does not place private API orders.",
    livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
  };
  quoteStore.set(quoteKey(found.accountId, found.idempotencyKey), ready);
  audit(account, quoteId, "CHECKOUT_READY", `spend=${found.spendUsd} ${found.currency} url=${ready.officialBuyUrl}`, nowMs);
  return ready;
}
