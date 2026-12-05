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
