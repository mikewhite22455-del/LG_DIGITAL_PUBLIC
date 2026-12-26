"use strict";

const crypto = require("node:crypto");
const fs = require("node:fs");
const path = require("node:path");
const { SUPPORTED_EXCHANGES } = require("./key-vault.cjs");
const {
  ALLOWED_PAIRS,
  EXCHANGE_CATALOG,
  createExchangeAdapter,
} = require("./exchange-adapters.cjs");
const {
  createLiveHttpTransport,
  createNdaxWsClient,
  fetchLiveSpotMarkets,
  fetchLiveCandles,
} = require("./live-transport.cjs");

const DEFAULT_CONFIG = Object.freeze({
  enabledExchanges: ["kraken", "coinbase", "ndax", "gemini"],
  quoteCurrencies: ["CAD", "USD"], // "CAD", "USD", or both
  baseAssets: ["BTC", "ETH", "SOL", "XRP"],
  orderNotional: 0, // 0 = Uncapped (use full available balance minus fee headroom); or any custom CAD/USD amount with no upper cap
  stopLossPct: 2.5, // Optional (0 = OFF, no upper cap)
  trailingStopPct: 2.0, // Optional (0 = OFF, no upper cap)
  takeProfitPct: 5.0, // Optional (0 = OFF, no upper cap)
  cooldownSec: 60, // Optional (0 = no cooldown)
  pollIntervalSec: 30,
  minConsensus: 2, // Minimum agreeing indicators out of 3
  exitOnly: false,
});

function nonNegativeNumber(val, min, fallback) {
  const n = Number(val);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, n);
}

function sanitizeConfig(raw = {}, prev = DEFAULT_CONFIG) {
  const allowedBases = new Set(["BTC", "ETH", "SOL", "XRP", "LTC", "DOGE"]);
  const allowedQuotes = new Set(["CAD", "USD"]);

  const enabledExchanges = Array.isArray(raw.enabledExchanges)
    ? [...new Set(raw.enabledExchanges.map((x) => String(x || "").toLowerCase()).filter((x) => SUPPORTED_EXCHANGES.includes(x)))]
    : [...prev.enabledExchanges];

  const quoteCurrencies = Array.isArray(raw.quoteCurrencies)
    ? [...new Set(raw.quoteCurrencies.map((x) => String(x || "").toUpperCase()).filter((x) => allowedQuotes.has(x)))]
    : [...prev.quoteCurrencies];

  const baseAssets = Array.isArray(raw.baseAssets)
    ? [...new Set(raw.baseAssets.map((x) => String(x || "").toUpperCase()).filter((x) => allowedBases.has(x)))]
    : [...prev.baseAssets];

  return {
    enabledExchanges: enabledExchanges.length ? enabledExchanges : ["kraken"],
    quoteCurrencies: quoteCurrencies.length ? quoteCurrencies : ["CAD", "USD"],
    baseAssets: baseAssets.length ? baseAssets : ["BTC", "ETH"],
    orderNotional: nonNegativeNumber(raw.orderNotional ?? prev.orderNotional, 0, DEFAULT_CONFIG.orderNotional),
    stopLossPct: nonNegativeNumber(raw.stopLossPct ?? prev.stopLossPct, 0, DEFAULT_CONFIG.stopLossPct),
    trailingStopPct: nonNegativeNumber(raw.trailingStopPct ?? prev.trailingStopPct, 0, DEFAULT_CONFIG.trailingStopPct),
    takeProfitPct: nonNegativeNumber(raw.takeProfitPct ?? prev.takeProfitPct, 0, DEFAULT_CONFIG.takeProfitPct),
    cooldownSec: Math.floor(nonNegativeNumber(raw.cooldownSec ?? prev.cooldownSec, 0, DEFAULT_CONFIG.cooldownSec)),
    pollIntervalSec: Math.floor(nonNegativeNumber(raw.pollIntervalSec ?? prev.pollIntervalSec, 5, DEFAULT_CONFIG.pollIntervalSec)),
    minConsensus: Math.min(3, Math.max(1, Math.floor(nonNegativeNumber(raw.minConsensus ?? prev.minConsensus, 1, DEFAULT_CONFIG.minConsensus)))),
    exitOnly: raw.exitOnly !== undefined ? Boolean(raw.exitOnly) : Boolean(prev.exitOnly),
  };
}

