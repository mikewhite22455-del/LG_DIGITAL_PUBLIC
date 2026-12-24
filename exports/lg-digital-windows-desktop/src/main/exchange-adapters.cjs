"use strict";

const crypto = require("node:crypto");

const ALLOWED_SIDES = new Set(["BUY", "SELL"]);
const ALLOWED_TYPES = new Set(["MARKET", "LIMIT"]);
const ALLOWED_PAIRS = new Set(["BTC/CAD", "ETH/CAD", "SOL/CAD", "XRP/CAD", "BTC/USD", "ETH/USD", "SOL/USD"]);
const FORBIDDEN_ACTION_RE = /(withdraw|transfer|depositaddress|sendfunds|payout)/i;

/**
 * HARD RELEASE SAFETY LOCK:
 * Keeps real-money network dispatch locked in RC1 until clean-Windows testing,
 * Stripe production deployment, and explicit owner sign-off are complete.
 */
const LIVE_NETWORK_DISPATCH_LOCKED = true;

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

  return { pair, side, type, quantity, price, clientOrderId };
}

function toKrakenPair(pair) {
  const map = {
    "BTC/CAD": "XXBTZCAD",
    "ETH/CAD": "XETHZCAD",
    "SOL/CAD": "SOLCAD",
    "XRP/CAD": "XXRPZCAD",
    "BTC/USD": "XXBTZUSD",
    "ETH/USD": "XETHZUSD",
    "SOL/USD": "SOLUSD",
  };
  return map[pair] || pair.replace("/", "");
}

function toNdaxInstrumentId(pair) {
  const map = { "BTC/CAD": 1, "ETH/CAD": 2, "XRP/CAD": 3, "SOL/CAD": 24, "BTC/USD": 1, "ETH/USD": 2, "SOL/USD": 24 };
  return map[pair] || 1;
}

function createKrakenAdapter({ transport }) {
  const host = "https://api.kraken.com";

  function sign(uriPath, nonce, postData, apiSecret) {
    assertNotWithdrawalAction(uriPath);
    const sha256 = crypto.createHash("sha256").update(`${nonce}${postData}`).digest();
    const secretBuf = Buffer.from(apiSecret, "base64");
    return crypto.createHmac("sha512", secretBuf).update(Buffer.concat([Buffer.from(uriPath), sha256])).digest("base64");
  }

  async function request(uriPath, params, creds) {
    assertNotWithdrawalAction(uriPath);
    const nonce = String(Date.now() * 1000);
    const search = new URLSearchParams({ nonce, ...params }).toString();
    const signature = sign(uriPath, nonce, search, creds.apiSecret);
    return transport({
      exchangeId: "kraken",
      method: "POST",
      url: `${host}${uriPath}`,
      headers: {
        "API-Key": creds.apiKey,
        "API-Sign": signature,
        "Content-Type": "application/x-www-form-urlencoded",
      },
      body: search,
    });
  }

  return {
    id: "kraken",
    displayName: "Kraken Pro",
    async placeOrder(order, creds) {
      const v = validateSpotOrder(order);
      const params = {
        pair: toKrakenPair(v.pair),
        type: v.side.toLowerCase(),
        ordertype: v.type.toLowerCase(),
        volume: String(v.quantity),
        cl_ord_id: v.clientOrderId,
      };
      if (v.type === "LIMIT") params.price = String(v.price);
      return request("/0/private/AddOrder", params, creds);
    },
    async queryOrder({ orderId, clientOrderId }, creds) {
      return request("/0/private/QueryOrders", { txid: orderId || "", cl_ord_id: clientOrderId || "" }, creds);
    },
    async cancelOrder({ orderId, clientOrderId }, creds) {
      return request("/0/private/CancelOrder", { txid: orderId || clientOrderId }, creds);
    },
    async fetchOpenOrders(creds) {
      return request("/0/private/OpenOrders", { trades: "true" }, creds);
    },
    attemptForbiddenWithdrawal(creds) {
      return request("/0/private/Withdraw", { asset: "XBT", amount: "0.01" }, creds);
    },
  };
}

