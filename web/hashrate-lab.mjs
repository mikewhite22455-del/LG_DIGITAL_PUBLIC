/** NiceHash-style hashrate buyer calculate & compare helpers (sample market data). */

export const BUYER_FEE_RATE = 0.03;
export const ORDER_CREATE_FEE = 0.00001;

export const COINS = [
  {
    id: "btc",
    name: "Bitcoin",
    ticker: "BTC",
    algorithm: "SHA256AsicBoost",
    unit: "PH/s",
    marketPrice: 0.000412,
    poolRevenue: 0.000445,
    available: 820,
  },
  {
    id: "ltc",
    name: "Litecoin",
    ticker: "LTC",
    algorithm: "Scrypt",
    unit: "GH/s",
    marketPrice: 0.00185,
    poolRevenue: 0.00202,
    available: 340,
  },
  {
    id: "doge",
    name: "Dogecoin",
    ticker: "DOGE",
    algorithm: "Scrypt",
    unit: "GH/s",
    marketPrice: 0.00185,
    poolRevenue: 0.00198,
    available: 310,
  },
  {
    id: "xmr",
    name: "Monero",
    ticker: "XMR",
    algorithm: "RandomX",
    unit: "MH/s",
    marketPrice: 0.000092,
    poolRevenue: 0.000101,
    available: 95,
  },
  {
    id: "rvn",
    name: "Ravencoin",
    ticker: "RVN",
    algorithm: "KawPow",
    unit: "MH/s",
    marketPrice: 0.000038,
    poolRevenue: 0.000041,
    available: 420,
  },
  {
    id: "kas",
    name: "Kaspa",
    ticker: "KAS",
    algorithm: "kHeavyHash",
    unit: "TH/s",
    marketPrice: 0.000156,
    poolRevenue: 0.000171,
    available: 180,
  },
];

export function coinEdgePct(coin) {
  if (!coin?.marketPrice) return 0;
  return ((coin.poolRevenue - coin.marketPrice) / coin.marketPrice) * 100;
}

export function buildAlgoCompare(coins = COINS) {
  return coins
    .map((coin) => {
      const edgePct = coinEdgePct(coin);
      return {
        ...coin,
        edgePct,
        worthIt: false, // Sample pool payouts are not verified buy opportunities.
      };
    })
    .sort((a, b) => b.edgePct - a.edgePct);
}

export function compareHashBudget(coin, units) {
  const capped = Math.min(Math.max(units, 0), coin.available);
  const cost = coin.marketPrice * capped * (1 + BUYER_FEE_RATE);
  const revenue = coin.poolRevenue * capped;
  return {
    capped,
    cost,
    revenue,
    netDay: revenue - cost,
    edgePct: coinEdgePct(coin),
  };
}

export function calcOrderEconomics({ amountBtc, pricePerUnitDay, limit }) {
  if (pricePerUnitDay <= 0 || limit <= 0 || amountBtc <= 0) {
    return { durationHours: 0, projectedSpend: 0, buyerFee: 0, totalCost: 0 };
  }
  const spendPerHour = (pricePerUnitDay * limit) / 24;
  const durationHours = Math.min(amountBtc / spendPerHour, 10 * 24);
  const projectedSpend = Math.min(amountBtc, spendPerHour * durationHours);
  const buyerFee = projectedSpend * BUYER_FEE_RATE;
  return {
    durationHours,
    projectedSpend,
    buyerFee,
    totalCost: projectedSpend + buyerFee + ORDER_CREATE_FEE,
  };
}

export function calcProfit({
  orderSpent,
  poolPayoutBtc,
  poolFeeRate = 0.01,
  otherFees = 0,
}) {
  const buyerFee = orderSpent * BUYER_FEE_RATE;
  const totalCost = orderSpent + buyerFee + ORDER_CREATE_FEE;
  const poolFee = poolPayoutBtc * poolFeeRate;
  const netReceived = poolPayoutBtc - poolFee - otherFees;
  return {
    buyerFee,
    totalCost,
    netReceived,
    profit: netReceived - totalCost,
  };
}

export function buildHashrateCurve(coin, points = 8) {
  return Array.from({ length: points }, (_, i) => {
    const hashrate = Number((((i + 1) / points) * coin.available).toFixed(2));
    const earnings = coin.poolRevenue * hashrate;
    const cost = coin.marketPrice * hashrate * (1 + BUYER_FEE_RATE);
    return {
      hashrate,
      earnings,
      cost,
      net: earnings - cost,
    };
  });
}

/** Explain a standard BTC order using already-normalized sample rates, never a buy call. */
export function estimateBuyerFees({ marketPrice, poolRevenue, orderSpent, poolFeeRate, otherFees }) {
  if (![marketPrice, poolRevenue, orderSpent, poolFeeRate, otherFees].every(Number.isFinite)
    || marketPrice <= 0 || poolRevenue < 0 || orderSpent <= 0
    || poolFeeRate < 0 || poolFeeRate > 1 || otherFees < 0) return null;
  const poolPayoutBtc = orderSpent * (poolRevenue / marketPrice);
  if (!Number.isFinite(poolPayoutBtc)) return null;
  const result = calcProfit({ orderSpent, poolPayoutBtc, poolFeeRate, otherFees });
  const poolFee = poolPayoutBtc * poolFeeRate;
  const allInCost = result.totalCost + otherFees;
  const netPct = result.profit / allInCost * 100;
  if (![result.profit, allInCost, netPct].every(Number.isFinite)) return null;
  return { ...result, poolPayoutBtc, poolFee, allInCost, netPct };
}

