/**
 * Educational NiceHash seller paying vs ViaBTC public pool unit-output compare.
 * Sources:
 * - https://api2.nicehash.com/main/api/v2/public/simplemultialgo/info/
 * - https://www.viabtc.com/res/pool/state/new
 * Does not place orders, switch pools, or require private credentials.
 */

import { NICEHASH_PUBLIC } from "./nicehash-public.mjs";
import { CAD_FX_RATE } from "./store.mjs";

export const VIABTC_POOL_STATE_URL = "https://www.viabtc.com/res/pool/state/new";
export const DEFAULT_NH_MINER_FEE = 0.02;
export const DEFAULT_VIABTC_PPS_FEE = 0.04;

export const HARDWARE_PROFILES = [
  {
    id: "antminer-z15-pro",
    name: "Antminer Z15 Pro",
    class: "ASIC",
    niceHashAlgorithm: "EQUIHASH",
    viaBtcCoin: "ZEC",
    hashrateValue: 840,
    hashrateUnit: "kSol/s",
    wattage: 2780,
  },
  {
    id: "antminer-s21-pro",
    name: "Antminer S21 Pro",
    class: "ASIC",
    niceHashAlgorithm: "SHA256",
    viaBtcCoin: "BTC",
    hashrateValue: 234,
    hashrateUnit: "TH/s",
    wattage: 3510,
  },
  {
    id: "antminer-l9",
    name: "Antminer L9",
    class: "ASIC",
    niceHashAlgorithm: "SCRYPT",
    viaBtcCoin: "LTC",
    hashrateValue: 16,
    hashrateUnit: "GH/s",
    wattage: 3360,
  },
  {
    id: "gpu-rtx-4090",
    name: "RTX 4090",
    class: "GPU",
    niceHashAlgorithm: "KAWPOW",
    viaBtcCoin: null,
    hashrateValue: 46,
    hashrateUnit: "MH/s",
    wattage: 320,
  },
  {
    id: "cpu-ryzen-9-7950x",
    name: "Ryzen 9 7950X",
    class: "CPU",
    niceHashAlgorithm: "RANDOMX",
    viaBtcCoin: null,
    hashrateValue: 16.5,
    hashrateUnit: "KH/s",
    wattage: 170,
  },
];

export function normalizeUnit(unit) {
  return String(unit || "")
    .trim()
    .toUpperCase()
    .replace(/\s+/g, "")
    .replace(/\/S$/, "");
}

export function hashrateToNativeUnits(value, unit) {
  const v = Number(value);
  if (!Number.isFinite(v) || v <= 0) return 0;
  switch (normalizeUnit(unit)) {
    case "H":
      return v;
    case "KH":
      return v * 1e3;
    case "MH":
      return v * 1e6;
    case "GH":
      return v * 1e9;
    case "TH":
      return v * 1e12;
    case "PH":
      return v * 1e15;
    case "SOL":
      return v;
    case "KSOL":
      return v * 1e3;
    default:
      return v;
  }
}

export function hashrateInPoolUnit(value, deviceUnit, poolUnit) {
  const native = hashrateToNativeUnits(value, deviceUnit);
  if (native <= 0) return 0;
  switch (normalizeUnit(poolUnit)) {
    case "H":
      return native;
    case "KH":
      return native / 1e3;
    case "MH":
      return native / 1e6;
    case "GH":
      return native / 1e9;
    case "TH":
      return native / 1e12;
    case "PH":
      return native / 1e15;
    case "SOL":
      return native;
    case "KSOL":
      return native / 1e3;
    default:
      return native;
  }
}

export function powerCostUsdPerDay(wattage, kwhRateUsd = 0.1) {
  const w = Math.max(0, Number(wattage) || 0);
  const rate = Number.isFinite(kwhRateUsd) && kwhRateUsd >= 0 ? kwhRateUsd : 0.1;
  return (w / 1000) * 24 * rate;
}

export function sideEstimate({
  venue,
  grossBtc,
  feeRate,
  powerUsd,
  btcUsd,
  usdToCad = CAD_FX_RATE,
  detail = "",
}) {
  const safeGross = Number.isFinite(grossBtc) && grossBtc > 0 ? grossBtc : 0;
  const fee = safeGross * Math.min(Math.max(feeRate || 0, 0), 0.5);
  const netBtc = safeGross - fee;
  const px = Number.isFinite(btcUsd) && btcUsd > 0 ? btcUsd : 1;
  const fx = Number.isFinite(usdToCad) && usdToCad > 0 ? usdToCad : CAD_FX_RATE;
  const netUsd = netBtc * px - powerUsd;
  return {
    venue,
    grossBtcPerDay: safeGross,
    feeRate,
    feeBtcPerDay: fee,
    netBtcPerDay: netBtc,
    powerCostUsdPerDay: powerUsd,
    netUsdPerDay: netUsd,
    netCadPerDay: netUsd * fx,
    detail,
  };
}

