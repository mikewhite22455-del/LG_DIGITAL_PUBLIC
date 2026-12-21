export const CAD_FX_RATE = 1.38;
export const SUPPORT_EMAIL = "lyle.gough@lg-digital.ca";
export const DOMAIN_NAME = "lg-digital.ca";

/**
 * Optional Stripe Payment Links for instant live card/Apple Pay/Google Pay checkout.
 * Paste your real Stripe Payment Link URLs from https://dashboard.stripe.com/payment-links
 * to route memberships directly to Stripe Checkout. When left blank, checkout generates
 * a verified order invoice & email dispatch summary with zero simulated card charges.
 */
export const STRIPE_PAYMENT_LINKS = {
  pro_monthly: "",
  pro_annual: "",
  elite_monthly: "",
  elite_annual: "",
  founder_lifetime: "",
};

/**
 * Merchant crypto settlement treasury configuration for LG Digital hardware orders.
 * Replace with your production Bitcoin SegWit & ERC-20/Base USDC settlement addresses.
 */
export const CRYPTO_PAYMENT_ASSETS = {
  BTC: {
    code: "BTC",
    coinId: "bitcoin",
    name: "Bitcoin",
    network: "Bitcoin Mainnet (SegWit)",
    address: "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
    decimals: 8,
    confirmations: "2 network confirmations (~20 min)",
  },
  USDC: {
    code: "USDC",
    coinId: "usd-coin",
    name: "USD Coin",
    network: "Ethereum / Base (ERC-20 USDC)",
    address: "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
    usdcContract: "0xA0b86991c6218b36c1d19D4a2e9Eb0cE3606eB48",
    decimals: 2,
    confirmations: "Instant finality (~15 sec on Base / ~2 min on ETH)",
  },
};

export const MEMBERSHIP_TIERS = [
  {
    id: "starter",
    name: "Starter Desk",
    badge: "FREE ACCESS",
    tagline: "Core market telemetry, paper trading, and PoW miner quotes.",
    monthlyUsd: 0,
    annualUsd: 0,
    highlighted: false,
    ctaLabel: "Start Free in App",
    features: [
      "Live Crypto Fear & Greed Index Gauge",
      "Real-Time Tri-Exchange Spot Price Feeds & CoinDesk Wire",
      "Paper Trading Ticket & Quant Strategy Previews",
      "Universal Multi-Coin Miner PoW Quotes",
    ],
  },
  {
    id: "pro",
    name: "Pro Trader",
    badge: "MOST POPULAR",
    tagline: "Full scanning, live TradingView backtesting, arbitrage, and AI Copilot.",
    monthlyUsd: 29.99,
    annualUsd: 287.90,
    highlighted: true,
    ctaLabel: "Add Pro Trader to Cart",
    features: [
      "Full Adaptive USD/CAD Whole-Exchange Profit Scanner",
      "Unlimited Live TradingView Charts & Indicator Backtester",
      "Cross-Exchange Arbitrage Depth Scanner & Alerts",
      "Official Sports League Edge, De-Vig & Kelly Calculators",
      "AI Quant Copilot Trading Advisor",
    ],
  },
  {
    id: "elite",
    name: "Elite Desk",
    badge: "FULL ACCESS",
    tagline: "Priority execution insights, multi-rig miner desk, and VIP signals.",
    monthlyUsd: 79.99,
    annualUsd: 767.90,
    highlighted: false,
    ctaLabel: "Add Elite Desk to Cart",
    features: [
      "Everything in Pro Trader + Priority Execution Insights",
      "Multi-Exchange Adaptive Autopilot & Custom Stop Schedules",
      "Push, Email & Webhook Price Trigger Routing",
      "Multi-Rig Universal ASIC/GPU Miner Portfolio Tools",
      "VIP Telegram Signals & Commercial Member Support",
    ],
  },
];

