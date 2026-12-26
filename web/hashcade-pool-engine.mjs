/**
 * LG DIGITAL · HASHCADE — Dual-Port Canadian Solo Pool, Rig Telemetry & Partner Engine
 * Pure, deterministic, zero-dependency ESM module shared across Web UI, Desktop bundle, and unit tests.
 *
 * Phase 1: Dual-Port Canadian Solo Stratum Pool (Standard Rigs :3333 + NiceHash High-Diff :4444)
 * Phase 2 Ready: Unified pool API schema designed to graduate to Canadian PPLNS/FPPS + Stratum V2 + CAD off-ramp.
 */

export const BTC_DEFAULT_BLOCK_REWARD = 3.125;
export const BTC_DEFAULT_NETWORK_DIFF = 110_000_000_000_000; // Fallback ~110T when live feed unavailable

export const CANADIAN_HYDRO_PRESETS = Object.freeze([
  { id: "qc", label: "Quebec (Hydro-Québec)", kwhCad: 0.07, region: "CA-QC" },
  { id: "bc", label: "British Columbia (BC Hydro)", kwhCad: 0.11, region: "CA-BC" },
  { id: "mb", label: "Manitoba Hydro", kwhCad: 0.095, region: "CA-MB" },
  { id: "on", label: "Ontario (Off-Peak / Avg)", kwhCad: 0.14, region: "CA-ON" },
  { id: "ab", label: "Alberta (Avg Retail)", kwhCad: 0.16, region: "CA-AB" },
  { id: "us", label: "US Average (~$0.12 USD)", kwhCad: 0.165, region: "US" },
]);

export const HASHCADE_POOL_PRESETS = Object.freeze([
  {
    id: "hashcade_ca_solo",
    name: "HASHCADE Canada Solo Pool",
    shortName: "HASHCADE CA Solo",
    badge: "OWN POOL · 1.0% FEE",
    region: "Canada (Montreal / Toronto)",
    coin: "btc",
    algorithm: "SHA256ASICBOOST",
    feePct: 1.0,
    poolMode: "solo",
    phase2Note: "Phase 2 upgrade path: Canadian PPLNS / FPPS pooled mining + Stratum V2 + CAD off-ramp.",
    defaultHost: "ca-solo.lg-digital.ca",
    standardPort: 3333,
    nicehashPort: 4444,
    nicehashMinDiff: 524288,
    extranonce2Bytes: 4,
    passwordDefault: "x",
    supportsNiceHashPort: true,
    explorerUrl: "https://lg-digital.ca/hashcade",
    description:
      "Your own non-custodial Canadian BTC Solo Stratum server (half of CKPool's 2% fee). Standard rigs connect on :3333; NiceHash & MiningRigRentals connect on high-diff :4444.",
  },
  {
    id: "ckpool_solo",
    name: "CKPool Solo (North America)",
    shortName: "CKPool Solo",
    badge: "SUBSTITUTE · 2.0% FEE",
    region: "North America",
    coin: "btc",
    algorithm: "SHA256ASICBOOST",
    feePct: 2.0,
    poolMode: "solo",
    defaultHost: "solo.ckpool.org",
    standardPort: 3333,
    nicehashPort: 3333,
    nicehashMinDiff: 500000,
    extranonce2Bytes: 8,
    passwordDefault: "x",
    supportsNiceHashPort: true,
    explorerUrl: "https://solo.ckpool.org/",
    description:
      "Battle-tested public BTC solo pool (Con Kolivas). Works immediately today for Bitaxe, Antminer, and NiceHash SHA256ASICBOOST rentals.",
  },
  {
    id: "ckpool_eu_solo",
    name: "CKPool Solo (Europe)",
    shortName: "CKPool EU Solo",
    badge: "SUBSTITUTE · 2.0% FEE",
    region: "Europe",
    coin: "btc",
    algorithm: "SHA256ASICBOOST",
    feePct: 2.0,
    poolMode: "solo",
    defaultHost: "eusolo.ckpool.org",
    standardPort: 3333,
    nicehashPort: 3333,
    nicehashMinDiff: 500000,
    extranonce2Bytes: 8,
    passwordDefault: "x",
    supportsNiceHashPort: true,
    explorerUrl: "https://eusolo.ckpool.org/",
    description: "European CKPool BTC solo mirror with live public worker & best-share stats.",
  },
  {
    id: "public_pool",
    name: "Public Pool (Open-Source BTC Solo)",
    shortName: "Public Pool",
    badge: "SUBSTITUTE · 0% FEE",
    region: "Global · Bitaxe Favorite",
    coin: "btc",
    algorithm: "SHA256ASICBOOST",
    feePct: 0.0,
    poolMode: "solo",
    defaultHost: "public-pool.io",
    standardPort: 21496,
    nicehashPort: 21496,
    nicehashMinDiff: 10000,
    extranonce2Bytes: 4,
    passwordDefault: "x",
    supportsNiceHashPort: false,
    explorerUrl: "https://web.public-pool.io/",
    description:
      "Popular open-source Bitaxe & NerdQAxe solo pool with zero fee and clean per-worker best-difficulty telemetry.",
  },
  {
    id: "twominers_solo",
    name: "2Miners SOLO (Multi-Coin Dual-Port)",
    shortName: "2Miners SOLO",
    badge: "SUBSTITUTE · 1.5% FEE",
    region: "Global · NiceHash Port",
    coin: "btc",
    algorithm: "Multi-Algo",
    feePct: 1.5,
    poolMode: "solo",
    defaultHost: "solo-btc.2miners.com",
    standardPort: 6060,
    nicehashPort: 16060,
    nicehashMinDiff: 524288,
    extranonce2Bytes: 4,
    passwordDefault: "x",
    supportsNiceHashPort: true,
    explorerUrl: "https://2miners.com/",
    description:
      "Dual-port SOLO pool model supporting BTC, LTC, ZEC, KAS, RVN, ETC, ERG, FLUX, and CKB with dedicated NiceHash ports.",
  },
]);

