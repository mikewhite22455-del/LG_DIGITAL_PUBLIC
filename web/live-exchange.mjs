import crypto from "node:crypto";

export const LIVE_SUPPORTED_ASSETS = [
  { id: "bitcoin", symbol: "BTC", coinbasePair: "BTC-USD", kucoinPair: "BTC-USDT" },
  { id: "ethereum", symbol: "ETH", coinbasePair: "ETH-USD", kucoinPair: "ETH-USDT" },
  { id: "solana", symbol: "SOL", coinbasePair: "SOL-USD", kucoinPair: "SOL-USDT" },
  { id: "kaspa", symbol: "KAS", coinbasePair: null, kucoinPair: "KAS-USDT" },
  { id: "litecoin", symbol: "LTC", coinbasePair: "LTC-USD", kucoinPair: "LTC-USDT" },
  { id: "dogecoin", symbol: "DOGE", coinbasePair: "DOGE-USD", kucoinPair: "DOGE-USDT" },
  { id: "cardano", symbol: "ADA", coinbasePair: "ADA-USD", kucoinPair: "ADA-USDT" },
  { id: "ripple", symbol: "XRP", coinbasePair: "XRP-USD", kucoinPair: "XRP-USDT" },
];

const SYMBOL_TO_ID = new Map(LIVE_SUPPORTED_ASSETS.map(a => [a.symbol, a.id]));
const ID_TO_ASSET = new Map(LIVE_SUPPORTED_ASSETS.map(a => [a.id, a]));

export function isRealSecret(value) {
  const s = String(value || "").trim();
  return Boolean(s) && !s.endsWith("_PLACEHOLDER") && !s.endsWith("_DEFAULT_VALUE");
}

export function getLiveExchangeStatus(env = process.env) {
  const coinbaseConfigured = isRealSecret(env.COINBASE_API_KEY) && isRealSecret(env.COINBASE_API_SECRET);
  const kucoinConfigured =
    isRealSecret(env.KUCOIN_API_KEY) &&
    isRealSecret(env.KUCOIN_API_SECRET) &&
    isRealSecret(env.KUCOIN_API_PASSPHRASE);

  return {
    coinbase: {
      venue: "coinbase",
      label: "Coinbase Advanced",
      configured: coinbaseConfigured,
      requiredSecrets: ["COINBASE_API_KEY", "COINBASE_API_SECRET"],
    },
    kucoin: {
      venue: "kucoin",
      label: "KuCoin Spot",
      configured: kucoinConfigured,
      requiredSecrets: ["KUCOIN_API_KEY", "KUCOIN_API_SECRET", "KUCOIN_API_PASSPHRASE"],
    },
  };
}