export const FOUNDER_LIFETIME_PASS = {
  id: "founder_lifetime",
  name: "Lifetime Founder Pass",
  badge: "LIMITED EARLY-ADOPTER · ONE-TIME",
  priceUsd: 299,
  compareAnnualUsd: 767.90,
  tagline: "Pay once, own full Elite Desk access forever across Android & web — zero recurring monthly or annual renewals.",
  features: [
    "All Elite Desk features unlocked permanently (saves $767+/yr vs Elite Annual)",
    "Includes every future exchange adapter, scanner upgrade & AI Copilot release",
    "Verified Founder Pass badge + priority access to new desktop & mobile tools",
    "One-time checkout via BTC, USDC, CAD/USD Invoice, or Stripe Payment Link",
  ],
};

export const CONCIERGE_SESSIONS = [
  {
    id: "concierge_quickstart",
    name: "API & App Quick-Start Call",
    badge: "30 MIN · 1-ON-1 VIDEO",
    durationLabel: "30-minute live screen-share",
    priceUsd: 49,
    highlighted: false,
    tagline: "Go from zero to paper-tested, trade-only API setup on your preferred exchange in half an hour.",
    ctaLabel: "Book Quick-Start ($49)",
    features: [
      "Guided Android app & Paper Mode walkthrough",
      "Create trade-only API keys (Withdrawals OFF) on Kraken Pro, Coinbase, or NDAX",
      "Verify live balance sync, Spread Guard & Stop-Loss defaults",
      "Written post-call setup summary sent to your email",
    ],
  },
  {
    id: "concierge_pro_setup",
    name: "Pro Desk, Risk & Tax Calibration",
    badge: "MOST POPULAR · 60 MIN",
    durationLabel: "60-minute deep-dive session",
    priceUsd: 99,
    highlighted: true,
    tagline: "Complete multi-exchange setup, custom risk guards, cold-wallet tracking, and CSV tax workflow.",
    ctaLabel: "Book Pro Calibration ($99)",
    features: [
      "Everything in Quick-Start across up to 3 connected exchanges",
      "Calibrate Exit-Only Drawdown Lock, DCA cadence & Price Alerts",
      "Configure Watch-Only Cold Wallets (Ledger/Trezor public addresses)",
      "1-tap CSV export walkthrough for Koinly / CoinTracker CRA & IRS filing",
    ],
  },
  {
    id: "concierge_asic_blueprint",
    name: "ASIC Rig, Pool & Hosting Blueprint",
    badge: "60 MIN · MINING OPERATOR",
    durationLabel: "60-minute hardware & pool session",
    priceUsd: 149,
    highlighted: false,
    tagline: "Hands-on ASIC procurement, 240V home or colocation hosting ROI audit, and mining pool setup.",
    ctaLabel: "Book ASIC Blueprint ($149)",
    features: [
      "Live kWh electricity & ROI break-even review (BTC, Kaspa, LTC+DOGE)",
      "Home 240V PDU/breaker checklist vs. Compass/Simple Mining colocation",
      "Step-by-step pool setup (F2Pool, ViaBTC, Braiins OS+)",
      "Direct priority quote credit on any LG Digital ASIC Miner Store order",
    ],
  },
];

export const MINER_CATEGORIES = [
  { id: "all", label: "All Hardware" },
  { id: "sha256", label: "Bitcoin SHA-256" },
  { id: "kheavyhash", label: "Kaspa kHeavyHash" },
  { id: "scrypt", label: "Scrypt LTC/DOGE" },
  { id: "home", label: "Home / Silent" },
  { id: "accessories", label: "Accessories & PDUs" },
];

