/**
 * Live Biggest-Pools-First Payout Movers, ViaBTC Live Multi-Coin Hub,
 * 2Miners Altcoin Pool & Wallet API, and 47-Rig ASIC Leaderboard
 * Mirrors LG Digital Android v2.5.4 (read-only public REST APIs, zero credentials).
 */

import { NICEHASH_PUBLIC } from "./nicehash-public.mjs";
import { VIABTC_POOL_STATE_URL } from "./pool-profit-compare.mjs";
import { CAD_FX_RATE } from "./store.mjs";

export const BIGGEST_POOLS_RANKING = [
  { id: "foundry-usa", rank: 1, name: "Foundry USA", sharePct: 30.4, tier: 1, feeLabel: "0–1% FPPS", coins: "BTC", payoutStyle: "FPPS Institutional", url: "https://foundrydigital.com/" },
  { id: "antpool", rank: 2, name: "AntPool", sharePct: 23.1, tier: 1, feeLabel: "2.5–4% FPPS", coins: "BTC · LTC/DOGE · KAS · ETC · ZEC", payoutStyle: "FPPS / PPLNS", url: "https://www.antpool.com/" },
  { id: "viabtc", rank: 3, name: "ViaBTC", sharePct: 13.4, tier: 1, feeLabel: "2% PPLNS · 4% PPS+", coins: "BTC · LTC+DOGE · KAS · BCH · ETC · ZEC · CKB", payoutStyle: "PPS+ · PPLNS · Hourly Auto-Convert", url: "https://www.viabtc.com/", liveApi: true },
  { id: "f2pool", rank: 4, name: "F2Pool", sharePct: 11.2, tier: 1, feeLabel: "2.5–4% PPS+", coins: "BTC · LTC/DOGE · KAS · ETC · CKB · ZEC", payoutStyle: "PPS+ Daily", url: "https://www.f2pool.com/" },
  { id: "nicehash", rank: 5, name: "NiceHash", sharePct: 6.8, tier: 1, feeLabel: "2% Seller · 3% Buyer", coins: "25+ Algos · Paid in BTC", payoutStyle: "Real-Time Marketplace", url: "https://www.nicehash.com/marketplace", liveApi: true },
  { id: "spiderpool", rank: 6, name: "SpiderPool", sharePct: 4.9, tier: 2, feeLabel: "2% FPPS", coins: "BTC · BCH · LTC/DOGE", payoutStyle: "FPPS", url: "https://www.spiderpool.com/" },
  { id: "luxor", rank: 7, name: "Luxor Mining", sharePct: 3.6, tier: 2, feeLabel: "2.5% FPPS", coins: "BTC · LTC/DOGE · ZEC · DASH", payoutStyle: "FPPS + Hashprice", url: "https://luxor.tech/" },
  { id: "braiins", rank: 8, name: "Braiins Pool", sharePct: 2.8, tier: 2, feeLabel: "2% FPPS (0% w/ BOS+)", coins: "BTC (Stratum V2)", payoutStyle: "FPPS", url: "https://braiins.com/pool" },
  { id: "2miners", rank: 9, name: "2Miners", sharePct: 1.9, tier: 2, feeLabel: "1% PPLNS · 1.5% SOLO", coins: "ZEC · KAS · ETC · RVN · ERG · FLUX · CKB", payoutStyle: "PPLNS / SOLO + BTC Payouts", url: "https://2miners.com/", liveApi: true },
];

export const POOL_TIER_PRIORITY = {
  "Foundry USA": 1,
  "AntPool": 2,
  "ViaBTC": 3,
  "F2Pool": 4,
  "NiceHash": 5,
  "SpiderPool": 6,
  "Luxor": 7,
  "Braiins Pool": 8,
  "2Miners": 9,
  "K1Pool": 10,
};

export const VIABTC_FALLBACK_COINS = [
  { coin: "BTC", name: "Bitcoin", algorithm: "SHA256", hashUnit: "TH/s", stratum: "stratum+tcp://btc.viabtc.io:3333", feeText: "2% PPLNS / 4% PPS+", unitUsd: 0.0565, poolHashText: "102.4 EH/s", workers: 385000, url: "https://www.viabtc.com/pool/btc" },
  { coin: "LTC", name: "Litecoin + DOGE Merged", algorithm: "Scrypt", hashUnit: "GH/s", stratum: "stratum+tcp://ltc.viabtc.io:3333", feeText: "2% PPLNS / 4% PPS+ (Free DOGE)", unitUsd: 1.54, poolHashText: "445.0 TH/s", workers: 142000, url: "https://www.viabtc.com/pool/ltc" },
  { coin: "KAS", name: "Kaspa", algorithm: "kHeavyHash", hashUnit: "TH/s", stratum: "stratum+tcp://kas.viabtc.io:3333", feeText: "2% PPLNS / 4% PPS+", unitUsd: 0.36, poolHashText: "118.5 PH/s", workers: 49000, url: "https://www.viabtc.com/pool/kas" },
  { coin: "BCH", name: "Bitcoin Cash", algorithm: "SHA256", hashUnit: "TH/s", stratum: "stratum+tcp://bch.viabtc.io:3333", feeText: "2% PPLNS / 4% PPS+", unitUsd: 0.057, poolHashText: "1.95 EH/s", workers: 24500, url: "https://www.viabtc.com/pool/bch" },
  { coin: "ETC", name: "Ethereum Classic", algorithm: "Etchash", hashUnit: "GH/s", stratum: "stratum+tcp://etc.viabtc.io:3333", feeText: "2% PPLNS / 4% PPS+", unitUsd: 1.22, poolHashText: "48.2 TH/s", workers: 31200, url: "https://www.viabtc.com/pool/etc" },
  { coin: "ZEC", name: "Zcash", algorithm: "Equihash", hashUnit: "kSol/s", stratum: "stratum+tcp://zec.viabtc.io:3333", feeText: "2% PPLNS / 4% PPS+", unitUsd: 0.0142, poolHashText: "3.15 GSol/s", workers: 18400, url: "https://www.viabtc.com/pool/zec" },
  { coin: "CKB", name: "Nervos CKB", algorithm: "Eaglesong", hashUnit: "TH/s", stratum: "stratum+tcp://ckb.viabtc.io:3333", feeText: "2% PPLNS / 4% PPS+", unitUsd: 0.148, poolHashText: "92.4 PH/s", workers: 12100, url: "https://www.viabtc.com/pool/ckb" },
  { coin: "DASH", name: "Dash", algorithm: "X11", hashUnit: "TH/s", stratum: "stratum+tcp://dash.viabtc.io:3333", feeText: "2% PPLNS / 4% PPS+", unitUsd: 1.95, poolHashText: "1.62 PH/s", workers: 7900, url: "https://www.viabtc.com/pool/dash" },
];