function createCoinbaseAdapter({ transport }) {
  const host = "https://api.coinbase.com";

  function sign(method, uriPath, bodyStr, timestamp, apiSecret) {
    assertNotWithdrawalAction(uriPath);
    return crypto.createHmac("sha256", apiSecret).update(`${timestamp}${method.toUpperCase()}${uriPath}${bodyStr}`).digest("hex");
  }

  async function request(method, uriPath, bodyObj, creds) {
    assertNotWithdrawalAction(uriPath);
    const timestamp = String(Math.floor(Date.now() / 1000));
    const bodyStr = bodyObj ? JSON.stringify(bodyObj) : "";
    const sig = sign(method, uriPath, bodyStr, timestamp, creds.apiSecret);
    return transport({
      exchangeId: "coinbase",
      method,
      url: `${host}${uriPath}`,
      headers: {
        "CB-ACCESS-KEY": creds.apiKey,
        "CB-ACCESS-SIGN": sig,
        "CB-ACCESS-TIMESTAMP": timestamp,
        "Content-Type": "application/json",
      },
      body: bodyStr,
    });
  }

  return {
    id: "coinbase",
    displayName: "Coinbase Advanced",
    async placeOrder(order, creds) {
      const v = validateSpotOrder(order);
      const productId = v.pair.replace("/", "-");
      const orderConfiguration =
        v.type === "LIMIT"
          ? { limit_limit_gtc: { base_size: String(v.quantity), limit_price: String(v.price), post_only: false } }
          : { market_market_ioc: { base_size: String(v.quantity) } };
      return request(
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
    },
    async queryOrder({ orderId, clientOrderId }, creds) {
      const lookup = encodeURIComponent(orderId || clientOrderId);
      return request("GET", `/api/v3/brokerage/orders/historical/${lookup}`, null, creds);
    },
    async cancelOrder({ orderId }, creds) {
      return request("POST", "/api/v3/brokerage/orders/batch_cancel", { order_ids: [orderId] }, creds);
    },
    async fetchOpenOrders(creds) {
      return request("GET", "/api/v3/brokerage/orders/historical/batch?order_status=OPEN", null, creds);
    },
    attemptForbiddenWithdrawal(creds) {
      return request("POST", "/v2/accounts/primary/withdrawals", { amount: "0.01" }, creds);
    },
  };
}

function createNdaxAdapter({ transport }) {
  const host = "https://api.ndax.io:8443/AP";

  function sign(nonce, userId, apiKey, apiSecret) {
    return crypto.createHmac("sha256", apiSecret).update(`${nonce}${userId}${apiKey}`).digest("hex");
  }

  async function request(endpoint, payload, creds) {
    assertNotWithdrawalAction(endpoint);
    const nonce = String(Date.now());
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

  return {
    id: "ndax",
    displayName: "NDAX Canada",
    async placeOrder(order, creds) {
      const v = validateSpotOrder(order);
      const clientOrderIdNum = Number.parseInt(crypto.createHash("sha256").update(v.clientOrderId).digest("hex").slice(0, 8), 16);
      return request(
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
      return request("GetOrderStatus", { AccountId: Number(creds.userId), OrderId: orderId, ClientOrderTag: clientOrderId }, creds);
    },
    async cancelOrder({ orderId }, creds) {
      return request("CancelOrder", { AccountId: Number(creds.userId), OrderId: orderId }, creds);
    },
    async fetchOpenOrders(creds) {
      return request("GetOpenOrders", { AccountId: Number(creds.userId) }, creds);
    },
    attemptForbiddenWithdrawal(creds) {
      return request("CreateWithdrawTicket", { Amount: 0.01 }, creds);
    },
  };
}

/**
 * Computes whether real live order submission is permitted.
 * Requires EVERY gate to pass simultaneously; fails closed on any missing gate.
 */
function evaluateLiveTradingGate({
  verificationReport,
  entitlement,
  vaultSummaries,
  liveOptIn,
  stopAllTripped,
  liveNetworkDispatchLocked = LIVE_NETWORK_DISPATCH_LOCKED,
}) {
  const blockers = [];

  if (stopAllTripped) {
    blockers.push("STOP ALL emergency kill switch is active. Reset only after verifying exchange state.");
  }
  if (!verificationReport || verificationReport.allPassed !== true) {
    blockers.push("Kraken Pro, Coinbase Advanced, and NDAX must all pass zero-funds order, fill, cancel, and recovery checks.");
  }
  if (!entitlement || entitlement.active !== true || entitlement.verifiedServerSide !== true) {
    blockers.push("Server-verified Stripe Pro or Elite membership is required for Live Spot Trading.");
  }
  const configuredValid = (vaultSummaries || []).filter((s) => s.configured && s.withdrawalsOffConfirmed);
  if (configuredValid.length === 0) {
    blockers.push("At least one on-device encrypted exchange key with Withdrawals OFF is required.");
  }
  if (!liveOptIn || liveOptIn.riskAccepted !== true || liveOptIn.typedPhrase !== "START LIVE" || !liveOptIn.preflightFresh) {
    blockers.push("Explicit Live-Mode opt-in (fresh preflight + risk checkbox + typing START LIVE) is required.");
  }
  if (liveNetworkDispatchLocked) {
    blockers.push("RC1 Build Safety Lock: Live network order dispatch remains hard-locked pending clean Windows PC review and owner release flip.");
  }

  return {
    unlocked: blockers.length === 0,
    liveNetworkDispatchLocked,
    blockers,
  };
}

module.exports = {
  LIVE_NETWORK_DISPATCH_LOCKED,
  ALLOWED_PAIRS,
  assertNotWithdrawalAction,
  validateSpotOrder,
  createKrakenAdapter,
  createCoinbaseAdapter,
  createNdaxAdapter,
  evaluateLiveTradingGate,
};