export const MINER_PRODUCTS = [
  {
    id: "antminer-z15-pro",
    name: "Bitmain Antminer Z15 Pro",
    brand: "Bitmain",
    category: "equihash",
    tags: ["equihash", "zec"],
    algorithm: "Equihash 192,7",
    coinId: "zcash",
    coinSymbol: "ZEC",
    hashrate: "840 kSol/s",
    wattage: 2780,
    efficiency: "3.3 J/kSol",
    noiseDb: "75 dB",
    voltage: "220-277V",
    priceUsd: 2890,
    stockStatus: "In Stock · Ships from Canada",
    badge: "ZEC ASIC",
    visualType: "rack-asic",
    dailyCoinYield: 0.0325,
    summary: "Dedicated Equihash 192,7 Zcash ASIC — paired with NiceHash × ViaBTC compare in the Android Miner desk.",
  },
  {
    id: "antminer-s21-pro",
    name: "Bitmain Antminer S21 Pro",
    brand: "Bitmain",
    category: "sha256",
    tags: ["sha256"],
    algorithm: "SHA-256",
    coinId: "bitcoin",
    coinSymbol: "BTC",
    hashrate: "234 TH/s",
    wattage: 3510,
    efficiency: "15.0 J/TH",
    noiseDb: "75 dB",
    voltage: "220-277V",
    priceUsd: 4290,
    stockStatus: "In Stock · Ships from Canada",
    badge: "FLAGSHIP BTC",
    visualType: "rack-asic",
    dailyCoinYield: 0.000142,
    summary: "High-efficiency industrial Bitcoin miner tuned for low-cost hydro and commercial rack deployments.",
  },
  {
    id: "antminer-s21-xp",
    name: "Bitmain Antminer S21 XP",
    brand: "Bitmain",
    category: "sha256",
    tags: ["sha256"],
    algorithm: "SHA-256",
    coinId: "bitcoin",
    coinSymbol: "BTC",
    hashrate: "270 TH/s",
    wattage: 3645,
    efficiency: "13.5 J/TH",
    noiseDb: "76 dB",
    voltage: "220-277V",
    // Dec 21 Yes Mining cost + 25%; CAD from the same supplier snapshot.
    priceUsd: 3408.75,
    priceCadCents: 490655,
    stockStatus: "Pre-Order · Batch Allocation",
    badge: "13.5 J/TH ULTRA",
    visualType: "rack-asic",
    dailyCoinYield: 0.000164,
    summary: "Next-generation air-cooled SHA-256 efficiency leader built to maximize net margin across difficulty cycles.",
  },
  {
    id: "whatsminer-m60s",
    name: "MicroBT WhatsMiner M60S",
    brand: "MicroBT",
    category: "sha256",
    tags: ["sha256"],
    algorithm: "SHA-256",
    coinId: "bitcoin",
    coinSymbol: "BTC",
    hashrate: "186 TH/s",
    wattage: 3440,
    efficiency: "18.5 J/TH",
    noiseDb: "75 dB",
    voltage: "220-240V",
    priceUsd: 3190,
    stockStatus: "In Stock · Ready to Dispatch",
    badge: "COLD-CLIMATE WORKHORSE",
    visualType: "rack-asic",
    dailyCoinYield: 0.000113,
    summary: "Rugged single-chassis industrial chassis favored by Canadian farms for thermal stability and high uptime.",
  },
  {
    id: "antminer-l9-16g",
    name: "Bitmain Antminer L9 (16 GH/s)",
    brand: "Bitmain",
    category: "scrypt",
    tags: ["scrypt"],
    algorithm: "Scrypt",
    coinId: "dogecoin",
    coinSymbol: "LTC + DOGE",
    hashrate: "16 GH/s",
    wattage: 3360,
    efficiency: "0.21 J/MH",
    noiseDb: "75 dB",
    voltage: "220-277V",
    // Dec 21 Yes Mining cost + 25%; CAD from the same supplier snapshot.
    priceUsd: 2937.50,
    priceCadCents: 422824,
    stockStatus: "Limited Allocation",
    badge: "MERGED LTC + DOGE",
    visualType: "rack-asic",
    dailyCoinYield: 108,
    summary: "Flagship Scrypt ASIC delivering simultaneous Litecoin and Dogecoin merged-mining rewards.",
  },
  {
    id: "iceriver-ks5l",
    name: "IceRiver KS5L (12 TH/s)",
    brand: "IceRiver",
    category: "kheavyhash",
    tags: ["kheavyhash"],
    algorithm: "kHeavyHash",
    coinId: "kaspa",
    coinSymbol: "KAS",
    hashrate: "12 TH/s",
    wattage: 3400,
    efficiency: "283 J/TH",
    noiseDb: "75 dB",
    voltage: "200-240V",
    priceUsd: 2890,
    stockStatus: "In Stock · Ships from Canada",
    badge: "KASPA RACK",
    visualType: "rack-asic",
    dailyCoinYield: 78,
    summary: "Dedicated kHeavyHash Kaspa ASIC engineered for dense rack operations and rapid block DAG rewards.",
  },
  {
    id: "iceriver-ks0-ultra",
    name: "IceRiver KS0 Ultra",
    brand: "IceRiver",
    category: "home",
    tags: ["home", "kheavyhash"],
    algorithm: "kHeavyHash",
    coinId: "kaspa",
    coinSymbol: "KAS",
    hashrate: "400 GH/s",
    wattage: 100,
    efficiency: "250 J/TH",
    noiseDb: "15 dB",
    voltage: "110-240V PSU Incl.",
    priceUsd: 349,
    stockStatus: "In Stock · Ships in 48h",
    badge: "WHISPER DESK",
    visualType: "desk-box",
    dailyCoinYield: 2.6,
    summary: "Compact 100W desktop Kaspa miner with standard North American wall power and near-silent cooling.",
  },
  {
    id: "avalon-nano-3s",
    name: "Canaan Avalon Nano 3S",
    brand: "Canaan",
    category: "home",
    tags: ["home", "sha256"],
    algorithm: "SHA-256",
    coinId: "bitcoin",
    coinSymbol: "BTC",
    hashrate: "6 TH/s",
    wattage: 140,
    efficiency: "23.3 J/TH",
    noiseDb: "34 dB",
    voltage: "USB-C PD 140W Incl.",
    priceUsd: 269,
    stockStatus: "In Stock · Ships in 48h",
    badge: "HOME DESK HEATER",
    visualType: "desk-box",
    dailyCoinYield: 0.0000036,
    summary: "Plug-and-play bedroom and office Bitcoin miner that gently warms your workspace while stacking sats.",
  },
  {
    id: "bitaxe-gamma-601",
    name: "Bitaxe Gamma 601 Solo Miner",
    brand: "Open-Source ASIC",
    category: "home",
    tags: ["home", "sha256"],
    algorithm: "SHA-256 Solo",
    coinId: "bitcoin",
    coinSymbol: "BTC",
    hashrate: "1.2 TH/s",
    wattage: 18,
    efficiency: "15.0 J/TH",
    noiseDb: "24 dB",
    voltage: "5V DC PSU Incl.",
    priceUsd: 189,
    stockStatus: "In Stock · Ships in 48h",
    badge: "OPEN-SOURCE SOLO",
    visualType: "solo-mini",
    dailyCoinYield: 0.00000073,
    summary: "BM1370-powered open-source desktop Bitcoin solo lottery miner with OLED telemetry display and Wi-Fi UI.",
  },
  {
    id: "lg-smart-pdu-240v",
    name: "LG 240V 30A Metered Mining PDU",
    brand: "LG Digital Hardware",
    category: "accessories",
    tags: ["accessories"],
    algorithm: "Infrastructure",
    coinId: null,
    coinSymbol: "240V / 30A",
    hashrate: "7.2 kW Max",
    wattage: 0,
    efficiency: "8x C13 · 2x C19",
    noiseDb: "0 dB",
    voltage: "L6-30P Input",
    priceUsd: 229,
    stockStatus: "In Stock · Ships in 48h",
    badge: "FARM ESSENTIAL",
    visualType: "pdu-unit",
    dailyCoinYield: 0,
    summary: "Heavy-duty metered 240V rack PDU with live digital amperage/wattage screen and dual-breaker protection.",
  },
  {
    id: "asic-silencer-box",
    name: "Acoustic ASIC Silencer Enclosure",
    brand: "LG Digital Hardware",
    category: "accessories",
    tags: ["accessories", "home"],
    algorithm: "Noise Control",
    coinId: null,
    coinSymbol: "-29 dB Kit",
    hashrate: "Up to 3.8 kW",
    wattage: 0,
    efficiency: "200mm Exhaust",
    noiseDb: "~46 dB Output",
    voltage: "Universal Fit",
    priceUsd: 389,
    stockStatus: "In Stock · Ships in 3-5d",
    badge: "HOME GARAGE READY",
    visualType: "silencer-box",
    dailyCoinYield: 0,
    summary: "Insulated steel acoustic cabinet with 200mm inline duct flanges to run S21/M60/KS5/L9 rigs quietly at home.",
  },
];