/* ==================== QUANT TECHNICAL INDICATORS ==================== */
function computeEma(values, period) {
  if (!Array.isArray(values) || values.length === 0) return [];
  const k = 2 / (period + 1);
  const out = [values[0]];
  for (let i = 1; i < values.length; i++) {
    out.push(values[i] * k + out[i - 1] * (1 - k));
  }
  return out;
}

function computeRsi(closes, period = 14) {
  if (!Array.isArray(closes) || closes.length <= period) return 50;
  let gains = 0;
  let losses = 0;
  for (let i = 1; i <= period; i++) {
    const diff = closes[i] - closes[i - 1];
    if (diff >= 0) gains += diff;
    else losses -= diff;
  }
  let avgGain = gains / period;
  let avgLoss = losses / period;
  for (let i = period + 1; i < closes.length; i++) {
    const diff = closes[i] - closes[i - 1];
    avgGain = (avgGain * (period - 1) + (diff > 0 ? diff : 0)) / period;
    avgLoss = (avgLoss * (period - 1) + (diff < 0 ? -diff : 0)) / period;
  }
  if (avgLoss === 0) return 100;
  const rs = avgGain / avgLoss;
  return Number((100 - 100 / (1 + rs)).toFixed(2));
}

/**
 * Evaluates EMA(9)/EMA(21) trend, RSI(14), and 6-bar Momentum ROC on OHLC candles.
 */
function evaluateCandlesSignal(candles, { minConsensus = 2 } = {}) {
  const closes = (candles || []).map((c) => Number(c?.close ?? c)).filter((n) => Number.isFinite(n) && n > 0);
  if (closes.length < 22) {
    return { action: "HOLD", score: 50, buyVotes: 0, sellVotes: 0, rsi: 50, emaFast: 0, emaSlow: 0, rocPct: 0, reason: "Insufficient candles." };
  }

  const emaFastSeries = computeEma(closes, 9);
  const emaSlowSeries = computeEma(closes, 21);
  const lastIdx = closes.length - 1;
  const emaFast = emaFastSeries[lastIdx];
  const emaSlow = emaSlowSeries[lastIdx];
  const rsi = computeRsi(closes, 14);
  const prev6 = closes[Math.max(0, lastIdx - 6)];
  const rocPct = prev6 > 0 ? ((closes[lastIdx] - prev6) / prev6) * 100 : 0;

  let buyVotes = 0;
  let sellVotes = 0;
  const reasons = [];

  if (emaFast > emaSlow * 1.0005) {
    buyVotes += 1;
    reasons.push("EMA9>EMA21 uptrend");
  } else if (emaFast < emaSlow * 0.9995) {
    sellVotes += 1;
    reasons.push("EMA9<EMA21 downtrend");
  }

  if (rsi <= 38) {
    buyVotes += 1;
    reasons.push(`RSI ${rsi} oversold`);
  } else if (rsi >= 66) {
    sellVotes += 1;
    reasons.push(`RSI ${rsi} overbought`);
  }

  if (rocPct >= 0.35) {
    buyVotes += 1;
    reasons.push(`Momentum +${rocPct.toFixed(2)}%`);
  } else if (rocPct <= -0.35) {
    sellVotes += 1;
    reasons.push(`Momentum ${rocPct.toFixed(2)}%`);
  }

  let action = "HOLD";
  if (buyVotes >= minConsensus && buyVotes > sellVotes) action = "BUY";
  else if (sellVotes >= minConsensus && sellVotes > buyVotes) action = "SELL";

  const score = Math.max(0, Math.min(100, Math.round(50 + (buyVotes - sellVotes) * 16 + Math.max(-10, Math.min(10, rocPct * 4)))));
  return {
    action,
    score,
    buyVotes,
    sellVotes,
    rsi,
    emaFast: Number(emaFast.toFixed(4)),
    emaSlow: Number(emaSlow.toFixed(4)),
    rocPct: Number(rocPct.toFixed(2)),
    reason: reasons.length ? reasons.join(" · ") : "Neutral consolidation",
  };
}

function makeClientOrderId(exchangeId, side) {
  const suffix = `${Date.now().toString(36)}_${crypto.randomBytes(3).toString("hex")}`;
  return `lgd_${exchangeId.slice(0, 3)}_${side.slice(0, 1).toLowerCase()}_${suffix}`.slice(0, 40);
}

