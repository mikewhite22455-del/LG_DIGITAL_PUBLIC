"use strict";

const crypto = require("node:crypto");

const ALLOWED_LIVE_HTTP_HOSTS = new Set([
  "api.kraken.com",
  "api.coinbase.com",
  "api.exchange.coinbase.com",
  "api.ndax.io",
  "api.gemini.com",
  "api.frankfurter.app",
]);

const ALLOWED_LIVE_WS_HOSTS = new Set(["api.ndax.io"]);

const FORBIDDEN_PATH_RE = /(withdraw|withdrawal|withdrawals|transfer|transfers|depositaddress|sendfunds|payout|createwithdrawticket|submitwithdrawticket)/i;

const DEFAULT_TIMEOUT_MS = 12_000;

function assertAllowedHttpsUrl(rawUrl) {
  let parsed;
  try {
    parsed = new URL(String(rawUrl || ""));
  } catch {
    throw new Error(`Invalid URL '${rawUrl}'.`);
  }
  if (parsed.protocol !== "https:") {
    throw new Error(`Blocked non-HTTPS live exchange request: '${parsed.protocol}'.`);
  }
  if (!ALLOWED_LIVE_HTTP_HOSTS.has(parsed.hostname)) {
    throw new Error(`Blocked unapproved exchange host '${parsed.hostname}'.`);
  }
  if (FORBIDDEN_PATH_RE.test(parsed.pathname) || FORBIDDEN_PATH_RE.test(parsed.search)) {
    throw new Error(`Blocked prohibited fund-movement endpoint '${parsed.pathname}'. Withdrawals are permanently disabled.`);
  }
  return parsed.toString();
}

function assertAllowedWssUrl(rawUrl) {
  let parsed;
  try {
    parsed = new URL(String(rawUrl || ""));
  } catch {
    throw new Error(`Invalid WebSocket URL '${rawUrl}'.`);
  }
  if (parsed.protocol !== "wss:") {
    throw new Error(`Blocked non-WSS live exchange WebSocket: '${parsed.protocol}'.`);
  }
  if (!ALLOWED_LIVE_WS_HOSTS.has(parsed.hostname)) {
    throw new Error(`Blocked unapproved WebSocket host '${parsed.hostname}'.`);
  }
  return parsed.toString();
}

/**
 * Hardened live HTTPS transport for Kraken Pro, Coinbase Advanced, NDAX, and Gemini ActiveTrader.
 * - Enforces HTTPS-only + strict exchange host allowlist.
 * - Disables redirects (prevents redirect-based credential leaks).
 * - Blocks any withdrawal/transfer path before network I/O.
 * - Never logs API keys, secrets, or Authorization headers.
 */
function createLiveHttpTransport({ fetchImpl = globalThis.fetch, timeoutMs = DEFAULT_TIMEOUT_MS } = {}) {
  if (typeof fetchImpl !== "function") {
    throw new Error("Live HTTP transport requires fetch support (Node 22+ / Electron).");
  }

  return async function liveTransport(req) {
    const safeUrl = assertAllowedHttpsUrl(req?.url);
    const method = String(req?.method || "GET").toUpperCase();
    if (!["GET", "POST", "DELETE"].includes(method)) {
      throw new Error(`Unsupported HTTP method '${method}'.`);
    }

    const headers = {
      Accept: "application/json",
      "User-Agent": "LGDigital-Desktop/1.1.0",
      ...(req?.headers || {}),
    };

    const options = {
      method,
      headers,
      redirect: "error",
      signal: AbortSignal.timeout(timeoutMs),
    };
    if (method !== "GET" && req?.body !== undefined && req?.body !== null) {
      options.body = String(req.body);
    }

    const res = await fetchImpl(safeUrl, options);
    const rawText = await res.text();
    let data = null;
    if (rawText) {
      try {
        data = JSON.parse(rawText);
      } catch {
        data = { rawText: rawText.slice(0, 400) };
      }
    }

    return {
      ok: res.ok,
      status: res.status,
      data,
      rawText: rawText.slice(0, 400),
    };
  };
}

let lastNdaxNonce = 0;
function nextNdaxNonce() {
  const now = Date.now();
  lastNdaxNonce = Math.max(now, lastNdaxNonce + 1);
  return String(lastNdaxNonce);
}

/**
 * Live AlphaPoint WebSocket Gateway client for NDAX Canada (`wss://api.ndax.io/WSGateway/`).
 * Mirrors `NdaxReadOnlyGateway.kt` + `LiveTradingClient.kt` so live CAD & USD/USDC
 * authentication, balances, instruments, order placement, status, open orders, and cancel
 * work reliably over NDAX's production WebSocket API with zero third-party packages.
 */