export const FALLBACK_PRICES_USD = {
  bitcoin: 92000,
  ethereum: 3100,
  solana: 195,
  kaspa: 0.12,
  litecoin: 105,
  dogecoin: 0.24,
  cardano: 0.85,
  xrp: 2.35,
  zcash: 840,
};

export function convertPrice(usdAmount, currency = "USD") {
  const safe = Number.isFinite(usdAmount) ? usdAmount : 0;
  return currency === "CAD" ? safe * CAD_FX_RATE : safe;
}

export function formatCurrency(usdAmount, currency = "USD", maxDecimals = 2) {
  return formatAmount(convertPrice(usdAmount, currency), currency, maxDecimals);
}

function formatAmount(amount, currency, maxDecimals = 2) {
  const formatted = new Intl.NumberFormat(currency === "CAD" ? "en-CA" : "en-US", {
    style: "currency",
    currency,
    minimumFractionDigits: maxDecimals === 0 ? 0 : Math.min(2, maxDecimals),
    maximumFractionDigits: maxDecimals,
  }).format(amount);
  return currency === "CAD" ? `${formatted} CAD` : formatted;
}

export function formatMinerPrice(product, currency = "USD") {
  return currency === "CAD" && Number.isSafeInteger(product.priceCadCents)
    ? formatAmount(product.priceCadCents / 100, currency)
    : formatCurrency(product.priceUsd, currency, Number.isSafeInteger(product.priceCadCents) ? 2 : 0);
}

