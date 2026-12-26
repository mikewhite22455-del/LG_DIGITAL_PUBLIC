"use strict";

const crypto = require("node:crypto");

const ALLOWED_SIDES = new Set(["BUY", "SELL"]);
const ALLOWED_TYPES = new Set(["MARKET", "LIMIT"]);
const ALLOWED_PAIRS = new Set([
  "BTC/CAD", "ETH/CAD", "SOL/CAD", "XRP/CAD", "LTC/CAD", "DOGE/CAD",
  "BTC/USD", "ETH/USD", "SOL/USD", "XRP/USD", "LTC/USD", "DOGE/USD",
]);
const FORBIDDEN_ACTION_RE = /(withdraw|withdrawal|withdrawals|transfer|transfers|depositaddress|sendfunds|payout|createwithdrawticket|submitwithdrawticket)/i;

/**
 * HARD RELEASE SAFETY LOCK (Default for Public RC1):
 * Keeps real-money network dispatch locked by default in public RC1 builds.
 * Private Owner Desktop builds explicitly pass `privateOwnerBuild: true` & `liveNetworkDispatchLocked: false`
 * while still enforcing STOP ALL, 4-exchange verification, encrypted Withdrawals-OFF keys, and START LIVE opt-in.
 */
const LIVE_NETWORK_DISPATCH_LOCKED = true;

const EXCHANGE_CATALOG = Object.freeze({
  kraken: {
    id: "kraken",
    displayName: "Kraken Pro",
    quotes: ["CAD", "USD"],
    feeRate: 0.0026,
    pairs: {
      "BTC/CAD": "XXBTZCAD",
      "ETH/CAD": "XETHZCAD",
      "SOL/CAD": "SOLCAD",
      "XRP/CAD": "XXRPZCAD",
      "LTC/CAD": "XLTCZCAD",
      "DOGE/CAD": "XDGCAD",
      "BTC/USD": "XXBTZUSD",
      "ETH/USD": "XETHZUSD",
      "SOL/USD": "SOLUSD",
      "XRP/USD": "XXRPZUSD",
      "LTC/USD": "XLTCZUSD",
      "DOGE/USD": "XDGUSD",
    },
  },
  coinbase: {
    id: "coinbase",
    displayName: "Coinbase Advanced",
    quotes: ["USD", "CAD"],
    feeRate: 0.004,
    pairs: {
      "BTC/USD": "BTC-USD",
      "ETH/USD": "ETH-USD",
      "SOL/USD": "SOL-USD",
      "XRP/USD": "XRP-USD",
      "LTC/USD": "LTC-USD",
      "DOGE/USD": "DOGE-USD",
      "BTC/CAD": "BTC-CAD",
      "ETH/CAD": "ETH-CAD",
      "SOL/CAD": "SOL-CAD",
      "XRP/CAD": "XRP-CAD",
      "LTC/CAD": "LTC-CAD",
      "DOGE/CAD": "DOGE-CAD",
    },
  },
  ndax: {
    id: "ndax",
    displayName: "NDAX Canada",
    quotes: ["CAD", "USD"],
    feeRate: 0.002,
    pairs: {
      "BTC/CAD": 1,
      "ETH/CAD": 2,
      "XRP/CAD": 3,
      "LTC/CAD": 4,
      "DOGE/CAD": 18,
      "SOL/CAD": 24,
      "BTC/USD": 101,
      "ETH/USD": 102,
      "XRP/USD": 103,
      "LTC/USD": 104,
      "DOGE/USD": 118,
      "SOL/USD": 124,
    },
  },
  gemini: {
    id: "gemini",
    displayName: "Gemini ActiveTrader",
    quotes: ["USD", "CAD"],
    feeRate: 0.004,
    pairs: {
      "BTC/USD": "btcusd",
      "ETH/USD": "ethusd",
      "SOL/USD": "solusd",
      "XRP/USD": "xrpusd",
      "LTC/USD": "ltcusd",
      "DOGE/USD": "dogeusd",
      "BTC/CAD": "btccad",
      "ETH/CAD": "ethcad",
      "SOL/CAD": "solcad",
      "XRP/CAD": "xrpcad",
      "LTC/CAD": "ltccad",
      "DOGE/CAD": "dogecad",
    },
  },
});

let lastMonotonicMicroNonce = 0;
function nextMonotonicNonce() {
  const nowMicro = Date.now() * 1000;
  lastMonotonicMicroNonce = Math.max(nowMicro, lastMonotonicMicroNonce + 1);
  return String(lastMonotonicMicroNonce);
}

function assertNotWithdrawalAction(actionOrPath) {
  if (FORBIDDEN_ACTION_RE.test(String(actionOrPath || ""))) {
    throw new Error(`Blocked prohibited fund-movement action '${actionOrPath}'. Withdrawals are permanently disabled.`);
  }
}