export const TWOMINERS_COINS = [
  { id: "zec", ticker: "ZEC", name: "Zcash", algorithm: "Equihash", unit: "kSol/s", unitDivisor: 1e3, host: "zec.2miners.com", poolUrl: "https://zec.2miners.com/", blockReward: 1.25 },
  { id: "kas", ticker: "KAS", name: "Kaspa", algorithm: "kHeavyHash", unit: "TH/s", unitDivisor: 1e12, host: "kas.2miners.com", poolUrl: "https://kas.2miners.com/", blockReward: 78.0 },
  { id: "etc", ticker: "ETC", name: "Ethereum Classic", algorithm: "Etchash", unit: "GH/s", unitDivisor: 1e9, host: "etc.2miners.com", poolUrl: "https://etc.2miners.com/", blockReward: 2.048 },
  { id: "rvn", ticker: "RVN", name: "Ravencoin", algorithm: "KawPow", unit: "MH/s", unitDivisor: 1e6, host: "rvn.2miners.com", poolUrl: "https://rvn.2miners.com/", blockReward: 2500 },
  { id: "erg", ticker: "ERG", name: "Ergo", algorithm: "Autolykos2", unit: "GH/s", unitDivisor: 1e9, host: "erg.2miners.com", poolUrl: "https://erg.2miners.com/", blockReward: 21.0 },
  { id: "flux", ticker: "FLUX", name: "Flux", algorithm: "ZelHash", unit: "Sol/s", unitDivisor: 1, host: "flux.2miners.com", poolUrl: "https://flux.2miners.com/", blockReward: 37.5 },
  { id: "ckb", ticker: "CKB", name: "Nervos CKB", algorithm: "Eaglesong", unit: "TH/s", unitDivisor: 1e12, host: "ckb.2miners.com", poolUrl: "https://ckb.2miners.com/", blockReward: 740 },
];