function createNdaxWsClient({
  WebSocketImpl = globalThis.WebSocket,
  wsUrl = "wss://api.ndax.io/WSGateway/",
  timeoutMs = 15_000,
} = {}) {
  async function authenticated(creds, actionFn) {
    if (typeof WebSocketImpl !== "function") {
      throw new Error("NDAX live WebSocket requires Node 22+ / Electron WebSocket support.");
    }
    const safeWsUrl = assertAllowedWssUrl(wsUrl);
    const userId = String(creds?.userId || "").trim();
    const apiKey = String(creds?.apiKey || "").trim();
    const apiSecret = String(creds?.apiSecret || "").trim();
    const numericUserId = Number.parseInt(userId, 10);

    if (!/^\d{1,12}$/.test(userId) || !Number.isFinite(numericUserId) || numericUserId <= 0) {
      throw new Error("NDAX requires your numeric User ID (digits only).");
    }
    if (!apiKey || !apiSecret) {
      throw new Error("NDAX API key and secret are required.");
    }

    const socket = new WebSocketImpl(safeWsUrl);
    const pending = new Map();
    let seq = 0;
    let closed = false;

    const failAll = (err) => {
      closed = true;
      for (const [, waiter] of pending) {
        clearTimeout(waiter.timer);
        waiter.reject(err);
      }
      pending.clear();
    };

    const openPromise = new Promise((resolve, reject) => {
      const openTimer = setTimeout(() => {
        try { socket.close(); } catch {}
        reject(new Error("Timed out connecting to NDAX WebSocket gateway."));
      }, timeoutMs);

      const onOpen = () => {
        clearTimeout(openTimer);
        resolve();
      };
      const onError = () => {
        clearTimeout(openTimer);
        const err = new Error("Could not connect to NDAX secure WebSocket (wss://api.ndax.io/WSGateway/).");
        failAll(err);
        reject(err);
      };
      const onClose = () => {
        failAll(new Error("NDAX WebSocket closed before completing request."));
      };
      const onMessage = (event) => {
        const text = typeof event?.data === "string" ? event.data : String(event?.data || "");
        let envelope;
        try {
          envelope = JSON.parse(text);
        } catch {
          return;
        }
        const id = Number(envelope?.i);
        const kind = Number(envelope?.m);
        if (!pending.has(id) || (kind !== 1 && kind !== 5)) return;
        const waiter = pending.get(id);
        pending.delete(id);
        clearTimeout(waiter.timer);

        if (kind === 5) {
          waiter.reject(new Error(`NDAX rejected '${waiter.method}'. Check API key permissions and account access.`));
          return;
        }
        let body = envelope.o;
        if (typeof body === "string") {
          try {
            body = JSON.parse(body);
          } catch {
            waiter.reject(new Error(`NDAX returned malformed response for '${waiter.method}'.`));
            return;
          }
        }
        if (body && !Array.isArray(body) && typeof body === "object") {
          const errCode = Number(body.errorcode ?? body.ErrorCode ?? 0);
          if (body.result === false || (Number.isFinite(errCode) && errCode !== 0)) {
            const detail = body.errormsg || body.errorMsg || body.detail || `error code ${errCode}`;
            waiter.reject(new Error(`NDAX '${waiter.method}' failed: ${detail}`));
            return;
          }
        }
        waiter.resolve(body);
      };

      if (typeof socket.addEventListener === "function") {
        socket.addEventListener("open", onOpen);
        socket.addEventListener("error", onError);
        socket.addEventListener("close", onClose);
        socket.addEventListener("message", onMessage);
      } else {
        socket.onopen = onOpen;
        socket.onerror = onError;
        socket.onclose = onClose;
        socket.onmessage = onMessage;
      }
    });

    function call(method, payload = {}) {
      if (FORBIDDEN_PATH_RE.test(String(method || ""))) {
        return Promise.reject(new Error(`Blocked prohibited NDAX fund-movement method '${method}'. Withdrawals are permanently disabled.`));
      }
      if (closed) {
        return Promise.reject(new Error("NDAX WebSocket session is already closed."));
      }
      seq += 2;
      const reqId = seq;
      const frame = JSON.stringify({
        m: 0,
        i: reqId,
        n: method,
        o: JSON.stringify(payload),
      });
      return new Promise((resolve, reject) => {
        const timer = setTimeout(() => {
          pending.delete(reqId);
          reject(new Error(`NDAX '${method}' timed out.`));
        }, timeoutMs);
        pending.set(reqId, { method, resolve, reject, timer });
        try {
          socket.send(frame);
        } catch (err) {
          clearTimeout(timer);
          pending.delete(reqId);
          reject(err);
        }
      });
    }

    try {
      await openPromise;
      const nonce = nextNdaxNonce();
      const signature = crypto.createHmac("sha256", apiSecret).update(`${nonce}${userId}${apiKey}`).digest("hex");
      const auth = await call("AuthenticateUser", {
        APIKey: apiKey,
        Signature: signature,
        UserId: userId,
        Nonce: nonce,
      });

      const isAuthed = Boolean(auth?.Authenticated ?? auth?.authenticated);
      const isLocked = Boolean(auth?.Locked ?? auth?.locked);
      const requires2FA = Boolean(auth?.Requires2FA ?? auth?.requires2FA);
      if (isLocked) throw new Error("NDAX reports this account is locked.");
      if (requires2FA) throw new Error("NDAX requested additional 2FA verification on this API key.");
      if (!isAuthed) throw new Error("NDAX rejected authentication. Check numeric User ID, API Key, and API Secret.");

      const user = auth?.User || auth?.user || {};
      const omsId = Number(user.OMSId ?? user.omsId ?? 1) || 1;
      let accountId = Number(user.AccountId ?? user.accountId ?? 0);

      if (!Number.isFinite(accountId) || accountId <= 0) {
        const accounts = await call("GetUserAccounts", { OMSId: omsId, UserId: numericUserId });
        if (Array.isArray(accounts) && accounts.length > 0) {
          const first = accounts[0];
          accountId = typeof first === "object" ? Number(first.AccountId ?? first.accountId ?? 0) : Number(first);
        }
      }
      if (!Number.isFinite(accountId) || accountId <= 0) {
        throw new Error("NDAX did not return a valid trading AccountId.");
      }

      return await actionFn({ omsId, accountId, call });
    } finally {
      closed = true;
      for (const [, waiter] of pending) clearTimeout(waiter.timer);
      pending.clear();
      try { socket.close(1000, "done"); } catch {}
    }
  }

  return { authenticated };
}