function refreshedMinerLine(entry) {
  if (entry.type !== "hardware") return entry;
  const priced = MINER_PRODUCTS.find(p =>
    Number.isSafeInteger(p.priceCadCents) && entry.sku === `miner-${p.id}`);
  return priced ? { ...entry, unitPriceUsd: priced.priceUsd, priceCadCents: priced.priceCadCents } : entry;
}

export function refreshMinerCartPrices(cart) {
  return cart.map(refreshedMinerLine);
}

export function formatCartLine(entry, currency = "USD") {
  const line = refreshedMinerLine(entry);
  return formatAmount(currency === "CAD" && Number.isSafeInteger(line.priceCadCents)
    ? line.priceCadCents * line.quantity / 100
    : convertPrice(line.unitPriceUsd * line.quantity, currency), currency);
}

export function formatCartTotal(totals, currency = "USD", subtotal = false) {
  return formatAmount(currency === "CAD"
    ? (subtotal ? totals.subtotalCad : totals.totalCad)
    : (subtotal ? totals.subtotalUsd : totals.totalUsd), currency);
}

export function estimateMinerDaily(product, livePricesMap = {}, kwhRateUsd = 0.08) {
  if (!product || !product.coinId || product.wattage <= 0) {
    return {
      isMiningHardware: false,
      grossUsd: 0,
      powerCostUsd: 0,
      netDailyUsd: 0,
      netMonthlyUsd: 0,
      usedLivePrice: false,
    };
  }
  const live = livePricesMap[product.coinId];
  const usedLivePrice = Number.isFinite(live) && live > 0;
  const unitPrice = usedLivePrice ? live : (FALLBACK_PRICES_USD[product.coinId] || 0);
  const grossUsd = product.dailyCoinYield * unitPrice;
  const safeKwh = Number.isFinite(kwhRateUsd) && kwhRateUsd >= 0 ? kwhRateUsd : 0.08;
  const powerCostUsd = (product.wattage / 1000) * 24 * safeKwh;
  const netDailyUsd = grossUsd - powerCostUsd;
  return {
    isMiningHardware: true,
    grossUsd,
    powerCostUsd,
    netDailyUsd,
    netMonthlyUsd: netDailyUsd * 30,
    usedLivePrice,
  };
}