export function compareProfile({
  profile,
  niceHashPaying,
  viaBtcQuote,
  btcUsd,
  kwhRateUsd = 0.1,
  usdToCad = CAD_FX_RATE,
  niceHashFeeRate = DEFAULT_NH_MINER_FEE,
  viaBtcFeeRate = DEFAULT_VIABTC_PPS_FEE,
}) {
  const powerUsd = powerCostUsdPerDay(profile.wattage, kwhRateUsd);
  const nhGross =
    Number.isFinite(niceHashPaying) && niceHashPaying > 0
      ? (niceHashPaying * hashrateToNativeUnits(profile.hashrateValue, profile.hashrateUnit)) / 1e8
      : 0;
  const niceHash = Number.isFinite(niceHashPaying) && niceHashPaying > 0 ? sideEstimate({
    venue: "NiceHash",
    grossBtc: nhGross,
    feeRate: niceHashFeeRate,
    powerUsd,
    btcUsd,
    usdToCad,
    detail: `paying=${niceHashPaying}`,
  }) : null;

  let viaBtc = null;
  if (Number(viaBtcQuote?.unit_output_currency ?? viaBtcQuote?.unitOutputUsd) > 0 && profile.viaBtcCoin) {
    const units = hashrateInPoolUnit(
      profile.hashrateValue,
      profile.hashrateUnit,
      viaBtcQuote.hash_unit || viaBtcQuote.hashUnit || "TH/s",
    );
    const unitUsd = Number(viaBtcQuote.unit_output_currency ?? viaBtcQuote.unitOutputUsd) || 0;
    const grossUsd = unitUsd * units;
    const grossBtc = btcUsd > 0 ? grossUsd / btcUsd : 0;
    viaBtc = sideEstimate({
      venue: "ViaBTC",
      grossBtc,
      feeRate: viaBtcFeeRate,
      powerUsd,
      btcUsd,
      usdToCad,
      detail: `${profile.viaBtcCoin} unit_output_currency × ${units}`,
    });
  }

  const better =
    !niceHash
      ? null
      : !viaBtc
      ? (profile.viaBtcCoin ? null : "NiceHash")
      : niceHash.netUsdPerDay > viaBtc.netUsdPerDay
        ? "NiceHash"
        : viaBtc.netUsdPerDay > niceHash.netUsdPerDay
          ? "ViaBTC"
          : null;

  return {
    profile,
    niceHash,
    viaBtc,
    betterVenue: better,
    netDeltaUsdPerDay: viaBtc && niceHash
      ? Math.abs(niceHash.netUsdPerDay - viaBtc.netUsdPerDay)
      : 0,
    kwhRateUsd,
    btcUsd,
    usdToCad,
  };
}

export async function fetchJson(url, fetchImpl = fetch) {
  const res = await fetchImpl(url, {
    headers: { Accept: "application/json", "User-Agent": "LG-Digital-PoolCompare/1.0" },
  });
  if (!res.ok) throw new Error(`HTTP ${res.status} for ${url}`);
  return res.json();
}

export async function scanPoolProfitCompare({
  profileId = "antminer-s21-pro",
  kwhRateUsd = 0.1,
  btcUsd = 90000,
  usdToCad = CAD_FX_RATE,
  fetchImpl = fetch,
} = {}) {
  const profile = HARDWARE_PROFILES.find((p) => p.id === profileId) || HARDWARE_PROFILES[1];
  const [niceHashResponse, viaBtcResponse] = await Promise.allSettled([
    fetchJson(NICEHASH_PUBLIC.simpleMultiAlgo, fetchImpl),
    profile.viaBtcCoin ? fetchJson(VIABTC_POOL_STATE_URL, fetchImpl) : null,
  ]);
  const simple = niceHashResponse.status === "fulfilled" ? niceHashResponse.value : null;
  const viaState = viaBtcResponse.status === "fulfilled" ? viaBtcResponse.value : null;
  if (!simple && !viaState) throw new Error("No provider responded");

  const payingRow = (simple?.miningAlgorithms || []).find(
    (r) => String(r.algorithm).toUpperCase() === profile.niceHashAlgorithm,
  );
  const viaRow = profile.viaBtcCoin
    ? (viaState?.data || []).find((r) => String(r.coin).toUpperCase() === profile.viaBtcCoin)
    : null;
  return {
    ...compareProfile({
      profile,
      niceHashPaying: payingRow ? Number(payingRow.paying) : null,
      viaBtcQuote: viaRow,
      btcUsd,
      kwhRateUsd,
      usdToCad,
    }),
    observedAt: new Date().toISOString(),
  };
}