const LIVE_MARKET_SYMBOLS = [
  { base: "BTC", krakenUsd: "XXBTZUSD", krakenCad: "XXBTZCAD", coinbaseUsd: "BTC-USD", coinbaseCad: "BTC-CAD" },
  { base: "ETH", krakenUsd: "XETHZUSD", krakenCad: "XETHZCAD", coinbaseUsd: "ETH-USD", coinbaseCad: "ETH-CAD" },
  { base: "SOL", krakenUsd: "SOLUSD", krakenCad: "SOLCAD", coinbaseUsd: "SOL-USD", coinbaseCad: "SOL-CAD" },
  { base: "XRP", krakenUsd: "XXRPZUSD", krakenCad: "XXRPZCAD", coinbaseUsd: "XRP-USD", coinbaseCad: null },
  { base: "LTC", krakenUsd: "XLTCZUSD", krakenCad: "XLTCZCAD", coinbaseUsd: "LTC-USD", coinbaseCad: null },
  { base: "DOGE", krakenUsd: "XDGUSD", krakenCad: "XDGCAD", coinbaseUsd: "DOGE-USD", coinbaseCad: null },
];

/**
 * Fetches live spot tickers (USD & CAD) + live USD/CAD FX rate + live 1H candles from Kraken Public API.
 * Strictly read-only public endpoints — requires zero API keys.
 */