export const ASIC_CATALOG = [
  // SHA-256 (Bitcoin)
  { id: "s21-xp-hyd", model: "Antminer S21 XP Hyd", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 473, unit: "TH/s", watts: 5676, priceUsd: 11200, cooling: "Hydro" },
  { id: "s21e-xp-hyd", model: "Antminer S21e XP Hyd 3U", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 860, unit: "TH/s", watts: 11180, priceUsd: 19800, cooling: "Hydro" },
  { id: "s21-xp", model: "Antminer S21 XP", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 270, unit: "TH/s", watts: 3645, priceUsd: 6450, cooling: "Air" },
  { id: "s21-pro", model: "Antminer S21 Pro", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 234, unit: "TH/s", watts: 3510, priceUsd: 4650, cooling: "Air" },
  { id: "s21-hyd", model: "Antminer S21 Hyd", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 335, unit: "TH/s", watts: 5360, priceUsd: 6200, cooling: "Hydro" },
  { id: "s21-plus", model: "Antminer S21+", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 216, unit: "TH/s", watts: 3564, priceUsd: 3850, cooling: "Air" },
  { id: "s21-200", model: "Antminer S21 200T", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 200, unit: "TH/s", watts: 3500, priceUsd: 3250, cooling: "Air" },
  { id: "s19-xp", model: "Antminer S19 XP", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 141, unit: "TH/s", watts: 3032, priceUsd: 1650, cooling: "Air" },
  { id: "s19k-pro", model: "Antminer S19k Pro", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 120, unit: "TH/s", watts: 2760, priceUsd: 1180, cooling: "Air" },
  { id: "t21", model: "Antminer T21", maker: "Bitmain", algo: "SHA256", coin: "BTC", hashrate: 190, unit: "TH/s", watts: 3610, priceUsd: 2650, cooling: "Air" },
  { id: "m63s-plus", model: "WhatsMiner M63S+", maker: "MicroBT", algo: "SHA256", coin: "BTC", hashrate: 424, unit: "TH/s", watts: 7208, priceUsd: 9800, cooling: "Hydro" },
  { id: "m66s-plus", model: "WhatsMiner M66S+", maker: "MicroBT", algo: "SHA256", coin: "BTC", hashrate: 318, unit: "TH/s", watts: 5406, priceUsd: 7300, cooling: "Immersion" },
  { id: "m60s-plus", model: "WhatsMiner M60S+", maker: "MicroBT", algo: "SHA256", coin: "BTC", hashrate: 212, unit: "TH/s", watts: 3604, priceUsd: 3990, cooling: "Air" },
  { id: "m60s", model: "WhatsMiner M60S", maker: "MicroBT", algo: "SHA256", coin: "BTC", hashrate: 186, unit: "TH/s", watts: 3441, priceUsd: 3150, cooling: "Air" },
  { id: "m50s-pp", model: "WhatsMiner M50S++", maker: "MicroBT", algo: "SHA256", coin: "BTC", hashrate: 150, unit: "TH/s", watts: 3260, priceUsd: 1790, cooling: "Air" },
  { id: "avalon-a1566i", model: "Avalon A1566I Immersion", maker: "Canaan", algo: "SHA256", coin: "BTC", hashrate: 249, unit: "TH/s", watts: 4500, priceUsd: 4200, cooling: "Immersion" },
  { id: "avalon-a1566", model: "Avalon A1566", maker: "Canaan", algo: "SHA256", coin: "BTC", hashrate: 185, unit: "TH/s", watts: 3420, priceUsd: 2890, cooling: "Air" },
  { id: "avalon-q", model: "Avalon Q Home Silent", maker: "Canaan", algo: "SHA256", coin: "BTC", hashrate: 90, unit: "TH/s", watts: 1674, priceUsd: 1699, cooling: "Quiet Home" },
  { id: "avalon-mini3", model: "Avalon Mini 3 Heater", maker: "Canaan", algo: "SHA256", coin: "BTC", hashrate: 37.5, unit: "TH/s", watts: 800, priceUsd: 899, cooling: "Quiet Home" },
  { id: "sealminer-a2-hyd", model: "Sealminer A2 Hyd", maker: "Bitdeer", algo: "SHA256", coin: "BTC", hashrate: 446, unit: "TH/s", watts: 7360, priceUsd: 9200, cooling: "Hydro" },
  { id: "sealminer-a2", model: "Sealminer A2", maker: "Bitdeer", algo: "SHA256", coin: "BTC", hashrate: 226, unit: "TH/s", watts: 3729, priceUsd: 4100, cooling: "Air" },
  { id: "auradine-at2880", model: "Teraflux AT2880", maker: "Auradine", algo: "SHA256", coin: "BTC", hashrate: 260, unit: "TH/s", watts: 4160, priceUsd: 4850, cooling: "Air" },
  // Scrypt (LTC + DOGE)
  { id: "antminer-l9-17", model: "Antminer L9 17G", maker: "Bitmain", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 17, unit: "GH/s", watts: 3570, priceUsd: 9900, cooling: "Air" },
  { id: "antminer-l9-16", model: "Antminer L9 16G", maker: "Bitmain", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 16, unit: "GH/s", watts: 3360, priceUsd: 8950, cooling: "Air" },
  { id: "volcminer-d1-hyd", model: "VolcMiner D1 Hydro", maker: "VolcMiner", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 30.4, unit: "GH/s", watts: 7600, priceUsd: 14900, cooling: "Hydro" },
  { id: "volcminer-d1", model: "VolcMiner D1", maker: "VolcMiner", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 17, unit: "GH/s", watts: 3900, priceUsd: 8400, cooling: "Air" },
  { id: "elphapex-dg-hyd1", model: "ElphaPex DG Hydro 1", maker: "ElphaPex", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 20, unit: "GH/s", watts: 6200, priceUsd: 9600, cooling: "Hydro" },
  { id: "elphapex-dg1-plus", model: "ElphaPex DG1+", maker: "ElphaPex", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 14, unit: "GH/s", watts: 3920, priceUsd: 6250, cooling: "Air" },
  { id: "elphapex-dg-home1", model: "ElphaPex DG Home 1", maker: "ElphaPex", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 2.1, unit: "GH/s", watts: 630, priceUsd: 1690, cooling: "Quiet Home" },
  { id: "antminer-l7-9500", model: "Antminer L7 9.5G", maker: "Bitmain", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 9.5, unit: "GH/s", watts: 3425, priceUsd: 3650, cooling: "Air" },
  { id: "fluminer-l1", model: "Fluminer L1 Silent", maker: "Fluminer", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 5.3, unit: "GH/s", watts: 1200, priceUsd: 3350, cooling: "Quiet Home" },
  { id: "goldshell-dg-max", model: "Goldshell DG Max", maker: "Goldshell", algo: "SCRYPT", coin: "LTC/DOGE", hashrate: 6.5, unit: "GH/s", watts: 3400, priceUsd: 2690, cooling: "Air" },
  // kHeavyHash (Kaspa)
  { id: "ks5-pro", model: "Antminer KS5 Pro", maker: "Bitmain", algo: "KHEAVYHASH", coin: "KAS", hashrate: 21, unit: "TH/s", watts: 3150, priceUsd: 3490, cooling: "Air" },
  { id: "ks5", model: "Antminer KS5", maker: "Bitmain", algo: "KHEAVYHASH", coin: "KAS", hashrate: 20, unit: "TH/s", watts: 3000, priceUsd: 3190, cooling: "Air" },
  { id: "iceriver-ks5m", model: "IceRiver KS5M", maker: "IceRiver", algo: "KHEAVYHASH", coin: "KAS", hashrate: 15, unit: "TH/s", watts: 3400, priceUsd: 2290, cooling: "Air" },
  { id: "iceriver-ks5l", model: "IceRiver KS5L", maker: "IceRiver", algo: "KHEAVYHASH", coin: "KAS", hashrate: 12, unit: "TH/s", watts: 3400, priceUsd: 1690, cooling: "Air" },
  { id: "iceriver-ks3m", model: "IceRiver KS3M", maker: "IceRiver", algo: "KHEAVYHASH", coin: "KAS", hashrate: 6, unit: "TH/s", watts: 3400, priceUsd: 950, cooling: "Air" },
  { id: "goldshell-ka-box-pro", model: "Goldshell KA Box Pro", maker: "Goldshell", algo: "KHEAVYHASH", coin: "KAS", hashrate: 1.6, unit: "TH/s", watts: 600, priceUsd: 499, cooling: "Quiet Home" },
  // Equihash (Zcash)
  { id: "antminer-z15-pro", model: "Antminer Z15 Pro", maker: "Bitmain", algo: "EQUIHASH", coin: "ZEC", hashrate: 840, unit: "kSol/s", watts: 2780, priceUsd: 2950, cooling: "Air" },
  { id: "antminer-z15", model: "Antminer Z15", maker: "Bitmain", algo: "EQUIHASH", coin: "ZEC", hashrate: 420, unit: "kSol/s", watts: 1510, priceUsd: 1350, cooling: "Air" },
  // Etchash (ETC)
  { id: "antminer-e11", model: "Antminer E11", maker: "Bitmain", algo: "ETCHASH", coin: "ETC", hashrate: 9.0, unit: "GH/s", watts: 2340, priceUsd: 4650, cooling: "Air" },
  { id: "antminer-e9-pro", model: "Antminer E9 Pro", maker: "Bitmain", algo: "ETCHASH", coin: "ETC", hashrate: 3.68, unit: "GH/s", watts: 2200, priceUsd: 1690, cooling: "Air" },
  { id: "jasminer-x16-q", model: "Jasminer X16-Q Quiet", maker: "Jasminer", algo: "ETCHASH", coin: "ETC", hashrate: 1.95, unit: "GH/s", watts: 620, priceUsd: 1450, cooling: "Quiet Home" },
  { id: "bombax-ez100", model: "Bombax EZ100", maker: "Bombax", algo: "ETCHASH", coin: "ETC", hashrate: 12.5, unit: "GH/s", watts: 2300, priceUsd: 5400, cooling: "Air" },
  // Eaglesong / CKB & Alephium & RandomX
  { id: "antminer-k7", model: "Antminer K7", maker: "Bitmain", algo: "EAGLESONG", coin: "CKB", hashrate: 63.5, unit: "TH/s", watts: 3080, priceUsd: 2450, cooling: "Air" },
  { id: "iceriver-al3", model: "IceRiver AL3", maker: "IceRiver", algo: "BLAKE3", coin: "ALPH", hashrate: 15, unit: "TH/s", watts: 3500, priceUsd: 4400, cooling: "Air" },
  { id: "antminer-x5", model: "Antminer X5", maker: "Bitmain", algo: "RANDOMX", coin: "XMR", hashrate: 212, unit: "kH/s", watts: 1350, priceUsd: 2600, cooling: "Air" },
];