class FourExchangeAutopilotEngine {
  constructor({
    vault,
    stateDir = null,
    getLiveGate,
    adapterFactory = null,
    marketFeedFn = null,
    candleFeedFn = null,
    onStateChange = null,
  }) {
    this.vault = vault;
    this.stateDir = stateDir ? path.resolve(stateDir) : null;
    this.getLiveGate = getLiveGate;
    this.onStateChange = typeof onStateChange === "function" ? onStateChange : () => {};

    const liveHttp = createLiveHttpTransport();
    const liveNdaxWs = createNdaxWsClient();
    this.adapterFactory =
      adapterFactory ||
      ((exchangeId) =>
        createExchangeAdapter(exchangeId, {
          transport: liveHttp,
          wsClient: exchangeId === "ndax" ? liveNdaxWs : null,
        }));
    this.marketFeedFn = marketFeedFn || (() => fetchLiveSpotMarkets());
    this.candleFeedFn = candleFeedFn || ((pair) => fetchLiveCandles(pair, { intervalMinutes: 60 }));

    this.config = { ...DEFAULT_CONFIG };
    this.running = false;
    this.mode = "PAPER"; // Always starts in PAPER mode
    this.timer = null;
    this.cycleInProgress = false;
    this.dailyPnlDate = new Date().toISOString().slice(0, 10);
    this.dailyRealizedPnl = { CAD: 0, USD: 0 };

    this.liveBalances = {}; // exchangeId -> balance summary
    this.connectionStatus = {}; // exchangeId -> { ok, message, checkedAt, openOrderCount }
    this.marketSnapshot = { usdToCad: 1.385, fetchedAt: null, markets: {} };
    this.latestSignals = []; // array of latest signal evaluations
    this.positions = {}; // key: `${mode}:${exchangeId}:${pair}` -> { exchangeId, pair, mode, qty, avgPrice, peakPrice, openedAt }
    this.paperCash = { CAD: 10_000, USD: 10_000 };
    this.cooldowns = new Map(); // key -> timestamp ms
    this.journal = [];
    this.activityLog = [];

    this._loadJournal();
  }

  _journalPath() {
    if (!this.stateDir) return null;
    const resolved = path.resolve(this.stateDir, "autopilot-journal.json");
    if (!resolved.startsWith(this.stateDir + path.sep)) {
      throw new Error("Journal path escapes stateDir.");
    }
    return resolved;
  }

  _loadJournal() {
    try {
      const file = this._journalPath();
      if (file && fs.existsSync(file)) {
        const parsed = JSON.parse(fs.readFileSync(file, "utf8"));
        if (Array.isArray(parsed?.journal)) this.journal = parsed.journal.slice(0, 200);
        if (parsed?.positions && typeof parsed.positions === "object") this.positions = parsed.positions;
        if (parsed?.config && typeof parsed.config === "object") this.config = sanitizeConfig(parsed.config, this.config);
      }
    } catch {
      // Clean defaults on corrupt journal
    }
  }

  _persistJournal() {
    try {
      const file = this._journalPath();
      if (!file) return;
      fs.mkdirSync(this.stateDir, { recursive: true, mode: 0o700 });
      const tmp = path.resolve(this.stateDir, `autopilot-journal.${process.pid}.tmp`);
      fs.writeFileSync(
        tmp,
        JSON.stringify({ config: this.config, positions: this.positions, journal: this.journal.slice(0, 200) }, null, 2),
        { mode: 0o600 }
      );
      fs.renameSync(tmp, file);
    } catch {
      // Non-fatal
    }
  }

  _log(level, message) {
    this.activityLog.unshift({
      at: new Date().toISOString(),
      level,
      message: String(message || ""),
    });
    if (this.activityLog.length > 80) this.activityLog.length = 80;
  }

  _resetDailyCountersIfNeeded() {
    const today = new Date().toISOString().slice(0, 10);
    if (today !== this.dailyPnlDate) {
      this.dailyPnlDate = today;
      this.dailyRealizedPnl = { CAD: 0, USD: 0 };
    }
  }

  updateConfig(partial) {
    this.config = sanitizeConfig(partial, this.config);
    this._persistJournal();
    const sizeLabel = this.config.orderNotional > 0 ? `$${this.config.orderNotional} / trade` : "Uncapped (Full Available Balance)";
    this._log("INFO", `Autopilot config updated: ${this.config.enabledExchanges.join(", ")} · ${this.config.quoteCurrencies.join("/")} · ${sizeLabel} · No Caps.`);
    this.onStateChange();
    return this.getSnapshot();
  }

