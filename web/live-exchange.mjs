import crypto from "node:crypto";

export const LIVE_SUPPORTED_ASSETS = [
  { id: "bitcoin", symbol: "BTC", coinbasePair: "BTC-USD", kucoinPair: "BTC-USDT", krakenPair: "XBTUSD" },
  { id: "ethereum", symbol: "ETH", coinbasePair: "ETH-USD", kucoinPair: "ETH-USDT", krakenPair: "ETHUSD" },
  { id: "solana", symbol: "SOL", coinbasePair: "SOL-USD", kucoinPair: "SOL-USDT", krakenPair: "SOLUSD" },
  { id: "kaspa", symbol: "KAS", coinbasePair: null, kucoinPair: "KAS-USDT", krakenPair: "KASUSD" },
  { id: "litecoin", symbol: "LTC", coinbasePair: "LTC-USD", kucoinPair: "LTC-USDT", krakenPair: "LTCUSD" },
  { id: "dogecoin", symbol: "DOGE", coinbasePair: "DOGE-USD", kucoinPair: "DOGE-USDT", krakenPair: "XDGUSD" },
  { id: "cardano", symbol: "ADA", coinbasePair: "ADA-USD", kucoinPair: "ADA-USDT", krakenPair: "ADAUSD" },
  { id: "ripple", symbol: "XRP", coinbasePair: "XRP-USD", kucoinPair: "XRP-USDT", krakenPair: "XRPUSD" },
];

const KRAKEN_ASSET_TO_ID = new Map([
  ["XXBT", "bitcoin"],
  ["XBT", "bitcoin"],
  ["BTC", "bitcoin"],
  ["XETH", "ethereum"],
  ["ETH", "ethereum"],
  ["SOL", "solana"],
  ["KAS", "kaspa"],
  ["XLTC", "litecoin"],
  ["LTC", "litecoin"],
  ["XXDG", "dogecoin"],
  ["XDG", "dogecoin"],
  ["DOGE", "dogecoin"],
  ["ADA", "cardano"],
  ["XXRP", "ripple"],
  ["XRP", "ripple"],
]);

const SYMBOL_TO_ID = new Map(LIVE_SUPPORTED_ASSETS.map(a => [a.symbol, a.id]));
const ID_TO_ASSET = new Map(LIVE_SUPPORTED_ASSETS.map(a => [a.id, a]));

export function isRealSecret(value) {
  const s = String(value || "").trim();
  return Boolean(s) && !s.endsWith("_PLACEHOLDER") && !s.endsWith("_DEFAULT_VALUE") && !/placeholder/i.test(s);
}

export function sanitizeBrokerTag(value) {
  const s = String(value || "").trim();
  if (!isRealSecret(s)) return "";
  return /^[A-Za-z0-9_-]{2,24}$/.test(s) ? s : "";
}

function sanitizeBrokerSecret(value) {
  const s = String(value || "").trim();
  if (!isRealSecret(s) || /[\r\n]/.test(s)) return "";
  return s;
}

export function getBrokerConfig(env = process.env) {
  const krakenBrokerId = sanitizeBrokerTag(env.KRAKEN_BROKER_ID);
  const krakenUserRef = /^\d{1,9}$/.test(krakenBrokerId) ? krakenBrokerId : "";
  const coinbaseBrokerId = sanitizeBrokerTag(env.COINBASE_BROKER_ID);
  const kucoinPartner = sanitizeBrokerTag(env.KUCOIN_BROKER_PARTNER);
  const kucoinPartnerKey = sanitizeBrokerSecret(env.KUCOIN_BROKER_KEY);
  return {
    krakenBrokerId,
    krakenUserRef,
    coinbaseBrokerId,
    kucoinPartner,
    kucoinPartnerKey,
    kucoinFullBrokerActive: Boolean(kucoinPartner && kucoinPartnerKey),
  };
}