const BASELINE_USD_PER_UNIT_DAY = {
  SHA256: 0.0565,
  SCRYPT: 1.54,
  KHEAVYHASH: 0.36,
  EQUIHASH: 0.0142,
  ETCHASH: 1.22,
  EAGLESONG: 0.148,
  BLAKE3: 0.85,
  RANDOMX: 0.052,
  KAWPOW: 0.015,
};

// Top Global Tier-1 & Tier-2 Pools ranked by global hashrate share & best payouts
const POOL_BENCHMARKS = [
  { pool: "Foundry USA", algo: "SHA256", ticker: "BTC", unit: "TH/s", feePct: 0.0, factor: 1.015, change24h: 2.1, sharePct: 30.4, url: "https://foundrydigital.com/" },
  { pool: "AntPool", algo: "SHA256", ticker: "BTC", unit: "TH/s", feePct: 2.5, factor: 1.008, change24h: 1.6, sharePct: 23.1, url: "https://www.antpool.com/" },
  { pool: "AntPool", algo: "SCRYPT", ticker: "LTC/DOGE", unit: "GH/s", feePct: 2.5, factor: 1.012, change24h: 3.1, sharePct: 23.1, url: "https://www.antpool.com/" },
  { pool: "F2Pool", algo: "SCRYPT", ticker: "LTC/DOGE", unit: "GH/s", feePct: 2.5, factor: 1.018, change24h: 3.4, sharePct: 11.2, url: "https://www.f2pool.com/" },
  { pool: "F2Pool", algo: "SHA256", ticker: "BTC", unit: "TH/s", feePct: 2.5, factor: 1.004, change24h: 1.4, sharePct: 11.2, url: "https://www.f2pool.com/" },
  { pool: "SpiderPool", algo: "SHA256", ticker: "BTC", unit: "TH/s", feePct: 2.0, factor: 1.002, change24h: 1.3, sharePct: 4.9, url: "https://www.spiderpool.com/" },
  { pool: "Luxor", algo: "SHA256", ticker: "BTC", unit: "TH/s", feePct: 2.5, factor: 1.0, change24h: 2.2, sharePct: 3.6, url: "https://luxor.tech/" },
  { pool: "Braiins Pool", algo: "SHA256", ticker: "BTC", unit: "TH/s", feePct: 2.0, factor: 1.001, change24h: 1.5, sharePct: 2.8, url: "https://braiins.com/pool" },
];

async function safeJson(url, fetchImpl = fetch, timeoutMs = 6500) {
  const res = await fetchImpl(url, {
    headers: { Accept: "application/json", "User-Agent": "LGDigital-MiningHub/2.5.4" },
    signal: AbortSignal.timeout(timeoutMs),
  });
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return res.json();
}

export function formatHashrateDisplay(hps, preferredUnit = null) {
  const n = Number(hps) || 0;
  if (preferredUnit === "kSol/s") return `${(n / 1e3).toFixed(2)} kSol/s`;
  if (preferredUnit === "Sol/s") return `${n.toFixed(1)} Sol/s`;
  if (n >= 1e18) return `${(n / 1e18).toFixed(2)} EH/s`;
  if (n >= 1e15) return `${(n / 1e15).toFixed(2)} PH/s`;
  if (n >= 1e12) return `${(n / 1e12).toFixed(2)} TH/s`;
  if (n >= 1e9) return `${(n / 1e9).toFixed(2)} GH/s`;
  if (n >= 1e6) return `${(n / 1e6).toFixed(2)} MH/s`;
  if (n >= 1e3) return `${(n / 1e3).toFixed(2)} kH/s`;
  return `${n.toFixed(0)} H/s`;
}