function validateSpotOrder(order) {
  if (!order || typeof order !== "object") throw new Error("Order payload is required.");
  const pair = String(order.pair || "").trim().toUpperCase();
  const side = String(order.side || "").trim().toUpperCase();
  const type = String(order.type || "").trim().toUpperCase();
  const quantity = Number(order.quantity);
  const price = order.price === undefined || order.price === null ? null : Number(order.price);
  const referencePrice = order.referencePrice === undefined || order.referencePrice === null ? price : Number(order.referencePrice);
  const clientOrderId = String(order.clientOrderId || "").trim();

  if (!ALLOWED_PAIRS.has(pair)) throw new Error(`Unsupported spot pair '${pair}'.`);
  if (!ALLOWED_SIDES.has(side)) throw new Error(`Invalid order side '${side}'.`);
  if (!ALLOWED_TYPES.has(type)) throw new Error(`Invalid order type '${type}'.`);
  if (!Number.isFinite(quantity) || quantity <= 0) throw new Error("Order quantity must be a positive finite number.");
  if (type === "LIMIT" && (!Number.isFinite(price) || price <= 0)) {
    throw new Error("LIMIT orders require a positive finite limit price.");
  }
  if (!/^[a-zA-Z0-9_-]{8,48}$/.test(clientOrderId)) {
    throw new Error("Order requires a deterministic clientOrderId (8–48 safe chars) for recovery.");
  }

  return { pair, side, type, quantity, price, referencePrice, clientOrderId };
}

function normalizeAssetCode(rawCode) {
  const code = String(rawCode || "").trim().toUpperCase();
  const aliases = {
    ZUSD: "USD",
    ZCAD: "CAD",
    XXBT: "BTC",
    XBT: "BTC",
    XETH: "ETH",
    XXRP: "XRP",
    XLTC: "LTC",
    XXDG: "DOGE",
    XDG: "DOGE",
  };
  return aliases[code] || code.replace(/\.(F|S|M)$/, "");
}

function summarizeBalances(exchangeId, displayName, availableByAsset) {
  const assets = {};
  for (const [rawKey, rawVal] of Object.entries(availableByAsset || {})) {
    const asset = normalizeAssetCode(rawKey);
    const val = Number(rawVal);
    if (!asset || !Number.isFinite(val) || val <= 0) continue;
    assets[asset] = Number(((assets[asset] || 0) + val).toFixed(8));
  }
  const usdAvailable = Number((assets.USD || 0).toFixed(2));
  const cadAvailable = Number((assets.CAD || 0).toFixed(2));
  const stableAvailable = Number(((assets.USDC || 0) + (assets.USDT || 0)).toFixed(2));
  return {
    ok: true,
    exchangeId,
    displayName,
    usdAvailable,
    cadAvailable,
    stableAvailable,
    assets,
    syncedAt: new Date().toISOString(),
  };
}

function toKrakenPair(pair) {
  return EXCHANGE_CATALOG.kraken.pairs[pair] || pair.replace("/", "");
}

function toCoinbaseProductId(pair) {
  return EXCHANGE_CATALOG.coinbase.pairs[pair] || pair.replace("/", "-");
}

function toNdaxInstrumentId(pair) {
  return EXCHANGE_CATALOG.ndax.pairs[pair] || 1;
}