export const BUYING_STEPS = [
  {
    id: "deposit",
    title: "Deposit BTC",
    body: "Fund your NiceHash wallet with Bitcoin. Hashrate is paid in BTC only; unused balance can be withdrawn anytime.",
  },
  {
    id: "coin",
    title: "Pick coin & algorithm",
    body: "Match the coin you want to mine to its Proof-of-Work algorithm. Price per unit varies by market demand.",
  },
  {
    id: "pool",
    title: "Wire a mining pool",
    body: "Register a worker on your pool, save stratum settings in My pools, then verify the connection before bidding.",
  },
  {
    id: "order",
    title: "Place the order",
    body: "Set price (priority), limit (max speed), and amount (BTC budget). Duration is derived from those three.",
  },
  {
    id: "monitor",
    title: "Monitor & adjust",
    body: "Watch accepted shares, rejects, and delta. Raise price to climb the book, refill amount, or cancel with unused BTC returned.",
  },
  {
    id: "profit",
    title: "Check real P&L",
    body: "Profit is pool payout minus spent hashrate, NiceHash’s 3% buyer fee, pool fees, and withdrawal costs — not a calculator estimate.",
  },
];

export const COMPARE_ROWS = [
  { label: "Type", cloud: "Long-term prepaid contracts", nice: "Short-term marketplace bids" },
  { label: "Duration", cloud: "Months, years, or “lifetime”", nice: "Minutes up to 10 days" },
  { label: "Payment", cloud: "Upfront lock-in", nice: "Pay only for delivered hashrate" },
  { label: "Price", cloud: "Set by the farm", nice: "Supply & demand on the open book" },
  { label: "Control", cloud: "Provider picks pool & payout", nice: "You pick pool; rewards hit your wallet" },
  { label: "Risk", cloud: "Stuck if mining goes red", nice: "Cancel anytime; unused BTC returns" },
];

export const MARKETPLACE_RULES = [
  {
    title: "Price sets priority",
    body: "On each algorithm × region book, higher BTC/unit/day climbs above lower bids. Equal prices keep older orders first.",
  },
  {
    title: "EasyMining & fixed first",
    body: "EasyMining / Business / Fixed-style orders outrank standard bids before price sorting applies within each class.",
  },
  {
    title: "You pay accepted shares",
    body: "Rejected or dead pool connections do not spend your balance the same way. Red orders usually mean the pool link failed.",
  },
];

/** Sample rival order book for buyer-rank education (not a live NiceHash feed). */
export function buildRivalBook(coin, yourPrice) {
  const base = coin.marketPrice;
  const seeds = [
    { mul: 1.08, limit: 42, age: 14, kind: "fixed" },
    { mul: 1.04, limit: 18, age: 3, kind: "standard" },
    { mul: 1.01, limit: 55, age: 9, kind: "standard" },
    { mul: 0.99, limit: 27, age: 21, kind: "standard" },
    { mul: 0.96, limit: 12, age: 2, kind: "standard" },
    { mul: 0.93, limit: 33, age: 6, kind: "standard" },
  ];
  const rivals = seeds.map((s, i) => ({
    id: `r${i}`,
    price: Number((base * s.mul).toFixed(8)),
    limit: s.limit,
    ageHours: s.age,
    kind: s.kind,
  }));
  if (yourPrice > 0) {
    rivals.push({
      id: "you",
      price: yourPrice,
      limit: 0,
      ageHours: 0,
      kind: "standard",
    });
  }
  return rivals;
}

export function sortOrderBook(orders) {
  return [...orders].sort((a, b) => {
    if (a.kind !== b.kind) return a.kind === "fixed" ? -1 : 1;
    if (b.price !== a.price) return b.price - a.price;
    return b.ageHours - a.ageHours;
  });
}

/** Synthetic 24h earnings vs cost timeline with mild difficulty drift. */
export function buildDayTimeline(coin, hashrate) {
  return Array.from({ length: 24 }, (_, hour) => {
    const wave = 1 + Math.sin((hour / 24) * Math.PI * 2) * 0.08;
    const difficultyIndex = Number((1 + Math.cos((hour / 12) * Math.PI) * 0.06).toFixed(3));
    const earnings = (coin.poolRevenue * hashrate * wave) / 24 / difficultyIndex;
    const cost = (coin.marketPrice * hashrate) / 24;
    return {
      hour: `${String(hour).padStart(2, "0")}:00`,
      earnings: Number(earnings.toFixed(8)),
      cost: Number(cost.toFixed(8)),
      difficultyIndex,
    };
  });
}

/** Deterministic variance samples — short orders swing harder than long ones. */
export function sampleVarianceOutcomes(expectedNet, hours, samples = 40) {
  const volatility = Math.max(0.15, 2.2 / Math.sqrt(Math.max(hours, 0.5)));
  return Array.from({ length: samples }, (_, i) => {
    const t = (i + 1) / (samples + 1);
    const shock = Math.sin(t * 12.7) * 0.55 + Math.cos(t * 5.3) * 0.35;
    return Number((expectedNet * (1 + shock * volatility)).toFixed(8));
  });
}