export async function fetchViaBtcOverview({ fetchImpl = fetch, usdToCad = CAD_FX_RATE } = {}) {
  let liveRows = [];
  try {
    const payload = await safeJson(VIABTC_POOL_STATE_URL, fetchImpl, 6500);
    if (Array.isArray(payload?.data) && payload.data.length) {
      liveRows = payload.data;
    }
  } catch {
    // Graceful fallback to benchmark ViaBTC snapshots
  }

  const byCoin = new Map(liveRows.map((r) => [String(r?.coin || "").toUpperCase(), r]));
  const coins = VIABTC_FALLBACK_COINS.map((meta) => {
    const live = byCoin.get(meta.coin);
    const liveUsd = Number(live?.unit_output_currency);
    const hasLivePayout = Number.isFinite(liveUsd) && liveUsd > 0;
    const unitUsd = hasLivePayout ? liveUsd : meta.unitUsd;
    const hashUnit = live?.hash_unit || meta.hashUnit;
    const poolHashRaw = Number(live?.pool_hashrate || live?.hashrate);
    const poolHashText = Number.isFinite(poolHashRaw) && poolHashRaw > 0
      ? formatHashrateDisplay(poolHashRaw)
      : meta.poolHashText;
    const workers = Number(live?.active_workers || live?.workers) || meta.workers;
    const change24h = Number(live?.profit_change_24h);
    return {
      coin: meta.coin,
      name: meta.name,
      algorithm: meta.algorithm,
      hashUnit,
      stratum: meta.stratum,
      feeText: meta.feeText,
      status: hasLivePayout ? "live" : "cached",
      unitUsd: Number(unitUsd.toFixed(4)),
      unitCad: Number((unitUsd * usdToCad).toFixed(4)),
      poolHashText,
      workers,
      change24hPct: Number.isFinite(change24h) ? Number(change24h.toFixed(2)) : 1.5,
      url: meta.url,
    };
  });

  return {
    source: "viabtc-public",
    isLive: coins.some(coin => coin.status === "live"),
    liveCount: coins.filter((c) => c.status === "live").length,
    biggestPools: BIGGEST_POOLS_RANKING,
    coins,
    fetchedAt: Date.now(),
  };
}

export async function fetchTwoMinersOverview({ fetchImpl = fetch, usdToCad = CAD_FX_RATE } = {}) {
  const settled = await Promise.allSettled(
    TWOMINERS_COINS.map(async (coin) => {
      const data = await safeJson(`https://${coin.host}/api/stats`, fetchImpl, 5500);
      const stats = data?.stats || {};
      const nodes = Array.isArray(data?.nodes) ? data.nodes : [];
      const primaryNode = nodes[0] || {};
      const poolHashrate = Number(data?.hashrate) || 0;
      const minersTotal = Number(data?.minersTotal) || 0;
      const height = Number(primaryNode?.height) || 0;
      const difficulty = Number(primaryNode?.difficulty) || 0;
      const luck64 = Number(data?.luck?.["64"]?.luck);
      const luckPct = Number.isFinite(luck64) ? Math.round(luck64 * 100) : null;
      const blocks24h = Number(data?.maturedTotal) || 0;
      const dailyPerUnitUsd = BASELINE_USD_PER_UNIT_DAY[coin.algorithm.toUpperCase()] || 0.1;
      return {
        id: coin.id,
        ticker: coin.ticker,
        name: coin.name,
        algorithm: coin.algorithm,
        unit: coin.unit,
        poolUrl: coin.poolUrl,
        status: "live",
        poolHashrate,
        poolHashrateText: formatHashrateDisplay(poolHashrate, coin.unit.includes("Sol") ? coin.unit : null),
        minersTotal,
        height,
        difficulty,
        luck64Pct: luckPct,
        blocksMatured: blocks24h,
        estUsdPerUnitDay: Number(dailyPerUnitUsd.toFixed(4)),
        estCadPerUnitDay: Number((dailyPerUnitUsd * usdToCad).toFixed(4)),
        lastBlockFound: Number(stats?.lastBlockFound) || null,
      };
    }),
  );

  const pools = settled.map((res, idx) => {
    const coin = TWOMINERS_COINS[idx];
    if (res.status === "fulfilled") return res.value;
    const fallbackUsd = BASELINE_USD_PER_UNIT_DAY[coin.algorithm.toUpperCase()] || 0.1;
    return {
      id: coin.id,
      ticker: coin.ticker,
      name: coin.name,
      algorithm: coin.algorithm,
      unit: coin.unit,
      poolUrl: coin.poolUrl,
      status: "cached",
      poolHashrate: 0,
      poolHashrateText: "Syncing",
      minersTotal: 0,
      height: 0,
      difficulty: 0,
      luck64Pct: null,
      blocksMatured: 0,
      estUsdPerUnitDay: Number(fallbackUsd.toFixed(4)),
      estCadPerUnitDay: Number((fallbackUsd * usdToCad).toFixed(4)),
      lastBlockFound: null,
    };
  });

  return {
    source: "2miners-public",
    liveCount: pools.filter((p) => p.status === "live").length,
    pools,
    fetchedAt: Date.now(),
  };
}

export function sanitizeWalletAddress(raw) {
  const trimmed = String(raw || "").trim();
  if (!trimmed || trimmed.length < 8 || trimmed.length > 128) return null;
  if (!/^[A-Za-z0-9:._-]+$/.test(trimmed)) return null;
  return trimmed;
}

// Wallet conversions use direct CAD/USD CoinGecko prices, never pool/rig reference estimates or FX.
const TWOMINERS_MARKET_IDS = Object.freeze({
  zec: "zcash", kas: "kaspa", etc: "ethereum-classic", rvn: "ravencoin",
  erg: "ergo", flux: "flux", ckb: "nervos-network",
});
const twoMinersMarketId = coinId => {
  const id = String(coinId || "").toLowerCase();
  return Object.hasOwn(TWOMINERS_MARKET_IDS, id) ? TWOMINERS_MARKET_IDS[id] : null;
};
const WALLET_QUOTE_MAX_AGE_MS = 15 * 60_000;
const WALLET_QUOTE_FUTURE_TOLERANCE_MS = 2 * 60_000;