  async refreshMarketData() {
    const snap = await this.marketFeedFn();
    if (snap && snap.markets && Object.keys(snap.markets).length > 0) {
      this.marketSnapshot = snap;
    }
    this.onStateChange();
    return this.marketSnapshot;
  }

  async testExchangeConnection(exchangeId) {
    const id = String(exchangeId || "").trim().toLowerCase();
    if (!SUPPORTED_EXCHANGES.includes(id)) {
      throw new Error(`Unsupported exchange '${exchangeId}'.`);
    }
    const creds = this.vault.getDecryptedCredentials(id);
    if (!creds) {
      throw new Error(`${EXCHANGE_CATALOG[id].displayName} API keys are not saved in the local vault yet.`);
    }

    const adapter = this.adapterFactory(id);
    try {
      const balances = await adapter.fetchBalances(creds);
      let openOrders = [];
      try {
        const openRes = await adapter.fetchOpenOrders(creds);
        openOrders = Array.isArray(openRes?.openOrders) ? openRes.openOrders : [];
      } catch {
        // Some keys may have balances+orders without open orders history
      }

      this.liveBalances[id] = balances;
      const msg = `Connected · CAD $${balances.cadAvailable.toFixed(2)} · USD $${balances.usdAvailable.toFixed(2)}${balances.stableAvailable > 0 ? ` (+$${balances.stableAvailable.toFixed(2)} stable)` : ""} · ${openOrders.length} open orders`;
      this.connectionStatus[id] = {
        ok: true,
        exchangeId: id,
        displayName: adapter.displayName,
        message: msg,
        openOrderCount: openOrders.length,
        openOrders,
        checkedAt: new Date().toISOString(),
      };
      this._log("SUCCESS", `${adapter.displayName}: ${msg}`);
      this.onStateChange();
      return { ok: true, exchangeId: id, balances, openOrders, status: this.connectionStatus[id] };
    } catch (err) {
      const msg = err?.message || "Connection test failed.";
      this.connectionStatus[id] = {
        ok: false,
        exchangeId: id,
        displayName: adapter.displayName,
        message: msg,
        openOrderCount: 0,
        openOrders: [],
        checkedAt: new Date().toISOString(),
      };
      this._log("ERROR", `${adapter.displayName} connection error: ${msg}`);
      this.onStateChange();
      return { ok: false, exchangeId: id, error: msg, status: this.connectionStatus[id] };
    }
  }

  async fetchAllConfiguredBalances() {
    const results = {};
    for (const id of SUPPORTED_EXCHANGES) {
      const summary = this.vault.getMaskedSummary(id);
      if (summary.configured) {
        results[id] = await this.testExchangeConnection(id);
      }
    }
    return results;
  }

  _assertLivePermitted() {
    const gate = this.getLiveGate();
    if (!gate || gate.unlocked !== true) {
      const reason = gate?.blockers?.[0] || "Live trading gate is locked.";
      throw new Error(`Live execution blocked: ${reason}`);
    }
  }