function toGeminiSymbol(pair) {
  return EXCHANGE_CATALOG.gemini.pairs[pair] || pair.replace("/", "").toLowerCase();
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

function isLiveTransportResponse(res) {
  return Boolean(res && typeof res === "object" && "status" in res && "data" in res);
}

/* =========================== 1. KRAKEN PRO =========================== */
function createKrakenAdapter({ transport }) {
  const host = "https://api.kraken.com";

  function sign(uriPath, nonce, postData, apiSecret) {
    assertNotWithdrawalAction(uriPath);
    const sha256 = crypto.createHash("sha256").update(`${nonce}${postData}`).digest();
    const cleanSecret = String(apiSecret || "").replace(/\s+/g, "");
    const secretBuf = Buffer.from(cleanSecret, "base64");
    return crypto.createHmac("sha512", secretBuf).update(Buffer.concat([Buffer.from(uriPath), sha256])).digest("base64");
  }

  async function request(uriPath, params, creds) {
    assertNotWithdrawalAction(uriPath);
    const nonce = nextMonotonicNonce();
    const search = new URLSearchParams({ nonce, ...params }).toString();
    const signature = sign(uriPath, nonce, search, creds.apiSecret);
    return transport({
      exchangeId: "kraken",
      method: "POST",
      url: `${host}${uriPath}`,
      headers: {
        "API-Key": String(creds.apiKey || "").replace(/\s+/g, ""),
        "API-Sign": signature,
        "Content-Type": "application/x-www-form-urlencoded",
      },
      body: search,
    });
  }

  function unwrapKrakenLive(res, fallbackLabel) {
    if (!isLiveTransportResponse(res)) return null;
    if (!res.ok) {
      throw new Error(`Kraken Pro ${fallbackLabel} failed (HTTP ${res.status}).`);
    }
    const payload = res.data || {};
    if (Array.isArray(payload.error) && payload.error.length > 0) {
      throw new Error(`Kraken Pro error: ${payload.error.join(", ")}`);
    }
    return payload.result || {};
  }

  return {
    id: "kraken",
    displayName: "Kraken Pro",
    quotes: ["CAD", "USD"],
    async fetchBalances(creds) {
      const res = await request("/0/private/BalanceEx", {}, creds);
      if (!isLiveTransportResponse(res)) {
        return res.balances || summarizeBalances("kraken", "Kraken Pro", res.assets || {});
      }
      const result = unwrapKrakenLive(res, "balance");
      const avail = {};
      for (const [code, entry] of Object.entries(result)) {
        if (entry && typeof entry === "object") {
          const bal = Number(entry.balance || 0);
          const hold = Number(entry.hold_trade || 0);
          avail[code] = Math.max(0, bal - hold);
        } else {
          avail[code] = Number(entry || 0);
        }
      }
      return summarizeBalances("kraken", "Kraken Pro", avail);
    },
    async placeOrder(order, creds) {
      const v = validateSpotOrder(order);
      const params = {
        pair: toKrakenPair(v.pair),
        type: v.side.toLowerCase(),
        ordertype: v.type.toLowerCase(),
        volume: String(Number(v.quantity.toFixed(8))),
        cl_ord_id: v.clientOrderId,
      };
      if (v.type === "LIMIT") params.price = String(Number(v.price.toFixed(v.price >= 100 ? 2 : 5)));
      const res = await request("/0/private/AddOrder", params, creds);
      const live = unwrapKrakenLive(res, "AddOrder");
      if (!live) return res;
      const orderId = Array.isArray(live.txid) && live.txid[0] ? String(live.txid[0]) : v.clientOrderId;
      return {
        ok: true,
        order: {
          orderId,
          clientOrderId: v.clientOrderId,
          exchangeId: "kraken",
          pair: v.pair,
          side: v.side,
          type: v.type,
          status: v.type === "MARKET" ? "FILLED" : "OPEN",
          quantity: v.quantity,
          filledQty: v.type === "MARKET" ? v.quantity : 0,
          avgFillPrice: v.price || v.referencePrice || 0,
          description: live.descr?.order || "",
        },
      };
    },
    async queryOrder({ orderId, clientOrderId }, creds) {
      const res = await request("/0/private/QueryOrders", { txid: orderId || "", cl_ord_id: clientOrderId || "" }, creds);
      const live = unwrapKrakenLive(res, "QueryOrders");
      if (!live) return res;
      const firstId = Object.keys(live)[0];
      const o = firstId ? live[firstId] : null;
      if (!o) return { ok: false, error: "ORDER_NOT_FOUND" };
      const statusMap = { closed: "FILLED", canceled: "CANCELED", expired: "CANCELED", open: "OPEN", pending: "OPEN" };
      return {
        ok: true,
        order: {
          orderId: firstId,
          clientOrderId: o.cl_ord_id || clientOrderId || "",
          exchangeId: "kraken",
          status: statusMap[String(o.status || "").toLowerCase()] || "OPEN",
          quantity: Number(o.vol || 0),
          filledQty: Number(o.vol_exec || 0),
          avgFillPrice: Number(o.price || 0),
          feePaid: Number(o.fee || 0),
        },
      };
    },
    async cancelOrder({ orderId, clientOrderId }, creds) {
      const res = await request("/0/private/CancelOrder", { txid: orderId || clientOrderId }, creds);
      const live = unwrapKrakenLive(res, "CancelOrder");
      if (!live) return res;
      return {
        ok: true,
        order: { orderId: orderId || clientOrderId, exchangeId: "kraken", status: "CANCELED" },
      };
    },
    async fetchOpenOrders(creds) {
      const res = await request("/0/private/OpenOrders", { trades: "true" }, creds);
      const live = unwrapKrakenLive(res, "OpenOrders");
      if (!live) return res;
      const open = live.open && typeof live.open === "object" ? live.open : {};
      const openOrders = Object.entries(open).map(([id, o]) => ({
        orderId: id,
        clientOrderId: o.cl_ord_id || "",
        exchangeId: "kraken",
        pair: o.descr?.pair || "",
        side: String(o.descr?.type || "").toUpperCase(),
        status: "OPEN",
        quantity: Number(o.vol || 0),
        filledQty: Number(o.vol_exec || 0),
        limitPrice: Number(o.descr?.price || 0),
      }));
      return { ok: true, openOrders };
    },
    attemptForbiddenWithdrawal(creds) {
      return request("/0/private/Withdraw", { asset: "XBT", amount: "0.01" }, creds);
    },
  };
}

/* =========================== 2. COINBASE ADVANCED =========================== */
function createCoinbaseAdapter({ transport }) {
  const host = "https://api.coinbase.com";

  function buildHeaders(method, uriPath, bodyStr, creds) {
    assertNotWithdrawalAction(uriPath);
    const apiKey = String(creds.apiKey || "").trim();
    const apiSecret = String(creds.apiSecret || "").trim();
    const pathOnly = uriPath.split("?")[0];

    if (apiSecret.includes("BEGIN EC PRIVATE KEY") || apiSecret.includes("BEGIN PRIVATE KEY")) {
      const jwt = buildCoinbaseJwt(apiKey, apiSecret, method, pathOnly);
      return {
        Authorization: `Bearer ${jwt}`,
        "Content-Type": "application/json",
      };
    }

    const timestamp = String(Math.floor(Date.now() / 1000));
    const sig = crypto
      .createHmac("sha256", apiSecret)
      .update(`${timestamp}${method.toUpperCase()}${pathOnly}${bodyStr}`)
      .digest("hex");
    return {
      "CB-ACCESS-KEY": apiKey,
      "CB-ACCESS-SIGN": sig,
      "CB-ACCESS-TIMESTAMP": timestamp,
      "Content-Type": "application/json",
    };
  }

  async function request(method, uriPath, bodyObj, creds) {
    assertNotWithdrawalAction(uriPath);
    const bodyStr = bodyObj ? JSON.stringify(bodyObj) : "";
    const headers = buildHeaders(method, uriPath, bodyStr, creds);
    return transport({
      exchangeId: "coinbase",
      method,
      url: `${host}${uriPath}`,
      headers,
      body: bodyStr,
    });
  }

  function unwrapCoinbaseLive(res, label) {
    if (!isLiveTransportResponse(res)) return null;
    if (!res.ok) {
      const msg = res.data?.message || res.data?.error_details || `HTTP ${res.status}`;
      throw new Error(`Coinbase Advanced ${label} failed: ${msg}`);
    }
    return res.data || {};
  }

  return {
    id: "coinbase",
    displayName: "Coinbase Advanced",
    quotes: ["USD", "CAD"],
    async fetchBalances(creds) {
      const res = await request("GET", "/api/v3/brokerage/accounts?limit=250", null, creds);
      if (!isLiveTransportResponse(res)) {
        return res.balances || summarizeBalances("coinbase", "Coinbase Advanced", res.assets || {});
      }
      const data = unwrapCoinbaseLive(res, "accounts");
      const avail = {};
      for (const acc of Array.isArray(data.accounts) ? data.accounts : []) {
        const cur = String(acc?.currency || "").toUpperCase();
        const val = Number(acc?.available_balance?.value ?? 0);
        if (cur && Number.isFinite(val) && val > 0) {
          avail[cur] = (avail[cur] || 0) + val;
        }
      }
      return summarizeBalances("coinbase", "Coinbase Advanced", avail);
    },
    async placeOrder(order, creds) {
      const v = validateSpotOrder(order);
      const productId = toCoinbaseProductId(v.pair);
      const baseSize = String(Number(v.quantity.toFixed(8)));
      const orderConfiguration =
        v.type === "LIMIT"
          ? { limit_limit_gtc: { base_size: baseSize, limit_price: String(Number(v.price.toFixed(v.price >= 100 ? 2 : 5))), post_only: false } }
          : v.side === "BUY" && Number.isFinite(v.referencePrice) && v.referencePrice > 0
          ? { market_market_ioc: { quote_size: String(Number((v.quantity * v.referencePrice).toFixed(2))) } }
          : { market_market_ioc: { base_size: baseSize } };

      const res = await request(
        "POST",
        "/api/v3/brokerage/orders",
        {
          client_order_id: v.clientOrderId,
          product_id: productId,
          side: v.side,
          order_configuration: orderConfiguration,
        },
        creds
      );
      const live = unwrapCoinbaseLive(res, "placeOrder");
      if (!live) return res;
      if (live.success === false) {
        const reason = live.error_response?.message || live.error_response?.error || "Coinbase rejected order.";
        throw new Error(`Coinbase Advanced rejected order: ${reason}`);
      }
      const orderId = String(live.success_response?.order_id || live.order_id || v.clientOrderId);
      return {
        ok: true,
        order: {
          orderId,
          clientOrderId: v.clientOrderId,
          exchangeId: "coinbase",
          pair: v.pair,
          side: v.side,
          type: v.type,
          status: v.type === "MARKET" ? "FILLED" : "OPEN",
          quantity: v.quantity,
          filledQty: v.type === "MARKET" ? v.quantity : 0,
          avgFillPrice: v.price || v.referencePrice || 0,
        },
      };
    },
    async queryOrder({ orderId, clientOrderId }, creds) {
      const lookup = encodeURIComponent(orderId || clientOrderId);
      const res = await request("GET", `/api/v3/brokerage/orders/historical/${lookup}`, null, creds);
      const live = unwrapCoinbaseLive(res, "queryOrder");
      if (!live) return res;
      const o = live.order || live;
      if (!o || !o.order_id) return { ok: false, error: "ORDER_NOT_FOUND" };
      const st = String(o.status || "OPEN").toUpperCase();
      return {
        ok: true,
        order: {
          orderId: String(o.order_id),
          clientOrderId: String(o.client_order_id || clientOrderId || ""),
          exchangeId: "coinbase",
          status: st === "CANCELLED" ? "CANCELED" : st,
          quantity: Number(o.filled_size || o.order_configuration?.limit_limit_gtc?.base_size || 0),
          filledQty: Number(o.filled_size || 0),
          avgFillPrice: Number(o.average_filled_price || 0),
          feePaid: Number(o.total_fees || 0),
        },
      };
    },
    async cancelOrder({ orderId }, creds) {
      const res = await request("POST", "/api/v3/brokerage/orders/batch_cancel", { order_ids: [orderId] }, creds);
      const live = unwrapCoinbaseLive(res, "cancelOrder");
      if (!live) return res;
      return { ok: true, order: { orderId, exchangeId: "coinbase", status: "CANCELED" } };
    },
    async fetchOpenOrders(creds) {
      const res = await request("GET", "/api/v3/brokerage/orders/historical/batch?order_status=OPEN", null, creds);
      const live = unwrapCoinbaseLive(res, "fetchOpenOrders");
      if (!live) return res;
      const list = Array.isArray(live.orders) ? live.orders : [];
      return {
        ok: true,
        openOrders: list.map((o) => ({
          orderId: String(o.order_id),
          clientOrderId: String(o.client_order_id || ""),
          exchangeId: "coinbase",
          pair: String(o.product_id || "").replace("-", "/"),
          side: String(o.side || "").toUpperCase(),
          status: "OPEN",
          quantity: Number(o.order_configuration?.limit_limit_gtc?.base_size || 0),
          filledQty: Number(o.filled_size || 0),
          limitPrice: Number(o.order_configuration?.limit_limit_gtc?.limit_price || 0),
        })),
      };
    },
    attemptForbiddenWithdrawal(creds) {
      return request("POST", "/v2/accounts/primary/withdrawals", { amount: "0.01" }, creds);
    },
  };
}

/* =========================== 3. NDAX CANADA =========================== */
function createNdaxAdapter({ transport = null, wsClient = null } = {}) {
  const host = "https://api.ndax.io:8443/AP";

  function sign(nonce, userId, apiKey, apiSecret) {
    return crypto.createHmac("sha256", apiSecret).update(`${nonce}${userId}${apiKey}`).digest("hex");
  }

  async function requestTransport(endpoint, payload, creds) {
    assertNotWithdrawalAction(endpoint);
    const nonce = nextMonotonicNonce();
    const sig = sign(nonce, creds.userId, creds.apiKey, creds.apiSecret);
    return transport({
      exchangeId: "ndax",
      method: "POST",
      url: `${host}/${endpoint}`,
      headers: {
        "Content-Type": "application/json",
        "X-NDAX-API-KEY": creds.apiKey,
        "X-NDAX-USER-ID": String(creds.userId),
        "X-NDAX-NONCE": nonce,
        "X-NDAX-SIGNATURE": sig,
      },
      body: JSON.stringify({ OMSId: 1, ...payload }),
    });
  }

  function roundStep(value, step, mode = "floor") {
    if (!Number.isFinite(step) || step <= 0) return value;
    const units = value / step;
    const rounded = mode === "ceil" ? Math.ceil(units - 1e-12) : Math.floor(units + 1e-12);
    const decimals = Math.max(0, (String(step).split(".")[1] || "").length);
    return Number((rounded * step).toFixed(Math.min(8, decimals)));
  }

  async function resolveLiveNdaxInstrument(call, omsId, pair) {
    const [base, wantedQuote] = pair.split("/");
    const instruments = await call("GetInstruments", { OMSId: omsId });
    if (!Array.isArray(instruments)) throw new Error("NDAX did not return its instrument directory.");

    const normalized = instruments.map((raw) => {
      const lower = {};
      for (const [k, v] of Object.entries(raw || {})) lower[k.toLowerCase()] = v;
      return lower;
    });

    const running = normalized.filter((inst) => {
      const st = String(inst.sessionstatus ?? "").toLowerCase();
      return st === "running" || st === "1";
    });

    // Exact match first (e.g. BTC/CAD or BTC/USD), then USDC/USDT fallback for USD-funded NDAX accounts
    const candidates = wantedQuote === "USD" ? ["USD", "USDC", "USDT"] : ["CAD"];
    for (const q of candidates) {
      const match = running.find(
        (inst) =>
          String(inst.product1symbol || "").trim().toUpperCase() === base &&
          String(inst.product2symbol || "").trim().toUpperCase() === q
      );
      if (match) {
        return {
          instrumentId: Number(match.instrumentid),
          quoteUsed: q,
          tick: Number(match.priceincrement) || 0.01,
          step: Number(match.quantityincrement) || 0.0001,
          minQty: Number(match.minimumquantity) || 0.0001,
        };
      }
    }
    throw new Error(`NDAX does not list an active ${pair} (or ${base}/USDC) spot market.`);
  }

  return {
    id: "ndax",
    displayName: "NDAX Canada",
    quotes: ["CAD", "USD"],
    async fetchBalances(creds) {
      if (wsClient) {
        return wsClient.authenticated(creds, async ({ omsId, accountId, call }) => {
          const positions = await call("GetAccountPositions", { OMSId: omsId, AccountId: accountId });
          const avail = {};
          for (const row of Array.isArray(positions) ? positions : []) {
            const sym = String(row.ProductSymbol ?? row.productSymbol ?? "").trim().toUpperCase();
            const amount = Number(row.Amount ?? row.amount ?? 0);
            const hold = Number(row.Hold ?? row.hold ?? 0);
            if (sym && Number.isFinite(amount)) {
              avail[sym] = (avail[sym] || 0) + Math.max(0, amount - (Number.isFinite(hold) ? hold : 0));
            }
          }
          return summarizeBalances("ndax", "NDAX Canada", avail);
        });
      }
      const res = await requestTransport("GetAccountPositions", { AccountId: Number(creds.userId) }, creds);
      return res.balances || summarizeBalances("ndax", "NDAX Canada", res.assets || {});
    },
    async placeOrder(order, creds) {
      const v = validateSpotOrder(order);
      const clientOrderIdNum = Number.parseInt(crypto.createHash("sha256").update(v.clientOrderId).digest("hex").slice(0, 8), 16);

      if (wsClient) {
        return wsClient.authenticated(creds, async ({ omsId, accountId, call }) => {
          const inst = await resolveLiveNdaxInstrument(call, omsId, v.pair);
          const qty = roundStep(v.quantity, inst.step, "floor");
          if (qty < inst.minQty || qty <= 0) {
            throw new Error(`Order quantity ${qty} is below NDAX minimum (${inst.minQty}) for ${v.pair}.`);
          }
          let limitPrice = v.price || 0;
          let timeInForce = 1; // GTC
          if (v.type === "MARKET") {
            const lvl = await call("GetLevel1", { OMSId: omsId, InstrumentId: inst.instrumentId });
            const top = v.side === "BUY" ? Number(lvl?.BestOffer ?? lvl?.bestOffer ?? v.referencePrice) : Number(lvl?.BestBid ?? lvl?.bestBid ?? v.referencePrice);
            if (!Number.isFinite(top) || top <= 0) throw new Error(`NDAX live quote unavailable for ${v.pair}.`);
            const collared = v.side === "BUY" ? top * 1.003 : top * 0.997;
            limitPrice = roundStep(collared, inst.tick, v.side === "BUY" ? "ceil" : "floor");
            timeInForce = 3; // IOC market-like limit collar (matches LiveTradingClient.kt)
          } else {
            limitPrice = roundStep(limitPrice, inst.tick, v.side === "BUY" ? "floor" : "ceil");
          }

          const sent = await call("SendOrder", {
            OMSId: omsId,
            AccountId: accountId,
            InstrumentId: inst.instrumentId,
            TimeInForce: timeInForce,
            ClientOrderId: clientOrderIdNum,
            OrderIdOCO: 0,
            UseDisplayQuantity: false,
            Side: v.side === "BUY" ? 0 : 1,
            Quantity: qty,
            OrderType: 2, // Limit
            PegPriceType: 3,
            LimitPrice: limitPrice,
          });
          const statusStr = String(sent?.status ?? sent?.Status ?? "");
          if (statusStr.toLowerCase() !== "accepted") {
            throw new Error(`NDAX rejected order for ${v.pair}: ${sent?.errormsg || sent?.errorMsg || statusStr || "Rejected"}`);
          }
          const orderId = String(sent?.OrderId ?? sent?.orderId ?? clientOrderIdNum);
          return {
            ok: true,
            order: {
              orderId,
              clientOrderId: v.clientOrderId,
              exchangeId: "ndax",
              pair: v.pair,
              quoteUsed: inst.quoteUsed,
              side: v.side,
              type: v.type,
              status: v.type === "MARKET" ? "FILLED" : "OPEN",
              quantity: qty,
              filledQty: v.type === "MARKET" ? qty : 0,
              avgFillPrice: limitPrice,
            },
          };
        });
      }

      return requestTransport(
        "SendOrder",
        {
          InstrumentId: toNdaxInstrumentId(v.pair),
          AccountId: Number(creds.userId),
          Side: v.side === "BUY" ? 0 : 1,
          OrderType: v.type === "LIMIT" ? 2 : 1,
          Quantity: v.quantity,
          LimitPrice: v.type === "LIMIT" ? v.price : 0,
          ClientOrderId: clientOrderIdNum,
          ClientOrderTag: v.clientOrderId,
          TimeInForce: 1,
        },
        creds
      );
    },
    async queryOrder({ orderId, clientOrderId }, creds) {
      if (wsClient) {
        return wsClient.authenticated(creds, async ({ omsId, accountId, call }) => {
          const st = await call("GetOrderStatus", { OMSId: omsId, AccountId: accountId, OrderId: Number(orderId) });
          const rawState = String(st?.OrderState ?? st?.orderState ?? "Working").toLowerCase();
          const mapped = rawState.includes("fully") ? "FILLED" : rawState.includes("cancel") ? "CANCELED" : "OPEN";
          return {
            ok: true,
            order: {
              orderId: String(st?.OrderId ?? orderId),
              clientOrderId: clientOrderId || String(st?.ClientOrderId ?? ""),
              exchangeId: "ndax",
              status: mapped,
              quantity: Number(st?.OrigQuantity ?? st?.Quantity ?? 0),
              filledQty: Number(st?.QuantityExecuted ?? 0),
              avgFillPrice: Number(st?.AvgPrice ?? st?.Price ?? 0),
              feePaid: 0,
            },
          };
        });
      }
      return requestTransport("GetOrderStatus", { AccountId: Number(creds.userId), OrderId: orderId, ClientOrderTag: clientOrderId }, creds);
    },
    async cancelOrder({ orderId }, creds) {
      if (wsClient) {
        return wsClient.authenticated(creds, async ({ omsId, accountId, call }) => {
          await call("CancelOrder", { OMSId: omsId, AccountId: accountId, OrderId: Number(orderId) });
          return { ok: true, order: { orderId: String(orderId), exchangeId: "ndax", status: "CANCELED" } };
        });
      }
      return requestTransport("CancelOrder", { AccountId: Number(creds.userId), OrderId: orderId }, creds);
    },
    async fetchOpenOrders(creds) {
      if (wsClient) {
        return wsClient.authenticated(creds, async ({ omsId, accountId, call }) => {
          const rows = await call("GetOpenOrders", { OMSId: omsId, AccountId: accountId });
          const openOrders = (Array.isArray(rows) ? rows : []).map((o) => ({
            orderId: String(o.OrderId ?? o.orderId),
            clientOrderId: String(o.ClientOrderId ?? o.clientOrderId ?? ""),
            exchangeId: "ndax",
            pair: `INST-${o.Instrument ?? o.InstrumentId ?? ""}`,
            side: String(o.Side ?? "").toUpperCase() === "SELL" || Number(o.Side) === 1 ? "SELL" : "BUY",
            status: "OPEN",
            quantity: Number(o.OrigQuantity ?? o.Quantity ?? 0),
            filledQty: Number(o.QuantityExecuted ?? 0),
            limitPrice: Number(o.Price ?? 0),
          }));
          return { ok: true, openOrders };
        });
      }
      return requestTransport("GetOpenOrders", { AccountId: Number(creds.userId) }, creds);
    },
    attemptForbiddenWithdrawal(creds) {
      assertNotWithdrawalAction("CreateWithdrawTicket");
      return requestTransport("CreateWithdrawTicket", { Amount: 0.01 }, creds);
    },
  };
}

/* =========================== 4. GEMINI ACTIVETRADER =========================== */
function createGeminiAdapter({ transport }) {
  const host = "https://api.gemini.com";

  function signPayload(payloadObj, apiSecret) {
    const payloadB64 = Buffer.from(JSON.stringify(payloadObj), "utf8").toString("base64");
    const signature = crypto.createHmac("sha384", String(apiSecret || "").trim()).update(payloadB64).digest("hex");
    return { payloadB64, signature };
  }

  async function request(uriPath, fields, creds) {
    assertNotWithdrawalAction(uriPath);
    const payloadObj = {
      request: uriPath,
      nonce: nextMonotonicNonce(),
      ...(fields || {}),
    };
    const { payloadB64, signature } = signPayload(payloadObj, creds.apiSecret);
    return transport({
      exchangeId: "gemini",
      method: "POST",
      url: `${host}${uriPath}`,
      headers: {
        "Content-Type": "text/plain",
        "X-GEMINI-APIKEY": String(creds.apiKey || "").trim(),
        "X-GEMINI-PAYLOAD": payloadB64,
        "X-GEMINI-SIGNATURE": signature,
        "Cache-Control": "no-cache",
      },
      body: "",
    });
  }

  function unwrapGeminiLive(res, label) {
    if (!isLiveTransportResponse(res)) return null;
    if (!res.ok || res.data?.result === "error") {
      const msg = res.data?.message || res.data?.reason || `HTTP ${res.status}`;
      throw new Error(`Gemini ActiveTrader ${label} failed: ${msg}`);
    }
    return res.data;
  }

  return {
    id: "gemini",
    displayName: "Gemini ActiveTrader",
    quotes: ["USD", "CAD"],
    async fetchBalances(creds) {
      const res = await request("/v1/balances", {}, creds);
      if (!isLiveTransportResponse(res)) {
        return res.balances || summarizeBalances("gemini", "Gemini ActiveTrader", res.assets || {});
      }
      const arr = unwrapGeminiLive(res, "balances");
      const avail = {};
      for (const item of Array.isArray(arr) ? arr : []) {
        const cur = String(item?.currency || "").toUpperCase();
        const val = Number(item?.available ?? item?.amount ?? 0);
        if (cur && Number.isFinite(val) && val > 0) {
          avail[cur] = (avail[cur] || 0) + val;
        }
      }
      return summarizeBalances("gemini", "Gemini ActiveTrader", avail);
    },
    async placeOrder(order, creds) {
      const v = validateSpotOrder(order);
      const symbol = toGeminiSymbol(v.pair);
      const isMarket = v.type === "MARKET";
      const basePx = isMarket ? Number(v.referencePrice || v.price || 0) : v.price;
      if (!Number.isFinite(basePx) || basePx <= 0) {
        throw new Error("Gemini requires a valid reference/limit price to collar IOC orders.");
      }
      const orderPx = isMarket
        ? (v.side === "BUY" ? basePx * 1.015 : basePx * 0.985)
        : basePx;

      const fields = {
        client_order_id: v.clientOrderId,
        symbol,
        amount: String(Number(v.quantity.toFixed(6))),
        price: String(Number(orderPx.toFixed(orderPx >= 100 ? 2 : 5))),
        side: v.side.toLowerCase(),
        type: "exchange limit",
      };
      if (isMarket) {
        fields.options = ["immediate-or-cancel"];
      }

      const res = await request("/v1/order/new", fields, creds);
      const live = unwrapGeminiLive(res, "placeOrder");
      if (!live) return res;
      const orderId = String(live.order_id || live.id || v.clientOrderId);
      const execQty = Number(live.executed_amount || 0);
      return {
        ok: true,
        order: {
          orderId,
          clientOrderId: v.clientOrderId,
          exchangeId: "gemini",
          pair: v.pair,
          side: v.side,
          type: v.type,
          status: live.is_cancelled ? "CANCELED" : (!live.is_live && execQty > 0 ? "FILLED" : "OPEN"),
          quantity: Number(live.original_amount || v.quantity),
          filledQty: execQty,
          avgFillPrice: Number(live.avg_execution_price || orderPx),
        },
      };
    },
    async queryOrder({ orderId, clientOrderId }, creds) {
      const fields = orderId ? { order_id: String(orderId) } : { client_order_id: String(clientOrderId || "") };
      const res = await request("/v1/order/status", fields, creds);
      const live = unwrapGeminiLive(res, "queryOrder");
      if (!live) return res;
      const status = live.is_cancelled ? "CANCELED" : (!live.is_live && Number(live.executed_amount || 0) > 0 ? "FILLED" : "OPEN");
      return {
        ok: true,
        order: {
          orderId: String(live.order_id || orderId || ""),
          clientOrderId: String(live.client_order_id || clientOrderId || ""),
          exchangeId: "gemini",
          status,
          quantity: Number(live.original_amount || 0),
          filledQty: Number(live.executed_amount || 0),
          avgFillPrice: Number(live.avg_execution_price || live.price || 0),
          feePaid: 0,
        },
      };
    },
    async cancelOrder({ orderId }, creds) {
      const res = await request("/v1/order/cancel", { order_id: String(orderId) }, creds);
      const live = unwrapGeminiLive(res, "cancelOrder");
      if (!live) return res;
      return { ok: true, order: { orderId: String(orderId), exchangeId: "gemini", status: "CANCELED" } };
    },
    async fetchOpenOrders(creds) {
      const res = await request("/v1/orders", {}, creds);
      const live = unwrapGeminiLive(res, "fetchOpenOrders");
      if (!live) return res;
      const rows = Array.isArray(live) ? live : [];
      return {
        ok: true,
        openOrders: rows.map((o) => ({
          orderId: String(o.order_id),
          clientOrderId: String(o.client_order_id || ""),
          exchangeId: "gemini",
          pair: String(o.symbol || "").toUpperCase(),
          side: String(o.side || "").toUpperCase(),
          status: "OPEN",
          quantity: Number(o.original_amount || 0),
          filledQty: Number(o.executed_amount || 0),
          limitPrice: Number(o.price || 0),
        })),
      };
    },
    attemptForbiddenWithdrawal(creds) {
      return request("/v1/withdraw/btc", { amount: "0.01", address: "blocked" }, creds);
    },
  };
}

function createExchangeAdapter(exchangeId, { transport, wsClient } = {}) {
  const id = String(exchangeId || "").trim().toLowerCase();
  if (id === "kraken") return createKrakenAdapter({ transport });
  if (id === "coinbase") return createCoinbaseAdapter({ transport });
  if (id === "ndax") return createNdaxAdapter({ transport, wsClient });
  if (id === "gemini") return createGeminiAdapter({ transport });
  throw new Error(`Unsupported exchange adapter '${exchangeId}'.`);
}

/**
 * Computes whether real live order submission is permitted.
 * Requires EVERY gate to pass simultaneously; fails closed on any missing gate.
 * In Private Owner Build mode (`privateOwnerBuild: true`), the owner's local private build
 * unlocks the RC1 release lock and Stripe requirement while STILL enforcing:
 *   1. STOP ALL kill switch is NOT active
 *   2. All 4 exchanges passed zero-funds verification
 *   3. At least one encrypted exchange key with Withdrawals OFF is configured
 *   4. Explicit Live-Mode opt-in (fresh preflight + risk disclosure + typing START LIVE)
 */
function evaluateLiveTradingGate({
  verificationReport,
  entitlement,
  vaultSummaries,
  liveOptIn,
  stopAllTripped,
  liveNetworkDispatchLocked = LIVE_NETWORK_DISPATCH_LOCKED,
  privateOwnerBuild = false,
}) {
  const blockers = [];
  const effectiveDispatchLocked = privateOwnerBuild ? false : Boolean(liveNetworkDispatchLocked);

  if (stopAllTripped) {
    blockers.push("STOP ALL emergency kill switch is active. Reset only after verifying exchange state.");
  }
  if (!verificationReport || verificationReport.allPassed !== true) {
    blockers.push("Kraken Pro, Coinbase Advanced, NDAX Canada, and Gemini ActiveTrader must all pass zero-funds order, fill, cancel, and recovery checks.");
  }
  if (!privateOwnerBuild && (!entitlement || entitlement.active !== true || entitlement.verifiedServerSide !== true)) {
    blockers.push("Server-verified Stripe Pro or Elite membership is required for Live Spot Trading.");
  }
  const configuredValid = (vaultSummaries || []).filter((s) => s.configured && s.withdrawalsOffConfirmed);
  if (configuredValid.length === 0) {
    blockers.push("At least one on-device encrypted exchange key with Withdrawals OFF is required.");
  }
  if (!liveOptIn || liveOptIn.riskAccepted !== true || liveOptIn.typedPhrase !== "START LIVE" || !liveOptIn.preflightFresh) {
    blockers.push("Explicit Live-Mode opt-in (fresh preflight + risk checkbox + typing START LIVE) is required.");
  }
  if (effectiveDispatchLocked) {
    blockers.push("RC1 Build Safety Lock: Live network order dispatch remains hard-locked pending clean Windows PC review and owner release flip.");
  }

  return {
    unlocked: blockers.length === 0,
    liveNetworkDispatchLocked: effectiveDispatchLocked,
    privateOwnerBuild: Boolean(privateOwnerBuild),
    blockers,
  };
}

module.exports = {
  LIVE_NETWORK_DISPATCH_LOCKED,
  ALLOWED_PAIRS,
  EXCHANGE_CATALOG,
  nextMonotonicNonce,
  assertNotWithdrawalAction,
  validateSpotOrder,
  toKrakenPair,
  toCoinbaseProductId,
  toNdaxInstrumentId,
  toGeminiSymbol,
  buildCoinbaseJwt,
  createKrakenAdapter,
  createCoinbaseAdapter,
  createNdaxAdapter,
  createGeminiAdapter,
  createExchangeAdapter,
  evaluateLiveTradingGate,
};