export const TWOMINERS_SOLO_COIN_PORTS = Object.freeze({
  btc: { ticker: "BTC", host: "solo-btc.2miners.com", standardPort: 6060, nicehashPort: 16060, algo: "SHA256ASICBOOST", blockReward: 3.125 },
  ltc: { ticker: "LTC", host: "solo-ltc.2miners.com", standardPort: 9090, nicehashPort: 19090, algo: "SCRYPT", blockReward: 6.25 },
  zec: { ticker: "ZEC", host: "solo-zec.2miners.com", standardPort: 1111, nicehashPort: 11111, algo: "EQUIHASH", blockReward: 1.25 },
  kas: { ticker: "KAS", host: "solo-kas.2miners.com", standardPort: 2020, nicehashPort: 12020, algo: "KHEAVYHASH", blockReward: 78 },
  rvn: { ticker: "RVN", host: "solo-rvn.2miners.com", standardPort: 7070, nicehashPort: 17070, algo: "KAWPOW", blockReward: 2500 },
  etc: { ticker: "ETC", host: "solo-etc.2miners.com", standardPort: 5050, nicehashPort: 15050, algo: "ETCHASH", blockReward: 2.048 },
  erg: { ticker: "ERG", host: "solo-erg.2miners.com", standardPort: 9999, nicehashPort: 19999, algo: "AUTOLYKOS2", blockReward: 21 },
  flux: { ticker: "FLUX", host: "solo-flux.2miners.com", standardPort: 19090, nicehashPort: 19091, algo: "ZELHASH", blockReward: 37.5 },
  ckb: { ticker: "CKB", host: "solo-ckb.2miners.com", standardPort: 6464, nicehashPort: 16464, algo: "EAGLESONG", blockReward: 740 },
});

export const HASHCADE_PARTNER_CATALOG = Object.freeze([
  {
    id: "dcentral",
    name: "D-Central Technologies",
    badge: "🇨🇦 CANADIAN BITAXE PARTNER",
    category: "hardware",
    canadian: true,
    commissionNote: "Hardware affiliate · Montreal, QC",
    summary: "Canada's open-source Bitaxe, NerdQAxe, ASIC space heater, and solo-mining repair hub.",
    ctaLabel: "Shop Canadian Bitaxe Gear ↗",
    defaultUrl: "https://d-central.tech/",
  },
  {
    id: "nicehash",
    name: "NiceHash Hashpower & EasyMining",
    badge: "⚡ RENT HASH → PORT 4444",
    category: "hashpower",
    canadian: false,
    commissionNote: "Partner program · ~15% fee share",
    summary: "Rent SHA-256 / Scrypt hashpower on demand and aim it straight at your HASHCADE NiceHash Stratum port (:4444).",
    ctaLabel: "Buy Hashpower on NiceHash ↗",
    defaultUrl: "https://www.nicehash.com/my/marketplace/SHA256ASICBOOST",
  },
  {
    id: "miningrigrentals",
    name: "MiningRigRentals (MRR)",
    badge: "⚡ DAY-1 HASHPOWER SUBSTITUTE",
    category: "hashpower",
    canadian: false,
    commissionNote: "Instant BTC referral · ~1% fee cut",
    summary: "Peer-to-peer ASIC rental marketplace with direct SHA-256 rig leases compatible with HASHCADE Port 3333 & 4444.",
    ctaLabel: "Rent Direct Rigs on MRR ↗",
    defaultUrl: "https://www.miningrigrentals.com/",
  },
  {
    id: "solosatoshi",
    name: "Solo Satoshi",
    badge: "⛏ OPEN-SOURCE LOTTERY MINERS",
    category: "hardware",
    canadian: false,
    commissionNote: "Bitaxe Gamma & NerdQAxe affiliate",
    summary: "Plug-and-play Bitaxe Gamma & open-source home solo miners pre-flashed with AxeOS for instant HASHCADE IP discovery.",
    ctaLabel: "Explore Bitaxe Miners ↗",
    defaultUrl: "https://www.solosatoshi.com/",
  },
  {
    id: "braiins",
    name: "Braiins OS+ Firmware",
    badge: "🔧 ASIC TUNING · PHASE 2 BRIDGE",
    category: "firmware",
    canadian: false,
    commissionNote: "Braiins OS Partner dev-fee split",
    summary: "Autotuning firmware for Antminer ASICs (CGMiner TCP 4028 telemetry + Stratum V2 ready for Phase 2 Canadian pooled mining).",
    ctaLabel: "Get Braiins OS+ Firmware ↗",
    defaultUrl: "https://braiins.com/os-firmware",
  },
  {
    id: "ledger",
    name: "Ledger Hardware Wallets",
    badge: "🔐 SELF-CUSTODY BLOCK PAYOUT",
    category: "wallet",
    canadian: false,
    commissionNote: "Affiliate · ~10% BTC commission",
    summary: "Generate a cold-storage bc1 Bitcoin payout address before solo mining—never point a 3.125 BTC block reward at a hot wallet.",
    ctaLabel: "Secure Payouts with Ledger ↗",
    defaultUrl: "https://www.ledger.com/",
  },
  {
    id: "trezor",
    name: "Trezor Open-Source Cold Storage",
    badge: "🔐 OPEN-SOURCE HARDWARE WALLET",
    category: "wallet",
    canadian: false,
    commissionNote: "Affiliate · 12%–15% commission",
    summary: "Open-source Bitcoin-only cold storage firmware for verifying solo coinbase payout addresses offline.",
    ctaLabel: "Get Trezor Cold Wallet ↗",
    defaultUrl: "https://trezor.io/",
  },
  {
    id: "ndax",
    name: "NDAX Canada (CAD Off-Ramp)",
    badge: "🍁 CANADIAN INTERAC CAD",
    category: "exchange",
    canadian: true,
    commissionNote: "CIRO-regulated Canadian exchange",
    summary: "Deposit CAD via Interac e-Transfer to fund hashpower or convert mined BTC to Canadian dollars.",
    ctaLabel: "Open NDAX Canada ↗",
    defaultUrl: "https://ndax.io/",
  },
]);