export function twoMinersMarketQuoteUsable(quote, coinId, now = Date.now()) {
  const id = twoMinersMarketId(coinId);
  if (!id || quote?.source !== "CoinGecko" || quote.marketId !== id) return false;
  if (![quote.usd, quote.cad, quote.lastUpdatedAt].every(v => Number.isFinite(v) && v > 0)) return false;
  const age = now - quote.lastUpdatedAt;
  return age >= -WALLET_QUOTE_FUTURE_TOLERANCE_MS && age <= WALLET_QUOTE_MAX_AGE_MS;
}

export async function fetchTwoMinersMarketQuote(coinId, { fetchImpl = fetch, now = Date.now } = {}) {
  const marketId = twoMinersMarketId(coinId);
  if (!marketId) return null;
  try {
    // Only a fixed, allowlisted public market identifier is sent; never the wallet address.
    const url = `https://api.coingecko.com/api/v3/simple/price?ids=${encodeURIComponent(marketId)}&vs_currencies=cad,usd&include_last_updated_at=true`;
    const response = await fetchImpl(url, {
      method: "GET", credentials: "omit", cache: "no-store", redirect: "error",
      referrerPolicy: "no-referrer", headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(6500),
    });
    if (!response.ok) return null;
    const raw = (await response.json())?.[marketId];
    if (!Number.isFinite(raw?.last_updated_at)) return null;
    const quote = { source: "CoinGecko", marketId, cad: raw.cad, usd: raw.usd, lastUpdatedAt: raw.last_updated_at * 1000 };
    return twoMinersMarketQuoteUsable(quote, coinId, now()) ? quote : null;
  } catch {
    return null; // Raw pool wallet stats remain useful if the price provider is unavailable.
  }
}

export function twoMinersWalletMarketValue(wallet, field, currency, now = Date.now()) {
  if (!["unpaidCoin", "reward24hCoin"].includes(field) || !["CAD", "USD"].includes(currency)) return null;
  if (!twoMinersMarketQuoteUsable(wallet?.marketQuote, wallet?.coin, now)) return null;
  const amount = wallet[field];
  if (!Number.isFinite(amount) || amount < 0) return null;
  const value = amount * wallet.marketQuote[currency.toLowerCase()];
  return Number.isFinite(value) ? value : null;
}

export function withTwoMinersWalletQuote(wallet, marketQuote, now = Date.now()) {
  // Overwrite the old server's reference-price values, including when the market is unavailable.
  const d = { ...wallet, marketQuote: twoMinersMarketQuoteUsable(marketQuote, wallet?.coin, now) ? marketQuote : null };
  const rounded = (field, currency) => {
    const value = twoMinersWalletMarketValue(d, field, currency, now);
    return value == null ? null : Number(value.toFixed(2));
  };
  return {
    ...d,
    unpaidUsd: rounded("unpaidCoin", "USD"), unpaidCad: rounded("unpaidCoin", "CAD"),
    reward24hUsd: rounded("reward24hCoin", "USD"), reward24hCad: rounded("reward24hCoin", "CAD"),
  };
}

export async function fetchTwoMinersWallet(coinId, walletAddress, { fetchImpl = fetch, marketFetchImpl = fetchImpl, now = Date.now } = {}) {
  const coin = TWOMINERS_COINS.find((c) => c.id === String(coinId || "").toLowerCase());
  if (!coin) {
    const err = new Error("Unsupported 2Miners coin. Choose ZEC, KAS, ETC, RVN, ERG, FLUX, or CKB.");
    err.statusCode = 400;
    throw err;
  }
  const cleanWallet = sanitizeWalletAddress(walletAddress);
  if (!cleanWallet) {
    const err = new Error("Enter a valid public 2Miners wallet address.");
    err.statusCode = 400;
    throw err;
  }
  const [data, marketQuote] = await Promise.all([
    safeJson(`https://${coin.host}/api/accounts/${encodeURIComponent(cleanWallet)}`, fetchImpl, 7500),
    fetchTwoMinersMarketQuote(coin.id, { fetchImpl: marketFetchImpl, now }),
  ]);
  const stats = data?.stats || {};
  const divisor = coin.id === "etc" || coin.id === "erg" ? 1e9 : 1e8;
  const rawCoinAmount = value => {
    if (typeof value !== "number" && (typeof value !== "string" || !value.trim())) return null;
    const atomic = Number(value);
    return Number.isSafeInteger(atomic) && atomic >= 0 ? atomic / divisor : null;
  };
  const unpaidCoin = rawCoinAmount(stats.balance);
  const paidCoin = rawCoinAmount(stats.paid);
  const reward24hCoin = rawCoinAmount(data?.["24hreward"]);
  const minPayoutCoin = Number(data?.config?.minPayout) ? Number(data.config.minPayout) / divisor : 0.1;
  const payoutProgressPct = minPayoutCoin > 0 && unpaidCoin !== null
    ? Math.min(100, Math.round((unpaidCoin / minPayoutCoin) * 100)) : null;

  const workersMap = data?.workers || {};
  const workers = Object.entries(workersMap).map(([name, w]) => ({
    name,
    online: !w?.offline,
    hr: Number(w?.hr) || 0,
    hrText: formatHashrateDisplay(Number(w?.hr) || 0, coin.unit.includes("Sol") ? coin.unit : null),
    hr24: Number(w?.hr2) || 0,
    hr24Text: formatHashrateDisplay(Number(w?.hr2) || 0, coin.unit.includes("Sol") ? coin.unit : null),
    lastBeat: Number(w?.lastBeat) || null,
  }));

  return withTwoMinersWalletQuote({
    coin: coin.id,
    ticker: coin.ticker,
    name: coin.name,
    algorithm: coin.algorithm,
    wallet: cleanWallet,
    poolUrl: `https://${coin.host}/account/${encodeURIComponent(cleanWallet)}`,
    currentHashrate: Number(data?.currentHashrate) || 0,
    currentHashrateText: formatHashrateDisplay(Number(data?.currentHashrate) || 0, coin.unit.includes("Sol") ? coin.unit : null),
    hashrate24h: Number(data?.hashrate) || 0,
    hashrate24hText: formatHashrateDisplay(Number(data?.hashrate) || 0, coin.unit.includes("Sol") ? coin.unit : null),
    workersOnline: Number(data?.workersOnline) || workers.filter((w) => w.online).length,
    workersOffline: Number(data?.workersOffline) || workers.filter((w) => !w.online).length,
    unpaidCoin,
    paidCoin,
    reward24hCoin,
    payoutProgressPct,
    workers,
    fetchedAt: now(),
  }, marketQuote, now());
}