export function addToCart(cart, item) {
  if (!item || typeof item.sku !== "string" || !item.sku) {
    throw new Error("Invalid cart item.");
  }
  const unitPriceUsd = Number(item.unitPriceUsd);
  if (!Number.isFinite(unitPriceUsd) || unitPriceUsd < 0) {
    throw new Error("Invalid item price.");
  }
  const next = refreshMinerCartPrices(cart.map(entry => ({ ...entry })));
  const existing = next.find(entry => entry.sku === item.sku);
  if (existing) {
    if (existing.type === "membership") {
      existing.quantity = 1;
    } else {
      existing.quantity = Math.min(99, existing.quantity + 1);
    }
    return next;
  }
  // Keep only one membership tier in the cart at a time
  const filtered = item.type === "membership"
    ? next.filter(entry => entry.type !== "membership")
    : next;
  filtered.push({
    sku: item.sku,
    name: String(item.name || "Item"),
    subtitle: String(item.subtitle || ""),
    type: item.type === "membership" ? "membership" : "hardware",
    unitPriceUsd,
    quantity: 1,
    stripeKey: item.stripeKey || "",
  });
  return refreshMinerCartPrices(filtered);
}

export function updateCartQuantity(cart, sku, delta) {
  const next = [];
  for (const entry of cart) {
    if (entry.sku !== sku) {
      next.push({ ...entry });
      continue;
    }
    const target = entry.type === "membership" ? (delta < 0 ? 0 : 1) : entry.quantity + delta;
    if (target > 0) {
      next.push({ ...entry, quantity: Math.min(99, target) });
    }
  }
  return next;
}

export function computeCartTotals(cart, shippingRegion = "canada") {
  let subtotalUsd = 0;
  let subtotalCadCents = 0;
  let hardwareSubtotalUsd = 0;
  let hardwareUnits = 0;
  let itemCount = 0;
  let hasHardware = false;
  let hasMembership = false;

  for (const rawEntry of cart) {
    const entry = refreshedMinerLine(rawEntry);
    const qty = Math.max(0, Math.min(99, Math.trunc(Number(entry.quantity) || 0)));
    if (qty <= 0) continue;
    const lineTotal = entry.unitPriceUsd * qty;
    subtotalUsd += lineTotal;
    subtotalCadCents += Number.isSafeInteger(entry.priceCadCents)
      ? entry.priceCadCents * qty : Math.round(convertPrice(lineTotal, "CAD") * 100);
    itemCount += qty;
    if (entry.type === "hardware") {
      hasHardware = true;
      hardwareSubtotalUsd += lineTotal;
      hardwareUnits += qty;
    } else {
      hasMembership = true;
    }
  }

  let shippingUsd = 0;
  if (hasHardware) {
    if (shippingRegion === "pickup") {
      shippingUsd = 0;
    } else if (hardwareSubtotalUsd >= 3500) {
      shippingUsd = 0;
    } else if (shippingRegion === "us") {
      shippingUsd = 65 + Math.max(0, hardwareUnits - 1) * 25;
    } else {
      shippingUsd = 39 + Math.max(0, hardwareUnits - 1) * 18;
    }
  }

  return {
    itemCount,
    hasHardware,
    hasMembership,
    subtotalUsd,
    subtotalCad: subtotalCadCents / 100,
    totalCad: (subtotalCadCents + Math.round(convertPrice(shippingUsd, "CAD") * 100)) / 100,
    shippingUsd,
    totalUsd: subtotalUsd + shippingUsd,
    freeShippingUnlocked: hasHardware && hardwareSubtotalUsd >= 3500 && shippingRegion !== "pickup",
  };
}