function base64Url(buf) {
  return Buffer.from(buf).toString("base64").replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function buildCoinbaseJwt(apiKey, rawPrivateKey, method, pathOnly) {
  const pem = rawPrivateKey.includes("\\n") ? rawPrivateKey.replace(/\\n/g, "\n") : rawPrivateKey;
  const now = Math.floor(Date.now() / 1000);
  const header = {
    alg: "ES256",
    kid: apiKey,
    nonce: crypto.randomBytes(16).toString("hex"),
    typ: "JWT",
  };
  const payload = {
    iss: "cdp",
    nbf: now,
    exp: now + 120,
    sub: apiKey,
    uri: `${method.toUpperCase()} api.coinbase.com${pathOnly}`,
  };
  const signingInput = `${base64Url(JSON.stringify(header))}.${base64Url(JSON.stringify(payload))}`;
  const sig = crypto.sign("sha256", Buffer.from(signingInput), {
    key: pem,
    dsaEncoding: "ieee-p1363",
  });
  return `${signingInput}.${base64Url(sig)}`;
}

function buildCoinbaseHeaders(env, method, pathWithQuery, bodyStr = "") {
  const apiKey = String(env.COINBASE_API_KEY || "").trim();
  const apiSecret = String(env.COINBASE_API_SECRET || "").trim();
  const pathOnly = pathWithQuery.split("?")[0];

  if (apiSecret.includes("BEGIN EC PRIVATE KEY") || apiSecret.includes("BEGIN PRIVATE KEY")) {
    const jwt = buildCoinbaseJwt(apiKey, apiSecret, method, pathOnly);
    return {
      Authorization: `Bearer ${jwt}`,
      "Content-Type": "application/json",
      Accept: "application/json",
      "User-Agent": "LGDigital-Web/1.0",
    };
  }

  const timestamp = String(Math.floor(Date.now() / 1000));
  const prehash = `${timestamp}${method.toUpperCase()}${pathOnly}${bodyStr}`;
  const sign = crypto.createHmac("sha256", apiSecret).update(prehash).digest("hex");
  return {
    "CB-ACCESS-KEY": apiKey,
    "CB-ACCESS-SIGN": sign,
    "CB-ACCESS-TIMESTAMP": timestamp,
    "Content-Type": "application/json",
    Accept: "application/json",
    "User-Agent": "LGDigital-Web/1.0",
  };
}

function buildKuCoinHeaders(env, method, endpoint, bodyStr = "") {
  const apiKey = String(env.KUCOIN_API_KEY || "").trim();
  const apiSecret = String(env.KUCOIN_API_SECRET || "").trim();
  const passphrase = String(env.KUCOIN_API_PASSPHRASE || "").trim();
  const timestamp = String(Date.now());
  const prehash = `${timestamp}${method.toUpperCase()}${endpoint}${bodyStr}`;
  const sign = crypto.createHmac("sha256", apiSecret).update(prehash).digest("base64");
  const signedPass = crypto.createHmac("sha256", apiSecret).update(passphrase).digest("base64");
  return {
    "KC-API-KEY": apiKey,
    "KC-API-SIGN": sign,
    "KC-API-TIMESTAMP": timestamp,
    "KC-API-PASSPHRASE": signedPass,
    "KC-API-KEY-VERSION": "2",
    "Content-Type": "application/json",
    Accept: "application/json",
    "User-Agent": "LGDigital-Web/1.0",
  };
}

export async function fetchLiveExchangeAccount(venue, { env = process.env, fetchFn = fetch } = {}) {
  const cleanVenue = String(venue || "").toLowerCase();
  const status = getLiveExchangeStatus(env);
  if (cleanVenue !== "coinbase" && cleanVenue !== "kucoin") {
    const err = new Error("Unsupported live exchange venue. Choose coinbase or kucoin.");
    err.statusCode = 400;
    throw err;
  }
  if (!status[cleanVenue].configured) {
    const err = new Error(
      `${status[cleanVenue].label} API credentials are not configured on the server. Add ${status[cleanVenue].requiredSecrets.join(", ")} in AI Studio Secrets.`
    );
    err.statusCode = 400;
    throw err;
  }

  if (cleanVenue === "kucoin") {
    const endpoint = "/api/v1/accounts?type=trade";
    const res = await fetchFn(`https://api.kucoin.com${endpoint}`, {
      method: "GET",
      headers: buildKuCoinHeaders(env, "GET", endpoint),
      signal: AbortSignal.timeout(10_000),
    });
    if (!res.ok) {
      const err = new Error(`KuCoin account sync failed (HTTP ${res.status}).`);
      err.statusCode = 502;
      throw err;
    }
    const payload = await res.json();
    if (payload?.code && payload.code !== "200000") {
      const err = new Error(payload.msg || `KuCoin API error ${payload.code}`);
      err.statusCode = 502;
      throw err;
    }
    const items = Array.isArray(payload?.data) ? payload.data : [];
    let cash = 0;
    const holdings = {};
    for (const acc of items) {
      const currency = String(acc?.currency || "").toUpperCase();
      const avail = Number(acc?.available ?? acc?.balance ?? 0);
      if (!Number.isFinite(avail) || avail <= 0) continue;
      if (currency === "USDT" || currency === "USD" || currency === "USDC") {
        cash += avail;
      } else {
        const coinId = SYMBOL_TO_ID.get(currency);
        if (coinId) {
          holdings[coinId] = (holdings[coinId] || 0) + Math.floor(avail * 100_000_000);
        }
      }
    }
    return {
      venue: "kucoin",
      label: "KuCoin Spot",
      cash: Math.round(cash * 100) / 100,
      holdings,
      syncedAt: Date.now(),
    };
  }

  // Coinbase Advanced Trade
  const endpoint = "/api/v3/brokerage/accounts?limit=100";
  const res = await fetchFn(`https://api.coinbase.com${endpoint}`, {
    method: "GET",
    headers: buildCoinbaseHeaders(env, "GET", endpoint),
    signal: AbortSignal.timeout(10_000),
  });
  if (!res.ok) {
    const err = new Error(`Coinbase account sync failed (HTTP ${res.status}).`);
    err.statusCode = 502;
    throw err;
  }
  const payload = await res.json();
  const accounts = Array.isArray(payload?.accounts) ? payload.accounts : [];
  let cash = 0;
  const holdings = {};
  for (const acc of accounts) {
    const currency = String(acc?.currency || "").toUpperCase();
    const avail = Number(acc?.available_balance?.value ?? 0);
    if (!Number.isFinite(avail) || avail <= 0) continue;
    if (currency === "USD" || currency === "USDC") {
      cash += avail;
    } else {
      const coinId = SYMBOL_TO_ID.get(currency);
      if (coinId) {
        holdings[coinId] = (holdings[coinId] || 0) + Math.floor(avail * 100_000_000);
      }
    }
  }
  return {
    venue: "coinbase",
    label: "Coinbase Advanced",
    cash: Math.round(cash * 100) / 100,
    holdings,
    syncedAt: Date.now(),
  };
}

export async function executeLiveExchangeOrder(orderInput, { env = process.env, fetchFn = fetch } = {}) {
  const venue = String(orderInput?.venue || "").toLowerCase();
  const side = String(orderInput?.side || "").toUpperCase();
  const coinId = String(orderInput?.coinId || "").toLowerCase();
  const amountUsd = Number(orderInput?.amountUsd);
  const price = Number(orderInput?.price);
  const maxOrderUsd = Number(orderInput?.maxOrderUsd);
  const confirmed = orderInput?.confirmed === true;

  if (!confirmed) {
    const err = new Error("Explicit live order confirmation is required.");
    err.statusCode = 400;
    throw err;
  }
  if (venue !== "coinbase" && venue !== "kucoin") {
    const err = new Error("Unsupported live exchange venue.");
    err.statusCode = 400;
    throw err;
  }
  if (side !== "BUY" && side !== "SELL") {
    const err = new Error("Order side must be BUY or SELL.");
    err.statusCode = 400;
    throw err;
  }
  const asset = ID_TO_ASSET.get(coinId);
  if (!asset) {
    const err = new Error("Unsupported trading asset.");
    err.statusCode = 400;
    throw err;
  }
  if (!Number.isFinite(amountUsd) || amountUsd < 1 || amountUsd > 25_000) {
    const err = new Error("Live order amount must be between $1 and $25,000 USD.");
    err.statusCode = 400;
    throw err;
  }
  const effectiveCap = Number.isFinite(maxOrderUsd) && maxOrderUsd >= 1 ? Math.min(maxOrderUsd, 25_000) : 100;
  if (amountUsd > effectiveCap) {
    const err = new Error(`Order of $${amountUsd.toFixed(2)} exceeds your Live Safety Cap of $${effectiveCap.toFixed(2)}.`);
    err.statusCode = 400;
    throw err;
  }
  if (!Number.isFinite(price) || price <= 0) {
    const err = new Error("A valid live reference price is required.");
    err.statusCode = 400;
    throw err;
  }

  const status = getLiveExchangeStatus(env);
  if (!status[venue].configured) {
    const err = new Error(
      `${status[venue].label} API credentials are not configured on the server. Add ${status[venue].requiredSecrets.join(", ")} in AI Studio Secrets.`
    );
    err.statusCode = 400;
    throw err;
  }

  const clientOrderId = `lgd-${Date.now()}-${crypto.randomBytes(4).toString("hex")}`;
  const baseQty = (amountUsd / price).toFixed(asset.symbol === "BTC" || asset.symbol === "ETH" ? 6 : 4);

  if (venue === "kucoin") {
    const endpoint = "/api/v1/orders";
    const bodyObj = {
      clientOid: clientOrderId,
      side: side.toLowerCase(),
      symbol: asset.kucoinPair,
      type: "market",
      ...(side === "BUY" ? { funds: amountUsd.toFixed(2) } : { size: baseQty }),
    };
    const bodyStr = JSON.stringify(bodyObj);
    const res = await fetchFn(`https://api.kucoin.com${endpoint}`, {
      method: "POST",
      headers: buildKuCoinHeaders(env, "POST", endpoint, bodyStr),
      body: bodyStr,
      signal: AbortSignal.timeout(12_000),
    });
    if (!res.ok) {
      const err = new Error(`KuCoin order request failed (HTTP ${res.status}).`);
      err.statusCode = 502;
      throw err;
    }
    const payload = await res.json();
    if (payload?.code && payload.code !== "200000") {
      const err = new Error(payload.msg || `KuCoin rejected order (${payload.code}).`);
      err.statusCode = 502;
      throw err;
    }
    return {
      orderId: String(payload?.data?.orderId || clientOrderId),
      venue: "kucoin",
      venueLabel: "KuCoin Spot",
      pair: asset.kucoinPair,
      symbol: asset.symbol,
      side,
      amount: Math.round(amountUsd * 100) / 100,
      price,
      time: new Date().toISOString(),
    };
  }

  // Coinbase Advanced Trade
  if (!asset.coinbasePair) {
    const err = new Error(`${asset.symbol} is not listed on Coinbase USD spot. Switch route to KuCoin Spot.`);
    err.statusCode = 400;
    throw err;
  }
  const endpoint = "/api/v3/brokerage/orders";
  const bodyObj = {
    client_order_id: clientOrderId,
    product_id: asset.coinbasePair,
    side,
    order_configuration: {
      market_market_ioc: side === "BUY"
        ? { quote_size: amountUsd.toFixed(2) }
        : { base_size: baseQty },
    },
  };
  const bodyStr = JSON.stringify(bodyObj);
  const res = await fetchFn(`https://api.coinbase.com${endpoint}`, {
    method: "POST",
    headers: buildCoinbaseHeaders(env, "POST", endpoint, bodyStr),
    body: bodyStr,
    signal: AbortSignal.timeout(12_000),
  });
  if (!res.ok) {
    const err = new Error(`Coinbase order request failed (HTTP ${res.status}).`);
    err.statusCode = 502;
    throw err;
  }
  const payload = await res.json();
  if (payload?.success === false) {
    const reason = payload?.error_response?.message || payload?.error_response?.error || "Coinbase rejected the order.";
    const err = new Error(reason);
    err.statusCode = 502;
    throw err;
  }
  return {
    orderId: String(payload?.success_response?.order_id || payload?.order_id || clientOrderId),
    venue: "coinbase",
    venueLabel: "Coinbase Advanced",
    pair: asset.coinbasePair,
    symbol: asset.symbol,
    side,
    amount: Math.round(amountUsd * 100) / 100,
    price,
    time: new Date().toISOString(),
  };
}