  async placeOrder({
    exchangeId,
    pair,
    side,
    type = "MARKET",
    notional,
    limitPrice = null,
    mode = null,
    reason = "Manual Order",
  }) {
    this._resetDailyCountersIfNeeded();
    const id = String(exchangeId || "").trim().toLowerCase();
    const cleanPair = String(pair || "").trim().toUpperCase();
    const cleanSide = String(side || "").trim().toUpperCase();
    const cleanType = String(type || "MARKET").trim().toUpperCase();
    const execMode = String(mode || this.mode || "PAPER").toUpperCase() === "LIVE" ? "LIVE" : "PAPER";

    if (!SUPPORTED_EXCHANGES.includes(id)) throw new Error(`Unsupported exchange '${exchangeId}'.`);
    if (!ALLOWED_PAIRS.has(cleanPair)) throw new Error(`Unsupported spot pair '${cleanPair}'.`);
    if (cleanSide !== "BUY" && cleanSide !== "SELL") throw new Error("Side must be BUY or SELL.");
    if (cleanType !== "MARKET" && cleanType !== "LIMIT") throw new Error("Order type must be MARKET or LIMIT.");

    const [base, quote] = cleanPair.split("/");
    let cleanNotional = Number(notional);
    if (cleanSide === "BUY" && this.config.exitOnly) {
      throw new Error("Exit-Only safety mode is enabled — new BUY orders are blocked.");
    }

    const market = this.marketSnapshot.markets[cleanPair];
    const refPrice = Number(limitPrice || market?.price || 0);
    if (!Number.isFinite(refPrice) || refPrice <= 0) {
      throw new Error(`No live price available yet for ${cleanPair}. Refresh live feed first.`);
    }

    if (cleanSide === "BUY" && (!Number.isFinite(cleanNotional) || cleanNotional <= 0)) {
      // Uncapped full-balance order when notional is 0/omitted
      if (execMode === "LIVE") {
        this._assertLivePermitted();
        const creds = this.vault.getDecryptedCredentials(id);
        if (!creds) throw new Error(`No encrypted API key saved for ${EXCHANGE_CATALOG[id].displayName}.`);
        const bal = this.liveBalances[id] || (await this.adapterFactory(id).fetchBalances(creds));
        this.liveBalances[id] = bal;
        const avail = quote === "CAD" ? bal.cadAvailable : bal.usdAvailable + bal.stableAvailable;
        const feeHeadroom = 1 - ((EXCHANGE_CATALOG[id]?.feeRate || 0.004) + 0.001);
        cleanNotional = Number((avail * feeHeadroom).toFixed(2));
      } else {
        cleanNotional = Number((this.paperCash[quote] || 0).toFixed(2));
      }
    }

    if (!Number.isFinite(cleanNotional) || cleanNotional <= 0) {
      throw new Error(`Order amount must be greater than $0 ${quote} (available funds may be $0).`);
    }

    const qty = Number((cleanNotional / refPrice).toFixed(base === "BTC" || base === "ETH" ? 6 : 4));
    const clientOrderId = makeClientOrderId(id, cleanSide);
    const posKey = `${execMode}:${id}:${cleanPair}`;

    if (execMode === "LIVE") {
      this._assertLivePermitted();
      const creds = this.vault.getDecryptedCredentials(id);
      if (!creds) throw new Error(`No encrypted API key saved for ${EXCHANGE_CATALOG[id].displayName}.`);

      // Refresh balance check if we don't have a recent one
      const bal = this.liveBalances[id] || (await this.adapterFactory(id).fetchBalances(creds));
      this.liveBalances[id] = bal;

      if (cleanSide === "BUY") {
        const availableQuote = quote === "CAD" ? bal.cadAvailable : bal.usdAvailable + bal.stableAvailable;
        if (availableQuote < cleanNotional) {
          throw new Error(
            `Insufficient ${quote} balance on ${EXCHANGE_CATALOG[id].displayName} (available $${availableQuote.toFixed(2)}, need $${cleanNotional.toFixed(2)}).`
          );
        }
      } else {
        const availBase = Number(bal.assets?.[base] || 0);
        if (availBase <= 0) {
          throw new Error(`No ${base} available to sell on ${EXCHANGE_CATALOG[id].displayName}.`);
        }
      }

      const adapter = this.adapterFactory(id);
      const sellQty = cleanSide === "SELL" ? Math.min(qty, Number(bal.assets?.[base] || qty)) : qty;
      const res = await adapter.placeOrder(
        {
          pair: cleanPair,
          side: cleanSide,
          type: cleanType,
          quantity: sellQty,
          price: cleanType === "LIMIT" ? refPrice : null,
          referencePrice: refPrice,
          clientOrderId,
        },
        creds
      );

      const receipt = {
        at: new Date().toISOString(),
        mode: "LIVE",
        exchangeId: id,
        exchangeName: EXCHANGE_CATALOG[id].displayName,
        pair: cleanPair,
        quote,
        side: cleanSide,
        type: cleanType,
        quantity: res.order?.quantity ?? sellQty,
        price: res.order?.avgFillPrice || refPrice,
        notional: Number(((res.order?.quantity ?? sellQty) * (res.order?.avgFillPrice || refPrice)).toFixed(2)),
        orderId: res.order?.orderId || clientOrderId,
        clientOrderId,
        status: res.order?.status || "OPEN",
        reason,
      };

      this._updatePositionFromFill(posKey, receipt);
      this.journal.unshift(receipt);
      if (this.journal.length > 200) this.journal.length = 200;
      this.cooldowns.set(`${id}:${cleanPair}`, Date.now());
      this._log("LIVE", `${receipt.exchangeName} LIVE ${cleanSide} ${cleanPair} ($${receipt.notional} ${quote}) · ${receipt.status} [${receipt.orderId}]`);
      this._persistJournal();
      this.onStateChange();
      return receipt;
    }

    // PAPER EXECUTION
    if (cleanSide === "BUY") {
      if (this.paperCash[quote] < cleanNotional) {
        throw new Error(`Insufficient Paper ${quote} cash ($${this.paperCash[quote].toFixed(2)} available).`);
      }
      this.paperCash[quote] = Number((this.paperCash[quote] - cleanNotional).toFixed(2));
    } else {
      const existing = this.positions[posKey];
      if (!existing || existing.qty <= 0) {
        throw new Error(`No open Paper position for ${cleanPair} on ${EXCHANGE_CATALOG[id].displayName}.`);
      }
      const sellQty = Math.min(existing.qty, qty);
      const proceeds = sellQty * refPrice;
      const pnl = (refPrice - existing.avgPrice) * sellQty;
      this.paperCash[quote] = Number((this.paperCash[quote] + proceeds).toFixed(2));
      this.dailyRealizedPnl[quote] = Number((this.dailyRealizedPnl[quote] + pnl).toFixed(2));
    }

    const receipt = {
      at: new Date().toISOString(),
      mode: "PAPER",
      exchangeId: id,
      exchangeName: EXCHANGE_CATALOG[id].displayName,
      pair: cleanPair,
      quote,
      side: cleanSide,
      type: cleanType,
      quantity: qty,
      price: refPrice,
      notional: Number(cleanNotional.toFixed(2)),
      orderId: `PAPER-${Date.now().toString(36).toUpperCase()}`,
      clientOrderId,
      status: cleanType === "MARKET" ? "FILLED" : "OPEN",
      reason,
    };

    if (receipt.status === "FILLED") {
      this._updatePositionFromFill(posKey, receipt);
    }
    this.journal.unshift(receipt);
    if (this.journal.length > 200) this.journal.length = 200;
    this.cooldowns.set(`${id}:${cleanPair}`, Date.now());
    this._log("INFO", `${receipt.exchangeName} PAPER ${cleanSide} ${cleanPair} ($${receipt.notional} ${quote}) · ${reason}`);
    this._persistJournal();
    this.onStateChange();
    return receipt;
  }