export function generateOrderReference(nowMs = Date.now()) {
  const stamp = new Date(nowMs).toISOString().slice(2, 10).replace(/-/g, "");
  const suffix = String(Math.abs(nowMs) % 10000).padStart(4, "0");
  return `LGD-${stamp}-${suffix}`;
}

/**
 * Computes real-time BTC or USDC crypto settlement amounts and standards-compliant
 * wallet payment URIs (BIP-21 for BTC, EIP-681 ERC-20 transfer for USDC).
 */
export function computeCryptoPaymentQuote(totalUsd, assetCode = "BTC", livePricesMap = {}, orderRef = "") {
  const safeUsd = Number.isFinite(totalUsd) && totalUsd > 0 ? Math.round(totalUsd * 100) / 100 : 0;
  const code = String(assetCode || "BTC").toUpperCase() === "USDC" ? "USDC" : "BTC";
  const cfg = CRYPTO_PAYMENT_ASSETS[code];
  const ref = String(orderRef || "").trim();

  if (code === "USDC") {
    const liveRate = Number(livePricesMap["usd-coin"] ?? livePricesMap.usdc);
    const usedLivePrice = Number.isFinite(liveRate) && liveRate > 0.9 && liveRate < 1.1;
    const unitPriceUsd = usedLivePrice ? liveRate : 1.0;
    const cryptoAmount = safeUsd > 0 ? Math.round((safeUsd / unitPriceUsd) * 100) / 100 : 0;
    const cryptoAmountFormatted = cryptoAmount.toFixed(2);
    const atomicUnits = Math.round(cryptoAmount * 1_000_000);
    const paymentUri = `ethereum:${cfg.usdcContract}/transfer?address=${cfg.address}&uint256=${atomicUnits}`;
    return {
      asset: "USDC",
      name: cfg.name,
      network: cfg.network,
      address: cfg.address,
      confirmations: cfg.confirmations,
      totalUsd: safeUsd,
      unitPriceUsd,
      usedLivePrice,
      cryptoAmount,
      cryptoAmountFormatted,
      paymentUri,
    };
  }

  const liveBtc = Number(livePricesMap.bitcoin);
  const usedLivePrice = Number.isFinite(liveBtc) && liveBtc > 0;
  const unitPriceUsd = usedLivePrice ? liveBtc : FALLBACK_PRICES_USD.bitcoin;
  const cryptoAmount = safeUsd > 0 && unitPriceUsd > 0 ? safeUsd / unitPriceUsd : 0;
  const cryptoAmountFormatted = cryptoAmount.toFixed(8);
  const params = new URLSearchParams();
  if (cryptoAmount > 0) params.set("amount", cryptoAmountFormatted);
  params.set("label", "LG Digital Hardware");
  if (ref) params.set("message", `Order ${ref}`);
  const paymentUri = `bitcoin:${cfg.address}?${params.toString()}`;

  return {
    asset: "BTC",
    name: cfg.name,
    network: cfg.network,
    address: cfg.address,
    confirmations: cfg.confirmations,
    totalUsd: safeUsd,
    unitPriceUsd,
    usedLivePrice,
    cryptoAmount,
    cryptoAmountFormatted,
    paymentUri,
  };
}