export function sanitizeHttpsUrl(rawUrl, fallback) {
  const s = String(rawUrl || "").trim();
  if (!/^https:\/\//i.test(s) || /placeholder/i.test(s)) return fallback;
  try {
    const u = new URL(s);
    if (u.protocol !== "https:") return fallback;
    return u.toString();
  } catch {
    return fallback;
  }
}

export function resolvePartnerLinks(partnerOverrides = {}) {
  return HASHCADE_PARTNER_CATALOG.map((entry) => {
    const ov = partnerOverrides?.[entry.id];
    const overrideUrl = typeof ov === "string" ? ov : (ov?.url || ov?.registerUrl || "");
    const url = sanitizeHttpsUrl(overrideUrl, entry.defaultUrl);
    const affiliateActive = Boolean(
      (typeof ov === "object" && ov && (ov.affiliateActive || ov.referralActive)) ||
      (overrideUrl && url !== entry.defaultUrl),
    );
    return {
      ...entry,
      url,
      affiliateActive,
    };
  });
}

export function validateSoloPoolAddress(coin, address) {
  const clean = String(address || "").trim();
  if (!clean) {
    return { valid: false, error: "Enter your public payout wallet address (never a seed phrase or private key)." };
  }
  // Guard against someone accidentally pasting a 12/24-word seed phrase or WIF/xprv
  if (/\s/.test(clean) || /^(xprv|yprv|zprv|tprv)/i.test(clean)) {
    return { valid: false, error: "Security block: only paste a public receiving address—never a seed phrase or private key." };
  }
  if (clean.length < 18 || clean.length > 120) {
    return { valid: false, error: "Wallet address length must be between 18 and 120 characters." };
  }
  if (!/^[a-zA-Z0-9:_-]+$/.test(clean)) {
    return { valid: false, error: "Wallet address contains invalid characters." };
  }
  const c = String(coin || "btc").toLowerCase();
  if (c === "btc") {
    const isBtc =
      /^(bc1[ac-hj-np-z02-9]{25,87}|[13][a-km-zA-HJ-NP-Z1-9]{25,34})$/.test(clean);
    if (!isBtc) {
      return { valid: false, error: "Enter a valid Bitcoin address starting with bc1, 1, or 3." };
    }
  }
  return { valid: true, coin: c, address: clean };
}

export function sanitizeWorkerTag(raw) {
  const cleaned = String(raw || "hashcade1")
    .trim()
    .replace(/[^a-zA-Z0-9_-]/g, "")
    .slice(0, 24);
  return cleaned || "hashcade1";
}

export function sanitizeStratumHost(raw, fallback = "ca-solo.lg-digital.ca") {
  const cleaned = String(raw || "")
    .trim()
    .replace(/^stratum\+tcp:\/\//i, "")
    .replace(/^https?:\/\//i, "")
    .replace(/\/.*$/, "")
    .replace(/:\d+$/, "");
  if (!cleaned || cleaned.length > 120 || !/^[a-zA-Z0-9.-]+$/.test(cleaned)) {
    return fallback;
  }
  return cleaned.toLowerCase();
}

export function buildDualPortStratumConfig({
  poolId = "hashcade_ca_solo",
  coin = "btc",
  customHost = "",
  standardPort = null,
  nicehashPort = null,
  walletAddress = "",
  workerName = "hashcade1",
} = {}) {
  const preset = HASHCADE_POOL_PRESETS.find((p) => p.id === poolId) || HASHCADE_POOL_PRESETS[0];
  const normalizedCoin = String(coin || preset.coin || "btc").toLowerCase();
  const worker = sanitizeWorkerTag(workerName);

  let host = preset.defaultHost;
  let stdPort = preset.standardPort;
  let nhPort = preset.nicehashPort;
  let algo = preset.algorithm;
  let blockReward = BTC_DEFAULT_BLOCK_REWARD;

  if (preset.id === "twominers_solo") {
    const m = TWOMINERS_SOLO_COIN_PORTS[normalizedCoin] || TWOMINERS_SOLO_COIN_PORTS.btc;
    host = m.host;
    stdPort = m.standardPort;
    nhPort = m.nicehashPort;
    algo = m.algo;
    blockReward = m.blockReward;
  } else if (preset.id === "hashcade_ca_solo") {
    host = sanitizeStratumHost(customHost, preset.defaultHost);
    if (Number.isInteger(Number(standardPort)) && Number(standardPort) >= 1024 && Number(standardPort) <= 65535) {
      stdPort = Number(standardPort);
    }
    if (Number.isInteger(Number(nicehashPort)) && Number(nicehashPort) >= 1024 && Number(nicehashPort) <= 65535) {
      nhPort = Number(nicehashPort);
    }
  }

  const displayWallet = String(walletAddress || "").trim() || "bc1qYOUR_BTC_PAYOUT_ADDRESS";
  const username = `${displayWallet}.${worker}`;

  return {
    poolId: preset.id,
    poolName: preset.name,
    poolMode: preset.poolMode,
    feePct: preset.feePct,
    coin: normalizedCoin,
    algorithm: algo,
    blockReward,
    host,
    standard: {
      port: stdPort,
      stratumUrl: `stratum+tcp://${host}:${stdPort}`,
      username,
      password: preset.passwordDefault,
      bestFor: "Home Solo Rigs (Bitaxe, NerdQAxe, Antminer, WhatsMiner, Braiins OS+)",
    },
    nicehash: {
      supported: preset.supportsNiceHashPort,
      port: nhPort,
      stratumUrl: `stratum+tcp://${host}:${nhPort}`,
      hostOnly: host,
      username,
      password: preset.passwordDefault,
      minDiff: preset.nicehashMinDiff,
      extranonce2Bytes: preset.extranonce2Bytes,
      bestFor: "NiceHash Hashpower Marketplace & MiningRigRentals (High-Diff Port)",
      verifierNotes: preset.supportsNiceHashPort
        ? `Extranonce2 >= ${preset.extranonce2Bytes} bytes · Start Diff ${preset.nicehashMinDiff.toLocaleString("en-US")} · ${algo}`
        : "Public Pool targets small home Bitaxe rigs; use HASHCADE Port 4444, CKPool, or 2Miners SOLO for NiceHash rentals.",
    },
  };
}

/* ── Strict RFC1918 Private LAN IP & Subnet Validation (Zero SSRF / Cloud Metadata Risk) ── */
function parseIpv4Octets(ip) {
  const s = String(ip || "").trim();
  const match = s.match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/);
  if (!match) return null;
  const octets = match.slice(1).map((n) => Number(n));
  if (octets.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) return null;
  return octets;
}

export function isPrivateRfc1918Ipv4(ip) {
  const o = parseIpv4Octets(ip);
  if (!o) return false;
  // Explicitly reject loopback (127.x), link-local/cloud metadata (169.254.x), 0.x, multicast/reserved (224+)
  if (o[0] === 127 || o[0] === 0 || o[0] >= 224) return false;
  if (o[0] === 169 && o[1] === 254) return false;
  // RFC1918 private LAN ranges only:
  if (o[0] === 10) return true;
  if (o[0] === 172 && o[1] >= 16 && o[1] <= 31) return true;
  if (o[0] === 192 && o[1] === 168) return true;
  return false;
}

export function validatePrivateLanIp(raw) {
  const clean = String(raw || "").trim().replace(/^https?:\/\//i, "").replace(/\/.*$/, "").replace(/:\d+$/, "");
  if (!clean) {
    return { valid: false, error: "Enter your solo mining rig's local LAN IP (e.g., 192.168.1.42)." };
  }
  const o = parseIpv4Octets(clean);
  if (!o) {
    return { valid: false, error: "Enter a valid IPv4 address like 192.168.1.42 or 10.0.0.25." };
  }
  if (!isPrivateRfc1918Ipv4(clean)) {
    return {
      valid: false,
      error: "Blocked for safety: only private local-network IPs (192.168.x.x, 10.x.x.x, 172.16–31.x.x) are allowed.",
    };
  }
  if (o[3] === 0 || o[3] === 255) {
    return { valid: false, error: "Use a host IP (.1 to .254), not a network/broadcast address." };
  }
  return { valid: true, ip: o.join(".") };
}

export function parsePrivateLanRange(raw) {
  const clean = String(raw || "").trim();
  if (!clean) {
    return { valid: false, error: "Enter a LAN subnet (e.g., 192.168.1.0/24) or range (192.168.1.10-192.168.1.80)." };
  }

  // Pattern 1: CIDR (/24 to /30)
  const cidrMatch = clean.match(/^(\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3})\/(\d{1,2})$/);
  if (cidrMatch) {
    const baseIp = cidrMatch[1];
    const prefix = Number(cidrMatch[2]);
    if (!isPrivateRfc1918Ipv4(baseIp)) {
      return { valid: false, error: "Subnet scan is restricted to private LAN ranges (192.168.x.x, 10.x.x.x, 172.16–31.x.x)." };
    }
    if (!Number.isInteger(prefix) || prefix < 24 || prefix > 30) {
      return { valid: false, error: "Subnet mask must be between /24 (max 254 IPs) and /30." };
    }
    const o = parseIpv4Octets(baseIp);
    const hostBits = 32 - prefix;
    const blockSize = 1 << hostBits;
    const startHost = Math.floor(o[3] / blockSize) * blockSize;
    const ips = [];
    for (let h = startHost + 1; h < startHost + blockSize - 1; h += 1) {
      if (h >= 1 && h <= 254) ips.push(`${o[0]}.${o[1]}.${o[2]}.${h}`);
    }
    return { valid: true, label: `${o[0]}.${o[1]}.${o[2]}.${startHost}/${prefix}`, ips };
  }

  // Pattern 2: Start-End range within same /24 (192.168.1.10-192.168.1.50 or 192.168.1.10-50)
  const rangeMatch = clean.match(/^(\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3})\s*-\s*(\d{1,3}(?:\.\d{1,3}\.\d{1,3}\.\d{1,3})?)$/);
  if (rangeMatch) {
    const startCheck = validatePrivateLanIp(rangeMatch[1]);
    if (!startCheck.valid) return startCheck;
    const sO = parseIpv4Octets(startCheck.ip);
    let endIp = rangeMatch[2];
    if (/^\d{1,3}$/.test(endIp)) {
      endIp = `${sO[0]}.${sO[1]}.${sO[2]}.${endIp}`;
    }
    const endCheck = validatePrivateLanIp(endIp);
    if (!endCheck.valid) return endCheck;
    const eO = parseIpv4Octets(endCheck.ip);
    if (sO[0] !== eO[0] || sO[1] !== eO[1] || sO[2] !== eO[2]) {
      return { valid: false, error: "Start and end IP must be in the same /24 LAN subnet." };
    }
    if (eO[3] < sO[3]) {
      return { valid: false, error: "End IP must be greater than or equal to start IP." };
    }
    const ips = [];
    for (let h = sO[3]; h <= eO[3]; h += 1) {
      ips.push(`${sO[0]}.${sO[1]}.${sO[2]}.${h}`);
    }
    return { valid: true, label: `${startCheck.ip}–${eO[3]}`, ips };
  }

  // Pattern 3: Single private IP
  const single = validatePrivateLanIp(clean);
  if (single.valid) {
    return { valid: true, label: single.ip, ips: [single.ip] };
  }
  return single;
}

/* ── Human Formatting Helpers ── */
export function parseDifficultyString(val) {
  if (typeof val === "number" && Number.isFinite(val)) return Math.max(0, val);
  const s = String(val || "").trim().replace(/,/g, "");
  if (!s) return 0;
  const m = s.match(/^([\d.]+)\s*([kKmMgGtTpPeE])?$/);
  if (!m) {
    const direct = Number(s);
    return Number.isFinite(direct) && direct >= 0 ? direct : 0;
  }
  const num = Number(m[1]);
  const unit = (m[2] || "").toUpperCase();
  const mult = { "": 1, K: 1e3, M: 1e6, G: 1e9, T: 1e12, P: 1e15, E: 1e18 }[unit] || 1;
  return Number.isFinite(num) ? num * mult : 0;
}

export function formatDifficulty(diff) {
  const n = Number(diff) || 0;
  if (n >= 1e15) return `${(n / 1e15).toFixed(2)} P`;
  if (n >= 1e12) return `${(n / 1e12).toFixed(2)} T`;
  if (n >= 1e9) return `${(n / 1e9).toFixed(2)} G`;
  if (n >= 1e6) return `${(n / 1e6).toFixed(2)} M`;
  if (n >= 1e3) return `${(n / 1e3).toFixed(2)} K`;
  return `${Math.round(n)}`;
}

export function formatHashrateGhs(ghs) {
  const n = Number(ghs) || 0;
  if (n >= 1e6) return `${(n / 1e6).toFixed(2)} PH/s`;
  if (n >= 1e3) return `${(n / 1e3).toFixed(2)} TH/s`;
  if (n >= 1) return `${n.toFixed(1)} GH/s`;
  if (n >= 0.001) return `${(n * 1e3).toFixed(1)} MH/s`;
  return "0 GH/s";
}

export function parseHashrateTextToGhs(raw) {
  if (typeof raw === "number" && Number.isFinite(raw)) return Math.max(0, raw);
  const s = String(raw || "").trim().replace(/\/s$/i, "");
  const m = s.match(/^([\d.]+)\s*([kKmMgGtTpPeE])?[hH]?$/);
  if (!m) return 0;
  const num = Number(m[1]);
  const u = (m[2] || "").toUpperCase();
  const toGhs = { "": 1e-9, K: 1e-6, M: 1e-3, G: 1, T: 1e3, P: 1e6, E: 1e9 }[u] ?? 1;
  return Number.isFinite(num) ? num * toGhs : 0;
}

export function formatUptime(sec) {
  const s = Math.max(0, Math.floor(Number(sec) || 0));
  const d = Math.floor(s / 86400);
  const h = Math.floor((s % 86400) / 3600);
  const m = Math.floor((s % 3600) / 60);
  if (d > 0) return `${d}d ${h}h`;
  if (h > 0) return `${h}h ${m}m`;
  return `${m}m`;
}

export function calculateBestDiffProgress(bestDiff, networkDiff = BTC_DEFAULT_NETWORK_DIFF) {
  const best = Math.max(0, Number(bestDiff) || 0);
  const net = Math.max(1, Number(networkDiff) || BTC_DEFAULT_NETWORK_DIFF);
  const linearPct = Math.min(100, (best / net) * 100);
  // Logarithmic arcade progress meter so a Bitaxe hitting 2.5G vs 110T still shows thrilling visual climb
  const logMeterPct = best <= 1
    ? 0
    : Math.min(100, Math.max(2, (Math.log10(best) / Math.log10(net)) * 100));
  const ratio = best > 0 ? Math.max(1, Math.round(net / best)) : null;
  return {
    bestDiff: best,
    bestDiffText: formatDifficulty(best),
    networkDiff: net,
    networkDiffText: formatDifficulty(net),
    linearPct: Number(linearPct.toFixed(6)),
    logMeterPct: Number(logMeterPct.toFixed(1)),
    gapFactorText: ratio ? `1 / ${ratio.toLocaleString("en-US")} of block target` : "Waiting for first share",
  };
}

export function calculateRigPowerCost({ powerW = 0, kwhRateCad = 0.11, currency = "CAD", usdToCad = 1.38 } = {}) {
  const watts = Math.max(0, Number(powerW) || 0);
  const kwhPerDay = (watts / 1000) * 24;
  const cadPerDay = kwhPerDay * Math.max(0, Number(kwhRateCad) || 0);
  const rate = Number(usdToCad) > 0 ? Number(usdToCad) : 1.38;
  const usdPerDay = cadPerDay / rate;
  return {
    powerW: Math.round(watts),
    kwhPerDay: Number(kwhPerDay.toFixed(2)),
    dailyCad: Number(cadPerDay.toFixed(2)),
    dailyUsd: Number(usdPerDay.toFixed(2)),
    monthlyCad: Number((cadPerDay * 30.4).toFixed(2)),
    monthlyUsd: Number((usdPerDay * 30.4).toFixed(2)),
    displayDaily: currency === "USD" ? `$${usdPerDay.toFixed(2)} USD/day` : `$${cadPerDay.toFixed(2)} CAD/day`,
  };
}

/* ── Hardware Rig Telemetry Normalizers (Bitaxe/AxeOS & CGMiner/Antminer/WhatsMiner/Braiins) ── */
export function parseBitaxeSystemInfo(ip, raw, nowMs = Date.now()) {
  if (!raw || typeof raw !== "object") return null;
  const hashrateGhs = Number(raw.hashRate) || 0;
  const tempC = Number(raw.temp ?? raw.vrTemp ?? 0) || 0;
  const bestDiff = parseDifficultyString(raw.bestDiff);
  const bestSessionDiff = parseDifficultyString(raw.bestSessionDiff);
  const sharesAccepted = Math.max(0, Math.floor(Number(raw.sharesAccepted) || 0));
  const sharesRejected = Math.max(0, Math.floor(Number(raw.sharesRejected) || 0));
  const powerW = Number(raw.power) || 0;
  const fanRpm = Math.max(0, Math.round(Number(raw.fanrpm ?? raw.fanRpm ?? 0) || 0));
  const uptimeSec = Math.max(0, Math.floor(Number(raw.uptimeSeconds) || 0));
  const model = String(raw.ASICModel || raw.boardVersion || "Bitaxe / AxeOS").slice(0, 48);
  const hostname = String(raw.hostname || `bitaxe-${String(ip).split(".").pop()}`).slice(0, 48);
  const stratumHost = String(raw.stratumURL || "").trim();
  const stratumPort = raw.stratumPort ? `:${raw.stratumPort}` : "";
  const poolUrl = stratumHost ? `${stratumHost}${stratumPort}` : "Solo Stratum";
  const worker = String(raw.stratumUser || "").slice(0, 96);
  const status = tempC >= 75 ? "overheat" : "online";

  return {
    id: `axeos:${ip}`,
    ip: String(ip),
    protocol: "axeos_http",
    protocolLabel: "Bitaxe / AxeOS",
    model,
    hostname,
    hashrateGhs: Number(hashrateGhs.toFixed(2)),
    hashrateText: formatHashrateGhs(hashrateGhs),
    bestDiff,
    bestDiffText: formatDifficulty(bestDiff),
    bestSessionDiff,
    bestSessionDiffText: formatDifficulty(bestSessionDiff),
    sharesAccepted,
    sharesRejected,
    tempC: Number(tempC.toFixed(1)),
    fanRpm,
    powerW: Number(powerW.toFixed(1)),
    poolUrl,
    worker,
    uptimeSec,
    uptimeText: formatUptime(uptimeSec),
    status,
    lastSeenMs: nowMs,
  };
}

export function parseCgminerResponses(ip, summaryRaw, devsRaw = null, poolsRaw = null, nowMs = Date.now()) {
  const summary = Array.isArray(summaryRaw?.SUMMARY) ? summaryRaw.SUMMARY[0] : null;
  if (!summary || typeof summary !== "object") return null;

  let hashrateGhs = 0;
  if (Number.isFinite(Number(summary["GHS 5s"]))) {
    hashrateGhs = Number(summary["GHS 5s"]);
  } else if (Number.isFinite(Number(summary["GHS av"]))) {
    hashrateGhs = Number(summary["GHS av"]);
  } else if (Number.isFinite(Number(summary["MHS 5s"]))) {
    hashrateGhs = Number(summary["MHS 5s"]) / 1000;
  } else if (Number.isFinite(Number(summary["MHS av"]))) {
    hashrateGhs = Number(summary["MHS av"]) / 1000;
  }

  const devs = Array.isArray(devsRaw?.DEVS) ? devsRaw.DEVS : [];
  let maxTemp = 0;
  let fanRpm = 0;
  for (const d of devs) {
    const t = Number(d.Temperature ?? d["Chip Temp Max"] ?? d.temp ?? 0) || 0;
    if (t > maxTemp) maxTemp = t;
    const f = Number(d["Fan Speed In"] ?? d.Fan ?? d.fan ?? 0) || 0;
    if (f > fanRpm) fanRpm = f;
  }

  const pools = Array.isArray(poolsRaw?.POOLS) ? poolsRaw.POOLS : [];
  const activePool = pools.find((p) => p.Status === "Alive" && p.Stratum) || pools[0] || {};
  const statusObj = Array.isArray(summaryRaw?.STATUS) ? summaryRaw.STATUS[0] : {};
  const desc = String(statusObj?.Description || "ASIC CGMiner").slice(0, 48);

  const bestDiff = parseDifficultyString(summary["Best Share"] ?? 0);
  const sharesAccepted = Math.max(0, Math.floor(Number(summary.Accepted) || 0));
  const sharesRejected = Math.max(0, Math.floor(Number(summary.Rejected) || 0));
  const uptimeSec = Math.max(0, Math.floor(Number(summary.Elapsed) || 0));
  const powerW = Number(summary.Power ?? summary["Power Consumption"] ?? 0) || 0;
  const status = maxTemp >= 80 ? "overheat" : "online";

  return {
    id: `cgminer:${ip}`,
    ip: String(ip),
    protocol: "cgminer_tcp",
    protocolLabel: "ASIC · CGMiner :4028",
    model: desc,
    hostname: `asic-${String(ip).split(".").pop()}`,
    hashrateGhs: Number(hashrateGhs.toFixed(2)),
    hashrateText: formatHashrateGhs(hashrateGhs),
    bestDiff,
    bestDiffText: formatDifficulty(bestDiff),
    bestSessionDiff: bestDiff,
    bestSessionDiffText: formatDifficulty(bestDiff),
    sharesAccepted,
    sharesRejected,
    tempC: Number(maxTemp.toFixed(1)),
    fanRpm: Math.round(fanRpm),
    powerW: Number(powerW.toFixed(1)),
    poolUrl: String(activePool.URL || "Stratum Pool").slice(0, 96),
    worker: String(activePool.User || "").slice(0, 96),
    uptimeSec,
    uptimeText: formatUptime(uptimeSec),
    status,
    lastSeenMs: nowMs,
  };
}

/* ── Live Public & Own Solo Pool Stats Normalizers ── */
export function parseCkpoolStats(address, raw, poolId = "ckpool_solo", nowMs = Date.now()) {
  if (!raw || typeof raw !== "object") return null;
  const hr5mGhs = parseHashrateTextToGhs(raw.hashrate5m || raw.hashrate1m || raw.hashrate1hr || "0");
  const hr1hGhs = parseHashrateTextToGhs(raw.hashrate1hr || "0");
  const bestEver = parseDifficultyString(raw.bestever ?? raw.bestshare ?? 0);
  const bestSession = parseDifficultyString(raw.bestshare ?? 0);
  const workerList = Array.isArray(raw.worker)
    ? raw.worker.map((w) => ({
        name: String(w.workername || "worker").split(".").pop() || "worker",
        hashrateGhs: parseHashrateTextToGhs(w.hashrate5m || w.hashrate1m || "0"),
        hashrateText: formatHashrateGhs(parseHashrateTextToGhs(w.hashrate5m || w.hashrate1m || "0")),
        bestDiff: parseDifficultyString(w.bestever ?? w.bestshare ?? 0),
        bestDiffText: formatDifficulty(parseDifficultyString(w.bestever ?? w.bestshare ?? 0)),
        online: parseHashrateTextToGhs(w.hashrate5m || w.hashrate1m || "0") > 0,
      }))
    : [];

  return {
    poolId,
    poolName: poolId === "ckpool_eu_solo" ? "CKPool EU Solo" : "CKPool Solo BTC",
    poolMode: "solo",
    coin: "btc",
    address: String(address),
    hashrateGhs: Number(hr5mGhs.toFixed(2)),
    hashrateText: formatHashrateGhs(hr5mGhs),
    hashrate1hText: formatHashrateGhs(hr1hGhs),
    workersOnline: Number(raw.workers) || workerList.filter((w) => w.online).length,
    shares: Math.max(0, Math.floor(Number(raw.shares) || 0)),
    bestDiff: bestEver,
    bestDiffText: formatDifficulty(bestEver),
    bestSessionDiff: bestSession,
    bestSessionDiffText: formatDifficulty(bestSession),
    lastShareSec: Number(raw.lastshare) || null,
    workers: workerList,
    fetchedAt: nowMs,
  };
}

export function parsePublicPoolStats(address, raw, nowMs = Date.now()) {
  if (!raw || typeof raw !== "object") return null;
  const rawWorkers = Array.isArray(raw.workers) ? raw.workers : [];
  let totalGhs = 0;
  const workers = rawWorkers.map((w) => {
    const ghs = (Number(w.hashRate) || 0) / 1e9;
    totalGhs += ghs;
    const bd = parseDifficultyString(w.bestDifficulty ?? 0);
    return {
      name: String(w.name || w.sessionId || "rig"),
      hashrateGhs: Number(ghs.toFixed(2)),
      hashrateText: formatHashrateGhs(ghs),
      bestDiff: bd,
      bestDiffText: formatDifficulty(bd),
      online: ghs > 0,
    };
  });
  const bestDiff = parseDifficultyString(raw.bestDifficulty ?? 0);
  return {
    poolId: "public_pool",
    poolName: "Public Pool BTC Solo",
    poolMode: "solo",
    coin: "btc",
    address: String(address),
    hashrateGhs: Number(totalGhs.toFixed(2)),
    hashrateText: formatHashrateGhs(totalGhs),
    hashrate1hText: formatHashrateGhs(totalGhs),
    workersOnline: Number(raw.workersCount) || workers.length,
    shares: workers.length,
    bestDiff,
    bestDiffText: formatDifficulty(bestDiff),
    bestSessionDiff: bestDiff,
    bestSessionDiffText: formatDifficulty(bestDiff),
    lastShareSec: null,
    workers,
    fetchedAt: nowMs,
  };
}

export function parseHashcadeOwnPoolStats(address, raw, nowMs = Date.now()) {
  if (!raw || typeof raw !== "object") return null;
  const ghs = Number(raw.hashrateGhs) || parseHashrateTextToGhs(raw.hashrate5m || raw.hashrate || "0");
  const bestDiff = parseDifficultyString(raw.bestDiff ?? raw.bestever ?? raw.bestshare ?? 0);
  const workers = Array.isArray(raw.workers)
    ? raw.workers.map((w) => ({
        name: String(w.name || "rig"),
        hashrateGhs: Number(w.hashrateGhs) || 0,
        hashrateText: formatHashrateGhs(Number(w.hashrateGhs) || 0),
        bestDiff: parseDifficultyString(w.bestDiff ?? 0),
        bestDiffText: formatDifficulty(parseDifficultyString(w.bestDiff ?? 0)),
        online: w.online !== false,
      }))
    : [];

  return {
    poolId: "hashcade_ca_solo",
    poolName: String(raw.poolName || "HASHCADE Canada Solo Pool"),
    poolMode: ["solo", "pplns", "fpps"].includes(raw.poolMode) ? raw.poolMode : "solo",
    feePct: Number.isFinite(Number(raw.feePct)) ? Number(raw.feePct) : 1.0,
    coin: String(raw.coin || "btc").toLowerCase(),
    address: String(address),
    hashrateGhs: Number(ghs.toFixed(2)),
    hashrateText: formatHashrateGhs(ghs),
    hashrate1hText: formatHashrateGhs(Number(raw.hashrate1hGhs) || ghs),
    workersOnline: Number(raw.workersOnline) || workers.filter((w) => w.online).length,
    shares: Math.max(0, Math.floor(Number(raw.shares) || 0)),
    bestDiff,
    bestDiffText: formatDifficulty(bestDiff),
    bestSessionDiff: parseDifficultyString(raw.bestSessionDiff ?? bestDiff),
    bestSessionDiffText: formatDifficulty(parseDifficultyString(raw.bestSessionDiff ?? bestDiff)),
    lastShareSec: Number(raw.lastShareSec) || null,
    workers,
    // Phase 2 pooled mining readiness fields (null/0 in Phase 1 solo mode)
    pendingPayoutBtc: Number(raw.pendingPayoutBtc) || 0,
    payoutCurrency: raw.payoutCurrency === "CAD" ? "CAD" : "BTC",
    fetchedAt: nowMs,
  };
}

export function parseTwoMinersSoloStats(coin, address, raw, nowMs = Date.now()) {
  if (!raw || typeof raw !== "object") return null;
  const ghs = (Number(raw.currentHashrate) || 0) / 1e9;
  const workersMap = raw.workers && typeof raw.workers === "object" ? raw.workers : {};
  const workers = Object.entries(workersMap).map(([name, w]) => {
    const wGhs = (Number(w?.hr) || 0) / 1e9;
    return {
      name,
      hashrateGhs: Number(wGhs.toFixed(2)),
      hashrateText: formatHashrateGhs(wGhs),
      bestDiff: 0,
      bestDiffText: "—",
      online: !w?.offline,
    };
  });
  return {
    poolId: "twominers_solo",
    poolName: `2Miners SOLO (${String(coin || "btc").toUpperCase()})`,
    poolMode: "solo",
    coin: String(coin || "btc").toLowerCase(),
    address: String(address),
    hashrateGhs: Number(ghs.toFixed(2)),
    hashrateText: formatHashrateGhs(ghs),
    hashrate1hText: formatHashrateGhs((Number(raw.hashrate) || 0) / 1e9),
    workersOnline: Number(raw.workersOnline) || workers.filter((w) => w.online).length,
    shares: Math.max(0, Math.floor(Number(raw.stats?.blocksFound) || 0)),
    bestDiff: Number(raw.stats?.roundShares) || 0,
    bestDiffText: raw.stats?.roundShares ? formatDifficulty(raw.stats.roundShares) : "Active",
    bestSessionDiff: 0,
    bestSessionDiffText: "—",
    lastShareSec: Number(raw.stats?.lastShare) || null,
    workers,
    fetchedAt: nowMs,
  };
}