async function fetchLiveSpotMarkets({ fetchImpl = globalThis.fetch, timeoutMs = 10_000 } = {}) {
  const krakenPairs = [
    "USDCAD",
    ...LIVE_MARKET_SYMBOLS.flatMap((s) => [s.krakenUsd, s.krakenCad]),
  ];
  const tickerUrl = assertAllowedHttpsUrl(
    `https://api.kraken.com/0/public/Ticker?pair=${encodeURIComponent(krakenPairs.join(","))}`
  );

  const res = await fetchImpl(tickerUrl, {
    method: "GET",
    headers: { Accept: "application/json", "User-Agent": "LGDigital-Desktop/1.1.0" },
    redirect: "error",
    signal: AbortSignal.timeout(timeoutMs),
  });
  if (!res.ok) {
    throw new Error(`Live market feed error (HTTP ${res.status}).`);
  }
  const payload = await res.json();
  if (Array.isArray(payload?.error) && payload.error.length > 0) {
    throw new Error(`Kraken public feed error: ${payload.error.join(", ")}`);
  }
  const result = payload?.result || {};

  function findTicker(code) {
    if (result[code]) return result[code];
    const upper = code.toUpperCase();
    for (const [k, v] of Object.entries(result)) {
      if (k.toUpperCase() === upper || k.toUpperCase().replace(/^[XZ]/, "") === upper.replace(/^[XZ]/, "")) {
        return v;
      }
    }
    return null;
  }

  const fxTicker = findTicker("USDCAD") || findTicker("ZUSDZCAD");
  const usdToCad = Number(fxTicker?.c?.[0]) || 1.385;

  const markets = {};
  for (const item of LIVE_MARKET_SYMBOLS) {
    const usdTick = findTicker(item.krakenUsd);
    const cadTick = findTicker(item.krakenCad);
    const usdPrice = Number(usdTick?.c?.[0]) || 0;
    const usdOpen = Number(usdTick?.o) || usdPrice;
    const usdDelta = usdOpen > 0 ? Number((((usdPrice - usdOpen) / usdOpen) * 100).toFixed(2)) : 0;
    const usdBid = Number(usdTick?.b?.[0]) || usdPrice;
    const usdAsk = Number(usdTick?.a?.[0]) || usdPrice;

    const cadPrice = Number(cadTick?.c?.[0]) || (usdPrice > 0 ? Number((usdPrice * usdToCad).toFixed(usdPrice > 100 ? 2 : 4)) : 0);
    const cadOpen = Number(cadTick?.o) || cadPrice;
    const cadDelta = cadOpen > 0 ? Number((((cadPrice - cadOpen) / cadOpen) * 100).toFixed(2)) : usdDelta;
    const cadBid = Number(cadTick?.b?.[0]) || cadPrice;
    const cadAsk = Number(cadTick?.a?.[0]) || cadPrice;

    if (usdPrice > 0) {
      markets[`${item.base}/USD`] = {
        pair: `${item.base}/USD`,
        base: item.base,
        quote: "USD",
        price: usdPrice,
        bid: usdBid,
        ask: usdAsk,
        spreadBps: usdPrice > 0 ? Number((((usdAsk - usdBid) / usdPrice) * 10_000).toFixed(2)) : 0,
        delta: usdDelta,
        volume24h: Number(usdTick?.v?.[1]) || 0,
        live: true,
        source: "Kraken Public Spot",
      };
    }
    if (cadPrice > 0) {
      markets[`${item.base}/CAD`] = {
        pair: `${item.base}/CAD`,
        base: item.base,
        quote: "CAD",
        price: cadPrice,
        bid: cadBid,
        ask: cadAsk,
        spreadBps: cadPrice > 0 ? Number((((cadAsk - cadBid) / cadPrice) * 10_000).toFixed(2)) : 0,
        delta: cadDelta,
        volume24h: Number(cadTick?.v?.[1]) || 0,
        live: true,
        source: cadTick ? "Kraken Public Spot (CAD)" : "Kraken USD × Live USD/CAD FX",
      };
    }
  }

  return {
    usdToCad: Number(usdToCad.toFixed(4)),
    fetchedAt: new Date().toISOString(),
    markets,
  };
}

/**
 * Fetches live OHLC candles for a spot pair from Kraken Public API (interval in minutes: 15, 60, 240, 1440).
 */
async function fetchLiveCandles(pair, { intervalMinutes = 60, fetchImpl = globalThis.fetch, timeoutMs = 10_000 } = {}) {
  const [base, quote] = String(pair || "BTC/USD").toUpperCase().split("/");
  const entry = LIVE_MARKET_SYMBOLS.find((s) => s.base === base);
  if (!entry) throw new Error(`Unsupported candle base asset '${base}'.`);

  const krakenCode = quote === "CAD" ? entry.krakenCad : entry.krakenUsd;
  const interval = [1, 5, 15, 30, 60, 240, 1440].includes(Number(intervalMinutes)) ? Number(intervalMinutes) : 60;
  const url = assertAllowedHttpsUrl(
    `https://api.kraken.com/0/public/OHLC?pair=${encodeURIComponent(krakenCode)}&interval=${interval}`
  );

  const res = await fetchImpl(url, {
    method: "GET",
    headers: { Accept: "application/json", "User-Agent": "LGDigital-Desktop/1.1.0" },
    redirect: "error",
    signal: AbortSignal.timeout(timeoutMs),
  });
  if (!res.ok) throw new Error(`Candle feed failed (HTTP ${res.status}).`);
  const payload = await res.json();
  if (Array.isArray(payload?.error) && payload.error.length > 0) {
    throw new Error(`Kraken candle error: ${payload.error.join(", ")}`);
  }
  const result = payload?.result || {};
  const seriesKey = Object.keys(result).find((k) => k !== "last");
  const rows = Array.isArray(result[seriesKey]) ? result[seriesKey] : [];
  return rows.slice(-60).map((r) => ({
    time: Number(r[0]) * 1000,
    open: Number(r[1]),
    high: Number(r[2]),
    low: Number(r[3]),
    close: Number(r[4]),
    volume: Number(r[6]),
  }));
}

module.exports = {
  ALLOWED_LIVE_HTTP_HOSTS,
  ALLOWED_LIVE_WS_HOSTS,
  assertAllowedHttpsUrl,
  assertAllowedWssUrl,
  createLiveHttpTransport,
  createNdaxWsClient,
  fetchLiveSpotMarkets,
  fetchLiveCandles,
};
