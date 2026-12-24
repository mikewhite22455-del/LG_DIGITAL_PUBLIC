"use strict";

const HASHRATE_MULTIPLIERS = Object.freeze({
  "H/s": 1,
  "kH/s": 1e3,
  "MH/s": 1e6,
  "GH/s": 1e9,
  "TH/s": 1e12,
  "PH/s": 1e15,
});

/**
 * Sample baseline daily gross revenue (USD) per reference hashrate unit across algorithms.
 * Clearly labeled as SAMPLE BASELINE offline estimates — users can override with live pool hashprice.
 */
const ALGORITHM_BASELINES = Object.freeze({
  "SHA-256": { refUnit: "TH/s", usdPerRefUnitDay: 0.054, nicehashMultiplier: 0.985, coins: "BTC / BCH" },
  Scrypt: { refUnit: "GH/s", usdPerRefUnitDay: 1.55, nicehashMultiplier: 0.99, coins: "LTC + DOGE" },
  kHeavyHash: { refUnit: "TH/s", usdPerRefUnitDay: 0.42, nicehashMultiplier: 0.97, coins: "KAS" },
  KawPow: { refUnit: "MH/s", usdPerRefUnitDay: 0.0115, nicehashMultiplier: 1.02, coins: "RVN / NiceHash" },
  Etchash: { refUnit: "MH/s", usdPerRefUnitDay: 0.0085, nicehashMultiplier: 0.98, coins: "ETC" },
  Autolykos2: { refUnit: "MH/s", usdPerRefUnitDay: 0.0042, nicehashMultiplier: 0.97, coins: "ERG" },
  RandomX: { refUnit: "kH/s", usdPerRefUnitDay: 0.048, nicehashMultiplier: 1.01, coins: "XMR (CPU)" },
  Custom: { refUnit: "TH/s", usdPerRefUnitDay: 0.05, nicehashMultiplier: 0.98, coins: "Custom PoW" },
});

const RIG_PRESETS = Object.freeze([
  { id: "s21_pro", name: "Bitmain Antminer S21 Pro", category: "ASIC", algorithm: "SHA-256", hashrate: 234, unit: "TH/s", watts: 3510, hardwareCostUsd: 4200 },
  { id: "s19k_pro", name: "Bitmain Antminer S19k Pro", category: "ASIC", algorithm: "SHA-256", hashrate: 120, unit: "TH/s", watts: 2760, hardwareCostUsd: 1350 },
  { id: "m60s", name: "MicroBT WhatsMiner M60S", category: "ASIC", algorithm: "SHA-256", hashrate: 186, unit: "TH/s", watts: 3441, hardwareCostUsd: 3100 },
  { id: "antminer_l7", name: "Bitmain Antminer L7", category: "ASIC", algorithm: "Scrypt", hashrate: 9.5, unit: "GH/s", watts: 3425, hardwareCostUsd: 4900 },
  { id: "ks5_pro", name: "Bitmain Antminer KS5 Pro", category: "ASIC", algorithm: "kHeavyHash", hashrate: 21, unit: "TH/s", watts: 3150, hardwareCostUsd: 3800 },
  { id: "bitaxe_gamma", name: "Bitaxe Gamma 601 (Home)", category: "Home Solo", algorithm: "SHA-256", hashrate: 1.2, unit: "TH/s", watts: 18, hardwareCostUsd: 175 },
  { id: "rtx_4090", name: "NVIDIA RTX 4090 Rig (1x GPU)", category: "GPU", algorithm: "KawPow", hashrate: 65, unit: "MH/s", watts: 340, hardwareCostUsd: 1850 },
  { id: "rtx_4070s", name: "NVIDIA RTX 4070 Super (1x GPU)", category: "GPU", algorithm: "KawPow", hashrate: 38, unit: "MH/s", watts: 190, hardwareCostUsd: 620 },
  { id: "rx_7900xtx", name: "AMD RX 7900 XTX (1x GPU)", category: "GPU", algorithm: "Autolykos2", hashrate: 225, unit: "MH/s", watts: 250, hardwareCostUsd: 950 },
  { id: "ryzen_7950x", name: "AMD Ryzen 9 7950X (CPU)", category: "CPU", algorithm: "RandomX", hashrate: 21.5, unit: "kH/s", watts: 170, hardwareCostUsd: 550 },
]);

const TOU_POWER_PRESETS = Object.freeze([
  { id: "ontario_off", label: "Ontario Off-Peak ($0.076/kWh)", ratePerKwh: 0.076 },
  { id: "ontario_mid", label: "Ontario Mid-Peak ($0.122/kWh)", ratePerKwh: 0.122 },
  { id: "ontario_on", label: "Ontario On-Peak ($0.158/kWh)", ratePerKwh: 0.158 },
  { id: "quebec_hydro", label: "Quebec / Hydro ($0.068/kWh)", ratePerKwh: 0.068 },
  { id: "colo_hosting", label: "Colocation Hosting ($0.075/kWh)", ratePerKwh: 0.075 },
  { id: "custom", label: "Custom Power Rate", ratePerKwh: 0.1 },
]);