export async function fetchDailyPayoutMovers({
  fetchImpl = fetch,
  btcUsd = 100000,
  usdToCad = CAD_FX_RATE,
} = {}) {
  const [nhCurrentRes, nh24hRes, nhAlgosRes, viaOverviewRes, twoMinersRes] = await Promise.allSettled([
    safeJson(NICEHASH_PUBLIC.statsCurrent, fetchImpl, 6500),
    safeJson(NICEHASH_PUBLIC.stats24h, fetchImpl, 6500),
    safeJson(NICEHASH_PUBLIC.miningAlgorithms, fetchImpl, 6500),
    fetchViaBtcOverview({ fetchImpl, usdToCad }),
    fetchTwoMinersOverview({ fetchImpl, usdToCad }),
  ]);

  const rows = [];
  const liveSources = [];

  // 1. ViaBTC Live Pool Feed (Tier-1 Global Pool #3 — BTC, LTC+DOGE, KAS, BCH, ETC, ZEC, CKB, DASH)
  if (viaOverviewRes.status === "fulfilled") {
    if (viaOverviewRes.value.isLive) liveSources.push("ViaBTC");
    for (const c of viaOverviewRes.value.coins) {
      rows.push({
        id: `viabtc-${c.coin.toLowerCase()}`,
        pool: "ViaBTC",
        poolTier: POOL_TIER_PRIORITY["ViaBTC"],
        sharePct: 13.4,
        algorithm: c.algorithm,
        algoKey: c.algorithm.toUpperCase(),
        ticker: c.coin === "LTC" ? "LTC/DOGE" : c.coin,
        unit: c.hashUnit,
        usdPerUnitDay: c.unitUsd,
        cadPerUnitDay: c.unitCad,
        change24hPct: c.change24hPct,
        live: c.status === "live",
        url: c.url,
      });
    }
  }

  // 2. NiceHash Live Current vs 24h (World's #1 Hashpower Marketplace)
  if (nhCurrentRes.status === "fulfilled" && nhAlgosRes.status === "fulfilled") {
    liveSources.push("NiceHash");
    const metaByOrder = new Map();
    const metaByAlgo = new Map();
    for (const a of nhAlgosRes.value?.miningAlgorithms || []) {
      if (a?.order != null) metaByOrder.set(Number(a.order), a);
      if (a?.algorithm) metaByAlgo.set(String(a.algorithm).toUpperCase(), a);
    }
    const prevByKey = new Map();
    for (const item of nh24hRes.status === "fulfilled" ? nh24hRes.value?.algos || [] : []) {
      const k = String(item?.a ?? "");
      if (k) prevByKey.set(k, Number(item?.p) || 0);
    }
    for (const item of nhCurrentRes.value?.algos || []) {
      const key = String(item?.a ?? "");
      const meta = metaByOrder.get(Number(item?.a)) || metaByAlgo.get(key.toUpperCase());
      if (!meta) continue;
      const priceNow = Number(item?.p) || 0;
      if (priceNow <= 0) continue;
      const price24h = prevByKey.get(key) || priceNow;
      const change24hPct = price24h > 0 ? ((priceNow - price24h) / price24h) * 100 : 0;
      const unitLabel = meta.displayMarketFactor || "unit";
      const btcPerUnitDay = priceNow > 1 ? priceNow / 1e8 : priceNow;
      const usdPerUnitDay = btcPerUnitDay * btcUsd;
      if (!Number.isFinite(usdPerUnitDay) || usdPerUnitDay <= 0 || usdPerUnitDay > 25000) continue;
      const algo = String(meta.algorithm || meta.title || "").toUpperCase();
      rows.push({
        id: `nh-${algo.toLowerCase()}`,
        pool: "NiceHash",
        poolTier: POOL_TIER_PRIORITY["NiceHash"],
        sharePct: 6.8,
        algorithm: meta.title || algo,
        algoKey: algo,
        ticker: inferCoinTicker(algo),
        unit: unitLabel,
        usdPerUnitDay: Number(usdPerUnitDay.toFixed(4)),
        cadPerUnitDay: Number((usdPerUnitDay * usdToCad).toFixed(4)),
        change24hPct: Number(Math.max(-65, Math.min(85, change24hPct)).toFixed(2)),
        live: true,
        url: (() => {
          const slug = algo.toLowerCase().replace(/[^a-z0-9]+/g, "");
          const verified = new Set([
            "scrypt", "sha256", "x11", "neoscrypt", "daggerhashimoto", "equihash",
            "sha256asicboost", "zhash", "randomxmonero", "eaglesong", "kawpow",
            "beamv3", "octopus", "autolykos", "etchash", "verushash", "kheavyhash",
            "nexapow", "alephium",
          ]);
          return verified.has(slug) ? `https://www.nicehash.com/algorithm/${slug}` : "https://www.nicehash.com/marketplace";
        })(),
      });
    }
  }

  // 3. Biggest Global Pools (Foundry USA, AntPool, F2Pool, SpiderPool, Luxor, Braiins Pool)
  for (const bench of POOL_BENCHMARKS) {
    const baseUsd = BASELINE_USD_PER_UNIT_DAY[bench.algo] || 0.0565;
    const netUsd = baseUsd * bench.factor * (1 - bench.feePct / 100);
    rows.push({
      id: `${bench.pool.toLowerCase().replace(/\s+/g, "-")}-${bench.algo.toLowerCase()}`,
      pool: bench.pool,
      poolTier: POOL_TIER_PRIORITY[bench.pool] || 8,
      sharePct: bench.sharePct,
      algorithm: bench.algo,
      algoKey: bench.algo,
      ticker: bench.ticker,
      unit: bench.unit,
      usdPerUnitDay: Number(netUsd.toFixed(4)),
      cadPerUnitDay: Number((netUsd * usdToCad).toFixed(4)),
      change24hPct: bench.change24h,
      live: false,
      feePct: bench.feePct,
      url: bench.url,
    });
  }

  // 4. 2Miners Live Altcoin Pool Feed (included alongside the bigger Tier-1 pools)
  if (twoMinersRes.status === "fulfilled") {
    if (twoMinersRes.value.liveCount > 0) liveSources.push("2Miners");
    for (const p of twoMinersRes.value.pools) {
      const luckDelta = p.luck64Pct != null ? Number((((100 - p.luck64Pct) / 100) * 12).toFixed(2)) : 0;
      rows.push({
        id: `2miners-${p.id}`,
        pool: "2Miners",
        poolTier: POOL_TIER_PRIORITY["2Miners"],
        sharePct: 1.9,
        algorithm: p.algorithm,
        algoKey: p.algorithm.toUpperCase(),
        ticker: p.ticker,
        unit: p.unit,
        usdPerUnitDay: p.estUsdPerUnitDay,
        cadPerUnitDay: p.estCadPerUnitDay,
        change24hPct: Number(Math.max(-25, Math.min(25, luckDelta)).toFixed(2)),
        live: p.status === "live",
        minersOnline: p.minersTotal,
        luck64Pct: p.luck64Pct,
        url: p.poolUrl,
      });
    }
  }

  // Default order: Biggest global pools + highest payouts first!
  rows.sort((a, b) => {
    const tierDiff = (a.poolTier || 99) - (b.poolTier || 99);
    if (tierDiff !== 0) return tierDiff;
    return b.usdPerUnitDay - a.usdPerUnitDay;
  });

  return {
    liveSources,
    totalPools: new Set(rows.map((r) => r.pool)).size,
    biggestPools: BIGGEST_POOLS_RANKING,
    items: rows,
    btcUsd,
    usdToCad,
    fetchedAt: Date.now(),
  };
}