  _updatePositionFromFill(posKey, receipt) {
    if (receipt.status !== "FILLED") return;
    if (receipt.side === "BUY") {
      const prev = this.positions[posKey];
      const nextQty = (prev?.qty || 0) + receipt.quantity;
      const avgPrice = prev
        ? (prev.qty * prev.avgPrice + receipt.quantity * receipt.price) / nextQty
        : receipt.price;
      this.positions[posKey] = {
        key: posKey,
        mode: receipt.mode,
        exchangeId: receipt.exchangeId,
        exchangeName: receipt.exchangeName,
        pair: receipt.pair,
        quote: receipt.quote,
        qty: Number(nextQty.toFixed(8)),
        avgPrice: Number(avgPrice.toFixed(4)),
        peakPrice: Math.max(prev?.peakPrice || 0, receipt.price),
        openedAt: prev?.openedAt || receipt.at,
      };
    } else if (receipt.side === "SELL") {
      const prev = this.positions[posKey];
      if (!prev) return;
      const soldQty = Math.min(prev.qty, receipt.quantity);
      const pnl = (receipt.price - prev.avgPrice) * soldQty;
      if (receipt.mode === "LIVE") {
        this.dailyRealizedPnl[receipt.quote] = Number(((this.dailyRealizedPnl[receipt.quote] || 0) + pnl).toFixed(2));
      }
      const rem = Number((prev.qty - soldQty).toFixed(8));
      if (rem <= 1e-8) {
        delete this.positions[posKey];
      } else {
        prev.qty = rem;
      }
    }
  }

  async cancelLiveOrder({ exchangeId, orderId }) {
    const id = String(exchangeId || "").trim().toLowerCase();
    const creds = this.vault.getDecryptedCredentials(id);
    if (!creds) throw new Error(`No credentials stored for ${id}.`);
    const adapter = this.adapterFactory(id);
    const res = await adapter.cancelOrder({ orderId }, creds);
    this._log("WARN", `Canceled order ${orderId} on ${adapter.displayName}.`);
    this.onStateChange();
    return res;
  }