function resolveNiceHashReferralUrl(env = process.env) {
  const rawUrl = String(env.NICEHASH_AFFILIATE_URL || "").trim();
  if (rawUrl.startsWith("https://") && !rawUrl.includes("PLACEHOLDER")) {
    return { url: rawUrl, referralActive: true };
  }
  const rawCode = String(env.NICEHASH_REFERRAL_CODE || "").trim();
  if (rawCode && !rawCode.includes("PLACEHOLDER") && /^[a-zA-Z0-9_-]{3,40}$/.test(rawCode)) {
    return {
      url: `https://www.nicehash.com/my/register?ref=${encodeURIComponent(rawCode)}`,
      referralActive: true,
    };
  }
  return { url: "https://www.nicehash.com/", referralActive: false };
}

/**
 * Calculates economics for ANY mining rig (preset or user-defined custom rig).
 */
function calculateAnyRigEconomics(input) {
  const name = String(input.name || "Custom Rig").trim().slice(0, 80);
  const algorithm = ALGORITHM_BASELINES[input.algorithm] ? input.algorithm : "Custom";
  const baseline = ALGORITHM_BASELINES[algorithm];
  const unit = HASHRATE_MULTIPLIERS[input.unit] ? input.unit : baseline.refUnit;
  const hashrate = Math.max(0, Number(input.hashrate) || 0);
  const watts = Math.max(0, Number(input.watts) || 0);
  const rigCount = Math.max(1, Math.min(10000, Math.floor(Number(input.rigCount) || 1)));
  const electricityRate = Math.max(0, Number(input.electricityRate) || 0);
  const poolFeePct = Math.max(0, Math.min(25, Number(input.poolFeePct ?? 1.5)));
  const hardwareCostUsd = Math.max(0, Number(input.hardwareCostUsd) || 0);
  const customUsdPerRefDay = Number(input.customUsdPerRefDay);
  const usdPerRefUnitDay =
    Number.isFinite(customUsdPerRefDay) && customUsdPerRefDay > 0 ? customUsdPerRefDay : baseline.usdPerRefUnitDay;

  const totalHashrateInBase = hashrate * HASHRATE_MULTIPLIERS[unit] * rigCount;
  const normalizedRefUnits = totalHashrateInBase / HASHRATE_MULTIPLIERS[baseline.refUnit];
  const totalWatts = watts * rigCount;
  const dailyKwh = (totalWatts / 1000) * 24;
  const dailyPowerCost = dailyKwh * electricityRate;

  const grossDailyPool = normalizedRefUnits * usdPerRefUnitDay * (1 - poolFeePct / 100);
  const netDailyPool = grossDailyPool - dailyPowerCost;

  // NiceHash 2% marketplace fee + automatic BTC payout multiplier
  const grossDailyNiceHash = normalizedRefUnits * usdPerRefUnitDay * baseline.nicehashMultiplier * 0.98;
  const netDailyNiceHash = grossDailyNiceHash - dailyPowerCost;

  const efficiencyPerRefUnit = normalizedRefUnits > 0 ? totalWatts / normalizedRefUnits : 0;
  const breakevenKwh = dailyKwh > 0 ? grossDailyPool / dailyKwh : 0;
  const totalCapex = hardwareCostUsd * rigCount;
  const roiDaysPool = netDailyPool > 0 && totalCapex > 0 ? Math.ceil(totalCapex / netDailyPool) : null;

  return {
    rigName: name,
    algorithm,
    coins: baseline.coins,
    rigCount,
    totalHashrateDisplay: `${Number((hashrate * rigCount).toFixed(3))} ${unit}`,
    totalWatts,
    dailyKwh: Number(dailyKwh.toFixed(2)),
    dailyPowerCost: Number(dailyPowerCost.toFixed(2)),
    pool: {
      grossDaily: Number(grossDailyPool.toFixed(2)),
      netDaily: Number(netDailyPool.toFixed(2)),
      netMonthly: Number((netDailyPool * 30).toFixed(2)),
      netAnnual: Number((netDailyPool * 365).toFixed(2)),
      roiDays: roiDaysPool,
    },
    nicehash: {
      grossDaily: Number(grossDailyNiceHash.toFixed(2)),
      netDaily: Number(netDailyNiceHash.toFixed(2)),
      netMonthly: Number((netDailyNiceHash * 30).toFixed(2)),
      payoutAsset: "BTC (4h auto-payout)",
    },
    efficiencyDisplay: `${Number(efficiencyPerRefUnit.toFixed(2))} W/${baseline.refUnit}`,
    breakevenRatePerKwh: Number(breakevenKwh.toFixed(4)),
    profitable: netDailyPool > 0 || netDailyNiceHash > 0,
    recommendedMode: netDailyNiceHash > netDailyPool ? "NiceHash Auto-Switch (BTC)" : "Direct Pool Mining",
    provenance: "SAMPLE_BASELINE_OFFLINE_MATH",
  };
}

module.exports = {
  HASHRATE_MULTIPLIERS,
  ALGORITHM_BASELINES,
  RIG_PRESETS,
  TOU_POWER_PRESETS,
  resolveNiceHashReferralUrl,
  calculateAnyRigEconomics,
};