export function getLiveExchangeStatus(env = process.env) {
  const krakenConfigured = isRealSecret(env.KRAKEN_API_KEY) && isRealSecret(env.KRAKEN_API_SECRET);
  const coinbaseConfigured = isRealSecret(env.COINBASE_API_KEY) && isRealSecret(env.COINBASE_API_SECRET);
  const kucoinConfigured =
    isRealSecret(env.KUCOIN_API_KEY) &&
    isRealSecret(env.KUCOIN_API_SECRET) &&
    isRealSecret(env.KUCOIN_API_PASSPHRASE);
  const broker = getBrokerConfig(env);

  return {
    kraken: {
      venue: "kraken",
      label: "Kraken Pro",
      configured: krakenConfigured,
      brokerTagActive: Boolean(broker.krakenBrokerId),
      requiredSecrets: ["KRAKEN_API_KEY", "KRAKEN_API_SECRET"],
    },
    coinbase: {
      venue: "coinbase",
      label: "Coinbase Advanced",
      configured: coinbaseConfigured,
      brokerTagActive: Boolean(broker.coinbaseBrokerId),
      requiredSecrets: ["COINBASE_API_KEY", "COINBASE_API_SECRET"],
    },
    kucoin: {
      venue: "kucoin",
      label: "KuCoin Spot",
      configured: kucoinConfigured,
      brokerTagActive: Boolean(broker.kucoinPartner),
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
  const { coinbaseBrokerId } = getBrokerConfig(env);
  const userAgent = coinbaseBrokerId
    ? `LGDigital-Web/2.5.18 (Broker/${coinbaseBrokerId})`
    : "LGDigital-Web/2.5.18";

  if (apiSecret.includes("BEGIN EC PRIVATE KEY") || apiSecret.includes("BEGIN PRIVATE KEY")) {
    const jwt = buildCoinbaseJwt(apiKey, apiSecret, method, pathOnly);
    return {
      Authorization: `Bearer ${jwt}`,
      "Content-Type": "application/json",
      Accept: "application/json",
      "User-Agent": userAgent,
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
    "User-Agent": userAgent,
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
  const broker = getBrokerConfig(env);
  const headers = {
    "KC-API-KEY": apiKey,
    "KC-API-SIGN": sign,
    "KC-API-TIMESTAMP": timestamp,
    "KC-API-PASSPHRASE": signedPass,
    "KC-API-KEY-VERSION": "2",
    "Content-Type": "application/json",
    Accept: "application/json",
    "User-Agent": broker.kucoinPartner
      ? `LGDigital-Web/2.5.18 (Broker/${broker.kucoinPartner})`
      : "LGDigital-Web/2.5.18",
  };
  if (broker.kucoinFullBrokerActive) {
    const partnerPrehash = `${timestamp}${broker.kucoinPartner}${apiKey}`;
    headers["KC-API-PARTNER"] = broker.kucoinPartner;
    headers["KC-API-PARTNER-SIGN"] = crypto
      .createHmac("sha256", broker.kucoinPartnerKey)
      .update(partnerPrehash)
      .digest("base64");
    headers["KC-API-PARTNER-VERIFY"] = "true";
  }
  return headers;
}

function buildKrakenHeaders(env, path, nonce, postData) {
  const apiKey = String(env.KRAKEN_API_KEY || "").replace(/\s+/g, "");
  const apiSecret = String(env.KRAKEN_API_SECRET || "").replace(/\s+/g, "");
  const sha256Digest = crypto.createHash("sha256").update(String(nonce) + postData).digest();
  const message = Buffer.concat([Buffer.from(path, "utf8"), sha256Digest]);
  const secretBuffer = Buffer.from(apiSecret, "base64");
  const sign = crypto.createHmac("sha512", secretBuffer).update(message).digest("base64");
  const { krakenBrokerId } = getBrokerConfig(env);
  return {
    "API-Key": apiKey,
    "API-Sign": sign,
    "Content-Type": "application/x-www-form-urlencoded; charset=utf-8",
    Accept: "application/json",
    "User-Agent": krakenBrokerId
      ? `LGDigital-Web/2.5.18 (Broker/${krakenBrokerId})`
      : "LGDigital-Web/2.5.18",
  };
}

export async function fetchLiveExchangeAccount(venue, { env = process.env, fetchFn = fetch } = {}) {
  const cleanVenue = String(venue || "").toLowerCase();
  const status = getLiveExchangeStatus(env);
  if (cleanVenue !== "kraken" && cleanVenue !== "coinbase" && cleanVenue !== "kucoin") {
    const err = new Error("Unsupported live exchange venue. Choose kraken, coinbase, or kucoin.");
    err.statusCode = 400;
    throw err;
  }
  if (!status[cleanVenue].configured) {
    const err = new Error(
      `${status[cleanVenue].label} API credentials are not configured on the server. Add ${status[cleanVenue].requiredSecrets.join(", ")} in environment secrets.`
    );
    err.statusCode = 400;
    throw err;
  }

  if (cleanVenue === "kraken") {
    const endpoint = "/0/private/Balance";
    const nonce = String(Date.now() * 1000);
    const postData = new URLSearchParams({ nonce }).toString();
    const res = await fetchFn(`https://api.kraken.com${endpoint}`, {
      method: "POST",
      headers: buildKrakenHeaders(env, endpoint, nonce, postData),
      body: postData,
      signal: AbortSignal.timeout(10_000),
    });
    if (!res.ok) {
      const err = new Error(`Kraken Pro account sync failed (HTTP ${res.status}).`);
      err.statusCode = 502;
      throw err;
    }
    const payload = await res.json();
    if (Array.isArray(payload?.error) && payload.error.length > 0) {
      const err = new Error(`Kraken Pro API error: ${payload.error.join(", ")}`);
      err.statusCode = 502;
      throw err;
    }
    const balances = payload?.result && typeof payload.result === "object" ? payload.result : {};
    let cash = 0;
    const holdings = {};
    for (const [rawCode, rawAmount] of Object.entries(balances)) {
      const code = String(rawCode || "").toUpperCase();
      const avail = Number(rawAmount);
      if (!Number.isFinite(avail) || avail <= 0) continue;
      if (code === "ZUSD" || code === "USD" || code === "USDC" || code === "USDT") {
        cash += avail;
      } else {
        const coinId = KRAKEN_ASSET_TO_ID.get(code);
        if (coinId) {
          holdings[coinId] = (holdings[coinId] || 0) + Math.floor(avail * 100_000_000);
        }
      }
    }
    return {
      venue: "kraken",
      label: "Kraken Pro",
      cash: Math.round(cash * 100) / 100,
      holdings,
      syncedAt: Date.now(),
    };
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
  if (venue !== "kraken" && venue !== "coinbase" && venue !== "kucoin") {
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
      `${status[venue].label} API credentials are not configured on the server. Add ${status[venue].requiredSecrets.join(", ")} in environment secrets.`
    );
    err.statusCode = 400;
    throw err;
  }

  const broker = getBrokerConfig(env);
  const randomSuffix = `${Date.now().toString(36)}-${crypto.randomBytes(4).toString("hex")}`;
  const clientOrderId = `lgd-${randomSuffix}`;
  const baseQty = (amountUsd / price).toFixed(asset.symbol === "BTC" || asset.symbol === "ETH" ? 6 : 4);

  if (venue === "kraken") {
    const endpoint = "/0/private/AddOrder";
    const nonce = String(Date.now() * 1000);
    const params = new URLSearchParams({
      nonce,
      ordertype: "market",
      type: side.toLowerCase(),
      pair: asset.krakenPair,
      volume: baseQty,
    });
    if (broker.krakenUserRef) {
      params.set("userref", broker.krakenUserRef);
    }
    const postData = params.toString();
    const res = await fetchFn(`https://api.kraken.com${endpoint}`, {
      method: "POST",
      headers: buildKrakenHeaders(env, endpoint, nonce, postData),
      body: postData,
      signal: AbortSignal.timeout(12_000),
    });
    if (!res.ok) {
      const err = new Error(`Kraken Pro order request failed (HTTP ${res.status}).`);
      err.statusCode = 502;
      throw err;
    }
    const payload = await res.json();
    if (Array.isArray(payload?.error) && payload.error.length > 0) {
      const err = new Error(`Kraken Pro rejected order: ${payload.error.join(", ")}`);
      err.statusCode = 502;
      throw err;
    }
    const txids = Array.isArray(payload?.result?.txid) ? payload.result.txid : [];
    return {
      orderId: String(txids[0] || clientOrderId),
      venue: "kraken",
      venueLabel: "Kraken Pro",
      pair: asset.krakenPair,
      symbol: asset.symbol,
      side,
      amount: Math.round(amountUsd * 100) / 100,
      price,
      brokerTagApplied: Boolean(broker.krakenBrokerId),
      time: new Date().toISOString(),
    };
  }

  if (venue === "kucoin") {
    const endpoint = "/api/v1/orders";
    const kucoinClientOid = (broker.kucoinPartner ? `${broker.kucoinPartner}-${randomSuffix}` : clientOrderId).slice(0, 40);
    const bodyObj = {
      clientOid: kucoinClientOid,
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
      orderId: String(payload?.data?.orderId || kucoinClientOid),
      venue: "kucoin",
      venueLabel: "KuCoin Spot",
      pair: asset.kucoinPair,
      symbol: asset.symbol,
      side,
      amount: Math.round(amountUsd * 100) / 100,
      price,
      brokerTagApplied: Boolean(broker.kucoinPartner),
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
  const coinbaseClientOid = (broker.coinbaseBrokerId ? `${broker.coinbaseBrokerId}-${randomSuffix}` : clientOrderId).slice(0, 64);
  const bodyObj = {
    client_order_id: coinbaseClientOid,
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
    orderId: String(payload?.success_response?.order_id || payload?.order_id || coinbaseClientOid),
    venue: "coinbase",
    venueLabel: "Coinbase Advanced",
    pair: asset.coinbasePair,
    symbol: asset.symbol,
    side,
    amount: Math.round(amountUsd * 100) / 100,
    price,
    brokerTagApplied: Boolean(broker.coinbaseBrokerId),
    time: new Date().toISOString(),
  };
}