  async runCycle() {
    if (this.cycleInProgress) return this.getSnapshot();
    this.cycleInProgress = true;
    try {
      this._resetDailyCountersIfNeeded();
      if (this.mode === "LIVE") {
        const gate = this.getLiveGate();
        if (!gate || gate.unlocked !== true) {
          this.stop("Live safety gate locked — autopilot halted.");
          return this.getSnapshot();
        }
      }

      await this.refreshMarketData();

      // 1. Protect open positions (hard stop-loss, trailing stop, take-profit)
      for (const pos of Object.values(this.positions)) {
        if (pos.mode !== this.mode) continue;
        const m = this.marketSnapshot.markets[pos.pair];
        if (!m || m.price <= 0) continue;

        if (m.price > pos.peakPrice) pos.peakPrice = m.price;
        const pnlPct = ((m.price - pos.avgPrice) / pos.avgPrice) * 100;
        const dropFromPeakPct = ((pos.peakPrice - m.price) / pos.peakPrice) * 100;

        let exitReason = null;
        if (this.config.stopLossPct > 0 && pnlPct <= -this.config.stopLossPct) {
          exitReason = `Hard Stop-Loss (${pnlPct.toFixed(2)}%)`;
        } else if (this.config.trailingStopPct > 0 && pnlPct > 0.5 && dropFromPeakPct >= this.config.trailingStopPct) {
          exitReason = `Trailing Stop (-${dropFromPeakPct.toFixed(2)}% from peak)`;
        } else if (this.config.takeProfitPct > 0 && pnlPct >= this.config.takeProfitPct) {
          exitReason = `Take-Profit (+${pnlPct.toFixed(2)}%)`;
        }

        if (exitReason) {
          try {
            await this.placeOrder({
              exchangeId: pos.exchangeId,
              pair: pos.pair,
              side: "SELL",
              type: "MARKET",
              notional: pos.qty * m.price,
              mode: this.mode,
              reason: `Autopilot ${exitReason}`,
            });
          } catch (err) {
            this._log("ERROR", `Autopilot exit failed for ${pos.pair} on ${pos.exchangeName}: ${err.message}`);
          }
        }
      }

      // 2. Scan selected base assets x quote currencies
      const signals = [];
      const activePairs = [];
      for (const base of this.config.baseAssets) {
        for (const quote of this.config.quoteCurrencies) {
          const pair = `${base}/${quote}`;
          if (ALLOWED_PAIRS.has(pair)) activePairs.push(pair);
        }
      }

      const candleCache = new Map();
      for (const pair of activePairs) {
        const [base] = pair.split("/");
        let candles = candleCache.get(base);
        if (!candles) {
          try {
            candles = await this.candleFeedFn(pair);
            candleCache.set(base, candles);
          } catch {
            candles = [];
          }
        }
        const evalResult = evaluateCandlesSignal(candles, { minConsensus: this.config.minConsensus });
        const market = this.marketSnapshot.markets[pair];
        signals.push({
          pair,
          price: market?.price || 0,
          delta: market?.delta || 0,
          ...evalResult,
          evaluatedAt: new Date().toISOString(),
        });
      }
      this.latestSignals = signals;

      // 3. Execute uncapped entries / signal exits across all enabled exchanges
      for (const exchangeId of this.config.enabledExchanges) {
        if (this.mode === "LIVE" && !this.vault.getMaskedSummary(exchangeId).configured) continue;

        for (const sig of signals) {
          if (sig.action === "HOLD" || sig.price <= 0) continue;
          const posKey = `${this.mode}:${exchangeId}:${sig.pair}`;
          const existingPos = this.positions[posKey];
          const lastTradeAt = this.cooldowns.get(`${exchangeId}:${sig.pair}`) || 0;
          const coolingDown = this.config.cooldownSec > 0 && Date.now() - lastTradeAt < this.config.cooldownSec * 1000;

          if (sig.action === "BUY" && !existingPos && !coolingDown && !this.config.exitOnly) {
            try {
              await this.placeOrder({
                exchangeId,
                pair: sig.pair,
                side: "BUY",
                type: "MARKET",
                notional: this.config.orderNotional, // 0 = full available balance (uncapped)
                mode: this.mode,
                reason: `Autopilot Signal (${sig.reason})`,
              });
            } catch (err) {
              this._log("WARN", `${EXCHANGE_CATALOG[exchangeId].displayName} skipped BUY ${sig.pair}: ${err.message}`);
            }
          } else if (sig.action === "SELL" && existingPos && !coolingDown) {
            try {
              await this.placeOrder({
                exchangeId,
                pair: sig.pair,
                side: "SELL",
                type: "MARKET",
                notional: existingPos.qty * sig.price,
                mode: this.mode,
                reason: `Autopilot Exit Signal (${sig.reason})`,
              });
            } catch (err) {
              this._log("ERROR", `${EXCHANGE_CATALOG[exchangeId].displayName} SELL ${sig.pair} error: ${err.message}`);
            }
          }
        }
      }
    } finally {
      this.cycleInProgress = false;
      this.onStateChange();
    }
    return this.getSnapshot();
  }