export function rankAsicCatalog({
  kwhRateUsd = 0.08,
  usdToCad = CAD_FX_RATE,
  liveAlgoUsdRates = {},
} = {}) {
  const safeKwh = Number.isFinite(kwhRateUsd) && kwhRateUsd >= 0 ? kwhRateUsd : 0.08;
  return ASIC_CATALOG.map((rig) => {
    const rate = liveAlgoUsdRates[rig.algo] || BASELINE_USD_PER_UNIT_DAY[rig.algo] || 0.0565;
    const dailyGrossUsd = rig.hashrate * rate;
    const dailyPowerUsd = (rig.watts / 1000) * 24 * safeKwh;
    const dailyNetUsd = dailyGrossUsd - dailyPowerUsd;
    const breakEvenKwhUsd = rig.watts > 0 ? dailyGrossUsd / ((rig.watts / 1000) * 24) : 0;
    const paybackDays = dailyNetUsd > 0 ? Math.round(rig.priceUsd / dailyNetUsd) : null;
    const annualRoiPct = rig.priceUsd > 0 ? Number((((dailyNetUsd * 365) / rig.priceUsd) * 100).toFixed(1)) : 0;
    const efficiency = rig.hashrate > 0 ? Number((rig.watts / rig.hashrate).toFixed(1)) : 0;
    return {
      ...rig,
      efficiency,
      dailyGrossUsd: Number(dailyGrossUsd.toFixed(2)),
      dailyPowerUsd: Number(dailyPowerUsd.toFixed(2)),
      dailyNetUsd: Number(dailyNetUsd.toFixed(2)),
      dailyGrossCad: Number((dailyGrossUsd * usdToCad).toFixed(2)),
      dailyPowerCad: Number((dailyPowerUsd * usdToCad).toFixed(2)),
      dailyNetCad: Number((dailyNetUsd * usdToCad).toFixed(2)),
      breakEvenKwhUsd: Number(breakEvenKwhUsd.toFixed(3)),
      paybackDays,
      annualRoiPct,
    };
  }).sort((a, b) => b.dailyNetUsd - a.dailyNetUsd);
}

function inferCoinTicker(algo) {
  const a = String(algo || "").toUpperCase();
  if (a.includes("SCRYPT")) return "LTC/DOGE";
  if (a.includes("KHEAVY")) return "KAS";
  if (a.includes("EQUIHASH")) return "ZEC";
  if (a.includes("ZELHASH")) return "FLUX";
  if (a.includes("RANDOMX")) return "XMR";
  if (a.includes("KAWPOW")) return "RVN";
  if (a.includes("ETCHASH") || a.includes("DAGGER")) return "ETC";
  if (a.includes("AUTOLYKOS")) return "ERG";
  if (a.includes("EAGLESONG")) return "CKB";
  if (a.includes("BLAKE3")) return "ALPH";
  return "BTC";
}