  start({ mode = "PAPER" } = {}) {
    const targetMode = String(mode || "PAPER").toUpperCase() === "LIVE" ? "LIVE" : "PAPER";
    if (targetMode === "LIVE") {
      this._assertLivePermitted();
      const anyConfigured = this.config.enabledExchanges.some((id) => this.vault.getMaskedSummary(id).configured);
      if (!anyConfigured) {
        throw new Error("Configure at least one enabled exchange API key (Withdrawals OFF) before starting Live Autopilot.");
      }
    }

    this.stop();
    this.mode = targetMode;
    this.running = true;
    this._log("SUCCESS", `Started 4-Exchange Autopilot in ${this.mode} mode (${this.config.enabledExchanges.join(", ")} · ${this.config.quoteCurrencies.join("/")}).`);
    this.onStateChange();

    // Run immediately and then on poll interval
    this.runCycle().catch((err) => this._log("ERROR", `Autopilot cycle error: ${err.message}`));
    this.timer = setInterval(() => {
      this.runCycle().catch((err) => this._log("ERROR", `Autopilot cycle error: ${err.message}`));
    }, this.config.pollIntervalSec * 1000);
    if (typeof this.timer.unref === "function") this.timer.unref();
    return this.getSnapshot();
  }

  stop(reason = "Autopilot stopped by user.") {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
    if (this.running) {
      this.running = false;
      this._log("INFO", reason);
    }
    this.onStateChange();
    return this.getSnapshot();
  }

  /**
   * Emergency STOP ALL kill switch:
   * Immediately halts autopilot, attempts to cancel ALL open live orders across every configured exchange,
   * and resets mode back to PAPER.
   */
  async emergencyStopAll(reason = "STOP ALL emergency kill switch triggered.") {
    this.stop(reason);
    this.mode = "PAPER";
    const cancelSummary = [];

    for (const id of SUPPORTED_EXCHANGES) {
      const summary = this.vault.getMaskedSummary(id);
      if (!summary.configured) continue;
      try {
        const creds = this.vault.getDecryptedCredentials(id);
        const adapter = this.adapterFactory(id);
        const openRes = await adapter.fetchOpenOrders(creds);
        const openOrders = Array.isArray(openRes?.openOrders) ? openRes.openOrders : [];
        let canceled = 0;
        for (const o of openOrders) {
          try {
            await adapter.cancelOrder({ orderId: o.orderId, clientOrderId: o.clientOrderId }, creds);
            canceled += 1;
          } catch {
            // Continue attempting remaining orders
          }
        }
        cancelSummary.push({ exchangeId: id, attempted: openOrders.length, canceled, error: null });
      } catch (err) {
        cancelSummary.push({ exchangeId: id, attempted: 0, canceled: 0, error: err?.message || "Cancel check failed" });
      }
    }

    this._log("WARN", `STOP ALL completed: ${reason}`);
    this.onStateChange();
    return { stopped: true, cancelSummary, snapshot: this.getSnapshot() };
  }

  resetPaperAccount() {
    this.paperCash = { CAD: 10_000, USD: 10_000 };
    for (const [k, p] of Object.entries(this.positions)) {
      if (p.mode === "PAPER") delete this.positions[k];
    }
    this.dailyRealizedPnl = { CAD: 0, USD: 0 };
    this._persistJournal();
    this._log("INFO", "Reset Paper Desk balances to $10,000 CAD + $10,000 USD.");
    this.onStateChange();
    return this.getSnapshot();
  }

  getSnapshot() {
    return {
      running: this.running,
      mode: this.mode,
      config: { ...this.config },
      dailyRealizedPnl: { ...this.dailyRealizedPnl },
      paperCash: { ...this.paperCash },
      liveBalances: { ...this.liveBalances },
      connectionStatus: { ...this.connectionStatus },
      marketSnapshot: this.marketSnapshot,
      latestSignals: this.latestSignals.slice(0, 24),
      positions: Object.values(this.positions),
      journal: this.journal.slice(0, 50),
      activityLog: this.activityLog.slice(0, 30),
    };
  }
}

module.exports = {
  DEFAULT_CONFIG,
  sanitizeConfig,
  computeEma,
  computeRsi,
  evaluateCandlesSignal,
  FourExchangeAutopilotEngine,
};
