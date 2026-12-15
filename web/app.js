import {
  DEFAULT_VOLATILITY_ALERT_CONFIG,
  buildPerformanceReportText,
  buildPortfolioHistory,
  buildTradeLedgerCsv,
  buildVolatilityHeatmap,
  buildVolumeByAsset,
  classifyRsi,
  clearTriggeredAlerts,
  computeAdjustedReturn,
  computeCorrelationMatrix,
  computeDrawdownAndRatios,
  computeProfitLoss,
  computeRebalancePlan,
  computeRsi,
  computeVolatilityScore,
  createPriceAlert,
  evaluatePriceAlerts,
  evaluateVolatilityAlert,
  executeRebalancePlan,
  initialAccount,
  rearmPriceAlert,
  recordPortfolioSnapshot,
  removePriceAlert,
  simulateDcaAndTrailingStop,
  toUtcDateKey,
  trade,
  updateVolatilityAlertConfig,
  validateAccount,
  validatePriceAlerts,
  validateSnapshots,
  validateVolatilityAlertConfig,
} from "./trading.mjs";
import {
  HISTORIC_SCENARIOS,
  buildLiveTapeScenario,
  getReplayFrame,
  getReplayScenario,
} from "./replay.mjs";
import { mountPortfolioChart } from "./portfolio-chart.bundle.js?v=20261210c";
import { createQrSvgElement } from "./qr.mjs";
import {
  CONCIERGE_SESSIONS,
  DOMAIN_NAME,
  FALLBACK_PRICES_USD,
  FOUNDER_LIFETIME_PASS,
  MEMBERSHIP_TIERS,
  MINER_CATEGORIES,
  MINER_PRODUCTS,
  STRIPE_PAYMENT_LINKS,
  SUPPORT_EMAIL,
  addToCart,
  computeCartTotals,
  computeCryptoPaymentQuote,
  estimateMinerDaily,
  formatCurrency,
  generateOrderReference,
  updateCartQuantity,
} from "./store.mjs";
import {
  appCheckHeaders,
  ensureAppCheckInitialized,
  getAppCheckStatus,
  isAppCheckConfigured
} from "./firebase-app-check.js";
import { getWebAiStatus, sendWebAiChat } from "./firebase-ai-chat.js";

const $ = id => document.getElementById(id);
const PAPER_STORAGE_KEY = "lg-digital-paper-account-v1";
const HISTORY_STORAGE_KEY = "lg-digital-paper-history-v1";
const DESK_MODE_STORAGE_KEY = "lg-digital-desk-mode-v1";
const LIVE_HISTORY_STORAGE_KEY = "lg-digital-live-history-v1";
const ALERTS_STORAGE_KEY = "lg-digital-paper-alerts-v1";
const VOLATILITY_ALERT_STORAGE_KEY = "lg-digital-volatility-alert-v1";
const STRATEGY_RULES_STORAGE_KEY = "lg-digital-strategy-rules-v1";
const CART_STORAGE_KEY = "lg-digital-store-cart-v1";

const FIREBASE_PROJECT_ID = "gen-lang-client-0651956804";
const FIREBASE_DB_ID = "ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df";
const PUBLIC_COINGECKO_URL = "https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd&ids=bitcoin,ethereum,solana,kaspa,litecoin,dogecoin,cardano,xrp&order=market_cap_desc&per_page=8&page=1&sparkline=true";
const PUBLIC_KUCOIN_URL = "https://api.kucoin.com/api/v1/market/allTickers";
const PUBLIC_COINBASE_STATS = pair => `https://api.exchange.coinbase.com/products/${pair}/stats`;
const EXCHANGE_PAIRS = [
  { id: "bitcoin", name: "Bitcoin", symbol: "BTC", kucoinPair: "BTC-USDT", coinbasePair: "BTC-USD" },
  { id: "ethereum", name: "Ethereum", symbol: "ETH", kucoinPair: "ETH-USDT", coinbasePair: "ETH-USD" },
  { id: "solana", name: "Solana", symbol: "SOL", kucoinPair: "SOL-USDT", coinbasePair: "SOL-USD" },
  { id: "kaspa", name: "Kaspa", symbol: "KAS", kucoinPair: "KAS-USDT", coinbasePair: null },
  { id: "litecoin", name: "Litecoin", symbol: "LTC", kucoinPair: "LTC-USDT", coinbasePair: "LTC-USD" },
  { id: "dogecoin", name: "Dogecoin", symbol: "DOGE", kucoinPair: "DOGE-USDT", coinbasePair: "DOGE-USD" },
  { id: "cardano", name: "Cardano", symbol: "ADA", kucoinPair: "ADA-USDT", coinbasePair: "ADA-USD" },
  { id: "ripple", name: "XRP", symbol: "XRP", kucoinPair: "XRP-USDT", coinbasePair: "XRP-USD" },
];

let portfolioChartHandle = null;

const state = {
  currency: "USD",
  billing: "annual",
  category: "all",
  search: "",
  sort: "featured",
  kwhRateUsd: 0.08,
  shippingRegion: "canada",
  activePreviewTab: "dashboard",
  chartRangeDays: 30,
  pnlRange: {
    preset: "30",
    startDate: "",
    endDate: "",
  },
  volatilityAlert: { ...DEFAULT_VOLATILITY_ALERT_CONFIG },
  rebalanceTargets: {},
  simulationMode: "live_exchange",
  feedSource: "aggregated",
  exchanges: {
    kucoin: { status: "connecting", error: null, quotes: {} },
    coinbase: { status: "connecting", error: null, quotes: {} },
    fetchedAt: 0,
  },
  selectedOrder: null,
  replay: {
    scenarioId: HISTORIC_SCENARIOS[0].id,
    stepIndex: 0,
    playing: false,
    speedMs: 700,
    timer: null,
    account: initialAccount(),
    snapshots: {},
  },
  alerts: [],
  strategyRules: [],
  dcaSim: {
    coinId: "bitcoin",
    amountUsd: 250,
    cadenceDays: 7,
    trailingStopPct: 8,
    takeProfitPct: 25,
  },
  cart: [],
  account: null,
  snapshots: {},
  coins: [],
  pricesMap: { ...FALLBACK_PRICES_USD },
  fetchedAt: 0,
  marketAvailable: false,
  busy: false,
  activeSpecsProductId: null,
  lastReceiptText: "",
  lastOrderRef: "",
  cryptoPay: {
    asset: "BTC",
    expiresAt: 0,
    timer: null,
    lastQuote: null,
    confirmedQuote: null,
  },
  liveExchange: {
    venue: "kraken",
    maxOrderUsd: 100,
    status: null,
    account: null,
    syncedAt: 0,
    snapshots: {},
    syncing: false,
    dispatching: false,
    error: null,
    pendingOrders: null,
  },
};

const usdMoney = value => new Intl.NumberFormat("en-US", {
  style: "currency",
  currency: "USD",
  maximumFractionDigits: value < 1 ? 6 : 2,
}).format(value);

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function showToast(message) {
  const toast = $("toast");
  if (!toast) return;
  toast.textContent = message;
  toast.hidden = false;
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => {
    toast.hidden = true;
  }, 3000);
}

function showPriceAlertToast(alert) {
  const stack = $("toast-stack");
  if (!stack) {
    showToast(`Price Alert: ${alert.symbol} ${alert.direction === "ABOVE" ? "rose above" : "dropped below"} ${usdMoney(alert.targetPrice)}`);
    return;
  }

  const card = el("div", `alert-toast${alert.direction === "BELOW" ? " down" : ""}`);
  card.setAttribute("role", "alert");

  const head = el("div", "alert-toast-head");
  head.append(el("span", "alert-toast-kicker", "PRICE ALERT TRIGGERED"));

  const dismiss = () => {
    clearTimeout(dismissTimer);
    card.remove();
  };

  const closeBtn = el("button", "alert-toast-close", "×");
  closeBtn.type = "button";
  closeBtn.setAttribute("aria-label", `Dismiss ${alert.symbol} price alert`);
  closeBtn.addEventListener("click", dismiss);
  head.append(closeBtn);

  const verb = alert.direction === "ABOVE" ? "crossed above" : "crossed below";
  const sign = alert.direction === "ABOVE" ? "≥" : "≤";
  const title = el("div", "alert-toast-title", `${alert.name} (${alert.symbol}) ${verb} ${usdMoney(alert.targetPrice)}`);
  const detail = el(
    "div",
    "alert-toast-detail",
    `Live spot: ${usdMoney(alert.triggeredPrice ?? alert.targetPrice)} · Target: ${sign} ${usdMoney(alert.targetPrice)}`
  );

  const actions = el("div", "alert-toast-actions");
  const tradeBtn = el("button", "btn btn-gold btn-xs", `Trade ${alert.symbol}`);
  tradeBtn.type = "button";
  tradeBtn.addEventListener("click", () => {
    if ($("coin")) $("coin").value = alert.coinId;
    if ($("side")) $("side").value = alert.direction === "BELOW" ? "BUY" : "SELL";
    $("trade-form")?.scrollIntoView({ behavior: "smooth", block: "center" });
    $("amount")?.focus();
    dismiss();
  });
  actions.append(tradeBtn);

  card.append(head, title, detail, actions);
  stack.append(card);

  let dismissTimer = setTimeout(dismiss, 9000);
  card.addEventListener("mouseenter", () => clearTimeout(dismissTimer));
  card.addEventListener("mouseleave", () => {
    dismissTimer = setTimeout(dismiss, 4000);
  });
}

function showVolatilityAlertToast(event, windowDays = 30) {
  const stack = $("toast-stack");
  if (!stack) {
    showToast(`High Volatility Alert: Score ${event.score}/100 exceeded ${event.threshold} (${event.dailyStdDevPct.toFixed(2)}%/day)`);
    return;
  }

  const card = el("div", "alert-toast vol-alert");
  card.setAttribute("role", "alert");

  const head = el("div", "alert-toast-head");
  head.append(el("span", "alert-toast-kicker vol-kicker", "HIGH-VOLATILITY REGIME ALERT"));

  const dismiss = () => {
    clearTimeout(dismissTimer);
    card.remove();
  };

  const closeBtn = el("button", "alert-toast-close", "×");
  closeBtn.type = "button";
  closeBtn.setAttribute("aria-label", "Dismiss high volatility alert");
  closeBtn.addEventListener("click", dismiss);
  head.append(closeBtn);

  const title = el(
    "div",
    "alert-toast-title",
    `Volatility Score ${event.score}/100 exceeded threshold (${event.threshold})`
  );
  const detail = el(
    "div",
    "alert-toast-detail",
    `${windowDays}D σ ${event.dailyStdDevPct.toFixed(2)}%/day · ${event.annualizedPct.toFixed(1)}% ann. · ${event.label} regime`
  );

  const actions = el("div", "alert-toast-actions");
  const raiseBtn = el("button", "btn btn-outline btn-xs", `Raise to ${Math.min(99, event.threshold + 10)}`);
  raiseBtn.type = "button";
  raiseBtn.addEventListener("click", () => {
    const bumped = Math.min(99, event.threshold + 10);
    saveVolatilityAlertConfig(updateVolatilityAlertConfig(state.volatilityAlert, { threshold: bumped }));
    renderPnlCalculator();
    showToast(`Volatility alert threshold raised to ${bumped}/100.`);
    dismiss();
  });

  const rebalanceBtn = el("button", "btn btn-gold btn-xs", "Rebalance Risk");
  rebalanceBtn.type = "button";
  rebalanceBtn.addEventListener("click", () => {
    dismiss();
    if (!$("open-rebalance-btn")?.disabled) {
      openRebalanceModal();
    } else {
      $("portfolio-chart-root")?.scrollIntoView({ behavior: "smooth", block: "center" });
    }
  });
  actions.append(raiseBtn, rebalanceBtn);

  card.append(head, title, detail, actions);
  stack.append(card);

  let dismissTimer = setTimeout(dismiss, 10_500);
  card.addEventListener("mouseenter", () => clearTimeout(dismissTimer));
  card.addEventListener("mouseleave", () => {
    dismissTimer = setTimeout(dismiss, 4500);
  });
}

function loadVolatilityAlertConfig() {
  try {
    const raw = localStorage.getItem(VOLATILITY_ALERT_STORAGE_KEY);
    state.volatilityAlert = raw
      ? validateVolatilityAlertConfig(JSON.parse(raw))
      : { ...DEFAULT_VOLATILITY_ALERT_CONFIG };
  } catch {
    state.volatilityAlert = { ...DEFAULT_VOLATILITY_ALERT_CONFIG };
  }
}

function saveVolatilityAlertConfig(config) {
  state.volatilityAlert = validateVolatilityAlertConfig(config);
  try {
    localStorage.setItem(VOLATILITY_ALERT_STORAGE_KEY, JSON.stringify(state.volatilityAlert));
  } catch {
    // Ignore storage quota / private mode failures
  }
}

/* ---------- Circuit Background Canvas (matches Android LgCircuitBackground) ---------- */
function initCircuitCanvas() {
  const canvas = $("circuit-bg");
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  if (!ctx) return;

  function draw() {
    const w = window.innerWidth;
    const h = window.innerHeight;
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    canvas.width = Math.max(1, Math.floor(w * dpr));
    canvas.height = Math.max(1, Math.floor(h * dpr));
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, w, h);

    const step = 68;
    ctx.strokeStyle = "rgba(66, 217, 213, 0.065)";
    ctx.lineWidth = 1;
    for (let x = 0; x < w; x += step) {
      ctx.beginPath();
      ctx.moveTo(x, 0);
      ctx.lineTo(x, h);
      ctx.stroke();
    }
    for (let y = 0; y < h; y += step) {
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(w, y);
      ctx.stroke();
    }

    // Subtle geometric turquoise & gold circuit traces
    ctx.strokeStyle = "rgba(66, 217, 213, 0.16)";
    ctx.lineWidth = 1.25;
    for (let i = 0; i < 6; i++) {
      const startX = (i * 230 + 60) % Math.max(240, w);
      const startY = (i * 170 + 80) % Math.max(240, h);
      ctx.beginPath();
      ctx.moveTo(startX, startY);
      ctx.lineTo(startX + 70, startY);
      ctx.lineTo(startX + 104, startY + 34);
      ctx.lineTo(startX + 170, startY + 34);
      ctx.stroke();
      ctx.fillStyle = i % 2 === 0 ? "rgba(66, 217, 213, 0.45)" : "rgba(237, 197, 106, 0.48)";
      ctx.beginPath();
      ctx.arc(startX + 170, startY + 34, 3, 0, Math.PI * 2);
      ctx.fill();
    }
  }

  draw();
  window.addEventListener("resize", draw);
}

/* ---------- Hardware Vector Illustrations (Static Safe SVG DOM) ---------- */
function createHardwareSvg(type) {
  const ns = "http://www.w3.org/2000/svg";
  const svg = document.createElementNS(ns, "svg");
  svg.setAttribute("viewBox", "0 0 220 120");
  svg.setAttribute("width", "190");
  svg.setAttribute("height", "104");
  svg.setAttribute("aria-hidden", "true");

  const add = (tag, attrs) => {
    const node = document.createElementNS(ns, tag);
    for (const [k, v] of Object.entries(attrs)) node.setAttribute(k, String(v));
    svg.appendChild(node);
  };

  if (type === "rack-asic") {
    add("rect", { x: 24, y: 22, width: 172, height: 76, rx: 10, fill: "#071E26", stroke: "#42D9D5", "stroke-width": 2 });
    add("rect", { x: 34, y: 32, width: 58, height: 56, rx: 6, fill: "#020A0D", stroke: "#8EAFBA", "stroke-width": 1.5 });
    add("circle", { cx: 63, cy: 60, r: 21, fill: "none", stroke: "#42D9D5", "stroke-width": 2 });
    add("circle", { cx: 63, cy: 60, r: 6, fill: "#EDC56A" });
    add("rect", { x: 102, y: 32, width: 58, height: 56, rx: 6, fill: "#020A0D", stroke: "#8EAFBA", "stroke-width": 1.5 });
    add("circle", { cx: 131, cy: 60, r: 21, fill: "none", stroke: "#EDC56A", "stroke-width": 2 });
    add("circle", { cx: 131, cy: 60, r: 6, fill: "#42D9D5" });
    add("rect", { x: 168, y: 34, width: 18, height: 52, rx: 4, fill: "#0A282B", stroke: "#8EAFBA" });
    add("circle", { cx: 177, cy: 46, r: 3.5, fill: "#45F4EE" });
    add("circle", { cx: 177, cy: 58, r: 3.5, fill: "#FFDA7B" });
  } else if (type === "desk-box") {
    add("rect", { x: 46, y: 24, width: 128, height: 72, rx: 14, fill: "#071E26", stroke: "#42D9D5", "stroke-width": 2 });
    add("rect", { x: 60, y: 38, width: 64, height: 44, rx: 8, fill: "#020A0D", stroke: "#EDC56A", "stroke-width": 1.5 });
    add("path", { d: "M72 64 L84 52 L96 58 L112 45", fill: "none", stroke: "#45F4EE", "stroke-width": 2.4, "stroke-linecap": "round" });
    add("circle", { cx: 146, cy: 60, r: 16, fill: "#020A0D", stroke: "#8EAFBA", "stroke-width": 2 });
    add("circle", { cx: 146, cy: 60, r: 4, fill: "#FFDA7B" });
  } else if (type === "solo-mini") {
    add("rect", { x: 68, y: 18, width: 84, height: 84, rx: 14, fill: "#071E26", stroke: "#EDC56A", "stroke-width": 2 });
    add("rect", { x: 82, y: 28, width: 56, height: 24, rx: 4, fill: "#020A0D", stroke: "#42D9D5", "stroke-width": 1.5 });
    add("line", { x1: 90, y1: 40, x2: 130, y2: 40, stroke: "#45F4EE", "stroke-width": 2.5, "stroke-linecap": "round" });
    add("circle", { cx: 110, cy: 74, r: 18, fill: "#020A0D", stroke: "#42D9D5", "stroke-width": 2 });
    add("circle", { cx: 110, cy: 74, r: 5, fill: "#FFDA7B" });
  } else if (type === "pdu-unit") {
    add("rect", { x: 20, y: 40, width: 180, height: 40, rx: 8, fill: "#071E26", stroke: "#42D9D5", "stroke-width": 2 });
    for (let i = 0; i < 6; i++) {
      add("rect", { x: 32 + i * 21, y: 50, width: 14, height: 20, rx: 3, fill: "#020A0D", stroke: "#8EAFBA", "stroke-width": 1.3 });
    }
    add("rect", { x: 160, y: 48, width: 30, height: 24, rx: 4, fill: "#020A0D", stroke: "#EDC56A", "stroke-width": 1.5 });
  } else {
    add("rect", { x: 36, y: 20, width: 148, height: 80, rx: 12, fill: "#071E26", stroke: "#42D9D5", "stroke-width": 2 });
    add("circle", { cx: 110, cy: 60, r: 26, fill: "#020A0D", stroke: "#EDC56A", "stroke-width": 2.2 });
    add("circle", { cx: 110, cy: 60, r: 14, fill: "none", stroke: "#45F4EE", "stroke-width": 1.5, "stroke-dasharray": "4 4" });
  }
  return svg;
}

/* ---------- Storage Helpers ---------- */
function savePaperAccount(next) {
  localStorage.setItem(PAPER_STORAGE_KEY, JSON.stringify(next));
  state.account = next;
}

function loadPaperAccount() {
  try {
    const saved = localStorage.getItem(PAPER_STORAGE_KEY);
    state.account = saved === null ? initialAccount() : validateAccount(JSON.parse(saved));
  } catch {
    state.account = null;
    $("trade-message").textContent = "Could not read the paper account. Check browser storage or reset the account.";
  }
  try {
    const savedHistory = localStorage.getItem(HISTORY_STORAGE_KEY);
    state.snapshots = savedHistory ? validateSnapshots(JSON.parse(savedHistory)) : {};
  } catch {
    state.snapshots = {};
  }
}

function saveSnapshots(next) {
  state.snapshots = next;
  try {
    localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(next));
  } catch {
    // Ignore private-mode storage restrictions
  }
}

function loadDeskModePrefs() {
  try {
    const raw = localStorage.getItem(DESK_MODE_STORAGE_KEY);
    if (!raw) return;
    const parsed = JSON.parse(raw);
    if (parsed && typeof parsed === "object") {
      if (parsed.simulationMode === "live_exchange" || parsed.simulationMode === "historic" || parsed.simulationMode === "live") {
        state.simulationMode = parsed.simulationMode;
      }
      if (typeof parsed.venue === "string") {
        state.liveExchange.venue = normalizeLiveVenue(parsed.venue);
      }
      const cap = Number(parsed.maxOrderUsd);
      if (Number.isFinite(cap) && cap >= 1 && cap <= 25_000) {
        state.liveExchange.maxOrderUsd = Math.round(cap);
      }
    }
  } catch {
    // Keep Live Kraken defaults if storage is unavailable
  }
}

function saveDeskModePrefs() {
  try {
    localStorage.setItem(DESK_MODE_STORAGE_KEY, JSON.stringify({
      simulationMode: state.simulationMode,
      venue: normalizeLiveVenue(state.liveExchange.venue),
      maxOrderUsd: state.liveExchange.maxOrderUsd,
    }));
  } catch {
    // Ignore private-mode storage restrictions
  }
}

function loadLiveSnapshots() {
  try {
    const savedHistory = localStorage.getItem(LIVE_HISTORY_STORAGE_KEY);
    state.liveExchange.snapshots = savedHistory ? validateSnapshots(JSON.parse(savedHistory)) : {};
  } catch {
    state.liveExchange.snapshots = {};
  }
}

function saveLiveSnapshots(next) {
  state.liveExchange.snapshots = next;
  try {
    localStorage.setItem(LIVE_HISTORY_STORAGE_KEY, JSON.stringify(next));
  } catch {
    // Ignore private-mode storage restrictions
  }
}

function loadPriceAlerts() {
  try {
    const raw = localStorage.getItem(ALERTS_STORAGE_KEY);
    state.alerts = raw ? validatePriceAlerts(JSON.parse(raw)) : [];
  } catch {
    state.alerts = [];
  }
}

function savePriceAlerts(next) {
  state.alerts = validatePriceAlerts(next);
  try {
    localStorage.setItem(ALERTS_STORAGE_KEY, JSON.stringify(state.alerts));
  } catch {
    // Ignore private-mode storage restrictions
  }
}

function saveCart(next) {
  state.cart = next;
  try {
    localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(next));
  } catch {
    // Ignore private-mode storage restrictions
  }
}

function loadCart() {
  try {
    const raw = localStorage.getItem(CART_STORAGE_KEY);
    const parsed = raw ? JSON.parse(raw) : [];
    state.cart = Array.isArray(parsed) ? parsed.filter(item => item && typeof item.sku === "string") : [];
  } catch {
    state.cart = [];
  }
}

/* ---------- Live Ticker & Interactive Phone Mockup ---------- */
function renderTicker() {
  const track = $("ticker-track");
  if (!track) return;
  track.replaceChildren();
  const list = state.coins.length
    ? state.coins
    : [
        { symbol: "BTC", price: FALLBACK_PRICES_USD.bitcoin, change: null },
        { symbol: "ETH", price: FALLBACK_PRICES_USD.ethereum, change: null },
        { symbol: "SOL", price: FALLBACK_PRICES_USD.solana, change: null },
        { symbol: "KAS", price: FALLBACK_PRICES_USD.kaspa, change: null },
        { symbol: "LTC", price: FALLBACK_PRICES_USD.litecoin, change: null },
        { symbol: "DOGE", price: FALLBACK_PRICES_USD.dogecoin, change: null },
      ];

  for (const coin of list) {
    const item = el("span", "ticker-item");
    item.append(el("strong", "", coin.symbol));
    item.append(el("span", "", formatCurrency(coin.price, state.currency, coin.price < 1 ? 4 : 2)));
    if (coin.change !== null && Number.isFinite(coin.change)) {
      const up = coin.change >= 0;
      const badge = el("span", `trend-pill ${up ? "up" : "down"}`, `${up ? "▲" : "▼"} ${Math.abs(coin.change).toFixed(2)}%`);
      item.append(badge);
    }
    track.append(item);
  }
}

function renderPhonePreview() {
  const stage = $("phone-stage");
  if (!stage) return;
  stage.replaceChildren();
  const btc = state.pricesMap.bitcoin || FALLBACK_PRICES_USD.bitcoin;
  const eth = state.pricesMap.ethereum || FALLBACK_PRICES_USD.ethereum;
  const sol = state.pricesMap.solana || FALLBACK_PRICES_USD.solana;
  const kas = state.pricesMap.kaspa || FALLBACK_PRICES_USD.kaspa;

  if (state.activePreviewTab === "dashboard") {
    const topCard = el("div", "mini-card");
    topCard.append(el("div", "mini-label", "GLOBAL TRI-EXCHANGE SEARCH"));
    topCard.append(el("div", "mini-big", state.marketAvailable ? "LIVE MARKETS SYNCED" : "CONNECTED · READY"));
    stage.append(topCard);

    const listCard = el("div", "mini-card");
    const rows = [
      { sym: "BTC", name: "Bitcoin", price: btc, chg: state.coins.find(c => c.id === "bitcoin")?.change ?? 2.4 },
      { sym: "ETH", name: "Ethereum", price: eth, chg: state.coins.find(c => c.id === "ethereum")?.change ?? 1.8 },
      { sym: "SOL", name: "Solana", price: sol, chg: state.coins.find(c => c.id === "solana")?.change ?? 3.1 },
      { sym: "KAS", name: "Kaspa", price: kas, chg: state.coins.find(c => c.id === "kaspa")?.change ?? -0.9 },
    ];
    for (const r of rows) {
      const row = el("div", "mini-coin-row");
      const left = el("div");
      left.append(el("strong", "", r.sym));
      left.append(el("small", "", r.name));
      const right = el("div", "mini-row");
      right.append(el("span", "", formatCurrency(r.price, state.currency, r.price < 1 ? 4 : 0)));
      const up = r.chg >= 0;
      right.append(el("span", `trend-pill ${up ? "up" : "down"}`, `${up ? "▲" : "▼"}${Math.abs(r.chg).toFixed(1)}%`));
      row.append(left, right);
      listCard.append(row);
    }
    stage.append(listCard);
  } else if (state.activePreviewTab === "arbitrage") {
    const card = el("div", "mini-card");
    card.append(el("div", "mini-label", "CROSS-EXCHANGE SPREAD RADAR"));
    card.append(el("div", "mini-big", "COINBASE ↔ KUCOIN LIVE API"));
    stage.append(card);

    const cbQuotes = state.exchanges.coinbase?.quotes || {};
    const kcQuotes = state.exchanges.kucoin?.quotes || {};
    const liveSpreads = EXCHANGE_PAIRS
      .map(asset => {
        const cb = cbQuotes[asset.id]?.price;
        const kc = kcQuotes[asset.id]?.price;
        if (!Number.isFinite(cb) || !Number.isFinite(kc) || cb <= 0 || kc <= 0) return null;
        const low = Math.min(cb, kc);
        const pct = ((Math.abs(cb - kc) / low) * 100);
        const route = cb < kc
          ? `Buy Coinbase (${usdMoney(cb)}) → Sell KuCoin (${usdMoney(kc)})`
          : `Buy KuCoin (${usdMoney(kc)}) → Sell Coinbase (${usdMoney(cb)})`;
        return { pair: `${asset.symbol} / USD`, spread: `+${pct.toFixed(2)}% Live`, route, pct };
      })
      .filter(Boolean)
      .sort((a, b) => b.pct - a.pct)
      .slice(0, 3);

    const pairs = liveSpreads.length
      ? liveSpreads
      : [
          { pair: "BTC / USD", spread: "Syncing", route: "Connecting Coinbase & KuCoin APIs…" },
          { pair: "ETH / USD", spread: "Syncing", route: "Fetching live order book quotes…" },
          { pair: "SOL / USD", spread: "Syncing", route: "Comparing Coinbase vs KuCoin…" },
        ];
    for (const p of pairs) {
      const rowCard = el("div", "mini-card");
      const top = el("div", "mini-row");
      top.append(el("strong", "", p.pair), el("span", "trend-pill up", p.spread));
      rowCard.append(top, el("div", "mini-label", p.route));
      stage.append(rowCard);
    }
  } else if (state.activePreviewTab === "advisor") {
    const card = el("div", "mini-card");
    card.append(el("div", "mini-label", "AI QUANT COPILOT · GEMINI POWERED"));
    card.append(el("div", "mini-big", "LIVE STRUCTURE BRIEF"));
    stage.append(card);

    const msg1 = el("div", "mini-chat");
    msg1.append(el("strong", "", "YOU"));
    msg1.append(document.createTextNode("Compare BTC spot momentum vs Antminer S21 Pro ROI at $0.08/kWh."));
    const msg2 = el("div", "mini-chat");
    msg2.append(el("strong", "", "LG DIGITAL AI DESK"));
    msg2.append(document.createTextNode(`At ${formatCurrency(btc, state.currency, 0)}/BTC and 15 J/TH efficiency, S21 Pro maintains healthy hydro margin while keeping upside exposure to BTC spot cycles.`));
    stage.append(msg1, msg2);
  } else {
    const s21 = MINER_PRODUCTS[0];
    const est = estimateMinerDaily(s21, state.pricesMap, state.kwhRateUsd);
    const card = el("div", "mini-card");
    card.append(el("div", "mini-label", "RESEARCH → MINER v2.5.19 · CAD / USD"));
    card.append(el("div", "mini-big", "ViaBTC · Top Pools · NiceHash"));
    stage.append(card);

    const detail = el("div", "mini-card");
    const items = [
      ["Top Rig (#1)", `Antminer S21 Pro · ${formatCurrency(est.netDailyUsd, state.currency)}/d`],
      ["Biggest Pools", "Foundry · AntPool · ViaBTC · F2Pool + 2Miners"],
      ["ViaBTC Live", "BTC · LTC+DOGE Merged · KAS · BCH · ZEC"],
      ["Virtual Mining", "Live Payout Chart + Direct NiceHash Buy"],
    ];
    for (const [k, v] of items) {
      const r = el("div", "mini-coin-row");
      r.append(el("span", "", k), el("strong", "", v));
      detail.append(r);
    }
    stage.append(detail);
  }
}

/* ---------- Memberships ---------- */
function renderMemberships() {
  const grid = $("membership-grid");
  if (!grid) return;
  grid.replaceChildren();

  for (const tier of MEMBERSHIP_TIERS) {
    const card = el("article", `tier-card${tier.highlighted ? " highlighted" : ""}`);
    card.append(el("span", "tier-badge", tier.badge));
    card.append(el("h3", "", tier.name));
    card.append(el("p", "tier-tagline", tier.tagline));

    const isAnnual = state.billing === "annual";
    const priceUsd = isAnnual ? tier.annualUsd : tier.monthlyUsd;
    const priceWrap = el("div", "tier-price");
    if (priceUsd === 0) {
      priceWrap.append(el("strong", "", formatCurrency(0, state.currency, 0)));
      priceWrap.append(el("span", "", "/ forever"));
    } else {
      priceWrap.append(el("strong", "", formatCurrency(priceUsd, state.currency)));
      priceWrap.append(el("span", "", isAnnual ? "/ year" : "/ month"));
    }
    card.append(priceWrap);

    const subPrice = el("div", "tier-subprice");
    if (priceUsd > 0 && isAnnual) {
      subPrice.textContent = `Equals ${formatCurrency(priceUsd / 12, state.currency)}/mo · Save 20% annually`;
    } else if (priceUsd > 0) {
      subPrice.textContent = `Or ${formatCurrency(tier.annualUsd, state.currency)}/yr with annual billing`;
    } else {
      subPrice.textContent = "Included free in the Android APK";
    }
    card.append(subPrice);

    const ul = el("ul", "tier-features");
    for (const feat of tier.features) {
      ul.append(el("li", "", feat));
    }
    card.append(ul);

    const btn = el("button", `btn btn-block ${tier.highlighted ? "btn-gold" : priceUsd === 0 ? "btn-outline" : "btn-teal"}`, tier.ctaLabel);
    btn.type = "button";
    btn.addEventListener("click", () => {
      if (priceUsd === 0) {
        $("live-desk")?.scrollIntoView({ behavior: "smooth" });
        showToast("Starter Desk is free — try the Live Paper Desk below or sign into the Android app.");
        return;
      }
      const cycleLabel = isAnnual ? "Annual (Save 20%)" : "Monthly";
      const stripeKey = `${tier.id}_${state.billing}`;
      const next = addToCart(state.cart, {
        sku: `membership-${tier.id}-${state.billing}`,
        name: `LG Digital ${tier.name} Membership`,
        subtitle: `${cycleLabel} · Android App + Member Desk`,
        type: "membership",
        unitPriceUsd: priceUsd,
        stripeKey,
      });
      saveCart(next);
      renderCart();
      openCartDrawer();
      showToast(`${tier.name} (${cycleLabel}) added to your cart.`);
    });
    card.append(btn);
    grid.append(card);
  }

  renderFounderPassCard();
}

/* ---------- Lifetime Founder Pass & 1-on-1 Paid Setup Calls ---------- */
let conciergeBookingUrls = {};
let founderPassStripeUrl = STRIPE_PAYMENT_LINKS.founder_lifetime || "";

function addFounderPassToCart() {
  const next = addToCart(state.cart, {
    sku: "membership-founder-lifetime",
    name: `LG Digital ${FOUNDER_LIFETIME_PASS.name}`,
    subtitle: "One-Time Payment · Lifetime Elite Desk Access (No Renewals)",
    type: "membership",
    unitPriceUsd: FOUNDER_LIFETIME_PASS.priceUsd,
    stripeKey: "founder_lifetime",
  });
  saveCart(next);
  renderCart();
  openCartDrawer();
  showToast("Lifetime Founder Pass added to your cart — pay once via BTC, USDC, or Card/Invoice.");
}

function renderFounderPassCard() {
  const slot = $("founder-pass-slot");
  if (!slot) return;
  slot.replaceChildren();

  const card = el("article", "founder-pass-card");

  const left = el("div", "founder-pass-info");
  left.append(el("span", "tier-badge founder-badge", FOUNDER_LIFETIME_PASS.badge));
  left.append(el("h3", "", FOUNDER_LIFETIME_PASS.name));
  left.append(el("p", "founder-pass-tagline", FOUNDER_LIFETIME_PASS.tagline));

  const ul = el("ul", "founder-pass-features");
  for (const feat of FOUNDER_LIFETIME_PASS.features) {
    ul.append(el("li", "", feat));
  }
  left.append(ul);

  const right = el("div", "founder-pass-cta");
  const priceWrap = el("div", "tier-price");
  priceWrap.append(el("strong", "", formatCurrency(FOUNDER_LIFETIME_PASS.priceUsd, state.currency, 0)));
  priceWrap.append(el("span", "", "/ lifetime"));
  right.append(priceWrap);

  right.append(
    el(
      "div",
      "tier-subprice",
      `One-time payment · Compare to ${formatCurrency(FOUNDER_LIFETIME_PASS.compareAnnualUsd, state.currency)}/yr Elite`
    )
  );

  if (founderPassStripeUrl && /^https:\/\//i.test(founderPassStripeUrl)) {
    const stripeLink = el(
      "a",
      "btn btn-gold btn-block",
      `Instant Card Checkout (${formatCurrency(FOUNDER_LIFETIME_PASS.priceUsd, state.currency, 0)}) ↗`
    );
    stripeLink.href = founderPassStripeUrl;
    stripeLink.target = "_blank";
    stripeLink.rel = "noopener noreferrer";
    right.append(stripeLink);

    const cryptoBtn = el("button", "btn btn-outline btn-block btn-sm", "Or Pay with BTC / USDC in Cart");
    cryptoBtn.type = "button";
    cryptoBtn.addEventListener("click", addFounderPassToCart);
    right.append(cryptoBtn);
  } else {
    const cartBtn = el(
      "button",
      "btn btn-gold btn-block",
      `Unlock Lifetime Founder Pass (${formatCurrency(FOUNDER_LIFETIME_PASS.priceUsd, state.currency, 0)})`
    );
    cartBtn.type = "button";
    cartBtn.addEventListener("click", addFounderPassToCart);
    right.append(cartBtn);
  }

  right.append(el("small", "founder-play-note", "Also available as a one-time non-consumable purchase inside the Android app via Google Play."));

  card.append(left, right);
  slot.append(card);
}

async function fetchConciergeBookingUrls() {
  try {
    const res = await fetch("/api/affiliates", { headers: { accept: "application/json" } });
    if (!res.ok) return;
    const data = await res.json();
    if (typeof data?.founderPassUrl === "string" && /^https:\/\//i.test(data.founderPassUrl)) {
      founderPassStripeUrl = data.founderPassUrl;
      renderFounderPassCard();
    }
    if (!Array.isArray(data?.conciergeSessions)) return;
    const next = {};
    for (const item of data.conciergeSessions) {
      if (item?.id && item?.affiliateActive && typeof item.url === "string" && /^https:\/\//i.test(item.url)) {
        next[item.id] = item.url;
      }
    }
    conciergeBookingUrls = next;
    renderConciergeSessions();
  } catch {
    // Keep built-in Cart & BTC/USDC/Invoice checkout gracefully
  }
}

function addConciergeSessionToCart(session) {
  const next = addToCart(state.cart, {
    sku: `service-${session.id}`,
    name: `1-on-1 Call: ${session.name}`,
    subtitle: `${session.durationLabel} · Live Video Onboarding`,
    type: "service",
    unitPriceUsd: session.priceUsd,
  });
  saveCart(next);
  renderCart();
  openCartDrawer();
  showToast(`${session.name} added to cart — pick BTC, USDC, or CAD/USD Invoice at checkout.`);
}

function renderConciergeSessions() {
  const grid = $("concierge-grid");
  if (!grid) return;
  grid.replaceChildren();

  for (const session of CONCIERGE_SESSIONS) {
    const card = el("article", `tier-card${session.highlighted ? " highlighted" : ""}`);
    card.append(el("span", "tier-badge", session.badge));
    card.append(el("h3", "", session.name));
    card.append(el("p", "tier-tagline", session.tagline));

    const priceWrap = el("div", "tier-price");
    priceWrap.append(el("strong", "", formatCurrency(session.priceUsd, state.currency, 0)));
    priceWrap.append(el("span", "", "/ session"));
    card.append(priceWrap);

    card.append(el("div", "tier-subprice", `${session.durationLabel} · One-time fee ($0 shipping)`));

    const ul = el("ul", "tier-features");
    for (const feat of session.features) {
      ul.append(el("li", "", feat));
    }
    card.append(ul);

    const actions = el("div", "concierge-actions");
    const directBookingUrl = conciergeBookingUrls[session.id];
    if (directBookingUrl) {
      const bookLink = el(
        "a",
        `btn btn-block ${session.highlighted ? "btn-gold" : "btn-teal"}`,
        `Instant Schedule & Pay (${formatCurrency(session.priceUsd, state.currency, 0)}) ↗`
      );
      bookLink.href = directBookingUrl;
      bookLink.target = "_blank";
      bookLink.rel = "noopener noreferrer";
      actions.append(bookLink);

      const cryptoBtn = el("button", "btn btn-block btn-outline btn-sm", "Or Pay with BTC / USDC in Cart");
      cryptoBtn.type = "button";
      cryptoBtn.addEventListener("click", () => addConciergeSessionToCart(session));
      actions.append(cryptoBtn);
    } else {
      const btn = el(
        "button",
        `btn btn-block ${session.highlighted ? "btn-gold" : "btn-teal"}`,
        `Book & Checkout (${formatCurrency(session.priceUsd, state.currency, 0)})`
      );
      btn.type = "button";
      btn.addEventListener("click", () => addConciergeSessionToCart(session));
      actions.append(btn);
    }

    card.append(actions);
    grid.append(card);
  }
}

/* ---------- Miner Store ---------- */
function renderMinerCategories() {
  const wrap = $("miner-categories");
  if (!wrap) return;
  wrap.replaceChildren();
  for (const cat of MINER_CATEGORIES) {
    const btn = el("button", `cat-pill${state.category === cat.id ? " active" : ""}`, cat.label);
    btn.type = "button";
    btn.setAttribute("role", "tab");
    btn.setAttribute("aria-selected", String(state.category === cat.id));
    btn.addEventListener("click", () => {
      state.category = cat.id;
      renderMinerCategories();
      renderMinerGrid();
    });
    wrap.append(btn);
  }
}

function renderMinerGrid() {
  const grid = $("miner-grid");
  if (!grid) return;
  grid.replaceChildren();

  $("kwh-display").textContent = `${formatCurrency(state.kwhRateUsd, state.currency, 2)}/kWh`;
  $("free-ship-threshold").textContent = formatCurrency(3500, state.currency, 0);
  $("miner-price-source").textContent = state.marketAvailable
    ? "Using live spot coin prices · Network difficulty and pool fees vary"
    : "Using benchmark spot prices until live feed connects · Network difficulty varies";

  const query = state.search.trim().toLowerCase();
  let list = MINER_PRODUCTS.filter(product => {
    const matchCat = state.category === "all" || product.category === state.category || product.tags.includes(state.category);
    if (!matchCat) return false;
    if (!query) return true;
    const hay = `${product.name} ${product.brand} ${product.algorithm} ${product.coinSymbol} ${product.summary}`.toLowerCase();
    return hay.includes(query);
  });

  list = [...list].sort((a, b) => {
    if (state.sort === "price-asc") return a.priceUsd - b.priceUsd;
    if (state.sort === "price-desc") return b.priceUsd - a.priceUsd;
    if (state.sort === "profit-desc") {
      const pa = estimateMinerDaily(a, state.pricesMap, state.kwhRateUsd).netDailyUsd;
      const pb = estimateMinerDaily(b, state.pricesMap, state.kwhRateUsd).netDailyUsd;
      return pb - pa;
    }
    return 0;
  });

  if (!list.length) {
    const empty = el("div", "panel");
    empty.style.gridColumn = "1 / -1";
    empty.append(el("h3", "", "No mining hardware matched your filter."));
    empty.append(el("p", "section-sub", "Try clearing your search term or switching back to All Hardware."));
    grid.append(empty);
    return;
  }

const MINER_PHOTO_MAP = {
  "antminer-z15-pro": { src: "/assets/miners/z15-pro.jpg", contain: true },
  "antminer-s21-pro": { src: "/assets/miners/s21-pro.webp", contain: true },
  "antminer-s21-xp": { src: "/assets/miners/s21-xp.webp", contain: true },
  "whatsminer-m60s": { src: "/assets/miners/s19k-pro.jpg", contain: true },
  "antminer-l9-16g": { src: "/assets/miners/l9.webp", contain: true },
  "iceriver-ks5l": { src: "/assets/app/img_user_miner_ae2.jpg", contain: false },
  "iceriver-ks0-ultra": { src: "/assets/app/img_miner_rig.jpg", contain: false },
  "avalon-nano-3s": { src: "/assets/miners/avalon-q.webp", contain: true },
  "bitaxe-gamma-601": { src: "/assets/brand-art/miner-concept.webp", contain: false },
  "lg-smart-pdu-240v": { src: "/assets/brand-art/mining-racks.webp", contain: false },
  "asic-silencer-box": { src: "/assets/miners/s21e-hyd.webp", contain: true },
};

function createMinerVisualMedia(product) {
  const mapped = MINER_PHOTO_MAP[product.id];
  if (!mapped) return createHardwareSvg(product.visualType);
  const img = document.createElement("img");
  img.src = mapped.src;
  img.alt = product.name;
  img.loading = "lazy";
  img.decoding = "async";
  img.className = mapped.contain ? "miner-photo-contain" : "miner-photo";
  return img;
}

  for (const product of list) {
    const est = estimateMinerDaily(product, state.pricesMap, state.kwhRateUsd);
    const card = el("article", "miner-card");

    const visual = el("div", "miner-visual");
    visual.append(el("span", "miner-badge", product.badge));
    visual.append(el("span", "miner-algo", product.algorithm));
    visual.append(createMinerVisualMedia(product));
    card.append(visual);

    const body = el("div", "miner-body");
    body.append(el("span", "miner-stock", product.stockStatus));
    body.append(el("h3", "", product.name));
    body.append(el("p", "miner-summary", product.summary));

    const specs = el("div", "specs-strip");
    const specData = [
      ["Output", product.hashrate],
      ["Power", product.wattage > 0 ? `${product.wattage} W` : product.voltage],
      ["Efficiency", product.efficiency],
    ];
    for (const [label, val] of specData) {
      const cellBox = el("div", "spec-cell");
      cellBox.append(el("span", "", label), el("strong", "", val));
      specs.append(cellBox);
    }
    body.append(specs);

    if (est.isMiningHardware) {
      const profitBox = el("div", "profit-box");
      const left = el("div");
      left.append(el("small", "", `Est. Gross (${product.coinSymbol})`));
      left.append(el("span", "", `${formatCurrency(est.grossUsd, state.currency)}/day`));

      const right = el("div");
      right.style.textAlign = "right";
      right.append(el("small", "", "Est. Net After Power"));
      const netSpan = el(
        "span",
        est.netDailyUsd >= 0 ? "profit-pos" : "profit-neg",
        `${est.netDailyUsd >= 0 ? "+" : ""}${formatCurrency(est.netDailyUsd, state.currency)}/day`
      );
      right.append(netSpan);
      profitBox.append(left, right);
      body.append(profitBox);
    } else {
      const infoBox = el("div", "profit-box");
      infoBox.append(el("span", "", `Spec: ${product.coinSymbol}`));
      infoBox.append(el("span", "profit-pos", product.noiseDb));
      body.append(infoBox);
    }

    const footer = el("div", "miner-footer");
    footer.append(el("span", "miner-price", formatCurrency(product.priceUsd, state.currency, 0)));

    const btns = el("div", "miner-btns");
    const specsBtn = el("button", "btn btn-outline btn-sm", "Specs");
    specsBtn.type = "button";
    specsBtn.addEventListener("click", () => openSpecsModal(product));

    const addBtn = el("button", "btn btn-teal btn-sm", "Add to Cart");
    addBtn.type = "button";
    addBtn.addEventListener("click", () => {
      const next = addToCart(state.cart, {
        sku: `miner-${product.id}`,
        name: product.name,
        subtitle: `${product.algorithm} · ${product.hashrate}`,
        type: "hardware",
        unitPriceUsd: product.priceUsd,
      });
      saveCart(next);
      renderCart();
      showToast(`${product.name} added to cart.`);
    });

    btns.append(specsBtn, addBtn);
    footer.append(btns);
    body.append(footer);
    card.append(body);
    grid.append(card);
  }
}

function openSpecsModal(product) {
  state.activeSpecsProductId = product.id;
  $("specs-brand").textContent = `${product.brand.toUpperCase()} · ${product.algorithm}`;
  $("specs-title").textContent = product.name;
  $("specs-price").textContent = formatCurrency(product.priceUsd, state.currency, 0);

  const body = $("specs-body");
  body.replaceChildren();
  body.append(el("p", "miner-summary", product.summary));

  const est = estimateMinerDaily(product, state.pricesMap, state.kwhRateUsd);
  const table = el("div", "specs-table");
  const rows = [
    ["Algorithm", product.algorithm],
    ["Hashrate / Rating", product.hashrate],
    ["Power Draw", product.wattage > 0 ? `${product.wattage} W` : "Passive / Accessory"],
    ["Efficiency / Ports", product.efficiency],
    ["Acoustic Noise", product.noiseDb],
    ["Voltage / Input", product.voltage],
    ["Dispatch Status", product.stockStatus],
    ["Est. Monthly Net", est.isMiningHardware ? formatCurrency(est.netMonthlyUsd, state.currency) : "Infrastructure Unit"],
  ];
  for (const [k, v] of rows) {
    const box = el("div");
    box.append(el("span", "", k), el("strong", "", v));
    table.append(box);
  }
  body.append(table);
  $("specs-modal").hidden = false;
}

/* ---------- Cart Drawer & Checkout Flow ---------- */
async function copyToClipboard(text, label) {
  if (!text) return;
  try {
    await navigator.clipboard.writeText(text);
    showToast(`${label} copied to clipboard.`);
  } catch {
    showToast(`Copy failed — select and copy ${label} manually.`);
  }
}

function stopCryptoCountdown() {
  if (state.cryptoPay.timer) {
    clearInterval(state.cryptoPay.timer);
    state.cryptoPay.timer = null;
  }
}

function updateCryptoCountdownLabel() {
  const elNode = $("crypto-countdown");
  if (!elNode) return;
  const remainingSec = Math.max(0, Math.ceil((state.cryptoPay.expiresAt - Date.now()) / 1000));
  const mins = String(Math.floor(remainingSec / 60)).padStart(2, "0");
  const secs = String(remainingSec % 60).padStart(2, "0");
  elNode.textContent = remainingSec > 0 ? `Rate lock ${mins}:${secs}` : "Rate expired — Refresh Rate";
}

function startCryptoCountdown() {
  stopCryptoCountdown();
  state.cryptoPay.expiresAt = Date.now() + 15 * 60_000;
  updateCryptoCountdownLabel();
  state.cryptoPay.timer = setInterval(updateCryptoCountdownLabel, 1000);
}

function renderCryptoPaymentPanel() {
  const panel = $("crypto-pay-panel");
  const railSelect = $("payment-rail");
  const submitBtn = $("checkout-submit-btn");
  if (!panel || !railSelect) return;

  const isCrypto = railSelect.value === "crypto";
  panel.hidden = !isCrypto;

  document.querySelectorAll("[data-crypto-asset]").forEach(btn => {
    const active = btn.dataset.cryptoAsset === state.cryptoPay.asset;
    btn.classList.toggle("active", active);
    btn.setAttribute("aria-pressed", String(active));
  });

  if (!isCrypto) {
    stopCryptoCountdown();
    if (submitBtn) submitBtn.textContent = "Generate Verified Order & Payment Link";
    return;
  }

  const totals = computeCartTotals(state.cart, state.shippingRegion);
  const quote = computeCryptoPaymentQuote(totals.totalUsd, state.cryptoPay.asset, state.pricesMap);
  state.cryptoPay.lastQuote = quote;

  if (submitBtn) {
    submitBtn.textContent = `Lock ${quote.cryptoAmountFormatted} ${quote.asset} & Create Order`;
  }

  const rateTag = quote.usedLivePrice ? "LIVE SPOT" : "BENCHMARK";
  if ($("crypto-rate-note")) {
    $("crypto-rate-note").textContent = quote.asset === "BTC"
      ? `1 BTC = ${usdMoney(quote.unitPriceUsd)} (${rateTag})`
      : `1 USDC = $1.00 USD (ERC-20 / Base)`;
  }
  if ($("crypto-amount-due")) $("crypto-amount-due").textContent = `${quote.cryptoAmountFormatted} ${quote.asset}`;
  if ($("crypto-usd-equiv")) {
    $("crypto-usd-equiv").textContent = `Order total: ${formatCurrency(totals.totalUsd, state.currency)} · ${quote.confirmations}`;
  }
  if ($("crypto-network")) $("crypto-network").textContent = quote.network;
  if ($("crypto-address")) $("crypto-address").textContent = quote.address;
  if ($("crypto-wallet-uri-link")) $("crypto-wallet-uri-link").href = quote.paymentUri;

  const qrBox = $("crypto-qr-box");
  if (qrBox) {
    qrBox.replaceChildren(
      createQrSvgElement(quote.paymentUri, {
        sizePx: 164,
        label: `Scan to pay ${quote.cryptoAmountFormatted} ${quote.asset} to LG Digital`,
      })
    );
  }

  if (!state.cryptoPay.timer) {
    startCryptoCountdown();
  } else {
    updateCryptoCountdownLabel();
  }
}

function renderCart() {
  const totals = computeCartTotals(state.cart, state.shippingRegion);
  $("cart-badge").textContent = String(totals.itemCount);
  $("cart-subtotal").textContent = formatCurrency(totals.subtotalUsd, state.currency);
  $("cart-shipping").textContent = totals.hasHardware
    ? (totals.shippingUsd === 0 ? "FREE" : formatCurrency(totals.shippingUsd, state.currency))
    : "Instant Digital ($0)";
  $("cart-total").textContent = formatCurrency(totals.totalUsd, state.currency);
  $("shipping-row").hidden = !totals.hasHardware;
  $("proceed-checkout-btn").disabled = totals.itemCount === 0;
  const cryptoBtn = $("proceed-crypto-btn");
  if (cryptoBtn) {
    cryptoBtn.hidden = !totals.hasHardware || totals.itemCount === 0;
  }

  const shipNote = $("free-ship-note");
  if (totals.freeShippingUnlocked) {
    shipNote.textContent = "Free insured Canadian/US hardware shipping unlocked.";
    shipNote.hidden = false;
  } else if (totals.hasHardware && state.shippingRegion !== "pickup") {
    const remaining = Math.max(0, 3500 - totals.subtotalUsd);
    shipNote.textContent = `Add ${formatCurrency(remaining, state.currency, 0)} more in hardware for free insured shipping.`;
    shipNote.hidden = false;
  } else {
    shipNote.hidden = true;
  }

  const list = $("cart-items");
  list.replaceChildren();
  if (!state.cart.length) {
    const empty = el("div", "cart-empty");
    empty.append(el("p", "", "Your LG Digital cart is currently empty."));
    empty.append(el("small", "", "Add a Pro/Elite Membership or any ASIC/Home Miner from the store."));
    list.append(empty);
    return;
  }

  for (const item of state.cart) {
    const row = el("div", "cart-row");
    const top = el("div", "cart-row-top");
    const titleWrap = el("div");
    titleWrap.append(el("strong", "", item.name), el("small", "", item.subtitle));
    const removeBtn = el("button", "qty-btn", "×");
    removeBtn.type = "button";
    removeBtn.setAttribute("aria-label", `Remove ${item.name}`);
    removeBtn.addEventListener("click", () => {
      saveCart(updateCartQuantity(state.cart, item.sku, -item.quantity));
      renderCart();
    });
    top.append(titleWrap, removeBtn);

    const bottom = el("div", "cart-row-bottom");
    const qtyCtrl = el("div", "qty-ctrl");
    if (item.type === "hardware") {
      const minus = el("button", "qty-btn", "−");
      minus.type = "button";
      minus.addEventListener("click", () => {
        saveCart(updateCartQuantity(state.cart, item.sku, -1));
        renderCart();
      });
      const plus = el("button", "qty-btn", "+");
      plus.type = "button";
      plus.addEventListener("click", () => {
        saveCart(updateCartQuantity(state.cart, item.sku, 1));
        renderCart();
      });
      qtyCtrl.append(minus, el("span", "", String(item.quantity)), plus);
    } else {
      qtyCtrl.append(el("small", "", "Digital Subscription · Qty 1"));
    }
    bottom.append(qtyCtrl, el("span", "cart-line-price", formatCurrency(item.unitPriceUsd * item.quantity, state.currency)));
    row.append(top, bottom);
    list.append(row);
  }
}

function openCartDrawer() {
  $("cart-backdrop").hidden = false;
  $("cart-drawer").hidden = false;
}

function closeCartDrawer() {
  $("cart-backdrop").hidden = true;
  $("cart-drawer").hidden = true;
}

function openCheckoutModal({ defaultRail } = {}) {
  closeCartDrawer();
  const totals = computeCartTotals(state.cart, state.shippingRegion);
  $("checkout-form-wrap").hidden = false;
  $("checkout-confirmation").hidden = true;
  $("checkout-error").hidden = true;
  $("hardware-address-fields").hidden = !totals.hasHardware;
  $("cust-address").required = totals.hasHardware;
  if (defaultRail && $("payment-rail")) {
    $("payment-rail").value = defaultRail;
  }
  $("checkout-summary-pill").textContent = `${totals.itemCount} item(s) · Total ${formatCurrency(totals.totalUsd, state.currency)} (${state.currency})`;
  $("checkout-modal").hidden = false;
  if ($("payment-rail")?.value === "crypto") {
    startCryptoCountdown();
  }
  renderCryptoPaymentPanel();
}

function closeCheckoutModal() {
  stopCryptoCountdown();
  $("checkout-modal").hidden = true;
}

function handleCheckoutSubmit(event) {
  event.preventDefault();
  const errorEl = $("checkout-error");
  errorEl.hidden = true;

  const totals = computeCartTotals(state.cart, state.shippingRegion);
  if (totals.itemCount === 0) {
    errorEl.textContent = "Your cart is empty.";
    errorEl.hidden = false;
    return;
  }

  const name = $("cust-name").value.trim();
  const email = $("cust-email").value.trim();
  const address = $("cust-address").value.trim();
  const paymentRail = $("payment-rail").value;
  const notes = $("cust-notes").value.trim();

  if (!name || !email || !email.includes("@")) {
    errorEl.textContent = "Please enter your full name and a valid email address.";
    errorEl.hidden = false;
    return;
  }
  if (totals.hasHardware && !address) {
    errorEl.textContent = "Please enter a Canada or USA shipping address for mining hardware.";
    errorEl.hidden = false;
    return;
  }

  const ref = generateOrderReference();
  const lockedCrypto = paymentRail === "crypto"
    ? computeCryptoPaymentQuote(totals.totalUsd, state.cryptoPay.asset, state.pricesMap, ref)
    : null;
  state.cryptoPay.confirmedQuote = lockedCrypto;

  const lines = [
    `LG DIGITAL ORDER INVOICE (${DOMAIN_NAME})`,
    `Order Reference: ${ref}`,
    `Timestamp: ${new Date().toISOString()}`,
    `Customer: ${name}`,
    `Member / Receipt Email: ${email}`,
    totals.hasHardware ? `Shipping (${state.shippingRegion.toUpperCase()}): ${address}` : "Delivery: Instant Android App Membership Sync",
    `Payment Method: ${lockedCrypto ? `CRYPTO (${lockedCrypto.asset} · ${lockedCrypto.network})` : `${paymentRail.toUpperCase()} (${state.currency})`}`,
    "",
    "ITEMS:",
    ...state.cart.map(item => `- ${item.name} (${item.subtitle}) x${item.quantity} = ${formatCurrency(item.unitPriceUsd * item.quantity, state.currency)}`),
    "",
    `Subtotal: ${formatCurrency(totals.subtotalUsd, state.currency)}`,
    `Shipping: ${totals.hasHardware ? (totals.shippingUsd === 0 ? "FREE" : formatCurrency(totals.shippingUsd, state.currency)) : "$0.00"}`,
    `TOTAL DUE: ${formatCurrency(totals.totalUsd, state.currency)}`,
  ];
  if (lockedCrypto) {
    lines.push(
      "",
      "CRYPTO PAYMENT DETAILS (15-MIN RATE LOCK):",
      `Exact Amount: ${lockedCrypto.cryptoAmountFormatted} ${lockedCrypto.asset}`,
      `Reference Spot Rate: 1 ${lockedCrypto.asset} = ${usdMoney(lockedCrypto.unitPriceUsd)} (${lockedCrypto.usedLivePrice ? "LIVE" : "BENCHMARK"})`,
      `Network: ${lockedCrypto.network}`,
      `Settlement Address: ${lockedCrypto.address}`,
      `Payment URI: ${lockedCrypto.paymentUri}`,
    );
  }
  if (notes) lines.push("", `Notes: ${notes}`);

  const receiptText = lines.join("\n");
  state.lastReceiptText = receiptText;
  state.lastOrderRef = ref;

  // Check if single-membership order has a configured real Stripe Payment Link
  const singleMembership = state.cart.length === 1 && state.cart[0].type === "membership" ? state.cart[0] : null;
  const configuredStripeUrl = singleMembership ? (STRIPE_PAYMENT_LINKS[singleMembership.stripeKey] || "") : "";

  $("confirm-ref").textContent = ref;
  $("confirm-receipt").textContent = receiptText;
  if (lockedCrypto) {
    $("confirm-copy").textContent = `Scan the QR code below to send ${lockedCrypto.cryptoAmountFormatted} ${lockedCrypto.asset} on ${lockedCrypto.network}. Include reference ${ref} when emailing your transaction hash to ${SUPPORT_EMAIL}.`;
    const confirmQr = $("confirm-crypto-qr");
    confirmQr.replaceChildren(
      createQrSvgElement(lockedCrypto.paymentUri, {
        sizePx: 148,
        label: `Order ${ref} ${lockedCrypto.asset} payment QR code`,
      })
    );
    $("confirm-crypto-amount").textContent = `${lockedCrypto.cryptoAmountFormatted} ${lockedCrypto.asset}`;
    $("confirm-crypto-network").textContent = `${lockedCrypto.network} · 1 ${lockedCrypto.asset} = ${usdMoney(lockedCrypto.unitPriceUsd)}`;
    $("confirm-crypto-addr").textContent = lockedCrypto.address;
    $("confirm-wallet-uri-link").href = lockedCrypto.paymentUri;
    $("confirm-crypto-box").hidden = false;
  } else {
    $("confirm-crypto-box").hidden = true;
    $("confirm-copy").textContent = configuredStripeUrl && paymentRail === "stripe"
      ? "Your order reference is ready. Click Pay Now via Stripe to complete instant card/Apple Pay/Google Pay settlement, or email a copy to our order desk."
      : `Your verified order summary has been prepared. Click "Email Order to LG Digital" to dispatch your invoice request to ${SUPPORT_EMAIL} for immediate settlement instructions.`;
  }

  const stripeLink = $("confirm-stripe-link");
  if (configuredStripeUrl && paymentRail === "stripe") {
    stripeLink.href = configuredStripeUrl;
    stripeLink.hidden = false;
  } else {
    stripeLink.hidden = true;
  }

  const mailtoSubject = encodeURIComponent(`LG Digital Order ${ref} — ${name}`);
  const mailtoBody = encodeURIComponent(receiptText);
  $("confirm-mailto-link").href = `mailto:${SUPPORT_EMAIL}?subject=${mailtoSubject}&body=${mailtoBody}`;

  stopCryptoCountdown();
  $("checkout-form-wrap").hidden = true;
  $("checkout-confirmation").hidden = false;
  saveCart([]);
  renderCart();
  showToast(`Order ${ref} created.`);
}

/* ---------- Live, Historic Replay & Live Exchange Mode Helpers ---------- */
function isHistoricMode() {
  return state.simulationMode === "historic";
}

function isLiveExchangeMode() {
  return state.simulationMode === "live_exchange";
}

function normalizeLiveVenue(raw) {
  if (raw === "coinbase") return "coinbase";
  if (raw === "kucoin") return "kucoin";
  return "kraken";
}

function getSelectedLiveVenueInfo() {
  const venue = normalizeLiveVenue(state.liveExchange.venue);
  const fromServer = state.liveExchange.status?.[venue];
  if (fromServer) return fromServer;
  if (venue === "kraken") {
    return { venue: "kraken", label: "Kraken Pro", configured: false, requiredSecrets: ["KRAKEN_API_KEY", "KRAKEN_API_SECRET"] };
  }
  return venue === "kucoin"
    ? { venue: "kucoin", label: "KuCoin Spot", configured: false, requiredSecrets: ["KUCOIN_API_KEY", "KUCOIN_API_SECRET", "KUCOIN_API_PASSPHRASE"] }
    : { venue: "coinbase", label: "Coinbase Advanced", configured: false, requiredSecrets: ["COINBASE_API_KEY", "COINBASE_API_SECRET"] };
}

async function fetchLiveExchangeStatus() {
  try {
    const res = await fetch("/api/live/status", { cache: "no-store", signal: AbortSignal.timeout(8_000) });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    if (data && data.venues) {
      state.liveExchange.status = data.venues;
    }
  } catch {
    // Static host or server unavailable — remain fail-closed (unconfigured)
    state.liveExchange.status = {
      kraken: { venue: "kraken", label: "Kraken Pro", configured: false, requiredSecrets: ["KRAKEN_API_KEY", "KRAKEN_API_SECRET"] },
      coinbase: { venue: "coinbase", label: "Coinbase Advanced", configured: false, requiredSecrets: ["COINBASE_API_KEY", "COINBASE_API_SECRET"] },
      kucoin: { venue: "kucoin", label: "KuCoin Spot", configured: false, requiredSecrets: ["KUCOIN_API_KEY", "KUCOIN_API_SECRET", "KUCOIN_API_PASSPHRASE"] },
    };
  }
  renderLiveExchangeControls();
}

async function syncLiveExchangeAccount({ silent = false } = {}) {
  const venue = normalizeLiveVenue(state.liveExchange.venue);
  const info = getSelectedLiveVenueInfo();
  if (!info.configured) {
    state.liveExchange.account = null;
    state.liveExchange.error = `Add ${info.requiredSecrets.join(", ")} in environment secrets to enable ${info.label} live trading.`;
    renderPaperDesk();
    if (!silent) showToast(`${info.label} server credentials are not configured.`);
    return false;
  }

  if (state.liveExchange.syncing) return false;
  state.liveExchange.syncing = true;
  state.liveExchange.error = null;
  renderLiveExchangeControls();

  try {
    const res = await fetch(`/api/live/account?venue=${encodeURIComponent(venue)}`, {
      cache: "no-store",
      signal: AbortSignal.timeout(12_000),
    });
    const payload = await res.json();
    if (!res.ok) {
      throw new Error(payload?.error || `Could not sync ${info.label} balances (HTTP ${res.status}).`);
    }
    const existingOrders = state.liveExchange.account?.venue === venue && Array.isArray(state.liveExchange.account.orders)
      ? state.liveExchange.account.orders
      : [];
    state.liveExchange.account = {
      venue,
      cash: Number(payload.cash) || 0,
      holdings: payload.holdings && typeof payload.holdings === "object" ? payload.holdings : {},
      orders: existingOrders,
    };
    state.liveExchange.syncedAt = payload.syncedAt || Date.now();
    state.liveExchange.error = null;
    if (!silent) showToast(`Synced real ${info.label} balances (${usdMoney(state.liveExchange.account.cash)} cash).`);
    return true;
  } catch (err) {
    state.liveExchange.error = err.message || "Live exchange balance sync failed.";
    if (!silent) showToast(state.liveExchange.error);
    return false;
  } finally {
    state.liveExchange.syncing = false;
    renderPaperDesk();
  }
}

function setLiveOrderCap(value) {
  const parsed = Number(value);
  const clamped = Number.isFinite(parsed) ? Math.max(1, Math.min(25_000, Math.round(parsed))) : 100;
  state.liveExchange.maxOrderUsd = clamped;
  saveDeskModePrefs();
  if ($("live-cap-input")) $("live-cap-input").value = String(clamped);
  document.querySelectorAll("[data-live-cap]").forEach(btn => {
    btn.classList.toggle("active", Number(btn.dataset.liveCap) === clamped);
  });
  renderPaperDesk();
}

function renderLiveExchangeControls() {
  const panel = $("live-exchange-controls");
  if (!panel) return;
  const liveMode = isLiveExchangeMode();
  panel.hidden = !liveMode;
  if (!liveMode) return;

  const info = getSelectedLiveVenueInfo();
  if ($("live-venue-select")) $("live-venue-select").value = state.liveExchange.venue;
  if ($("live-cap-input")) $("live-cap-input").value = String(state.liveExchange.maxOrderUsd);
  document.querySelectorAll("[data-live-cap]").forEach(btn => {
    btn.classList.toggle("active", Number(btn.dataset.liveCap) === state.liveExchange.maxOrderUsd);
  });

  const credPill = $("live-cred-status");
  if (credPill) {
    if (info.configured) {
      credPill.className = "venue-pill live";
      credPill.textContent = `${info.label}: KEYS READY`;
    } else {
      credPill.className = "venue-pill error";
      credPill.textContent = `${info.label}: KEYS NOT SET`;
    }
  }

  const syncMeta = $("live-sync-meta");
  if (syncMeta) {
    if (state.liveExchange.syncing) {
      syncMeta.textContent = "Syncing real balances from exchange…";
    } else if (state.liveExchange.syncedAt && state.liveExchange.account?.venue === state.liveExchange.venue) {
      syncMeta.textContent = `Balances synced ${new Date(state.liveExchange.syncedAt).toLocaleTimeString()} · Keys stay server-side`;
    } else {
      syncMeta.textContent = "Server-side signing only · Never exposed to browser";
    }
  }

  const syncBtn = $("live-sync-btn");
  if (syncBtn) {
    syncBtn.disabled = !info.configured || state.liveExchange.syncing;
    syncBtn.textContent = state.liveExchange.syncing ? "Syncing…" : "Sync Live Balances";
  }

  const banner = $("live-setup-banner");
  if (banner) {
    const showBanner = !info.configured || Boolean(state.liveExchange.error);
    banner.hidden = !showBanner;
    if (!info.configured) {
      $("live-setup-title").textContent = `${info.label} Server Credentials Required`;
      $("live-setup-copy").textContent = "Live orders are safely disabled until exchange API keys are added in AI Studio Secrets (read + trade permissions only — never enable withdrawals).";
      $("live-required-secrets").textContent = info.requiredSecrets.join(" · ");
      $("live-required-secrets").hidden = false;
    } else if (state.liveExchange.error) {
      $("live-setup-title").textContent = `${info.label} Sync Notice`;
      $("live-setup-copy").textContent = state.liveExchange.error;
      $("live-required-secrets").hidden = true;
    }
  }
}

function openLiveOrderConfirmModal(orders) {
  if (!Array.isArray(orders) || !orders.length) return;
  const info = getSelectedLiveVenueInfo();
  const venue = state.liveExchange.venue;

  // Validate safety cap & venue support before opening
  for (const ord of orders) {
    if (ord.amountUsd > state.liveExchange.maxOrderUsd) {
      throw new Error(`Order of ${usdMoney(ord.amountUsd)} exceeds your Live Safety Cap of ${usdMoney(state.liveExchange.maxOrderUsd)}. Raise the cap or reduce order size.`);
    }
    if (venue === "coinbase" && ord.coinId === "kaspa") {
      throw new Error("KAS is not listed on Coinbase Advanced USD spot. Switch venue to KuCoin Spot to trade KAS live.");
    }
  }

  state.liveExchange.pendingOrders = orders;
  $("live-confirm-title").textContent = orders.length > 1
    ? `Confirm ${orders.length} Live Rebalance Orders`
    : `Confirm Live ${orders[0].side} Order`;
  $("live-confirm-summary").textContent = `Routing real market order${orders.length > 1 ? "s" : ""} to ${info.label} via server-side signed API.`;

  const list = $("live-confirm-list");
  list.replaceChildren();
  let totalUsd = 0;
  for (const ord of orders) {
    totalUsd += ord.amountUsd;
    const estQty = ord.price > 0 ? ord.amountUsd / ord.price : 0;
    const row = el("div", "live-confirm-row");
    const left = el("div");
    left.append(
      el("span", `trend-pill ${ord.side === "BUY" ? "up" : "down"}`, ord.side),
      document.createTextNode(" "),
      el("strong", "", `${ord.symbol} · ${usdMoney(ord.amountUsd)}`)
    );
    const right = el("div");
    right.style.textAlign = "right";
    right.append(
      el("strong", "", `~${estQty.toFixed(estQty < 1 ? 6 : 4)} ${ord.symbol}`),
      el("small", "", `Spot ~${usdMoney(ord.price)} · ${info.label}`)
    );
    row.append(left, right);
    list.append(row);
  }

  $("live-confirm-cap-pill").textContent = `Safety Guardrail Active · Max per order: ${usdMoney(state.liveExchange.maxOrderUsd)} · Batch notional: ${usdMoney(totalUsd)}`;
  $("live-confirm-ack").checked = false;
  $("confirm-live-order-btn").disabled = true;
  $("confirm-live-order-btn").textContent = orders.length > 1 ? `Confirm & Send ${orders.length} Live Orders` : "Confirm & Send Live Order";
  $("live-confirm-error").hidden = true;
  $("live-order-confirm-modal").hidden = false;
}

function closeLiveOrderConfirmModal() {
  if (state.liveExchange.dispatching) return;
  state.liveExchange.pendingOrders = null;
  $("live-order-confirm-modal").hidden = true;
}

async function confirmAndDispatchLiveOrders() {
  const orders = state.liveExchange.pendingOrders;
  if (!Array.isArray(orders) || !orders.length || !$("live-confirm-ack")?.checked) return;

  const venue = state.liveExchange.venue;
  const info = getSelectedLiveVenueInfo();
  const confirmBtn = $("confirm-live-order-btn");
  const errEl = $("live-confirm-error");
  errEl.hidden = true;

  state.liveExchange.dispatching = true;
  confirmBtn.disabled = true;
  confirmBtn.textContent = "Routing to Exchange…";

  let filledCount = 0;
  try {
    for (const ord of orders) {
      const res = await fetch("/api/live/order", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          venue,
          side: ord.side,
          coinId: ord.coinId,
          amountUsd: ord.amountUsd,
          price: ord.price,
          maxOrderUsd: state.liveExchange.maxOrderUsd,
          confirmed: true,
        }),
        signal: AbortSignal.timeout(15_000),
      });
      const payload = await res.json();
      if (!res.ok) {
        throw new Error(payload?.error || `${info.label} order failed (HTTP ${res.status}).`);
      }

      const liveCoin = getActiveCoins().find(c => c.id === ord.coinId);
      const spark = Array.isArray(liveCoin?.sparkline) ? liveCoin.sparkline.slice(-24) : [];
      const rsi = computeRsi(spark, 14);
      const recordedOrder = {
        time: payload.time || new Date().toISOString(),
        side: payload.side || ord.side,
        symbol: payload.symbol || ord.symbol,
        amount: Number(payload.amount) || ord.amountUsd,
        price: Number(payload.price) || ord.price,
        live: true,
        orderId: payload.orderId || "",
        venue,
        venueLabel: payload.venueLabel || info.label,
        ...(spark.length >= 2 ? { trend: spark } : {}),
        ...(Number.isFinite(liveCoin?.change) ? { trendChange: liveCoin.change } : {}),
        market: {
          rsi: Number.isFinite(rsi) ? rsi : null,
          volume24h: Number.isFinite(liveCoin?.volume24h) ? liveCoin.volume24h : null,
          change24h: Number.isFinite(liveCoin?.change) ? liveCoin.change : null,
          high24h: Number.isFinite(liveCoin?.high24h) ? liveCoin.high24h : null,
          low24h: Number.isFinite(liveCoin?.low24h) ? liveCoin.low24h : null,
          coinbasePrice: Number.isFinite(liveCoin?.coinbasePrice) ? liveCoin.coinbasePrice : null,
          kucoinPrice: Number.isFinite(liveCoin?.kucoinPrice) ? liveCoin.kucoinPrice : null,
          source: `${info.label} Live API`,
        },
      };

      if (!state.liveExchange.account) {
        state.liveExchange.account = { venue, cash: 0, holdings: {}, orders: [] };
      }
      state.liveExchange.account = {
        ...state.liveExchange.account,
        orders: [recordedOrder, ...(state.liveExchange.account.orders || [])].slice(0, 50),
      };
      filledCount++;
    }

    state.liveExchange.dispatching = false;
    closeLiveOrderConfirmModal();
    $("amount").value = "";
    $("trade-message").textContent = `Live ${info.label} execution submitted (${filledCount} order${filledCount === 1 ? "" : "s"}). Syncing updated exchange balances…`;
    showToast(`Live order routed to ${info.label}.`);
    await syncLiveExchangeAccount({ silent: true });
    renderPaperDesk();
  } catch (err) {
    state.liveExchange.dispatching = false;
    errEl.textContent = filledCount > 0
      ? `Completed ${filledCount}/${orders.length} orders before error: ${err.message}`
      : (err.message || "Live order dispatch failed.");
    errEl.hidden = false;
    confirmBtn.disabled = false;
    confirmBtn.textContent = "Retry Live Order";
    if (filledCount > 0) await syncLiveExchangeAccount({ silent: true });
  }
}

function getCurrentReplayScenario() {
  return getReplayScenario(state.replay.scenarioId, state.coins, state.fetchedAt);
}

function getCurrentReplayFrame() {
  return getReplayFrame(getCurrentReplayScenario(), state.replay.stepIndex);
}

function getActiveFeedLabel() {
  if (isHistoricMode()) {
    const sc = getCurrentReplayScenario();
    return sc ? `Historic Replay (${sc.name})` : "Historic Replay";
  }
  if (state.feedSource === "coinbase") return "Coinbase API";
  if (state.feedSource === "kucoin") return "KuCoin API";
  const liveVenues = [];
  if (state.exchanges.coinbase?.status === "live") liveVenues.push("Coinbase");
  if (state.exchanges.kucoin?.status === "live") liveVenues.push("KuCoin");
  return liveVenues.length ? `Aggregated (${liveVenues.join(" + ")})` : "Live Spot Feed";
}

function buildResolvedLiveCoins() {
  const cgById = new Map(state.coins.map(c => [c.id, c]));
  const cbQuotes = state.exchanges.coinbase?.quotes || {};
  const kcQuotes = state.exchanges.kucoin?.quotes || {};
  const resolved = [];

  for (const meta of EXCHANGE_PAIRS) {
    const cg = cgById.get(meta.id);
    const cb = cbQuotes[meta.id];
    const kc = kcQuotes[meta.id];

    let primary = cg;
    let sourceLabel = "CoinGecko";
    if (state.feedSource === "coinbase") {
      if (cb) {
        primary = cb;
        sourceLabel = "Coinbase API";
      } else if (cg) {
        primary = cg;
        sourceLabel = "CoinGecko (Fallback)";
      } else if (kc) {
        primary = kc;
        sourceLabel = "KuCoin API (Fallback)";
      }
    } else if (state.feedSource === "kucoin") {
      if (kc) {
        primary = kc;
        sourceLabel = "KuCoin API";
      } else if (cg) {
        primary = cg;
        sourceLabel = "CoinGecko (Fallback)";
      } else if (cb) {
        primary = cb;
        sourceLabel = "Coinbase API (Fallback)";
      }
    } else {
      if (cg) {
        primary = cg;
        sourceLabel = (cb || kc) ? "Aggregated (CB/KC/CG)" : "CoinGecko";
      } else if (cb) {
        primary = cb;
        sourceLabel = "Coinbase API";
      } else if (kc) {
        primary = kc;
        sourceLabel = "KuCoin API";
      }
    }

    if (!primary || !Number.isFinite(primary.price) || primary.price <= 0) continue;

    const sparkline = Array.isArray(cg?.sparkline) && cg.sparkline.length >= 2
      ? [...cg.sparkline.slice(0, -1), primary.price]
      : [];
    const volume24h = Number.isFinite(primary.volume24h) && primary.volume24h > 0
      ? primary.volume24h
      : (cg?.volume24h ?? cb?.volume24h ?? kc?.volume24h ?? null);
    const high24h = Number.isFinite(primary.high24h) && primary.high24h > 0
      ? primary.high24h
      : (cg?.high24h ?? cb?.high24h ?? kc?.high24h ?? null);
    const low24h = Number.isFinite(primary.low24h) && primary.low24h > 0
      ? primary.low24h
      : (cg?.low24h ?? cb?.low24h ?? kc?.low24h ?? null);

    resolved.push({
      id: meta.id,
      name: meta.name,
      symbol: meta.symbol,
      price: primary.price,
      change: Number.isFinite(primary.change) ? primary.change : (cg?.change ?? cb?.change ?? kc?.change ?? null),
      volume24h,
      high24h,
      low24h,
      sparkline,
      source: sourceLabel,
      coinbasePrice: Number.isFinite(cb?.price) ? cb.price : null,
      kucoinPrice: Number.isFinite(kc?.price) ? kc.price : null,
    });
  }

  return resolved;
}

function getActiveCoins() {
  return isHistoricMode() ? (getCurrentReplayFrame()?.coins || []) : buildResolvedLiveCoins();
}

function getActiveAccount() {
  if (isHistoricMode()) return state.replay.account;
  if (isLiveExchangeMode()) return state.liveExchange.account;
  return state.account;
}

function getActiveSnapshots() {
  if (isHistoricMode()) return state.replay.snapshots;
  if (isLiveExchangeMode()) return state.liveExchange.snapshots;
  return state.snapshots;
}

function getActiveNowMs() {
  return isHistoricMode() ? (getCurrentReplayFrame()?.timestampMs || Date.now()) : Date.now();
}

function isDeskTradable() {
  if (isHistoricMode()) {
    return getActiveCoins().length > 0 && Boolean(state.replay.account);
  }
  const latestFetch = Math.max(state.fetchedAt || 0, state.exchanges.fetchedAt || 0);
  const hasLiveCoins = buildResolvedLiveCoins().length > 0;
  const freshPrices = hasLiveCoins && Date.now() - latestFetch < 90_000;
  if (isLiveExchangeMode()) {
    const info = getSelectedLiveVenueInfo();
    return freshPrices && Boolean(info.configured) && Boolean(state.liveExchange.account);
  }
  return freshPrices && Boolean(state.account);
}

function saveActiveAccount(next) {
  if (isHistoricMode()) {
    state.replay.account = next;
  } else if (isLiveExchangeMode()) {
    state.liveExchange.account = next;
  } else {
    savePaperAccount(next);
  }
}

function saveActiveSnapshots(next) {
  if (isHistoricMode()) {
    state.replay.snapshots = next;
  } else if (isLiveExchangeMode()) {
    saveLiveSnapshots(next);
  } else {
    saveSnapshots(next);
  }
}

function syncDeskAssetSelects() {
  const activeCoins = getActiveCoins();
  const coinSelect = $("coin");
  if (coinSelect && activeCoins.length) {
    const selected = coinSelect.value;
    coinSelect.replaceChildren(...activeCoins.map(coin => new Option(`${coin.name} (${coin.symbol})`, coin.id)));
    if (activeCoins.some(coin => coin.id === selected)) coinSelect.value = selected;
  }

  const alertCoinEl = $("alert-coin");
  if (alertCoinEl && activeCoins.length) {
    const prevAlertCoin = alertCoinEl.value;
    alertCoinEl.replaceChildren(...activeCoins.map(coin => new Option(`${coin.name} (${coin.symbol})`, coin.id)));
    if (activeCoins.some(coin => coin.id === prevAlertCoin)) alertCoinEl.value = prevAlertCoin;
  }
}

function stopReplayPlayback() {
  if (state.replay.timer) {
    clearInterval(state.replay.timer);
    state.replay.timer = null;
  }
  state.replay.playing = false;
}

function startReplayPlayback() {
  stopReplayPlayback();
  const scenario = getCurrentReplayScenario();
  if (!scenario || !scenario.frames.length) return;
  if (state.replay.stepIndex >= scenario.frames.length - 1) {
    state.replay.stepIndex = 0;
  }
  state.replay.playing = true;
  renderReplayControls();
  state.replay.timer = setInterval(() => {
    const sc = getCurrentReplayScenario();
    if (!sc || state.replay.stepIndex >= sc.frames.length - 1) {
      stopReplayPlayback();
      renderReplayControls();
      showToast(`Reached end of ${sc?.name || "historic replay"}.`);
      return;
    }
    setReplayStep(state.replay.stepIndex + 1, { evaluateAlerts: true });
  }, state.replay.speedMs);
}

function setReplayStep(nextIndex, { evaluateAlerts = true } = {}) {
  const scenario = getCurrentReplayScenario();
  if (!scenario || !scenario.frames.length) return;
  const clamped = Math.max(0, Math.min(scenario.frames.length - 1, Math.floor(nextIndex)));
  state.replay.stepIndex = clamped;
  const frame = getReplayFrame(scenario, clamped);

  if (evaluateAlerts && frame && state.alerts.length) {
    const { alerts: nextAlerts, triggered } = evaluatePriceAlerts(state.alerts, frame.coins, frame.timestampMs);
    if (triggered.length) {
      savePriceAlerts(nextAlerts);
      for (const alert of triggered) {
        showPriceAlertToast(alert);
      }
    }
  }

  renderPaperDesk();
}

function resetReplaySession(scenarioId = state.replay.scenarioId) {
  stopReplayPlayback();
  state.replay.scenarioId = scenarioId;
  state.replay.stepIndex = 0;
  state.replay.account = initialAccount();
  state.replay.snapshots = {};
  syncDeskAssetSelects();
  renderPaperDesk();
}

function setSimulationMode(mode) {
  const nextMode = mode === "historic" ? "historic" : (mode === "live_exchange" ? "live_exchange" : "live");
  if (state.simulationMode === nextMode) return;
  stopReplayPlayback();
  state.simulationMode = nextMode;
  saveDeskModePrefs();
  if (state.pnlRange.preset !== "custom") {
    applyPnlPreset(state.pnlRange.preset, { render: false });
  }
  syncDeskAssetSelects();
  renderPaperDesk();
  if (nextMode === "historic") {
    const sc = getCurrentReplayScenario();
    showToast(`Switched to Historic Replay (${sc.name}).`);
  } else if (nextMode === "live_exchange") {
    showToast("Switched to Live Exchange mode. Real orders require confirmation & safety cap checks.");
    fetchLiveExchangeStatus().then(() => {
      if (getSelectedLiveVenueInfo().configured) {
        syncLiveExchangeAccount({ silent: true });
      } else {
        renderPaperDesk();
      }
    });
  } else {
    showToast("Switched to Paper Trading (Live Market Feed).");
  }
}

function renderReplayControls() {
  const historic = isHistoricMode();
  const liveExchange = isLiveExchangeMode();
  document.querySelectorAll("[data-sim-mode]").forEach(btn => {
    const active = btn.dataset.simMode === state.simulationMode;
    btn.classList.toggle("active", active);
    btn.setAttribute("aria-pressed", String(active));
  });

  const desc = $("sim-mode-desc");
  if (desc) {
    if (liveExchange) {
      const info = getSelectedLiveVenueInfo();
      desc.textContent = `LIVE EXCHANGE MODE (${info.label}): Server-signed real orders with $${state.liveExchange.maxOrderUsd} per-order cap and mandatory confirmation.`;
    } else if (historic) {
      desc.textContent = "Replaying historical market bars in an isolated $100k sandbox. Step, scrub, or press Play to test strategies.";
    } else {
      desc.textContent = "Streaming real-time spot prices. Paper portfolio is saved locally in your browser.";
    }
  }

  renderLiveExchangeControls();

  const controls = $("replay-controls");
  if (!controls) return;
  controls.hidden = !historic;
  if (!historic) return;

  const scenarioSelect = $("replay-scenario");
  const liveTape = buildLiveTapeScenario(state.coins, state.fetchedAt);
  const allScenarios = liveTape ? [...HISTORIC_SCENARIOS, liveTape] : HISTORIC_SCENARIOS;
  if (scenarioSelect) {
    const currentKeys = [...scenarioSelect.options].map(o => o.value).join(",");
    const nextKeys = allScenarios.map(s => s.id).join(",");
    if (currentKeys !== nextKeys) {
      scenarioSelect.replaceChildren(...allScenarios.map(s => new Option(s.name, s.id)));
    }
    scenarioSelect.value = allScenarios.some(s => s.id === state.replay.scenarioId)
      ? state.replay.scenarioId
      : allScenarios[0].id;
  }

  const scenario = getCurrentReplayScenario();
  const frame = getCurrentReplayFrame();
  if (!scenario || !frame) return;

  const maxStep = Math.max(0, scenario.frames.length - 1);
  if ($("replay-scenario-sub")) $("replay-scenario-sub").textContent = scenario.subtitle;
  if ($("replay-date-label")) $("replay-date-label").textContent = frame.label;
  if ($("replay-step-label")) $("replay-step-label").textContent = frame.stepLabel;
  if ($("replay-start-date")) $("replay-start-date").textContent = scenario.frames[0].label;
  if ($("replay-end-date")) $("replay-end-date").textContent = scenario.frames[maxStep].label;

  const scrubber = $("replay-scrubber");
  if (scrubber) {
    scrubber.min = "0";
    scrubber.max = String(maxStep);
    scrubber.value = String(frame.index);
  }

  const playBtn = $("replay-play-btn");
  if (playBtn) playBtn.textContent = state.replay.playing ? "⏸ Pause" : "▶ Play";
  if ($("replay-prev-btn")) $("replay-prev-btn").disabled = frame.index <= 0;
  if ($("replay-next-btn")) $("replay-next-btn").disabled = frame.index >= maxStep;
}

/* ---------- Live Paper Desk Rendering ---------- */
function cell(row, text, className) {
  const td = document.createElement("td");
  td.textContent = text;
  if (className) td.className = className;
  row.append(td);
}

function renderPaperDesk() {
  renderReplayControls();

  const historic = isHistoricMode();
  const liveExchange = isLiveExchangeMode();
  const venueInfo = getSelectedLiveVenueInfo();
  const activeCoins = getActiveCoins();
  const activeAccount = getActiveAccount();
  const activeNowMs = getActiveNowMs();
  const tradable = isDeskTradable();
  const replayScenario = historic ? getCurrentReplayScenario() : null;
  const replayFrame = historic ? getCurrentReplayFrame() : null;

  const submitBtn = $("submit");
  submitBtn.disabled = !tradable;
  submitBtn.className = `btn ${liveExchange ? "btn-crimson" : "btn-gold"} btn-block`;
  if (liveExchange) {
    submitBtn.textContent = venueInfo.configured
      ? `Review Live Order (${venueInfo.label})`
      : `Configure ${venueInfo.label} Keys to Trade`;
  } else {
    submitBtn.textContent = historic ? "Place Replay Order" : "Place Paper Order";
  }
  $("coin").disabled = !activeCoins.length || (!tradable && !liveExchange);
  const rebalanceBtn = $("open-rebalance-btn");
  if (rebalanceBtn) rebalanceBtn.disabled = !tradable || !activeCoins.length;

  // Mode-aware labels so Paper vs Live Exchange is unmistakable
  if ($("portfolio-label")) $("portfolio-label").textContent = liveExchange ? `LIVE PORTFOLIO (${venueInfo.label.toUpperCase()})` : "PORTFOLIO VALUE";
  if ($("portfolio-sub")) $("portfolio-sub").textContent = liveExchange ? "Real exchange cash + spot holdings" : "Cash + current holdings";
  if ($("cash-label")) $("cash-label").textContent = liveExchange ? "LIVE EXCHANGE CASH" : (historic ? "REPLAY CASH" : "PAPER CASH");
  if ($("cash-sub")) $("cash-sub").textContent = liveExchange
    ? (venueInfo.configured ? `Synced from ${venueInfo.label}` : "Sync requires server API keys")
    : "Available to trade (USD)";
  if ($("holdings-col-header")) $("holdings-col-header").textContent = liveExchange ? "LIVE HOLDINGS" : "PAPER HOLDINGS";
  if ($("order-ticket-panel")) $("order-ticket-panel").classList.toggle("live-armed", liveExchange);
  if ($("ticket-eyebrow")) {
    $("ticket-eyebrow").textContent = liveExchange ? "LIVE EXCHANGE EXECUTION · REAL FUNDS" : "SIMULATED EXECUTION";
    $("ticket-eyebrow").classList.toggle("live-danger-eyebrow", liveExchange);
  }
  if ($("ticket-title")) $("ticket-title").textContent = liveExchange ? `Live Order Ticket (${venueInfo.label})` : (historic ? "Replay Order Ticket" : "Paper Order Ticket");
  if ($("ticket-footnote")) {
    $("ticket-footnote").textContent = liveExchange
      ? `Live Safety Cap: $${state.liveExchange.maxOrderUsd} max per order. Signed server-side via AI Studio Secrets with mandatory confirmation modal.`
      : "Paper balances & trades stay locally in your browser. No real funds or exchange accounts are touched.";
  }
  if ($("history-eyebrow")) $("history-eyebrow").textContent = liveExchange ? "LIVE EXECUTION LEDGER" : "SIMULATION LEDGER";
  if ($("history-title")) $("history-title").textContent = liveExchange ? `Recent Live Orders (${venueInfo.label})` : (historic ? "Recent Replay Orders" : "Recent Paper Orders");

  const refreshBtn = $("refresh");
  if (refreshBtn) {
    refreshBtn.disabled = historic || state.busy;
    refreshBtn.title = historic ? "Switch to Live Market to refresh real-time prices" : "";
  }
  const resetBtn = $("reset");
  if (resetBtn) {
    resetBtn.textContent = liveExchange
      ? "Sync Live Account"
      : (historic ? "Reset Replay ($100k)" : "Reset $100k Account");
    resetBtn.disabled = liveExchange && (!venueInfo.configured || state.liveExchange.syncing);
  }

  if (historic && replayFrame && replayScenario) {
    $("status").textContent = "REPLAY";
    $("status").className = "replay-badge-text";
    $("updated").textContent = `${replayFrame.label} · ${replayScenario.name}`;
    $("market-error").hidden = true;
  } else {
    const fresh = state.marketAvailable && Date.now() - Math.max(state.fetchedAt || 0, state.exchanges.fetchedAt || 0) < 90_000;
    $("status").textContent = liveExchange ? (venueInfo.configured && fresh ? "LIVE ARMED" : "LIVE LOCKED") : (fresh ? "LIVE" : "UNAVAILABLE");
    $("status").className = fresh && (!liveExchange || venueInfo.configured) ? "positive" : "negative";
    $("updated").textContent = state.fetchedAt ? `Updated ${new Date(state.fetchedAt).toLocaleTimeString()}` : "Waiting for live prices";
  }
  $("cash").textContent = activeAccount ? usdMoney(activeAccount.cash) : "—";

  const known = new Set(activeCoins.map(coin => coin.id));
  const missing = activeAccount && Object.entries(activeAccount.holdings).some(([id, units]) => units > 0 && !known.has(id));
  const livePortfolioValue = activeAccount && activeCoins.length && !missing
    ? activeAccount.cash + activeCoins.reduce((sum, coin) => sum + (activeAccount.holdings[coin.id] || 0) / 100_000_000 * coin.price, 0)
    : null;
  $("portfolio").textContent = livePortfolioValue !== null ? usdMoney(livePortfolioValue) : "—";

  if (livePortfolioValue !== null && activeAccount) {
    saveActiveSnapshots(recordPortfolioSnapshot(getActiveSnapshots(), livePortfolioValue, activeAccount.cash, activeNowMs));
  }
  renderPortfolioChart();
  renderPnlCalculator();
  renderCorrelationHeatmap();
  renderDcaSimulator();
  renderCloudSyncPanel();

  renderExchangeStatusBar();

  const tbody = $("market-list");
  tbody.replaceChildren();
  if (!activeCoins.length) {
    const row = tbody.insertRow();
    const td = row.insertCell();
    td.colSpan = 6;
    td.textContent = "No live prices available.";
  } else {
    for (const coin of activeCoins) {
      const row = tbody.insertRow();
      cell(row, `${coin.name} (${coin.symbol})`, "asset");
      cell(row, usdMoney(coin.price));
      const tdTrend = document.createElement("td");
      if (coin.change === null) {
        tdTrend.textContent = "—";
      } else {
        const up = coin.change >= 0;
        tdTrend.append(el("span", `trend-pill ${up ? "up" : "down"}`, `${up ? "▲" : "▼"} ${Math.abs(coin.change).toFixed(2)}%`));
      }
      row.append(tdTrend);

      const tdVenues = document.createElement("td");
      if (historic) {
        tdVenues.textContent = "Historic Bar";
      } else if (Number.isFinite(coin.coinbasePrice) || Number.isFinite(coin.kucoinPrice)) {
        const vWrap = el("div", "venue-quotes-cell");
        if (Number.isFinite(coin.coinbasePrice)) {
          const cbLine = el("span");
          cbLine.append(el("b", "", "CB"), document.createTextNode(usdMoney(coin.coinbasePrice)));
          vWrap.append(cbLine);
        }
        if (Number.isFinite(coin.kucoinPrice)) {
          const kcLine = el("span");
          kcLine.append(el("b", "", "KC"), document.createTextNode(usdMoney(coin.kucoinPrice)));
          vWrap.append(kcLine);
        }
        if (Number.isFinite(coin.coinbasePrice) && Number.isFinite(coin.kucoinPrice)) {
          const low = Math.min(coin.coinbasePrice, coin.kucoinPrice);
          const spreadPct = low > 0 ? ((Math.abs(coin.coinbasePrice - coin.kucoinPrice) / low) * 100) : 0;
          vWrap.append(el("span", "venue-spread", `Δ ${spreadPct.toFixed(2)}%`));
        }
        tdVenues.append(vWrap);
      } else {
        tdVenues.textContent = "—";
      }
      row.append(tdVenues);

      cell(row, activeAccount ? `${((activeAccount.holdings[coin.id] || 0) / 100_000_000).toFixed(8)} ${coin.symbol}` : "—");

      const tdAlert = document.createElement("td");
      const activeCount = state.alerts.filter(a => a.active && a.coinId === coin.id).length;
      const alertBtn = el(
        "button",
        `market-alert-btn${activeCount > 0 ? " has-alerts" : ""}`,
        activeCount > 0 ? `Alert (${activeCount})` : "+ Alert"
      );
      alertBtn.type = "button";
      alertBtn.setAttribute("aria-label", `Set price alert for ${coin.name}`);
      alertBtn.addEventListener("click", () => {
        if ($("alert-coin")) $("alert-coin").value = coin.id;
        applyAlertOffset(2);
        $("price-alerts-panel")?.scrollIntoView({ behavior: "smooth", block: "center" });
        $("alert-target")?.focus();
      });
      tdAlert.append(alertBtn);
      row.append(tdAlert);
    }
  }

  renderPriceAlerts();

  const orders = $("orders");
  orders.replaceChildren();
  if (!activeAccount || !activeAccount.orders.length) {
    const row = orders.insertRow();
    const td = row.insertCell();
    td.colSpan = 5;
    td.textContent = activeAccount
      ? (liveExchange
          ? `No live ${venueInfo.label} orders dispatched in this session yet.`
          : (historic ? "No replay orders yet. Place a simulated order and step forward to test your strategy." : "No paper orders yet. Place a simulated buy above."))
      : (liveExchange
          ? `Sync your ${venueInfo.label} account above (requires server API credentials in AI Studio Secrets).`
          : "Paper account unavailable.");
  } else {
    const coinBySymbol = new Map(activeCoins.map(c => [c.symbol.toUpperCase(), c]));
    for (const order of activeAccount.orders) {
      const row = orders.insertRow();
      row.className = "order-row-clickable";
      row.tabIndex = 0;
      row.setAttribute("role", "button");
      row.setAttribute("aria-label", `Inspect market conditions for ${order.side} ${order.symbol} ${usdMoney(order.amount)} order at ${usdMoney(order.price)}`);
      const openDetails = () => openOrderDetailModal(order);
      row.addEventListener("click", openDetails);
      row.addEventListener("keydown", event => {
        if (event.key === "Enter" || event.key === " ") {
          event.preventDefault();
          openDetails();
        }
      });

      cell(row, historic ? new Date(order.time).toLocaleDateString("en-US", { month: "short", day: "numeric", year: "numeric", timeZone: "UTC" }) : new Date(order.time).toLocaleString());
      cell(row, `${order.side} ${order.symbol}`, order.side === "BUY" ? "positive" : "negative");
      cell(row, usdMoney(order.amount));
      cell(row, usdMoney(order.price));

      const tdSpark = document.createElement("td");
      const liveCoin = coinBySymbol.get(String(order.symbol || "").toUpperCase());
      const points = Array.isArray(order.trend) && order.trend.length >= 2
        ? order.trend
        : (Array.isArray(liveCoin?.sparkline) && liveCoin.sparkline.length >= 2 ? liveCoin.sparkline : []);
      const changePct = Number.isFinite(order.trendChange)
        ? order.trendChange
        : (points.length >= 2 ? ((points[points.length - 1] - points[0]) / points[0]) * 100 : null);
      if (points.length >= 2) {
        const sparkWrap = createOrderSparkline(points, changePct, order.symbol, order.price);
        sparkWrap.append(el("span", "order-inspect-chip", "Details"));
        tdSpark.append(sparkWrap);
      } else {
        const fallbackWrap = el("div", "order-sparkline-cell");
        fallbackWrap.append(el("span", "", "—"), el("span", "order-inspect-chip", "Details"));
        tdSpark.append(fallbackWrap);
      }
      row.append(tdSpark);
    }
  }
}

function renderExchangeStatusBar() {
  const historic = isHistoricMode();
  document.querySelectorAll("[data-feed-source]").forEach(btn => {
    const active = btn.dataset.feedSource === state.feedSource;
    btn.classList.toggle("active", active);
    btn.setAttribute("aria-pressed", String(active));
    btn.disabled = historic;
  });

  const cbPill = $("venue-coinbase-status");
  if (cbPill) {
    const cb = state.exchanges.coinbase;
    const count = Object.keys(cb?.quotes || {}).length;
    if (historic) {
      cbPill.className = "venue-pill";
      cbPill.textContent = "Coinbase: Replay Paused";
    } else if (cb?.status === "live") {
      cbPill.className = "venue-pill live";
      cbPill.textContent = `Coinbase API: LIVE (${count})`;
    } else if (cb?.status === "error") {
      cbPill.className = "venue-pill error";
      cbPill.textContent = "Coinbase API: Offline";
    } else {
      cbPill.className = "venue-pill";
      cbPill.textContent = "Coinbase: Syncing";
    }
  }

  const kcPill = $("venue-kucoin-status");
  if (kcPill) {
    const kc = state.exchanges.kucoin;
    const count = Object.keys(kc?.quotes || {}).length;
    if (historic) {
      kcPill.className = "venue-pill";
      kcPill.textContent = "KuCoin: Replay Paused";
    } else if (kc?.status === "live") {
      kcPill.className = "venue-pill live";
      kcPill.textContent = `KuCoin API: LIVE (${count})`;
    } else if (kc?.status === "error") {
      kcPill.className = "venue-pill error";
      kcPill.textContent = "KuCoin API: Offline";
    } else {
      kcPill.className = "venue-pill";
      kcPill.textContent = "KuCoin: Syncing";
    }
  }
}

function formatCompactVolume(usdValue) {
  if (!Number.isFinite(usdValue) || usdValue <= 0) return "—";
  const rate = state.currency === "CAD" ? 1.38 : 1;
  const converted = usdValue * rate;
  const prefix = state.currency === "CAD" ? "CA$" : "$";
  if (converted >= 1_000_000_000) return `${prefix}${(converted / 1_000_000_000).toFixed(2)}B`;
  if (converted >= 1_000_000) return `${prefix}${(converted / 1_000_000).toFixed(2)}M`;
  if (converted >= 1_000) return `${prefix}${(converted / 1_000).toFixed(1)}K`;
  return `${prefix}${converted.toFixed(0)}`;
}

function createOrderModalChartSvg(points, changePct, fillPrice) {
  const ns = "http://www.w3.org/2000/svg";
  const width = 560;
  const height = 112;
  const padLeft = 10;
  const padRight = 10;
  const padTop = 14;
  const padBottom = 16;

  const min = Math.min(...points);
  const max = Math.max(...points);
  const span = max - min;
  const isUp = Number.isFinite(changePct) ? changePct >= 0 : points[points.length - 1] >= points[0];
  const strokeColor = isUp ? "#42D9D5" : "#FF5A6E";

  const coords = points.map((val, idx) => {
    const x = padLeft + (idx / (points.length - 1)) * (width - padLeft - padRight);
    const y = span > 0
      ? height - padBottom - ((val - min) / span) * (height - padTop - padBottom)
      : height / 2;
    return [Number(x.toFixed(1)), Number(y.toFixed(1))];
  });

  const svg = document.createElementNS(ns, "svg");
  svg.setAttribute("viewBox", `0 0 ${width} ${height}`);
  svg.setAttribute("role", "img");
  svg.setAttribute("aria-label", `Price chart leading into execution at ${usdMoney(fillPrice)}`);

  // Subtle horizontal dashed gridlines
  for (const frac of [0.2, 0.5, 0.8]) {
    const gy = padTop + frac * (height - padTop - padBottom);
    const line = document.createElementNS(ns, "line");
    line.setAttribute("x1", String(padLeft));
    line.setAttribute("x2", String(width - padRight));
    line.setAttribute("y1", gy.toFixed(1));
    line.setAttribute("y2", gy.toFixed(1));
    line.setAttribute("stroke", "rgba(66, 217, 213, 0.22)");
    line.setAttribute("stroke-dasharray", "4 4");
    line.setAttribute("stroke-width", "1");
    svg.appendChild(line);
  }

  const linePoints = coords.map(([x, y]) => `${x},${y}`).join(" ");
  const areaPoints = `${coords[0][0]},${height - padBottom} ${linePoints} ${coords[coords.length - 1][0]},${height - padBottom}`;

  const area = document.createElementNS(ns, "polygon");
  area.setAttribute("points", areaPoints);
  area.setAttribute("fill", strokeColor);
  area.setAttribute("fill-opacity", "0.14");
  svg.appendChild(area);

  const poly = document.createElementNS(ns, "polyline");
  poly.setAttribute("points", linePoints);
  poly.setAttribute("fill", "none");
  poly.setAttribute("stroke", strokeColor);
  poly.setAttribute("stroke-width", "2.4");
  poly.setAttribute("stroke-linecap", "round");
  poly.setAttribute("stroke-linejoin", "round");
  svg.appendChild(poly);

  const [lastX, lastY] = coords[coords.length - 1];
  const halo = document.createElementNS(ns, "circle");
  halo.setAttribute("cx", String(lastX));
  halo.setAttribute("cy", String(lastY));
  halo.setAttribute("r", "7");
  halo.setAttribute("fill", "rgba(237, 197, 106, 0.28)");
  svg.appendChild(halo);

  const dot = document.createElementNS(ns, "circle");
  dot.setAttribute("cx", String(lastX));
  dot.setAttribute("cy", String(lastY));
  dot.setAttribute("r", "4");
  dot.setAttribute("fill", "#FFDA7B");
  dot.setAttribute("stroke", "#020A0D");
  dot.setAttribute("stroke-width", "1.4");
  svg.appendChild(dot);

  return svg;
}

function openOrderDetailModal(order) {
  if (!order) return;
  state.selectedOrder = order;

  const activeCoins = getActiveCoins();
  const sym = String(order.symbol || "").toUpperCase();
  const liveCoin = activeCoins.find(c => c.symbol.toUpperCase() === sym);
  const snap = order.market || {};
  const points = Array.isArray(order.trend) && order.trend.length >= 2
    ? order.trend
    : (Array.isArray(liveCoin?.sparkline) && liveCoin.sparkline.length >= 2 ? liveCoin.sparkline : []);
  const rsi = Number.isFinite(snap.rsi) ? snap.rsi : computeRsi(points, 14);
  const rsiInfo = classifyRsi(rsi);
  const volume24h = Number.isFinite(snap.volume24h) && snap.volume24h > 0
    ? snap.volume24h
    : (Number.isFinite(liveCoin?.volume24h) && liveCoin.volume24h > 0 ? liveCoin.volume24h : null);
  const change24h = Number.isFinite(snap.change24h)
    ? snap.change24h
    : (Number.isFinite(order.trendChange) ? order.trendChange : null);
  const high24h = Number.isFinite(snap.high24h) && snap.high24h > 0
    ? snap.high24h
    : (points.length ? Math.max(...points) : null);
  const low24h = Number.isFinite(snap.low24h) && snap.low24h > 0
    ? snap.low24h
    : (points.length ? Math.min(...points) : null);
  const sourceLabel = snap.source || (isHistoricMode() ? "Historic Replay" : "Live Spot Feed");
  const quantity = order.price > 0 ? order.amount / order.price : 0;

  $("order-modal-title").textContent = `${order.side} ${sym} · ${formatCurrency(order.amount, state.currency)}`;
  $("order-modal-sub").textContent = `${new Date(order.time).toLocaleString()} · Source: ${sourceLabel}`;

  $("order-modal-price").textContent = formatCurrency(order.price, state.currency, order.price < 1 ? 6 : 2);
  const driftEl = $("order-modal-drift");
  if (liveCoin && Number.isFinite(liveCoin.price) && liveCoin.price > 0) {
    const driftPct = ((liveCoin.price - order.price) / order.price) * 100;
    driftEl.textContent = `Current: ${formatCurrency(liveCoin.price, state.currency, liveCoin.price < 1 ? 6 : 2)} (${driftPct >= 0 ? "+" : ""}${driftPct.toFixed(2)}%)`;
    driftEl.className = driftPct > 0.01 ? "positive" : driftPct < -0.01 ? "negative" : "";
  } else {
    driftEl.textContent = "Fill price locked at execution";
    driftEl.className = "";
  }

  $("order-modal-rsi").textContent = Number.isFinite(rsi) ? rsi.toFixed(1) : "—";
  const rsiBadge = $("order-modal-rsi-badge");
  rsiBadge.textContent = rsiInfo.label;
  rsiBadge.className = `trend-pill${rsiInfo.tone === "up" ? " up" : rsiInfo.tone === "down" ? " down" : ""}`;
  const marker = $("order-modal-rsi-marker");
  if (marker) {
    marker.style.left = `${Number.isFinite(rsi) ? Math.max(0, Math.min(100, rsi)) : 50}%`;
    marker.hidden = !Number.isFinite(rsi);
  }

  $("order-modal-volume").textContent = volume24h ? formatCompactVolume(volume24h) : "—";
  $("order-modal-volume-sub").textContent = Number.isFinite(snap.volume24h) && snap.volume24h > 0
    ? `24H market volume at fill (${state.currency})`
    : (volume24h ? `Current 24H market volume (${state.currency})` : "Volume unavailable for legacy order");

  const trendPill = $("order-modal-trend-pill");
  if (Number.isFinite(change24h)) {
    const up = change24h >= 0;
    trendPill.className = `trend-pill ${up ? "up" : "down"}`;
    trendPill.textContent = `${up ? "▲" : "▼"} ${Math.abs(change24h).toFixed(2)}% (24H)`;
  } else {
    trendPill.className = "trend-pill";
    trendPill.textContent = "No 24H delta";
  }

  const chartBox = $("order-modal-chart");
  chartBox.replaceChildren();
  if (points.length >= 2) {
    chartBox.append(createOrderModalChartSvg(points, change24h, order.price));
  } else {
    chartBox.append(el("small", "", "Price history sparkline was not recorded for this order."));
  }

  const grid = $("order-modal-grid");
  grid.replaceChildren();
  const rows = [
    ["Order Side & Asset", `${order.side} ${liveCoin?.name || sym} (${sym})`],
    ["Filled Quantity", `${quantity.toFixed(quantity < 1 ? 8 : 4)} ${sym}`],
    ["Order Notional", formatCurrency(order.amount, state.currency)],
    ["24H Range at Fill", (low24h && high24h)
      ? `${formatCurrency(low24h, state.currency, low24h < 1 ? 5 : 2)} – ${formatCurrency(high24h, state.currency, high24h < 1 ? 5 : 2)}`
      : "—"],
    ["Coinbase Spot at Fill", Number.isFinite(snap.coinbasePrice) ? usdMoney(snap.coinbasePrice) : (Number.isFinite(liveCoin?.coinbasePrice) ? `${usdMoney(liveCoin.coinbasePrice)} (live)` : "Not listed / N/A")],
    ["KuCoin Spot at Fill", Number.isFinite(snap.kucoinPrice) ? usdMoney(snap.kucoinPrice) : (Number.isFinite(liveCoin?.kucoinPrice) ? `${usdMoney(liveCoin.kucoinPrice)} (live)` : "N/A")],
    ["Execution Feed", sourceLabel],
    ["Settlement Type", order.live
      ? `Live Exchange Fill (${order.venueLabel || "Exchange"}${order.orderId ? ` · ID ${order.orderId}` : ""})`
      : "Simulated Paper Fill · 0% Fee"],
  ];
  for (const [label, val] of rows) {
    const box = el("div", "order-telemetry-cell");
    box.append(el("span", "", label), el("strong", "", val));
    grid.append(box);
  }

  const tradeBtn = $("order-modal-trade-btn");
  if (tradeBtn) {
    tradeBtn.textContent = `Trade ${sym} Again`;
    tradeBtn.disabled = !liveCoin;
  }

  $("order-detail-modal").hidden = false;
}

function closeOrderDetailModal() {
  $("order-detail-modal").hidden = true;
  state.selectedOrder = null;
}

function createOrderSparkline(points, changePct, symbol, fillPrice) {
  const ns = "http://www.w3.org/2000/svg";
  const width = 92;
  const height = 28;
  const padX = 4;
  const padY = 4;
  const min = Math.min(...points);
  const max = Math.max(...points);
  const span = max - min;

  const coords = points.map((val, idx) => {
    const x = padX + (idx / (points.length - 1)) * (width - padX * 2);
    const y = span > 0
      ? height - padY - ((val - min) / span) * (height - padY * 2)
      : height / 2;
    return [Number(x.toFixed(1)), Number(y.toFixed(1))];
  });

  const isUp = Number.isFinite(changePct)
    ? changePct >= 0
    : points[points.length - 1] >= points[0];
  const strokeColor = isUp ? "#42D9D5" : "#FF5A6E";

  const wrap = el("div", "order-sparkline-cell");
  const pctText = Number.isFinite(changePct)
    ? `${isUp ? "+" : ""}${changePct.toFixed(2)}%`
    : (isUp ? "Up" : "Down");
  const titleText = `${symbol} 24H trend at execution: ${pctText} (Fill ${usdMoney(fillPrice)})`;
  wrap.title = titleText;

  const svg = document.createElementNS(ns, "svg");
  svg.setAttribute("class", "order-sparkline-svg");
  svg.setAttribute("viewBox", `0 0 ${width} ${height}`);
  svg.setAttribute("width", String(width));
  svg.setAttribute("height", String(height));
  svg.setAttribute("role", "img");
  svg.setAttribute("aria-label", titleText);

  const linePoints = coords.map(([x, y]) => `${x},${y}`).join(" ");
  const areaPoints = `${coords[0][0]},${height - 2} ${linePoints} ${coords[coords.length - 1][0]},${height - 2}`;

  const area = document.createElementNS(ns, "polygon");
  area.setAttribute("points", areaPoints);
  area.setAttribute("fill", strokeColor);
  area.setAttribute("fill-opacity", "0.14");
  svg.appendChild(area);

  const poly = document.createElementNS(ns, "polyline");
  poly.setAttribute("points", linePoints);
  poly.setAttribute("fill", "none");
  poly.setAttribute("stroke", strokeColor);
  poly.setAttribute("stroke-width", "1.8");
  poly.setAttribute("stroke-linecap", "round");
  poly.setAttribute("stroke-linejoin", "round");
  svg.appendChild(poly);

  const [lastX, lastY] = coords[coords.length - 1];
  const dot = document.createElementNS(ns, "circle");
  dot.setAttribute("cx", String(lastX));
  dot.setAttribute("cy", String(lastY));
  dot.setAttribute("r", "2.8");
  dot.setAttribute("fill", "#FFDA7B");
  dot.setAttribute("stroke", "#020A0D");
  dot.setAttribute("stroke-width", "1.1");
  svg.appendChild(dot);

  wrap.append(svg);
  if (Number.isFinite(changePct)) {
    wrap.append(el("span", `order-sparkline-pct ${isUp ? "positive" : "negative"}`, `${isUp ? "▲" : "▼"} ${Math.abs(changePct).toFixed(2)}%`));
  }
  return wrap;
}

function formatTargetInputValue(value) {
  if (!Number.isFinite(value) || value <= 0) return "";
  const decimals = value < 1 ? 5 : value < 100 ? 3 : 2;
  return Number(value.toFixed(decimals)).toString();
}

function updateAlertSpotHint() {
  const hint = $("alert-current-price");
  const coinSelect = $("alert-coin");
  if (!hint || !coinSelect) return;
  const coin = getActiveCoins().find(c => c.id === coinSelect.value);
  hint.textContent = coin ? `Spot: ${usdMoney(coin.price)}` : "";
}

function applyAlertOffset(percentDelta) {
  const coinSelect = $("alert-coin");
  const dirSelect = $("alert-direction");
  const targetInput = $("alert-target");
  if (!coinSelect || !dirSelect || !targetInput) return;
  const coin = getActiveCoins().find(c => c.id === coinSelect.value);
  if (!coin || !Number.isFinite(coin.price) || coin.price <= 0) return;

  const target = coin.price * (1 + percentDelta / 100);
  dirSelect.value = percentDelta >= 0 ? "ABOVE" : "BELOW";
  targetInput.value = formatTargetInputValue(target);
  updateAlertSpotHint();
}

function setAlertFormMessage(text, isError = false) {
  const msg = $("alert-message");
  if (!msg) return;
  if (!text) {
    msg.hidden = true;
    msg.textContent = "";
    msg.classList.remove("is-error");
    return;
  }
  msg.textContent = text;
  msg.classList.toggle("is-error", isError);
  msg.hidden = false;
}

function renderPriceAlerts() {
  const activeCoins = getActiveCoins();
  const hasPrices = activeCoins.length > 0 && (isHistoricMode() || state.marketAvailable);
  const coinSelect = $("alert-coin");
  const targetInput = $("alert-target");
  const submitBtn = $("alert-submit");
  if (coinSelect) coinSelect.disabled = !hasPrices;
  if (targetInput) targetInput.disabled = !hasPrices;
  if (submitBtn) submitBtn.disabled = !hasPrices;
  updateAlertSpotHint();

  const activeCount = state.alerts.filter(a => a.active).length;
  const triggeredCount = state.alerts.length - activeCount;

  const badge = $("alerts-active-badge");
  if (badge) badge.textContent = `${activeCount} ACTIVE`;
  const jumpBtn = $("jump-alerts-btn");
  if (jumpBtn) jumpBtn.textContent = `Alerts (${activeCount})`;
  const clearBtn = $("clear-triggered-alerts-btn");
  if (clearBtn) clearBtn.hidden = triggeredCount === 0;

  const list = $("alerts-list");
  if (!list) return;
  list.replaceChildren();

  if (!state.alerts.length) {
    list.append(el("div", "alert-empty", "No price alerts set yet. Choose an asset and threshold above (or click + Alert in the live prices table)."));
    return;
  }

  const priceById = new Map(activeCoins.map(c => [c.id, c.price]));
  const ordered = [...state.alerts].sort((a, b) => {
    if (a.active !== b.active) return a.active ? -1 : 1;
    return Date.parse(b.triggeredAt || b.createdAt) - Date.parse(a.triggeredAt || a.createdAt);
  });

  for (const alert of ordered) {
    const row = el("div", `alert-row${alert.active ? "" : " triggered"}`);
    const main = el("div", "alert-row-main");
    main.append(el("span", `alert-status-pill ${alert.active ? "watching" : "triggered"}`, alert.active ? "WATCHING" : "TRIGGERED"));

    const sign = alert.direction === "ABOVE" ? "≥" : "≤";
    const condLabel = alert.direction === "ABOVE" ? "Rises Above" : "Drops Below";
    main.append(el("strong", "", `${alert.symbol} ${sign} ${usdMoney(alert.targetPrice)}`));

    const livePrice = priceById.get(alert.coinId);
    let subText = condLabel;
    if (alert.active && Number.isFinite(livePrice) && livePrice > 0) {
      const diffPct = ((alert.targetPrice - livePrice) / livePrice) * 100;
      subText = `${condLabel} · Now ${usdMoney(livePrice)} (${diffPct >= 0 ? "+" : ""}${diffPct.toFixed(2)}% to target)`;
    } else if (!alert.active && alert.triggeredAt) {
      const hitPrice = alert.triggeredPrice ? ` at ${usdMoney(alert.triggeredPrice)}` : "";
      subText = `Crossed${hitPrice} · ${new Date(alert.triggeredAt).toLocaleTimeString()}`;
    }
    main.append(el("span", "alert-row-sub", subText));

    const actions = el("div", "alert-row-actions");
    const tradeBtn = el("button", "btn btn-outline btn-xs", "Trade");
    tradeBtn.type = "button";
    tradeBtn.addEventListener("click", () => {
      if ($("coin")) $("coin").value = alert.coinId;
      if ($("side")) $("side").value = alert.direction === "BELOW" ? "BUY" : "SELL";
      $("trade-form")?.scrollIntoView({ behavior: "smooth", block: "center" });
      $("amount")?.focus();
    });
    actions.append(tradeBtn);

    if (!alert.active) {
      const rearmBtn = el("button", "btn btn-outline btn-xs", "Re-arm");
      rearmBtn.type = "button";
      rearmBtn.addEventListener("click", () => {
        try {
          savePriceAlerts(rearmPriceAlert(state.alerts, alert.id, getActiveCoins()));
          setAlertFormMessage(`Re-armed ${alert.symbol} ${sign} ${usdMoney(alert.targetPrice)} alert.`);
          renderPaperDesk();
        } catch (err) {
          setAlertFormMessage(err.message || "Could not re-arm alert.", true);
        }
      });
      actions.append(rearmBtn);
    }

    const delBtn = el("button", "qty-btn", "×");
    delBtn.type = "button";
    delBtn.setAttribute("aria-label", `Remove ${alert.symbol} price alert`);
    delBtn.addEventListener("click", () => {
      savePriceAlerts(removePriceAlert(state.alerts, alert.id));
      renderPaperDesk();
    });
    actions.append(delBtn);

    row.append(main, actions);
    list.append(row);
  }
}

async function fetchLiveMarkets() {
  // Primary: Node.js backend route (/api/markets); Fallback: public CoinGecko for static hosts (Cloudflare Pages / Netlify / GitHub Pages)
  try {
    const res = await fetch("/api/markets", { cache: "no-store", signal: AbortSignal.timeout(10_000) });
    if (res.ok) {
      const data = await res.json();
      if (Array.isArray(data.coins) && data.coins.length && Number.isFinite(data.fetchedAt)) {
        return data;
      }
    }
  } catch {
    // Fall through to public CoinGecko feed
  }

  const direct = await fetch(PUBLIC_COINGECKO_URL, {
    headers: { accept: "application/json" },
    signal: AbortSignal.timeout(12_000),
  });
  if (!direct.ok) throw new Error(`Live market provider returned HTTP ${direct.status}.`);
  const raw = await direct.json();
  if (!Array.isArray(raw)) throw new Error("Market provider returned invalid data.");
  const coins = raw
    .filter(c => typeof c.id === "string" && typeof c.name === "string" && typeof c.symbol === "string" && Number.isFinite(c.current_price) && c.current_price > 0)
    .map(c => {
      const rawSpark = Array.isArray(c.sparkline_in_7d?.price)
        ? c.sparkline_in_7d.price.filter(v => Number.isFinite(v) && v > 0).slice(-24)
        : [];
      if (rawSpark.length && rawSpark[rawSpark.length - 1] !== c.current_price) rawSpark.push(c.current_price);
      return {
        id: c.id,
        name: c.name,
        symbol: c.symbol.toUpperCase(),
        price: c.current_price,
        change: Number.isFinite(c.price_change_percentage_24h) ? c.price_change_percentage_24h : null,
        sparkline: rawSpark.slice(-24),
        ...(Number.isFinite(c.total_volume) && c.total_volume > 0 ? { volume24h: Math.round(c.total_volume) } : {}),
        ...(Number.isFinite(c.high_24h) && c.high_24h > 0 ? { high24h: c.high_24h } : {}),
        ...(Number.isFinite(c.low_24h) && c.low_24h > 0 ? { low24h: c.low_24h } : {}),
      };
    });
  if (!coins.length) throw new Error("Market provider returned no valid prices.");
  return { coins, fetchedAt: Date.now() };
}

async function fetchExchangeVenues() {
  // Primary: Node.js backend route (/api/exchanges) querying KuCoin + Coinbase server-side
  try {
    const res = await fetch("/api/exchanges", { cache: "no-store", signal: AbortSignal.timeout(10_000) });
    if (res.ok) {
      const data = await res.json();
      if (data && data.venues && Number.isFinite(data.fetchedAt)) {
        return data;
      }
    }
  } catch {
    // Fall through to direct browser calls for static deployments
  }

  const fetchDirectCoinbase = async () => {
    const supported = EXCHANGE_PAIRS.filter(p => Boolean(p.coinbasePair));
    const settled = await Promise.allSettled(
      supported.map(async asset => {
        const res = await fetch(PUBLIC_COINBASE_STATS(asset.coinbasePair), {
          headers: { accept: "application/json" },
          signal: AbortSignal.timeout(8_000),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const stats = await res.json();
        const price = Number(stats?.last);
        if (!Number.isFinite(price) || price <= 0) throw new Error("Invalid price");
        const open = Number(stats?.open);
        const baseVol = Number(stats?.volume);
        const high = Number(stats?.high);
        const low = Number(stats?.low);
        return [asset.id, {
          id: asset.id,
          name: asset.name,
          symbol: asset.symbol,
          pair: asset.coinbasePair,
          price,
          change: Number.isFinite(open) && open > 0 ? Math.round(((price - open) / open) * 10_000) / 100 : null,
          volume24h: Number.isFinite(baseVol) && baseVol > 0 ? Math.round(baseVol * price) : null,
          high24h: Number.isFinite(high) && high > 0 ? high : null,
          low24h: Number.isFinite(low) && low > 0 ? low : null,
        }];
      })
    );
    const quotes = {};
    for (const r of settled) {
      if (r.status === "fulfilled" && r.value) quotes[r.value[0]] = r.value[1];
    }
    if (!Object.keys(quotes).length) throw new Error("Coinbase API unavailable");
    return quotes;
  };

  const fetchDirectKuCoin = async () => {
    const res = await fetch(PUBLIC_KUCOIN_URL, {
      headers: { accept: "application/json" },
      signal: AbortSignal.timeout(8_000),
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const payload = await res.json();
    const tickers = payload?.data?.ticker;
    if (!Array.isArray(tickers)) throw new Error("Invalid KuCoin payload");
    const byPair = new Map(tickers.map(t => [t.symbol, t]));
    const quotes = {};
    for (const asset of EXCHANGE_PAIRS) {
      const t = byPair.get(asset.kucoinPair);
      const price = Number(t?.last);
      if (!Number.isFinite(price) || price <= 0) continue;
      const changeRate = Number(t.changeRate);
      const volValue = Number(t.volValue);
      quotes[asset.id] = {
        id: asset.id,
        name: asset.name,
        symbol: asset.symbol,
        pair: asset.kucoinPair,
        price,
        change: Number.isFinite(changeRate) ? Math.round(changeRate * 10_000) / 100 : null,
        volume24h: Number.isFinite(volValue) && volValue > 0 ? Math.round(volValue) : null,
        high24h: Number.isFinite(Number(t.high)) && Number(t.high) > 0 ? Number(t.high) : null,
        low24h: Number.isFinite(Number(t.low)) && Number(t.low) > 0 ? Number(t.low) : null,
      };
    }
    if (!Object.keys(quotes).length) throw new Error("KuCoin API unavailable");
    return quotes;
  };

  const [cbRes, kcRes] = await Promise.allSettled([fetchDirectCoinbase(), fetchDirectKuCoin()]);
  return {
    fetchedAt: Date.now(),
    venues: {
      coinbase: cbRes.status === "fulfilled"
        ? { status: "live", error: null, quotes: cbRes.value }
        : { status: "error", error: cbRes.reason?.message || "Coinbase unavailable", quotes: {} },
      kucoin: kcRes.status === "fulfilled"
        ? { status: "live", error: null, quotes: kcRes.value }
        : { status: "error", error: kcRes.reason?.message || "KuCoin unavailable", quotes: {} },
    },
  };
}

async function refreshMarkets() {
  if (state.busy) return;
  state.busy = true;
  $("refresh").disabled = true;
  try {
    const [cgResult, exResult] = await Promise.allSettled([
      fetchLiveMarkets(),
      fetchExchangeVenues(),
    ]);

    if (exResult.status === "fulfilled" && exResult.value?.venues) {
      state.exchanges = {
        kucoin: exResult.value.venues.kucoin || { status: "error", error: "Unavailable", quotes: {} },
        coinbase: exResult.value.venues.coinbase || { status: "error", error: "Unavailable", quotes: {} },
        fetchedAt: exResult.value.fetchedAt || Date.now(),
      };
    } else {
      state.exchanges = {
        kucoin: { status: "error", error: "KuCoin API unavailable", quotes: {} },
        coinbase: { status: "error", error: "Coinbase API unavailable", quotes: {} },
        fetchedAt: 0,
      };
    }

    if (cgResult.status === "fulfilled") {
      state.coins = cgResult.value.coins;
      state.fetchedAt = cgResult.value.fetchedAt;
    }

    const resolvedCoins = buildResolvedLiveCoins();
    const hasAnyLive = resolvedCoins.length > 0 && (
      cgResult.status === "fulfilled" ||
      state.exchanges.coinbase.status === "live" ||
      state.exchanges.kucoin.status === "live"
    );

    if (hasAnyLive) {
      state.marketAvailable = true;
      if (!state.fetchedAt) state.fetchedAt = state.exchanges.fetchedAt || Date.now();
      for (const coin of resolvedCoins) {
        state.pricesMap[coin.id] = coin.price;
      }
      if (!isHistoricMode()) {
        syncDeskAssetSelects();
        if (state.alerts.length) {
          const { alerts: nextAlerts, triggered } = evaluatePriceAlerts(state.alerts, resolvedCoins);
          if (triggered.length) {
            savePriceAlerts(nextAlerts);
            for (const alert of triggered) {
              showPriceAlertToast(alert);
            }
          }
        }
      }
      $("market-error").hidden = true;
    } else {
      throw new Error(cgResult.status === "rejected" ? (cgResult.reason?.message || "Live prices are unavailable.") : "Live prices are unavailable.");
    }
  } catch (error) {
    state.marketAvailable = false;
    if (!isHistoricMode()) {
      $("market-error").textContent = `${error.message || "Live prices are unavailable."} Paper orders are paused.`;
      $("market-error").hidden = false;
    }
  } finally {
    state.busy = false;
    $("refresh").disabled = false;
    renderTicker();
    renderPhonePreview();
    renderMinerGrid();
    renderPaperDesk();
    if (!$("checkout-modal")?.hidden && $("payment-rail")?.value === "crypto") {
      renderCryptoPaymentPanel();
    }
  }
}

/* ---------- Portfolio Rebalancer Modal ---------- */
function seedRebalanceTargets(preset = "current") {
  const activeAccount = getActiveAccount();
  const activeCoins = getActiveCoins();
  const plan = computeRebalancePlan(activeAccount, activeCoins, {});
  const next = {};
  if (preset === "cash") {
    for (const c of activeCoins) next[c.id] = 0;
  } else if (preset === "core") {
    for (const c of activeCoins) next[c.id] = 0;
    if (activeCoins.some(c => c.id === "bitcoin")) next.bitcoin = 60;
    if (activeCoins.some(c => c.id === "ethereum")) next.ethereum = 30;
    if (activeCoins.some(c => c.id === "solana")) next.solana = 10;
  } else if (preset === "equal") {
    const held = plan.allocations.filter(a => a.currentUsd >= 1).map(a => a.coin.id);
    const pool = held.length ? held : activeCoins.slice(0, 4).map(c => c.id);
    const share = pool.length ? Math.floor((100 / pool.length) * 10) / 10 : 0;
    for (const c of activeCoins) next[c.id] = pool.includes(c.id) ? share : 0;
  } else {
    for (const item of plan.allocations) {
      next[item.coin.id] = Math.round(item.currentPct * 10) / 10;
    }
  }
  state.rebalanceTargets = next;
}

function renderRebalanceModal() {
  const activeAccount = getActiveAccount();
  const activeCoins = getActiveCoins();
  if (!activeAccount || !activeCoins.length) return;
  const plan = computeRebalancePlan(activeAccount, activeCoins, state.rebalanceTargets);

  $("rebalance-total-val").textContent = usdMoney(plan.totalPortfolioUsd);
  const allocEl = $("rebalance-alloc-pct");
  allocEl.textContent = `${plan.totalTargetPct.toFixed(1)}%`;
  allocEl.className = plan.valid ? "positive" : "negative";

  const cashEl = $("rebalance-cash-pct");
  cashEl.textContent = `${Math.max(0, plan.targetCashPct).toFixed(1)}%`;
  cashEl.className = plan.targetCashPct < 0 ? "negative" : "";

  const errEl = $("rebalance-error");
  if (!plan.valid && plan.error) {
    errEl.textContent = plan.error;
    errEl.hidden = false;
  } else {
    errEl.hidden = true;
  }

  // Sort currently held assets first, then by catalog order
  const sortedAllocations = [...plan.allocations].sort((a, b) => {
    if ((a.currentUsd > 0) !== (b.currentUsd > 0)) return b.currentUsd - a.currentUsd;
    return b.currentUsd - a.currentUsd;
  });

  const rowsWrap = $("rebalance-rows");
  rowsWrap.replaceChildren();
  for (const item of sortedAllocations) {
    const row = el("div", "rebalance-row");

    const info = el("div", "rebalance-coin-info");
    info.append(
      el("strong", "", `${item.coin.name} (${item.coin.symbol})`),
      el("small", "", `Now: ${usdMoney(item.currentUsd)} (${item.currentPct.toFixed(1)}%)`)
    );

    const sliderWrap = el("div", "rebalance-slider-wrap");
    const slider = document.createElement("input");
    slider.type = "range";
    slider.min = "0";
    slider.max = "100";
    slider.step = "0.5";
    slider.value = String(item.targetPct);
    slider.setAttribute("aria-label", `Target percentage for ${item.coin.name}`);
    const targetValNote = el("small", "", `Target: ${usdMoney(item.targetUsd)}`);
    sliderWrap.append(slider, targetValNote);

    const pctWrap = el("div", "rebalance-pct-wrap");
    const numInput = document.createElement("input");
    numInput.type = "number";
    numInput.min = "0";
    numInput.max = "100";
    numInput.step = "0.5";
    numInput.value = String(item.targetPct);
    numInput.setAttribute("aria-label", `Target allocation percent input for ${item.coin.name}`);
    pctWrap.append(numInput, el("span", "", "%"));

    const updateTarget = rawVal => {
      const parsed = Number(rawVal);
      const clamped = Number.isFinite(parsed) ? Math.max(0, Math.min(100, Math.round(parsed * 10) / 10)) : 0;
      state.rebalanceTargets[item.coin.id] = clamped;
      slider.value = String(clamped);
      numInput.value = String(clamped);
      renderRebalanceSummaryAndOrders();
    };

    slider.addEventListener("input", event => updateTarget(event.target.value));
    numInput.addEventListener("input", event => updateTarget(event.target.value));

    row.append(info, sliderWrap, pctWrap);
    rowsWrap.append(row);
  }

  renderRebalanceSummaryAndOrders();
}

function renderRebalanceSummaryAndOrders() {
  const activeAccount = getActiveAccount();
  const activeCoins = getActiveCoins();
  if (!activeAccount || !activeCoins.length) return;
  const plan = computeRebalancePlan(activeAccount, activeCoins, state.rebalanceTargets);

  $("rebalance-total-val").textContent = usdMoney(plan.totalPortfolioUsd);
  const allocEl = $("rebalance-alloc-pct");
  allocEl.textContent = `${plan.totalTargetPct.toFixed(1)}%`;
  allocEl.className = plan.valid ? "positive" : "negative";

  const cashEl = $("rebalance-cash-pct");
  cashEl.textContent = `${Math.max(0, plan.targetCashPct).toFixed(1)}%`;
  cashEl.className = plan.targetCashPct < 0 ? "negative" : "";

  const errEl = $("rebalance-error");
  if (!plan.valid && plan.error) {
    errEl.textContent = plan.error;
    errEl.hidden = false;
  } else {
    errEl.hidden = true;
  }

  // Update per-row Target USD labels without losing input focus
  const targetNotes = $("rebalance-rows").querySelectorAll(".rebalance-slider-wrap small");
  const sortedAllocations = [...plan.allocations].sort((a, b) => {
    if ((a.currentUsd > 0) !== (b.currentUsd > 0)) return b.currentUsd - a.currentUsd;
    return b.currentUsd - a.currentUsd;
  });
  sortedAllocations.forEach((item, idx) => {
    if (targetNotes[idx]) targetNotes[idx].textContent = `Target: ${usdMoney(item.targetUsd)}`;
  });

  $("rebalance-order-count").textContent = `${plan.orders.length} ORDER${plan.orders.length === 1 ? "" : "S"}`;
  $("execute-rebalance-btn").disabled = !plan.valid || plan.orders.length === 0;

  const list = $("rebalance-orders-list");
  list.replaceChildren();
  if (!plan.valid) {
    list.append(el("p", "rebalance-empty", "Adjust allocations to 100% or less to generate suggested orders."));
    return;
  }
  if (!plan.orders.length) {
    list.append(el("p", "rebalance-empty", "Portfolio already matches your target allocation (within $1.00)."));
    return;
  }

  for (const ord of plan.orders) {
    const row = el("div", "rebalance-order-item");
    const meta = el("div", "rebalance-order-meta");
    meta.append(
      el("span", `trend-pill ${ord.side === "BUY" ? "up" : "down"}`, ord.side),
      el("strong", "", `${ord.symbol} · ${usdMoney(ord.amountUsd)}`),
      el("small", "", `~${ord.estQuantity.toFixed(6)} ${ord.symbol} (${ord.currentPct.toFixed(1)}% → ${ord.targetPct.toFixed(1)}%)`)
    );

    const loadBtn = el("button", "btn btn-outline btn-xs", "Load in Ticket");
    loadBtn.type = "button";
    loadBtn.addEventListener("click", () => {
      $("coin").value = ord.coinId;
      $("side").value = ord.side;
      $("amount").value = ord.amountUsd.toFixed(2);
      closeRebalanceModal();
      $("trade-form")?.scrollIntoView({ behavior: "smooth", block: "center" });
      showToast(`Loaded ${ord.side} ${usdMoney(ord.amountUsd)} of ${ord.symbol} into paper ticket.`);
    });

    row.append(meta, loadBtn);
    list.append(row);
  }
}

function openRebalanceModal() {
  if (!isDeskTradable() || !getActiveCoins().length) {
    showToast("Wait for prices before rebalancing.");
    return;
  }
  seedRebalanceTargets("current");
  renderRebalanceModal();
  $("rebalance-modal").hidden = false;
}

function closeRebalanceModal() {
  $("rebalance-modal").hidden = true;
}

function renderPortfolioChart() {
  if (!portfolioChartHandle) {
    portfolioChartHandle = mountPortfolioChart($("portfolio-chart-root"));
  }
  const activeAccount = getActiveAccount();
  const activeNowMs = getActiveNowMs();
  const series = buildPortfolioHistory(
    activeAccount,
    getActiveCoins(),
    getActiveSnapshots(),
    state.chartRangeDays,
    activeNowMs
  );
  const assetVolume = buildVolumeByAsset(
    activeAccount,
    state.chartRangeDays,
    activeNowMs
  );
  portfolioChartHandle.update({
    data: series,
    assetVolume,
    currency: state.currency,
    marketAvailable: isHistoricMode() ? true : state.marketAvailable,
    rangeDays: state.chartRangeDays,
    onRangeChange: days => {
      if (state.chartRangeDays === days) return;
      state.chartRangeDays = days;
      renderPortfolioChart();
    },
  });
}

function formatSignedMoney(usdValue) {
  const val = Number.isFinite(usdValue) ? usdValue : 0;
  const absFormatted = formatCurrency(Math.abs(val), state.currency);
  if (val > 0.004) return `+${absFormatted}`;
  if (val < -0.004) return `-${absFormatted}`;
  return formatCurrency(0, state.currency);
}

function applyPnlPreset(preset, { render = true } = {}) {
  const nowMs = getActiveNowMs();
  const endKey = toUtcDateKey(nowMs);
  state.pnlRange.preset = preset;

  if (preset === "all") {
    state.pnlRange.startDate = "";
    state.pnlRange.endDate = endKey;
  } else {
    const days = Number(preset) || 30;
    const startMs = nowMs - (days - 1) * 86_400_000;
    state.pnlRange.startDate = toUtcDateKey(startMs);
    state.pnlRange.endDate = endKey;
  }

  document.querySelectorAll("[data-pnl-preset]").forEach(btn => {
    btn.classList.toggle("active", btn.dataset.pnlPreset === preset);
  });
  if ($("pnl-start-date")) $("pnl-start-date").value = state.pnlRange.startDate;
  if ($("pnl-end-date")) $("pnl-end-date").value = state.pnlRange.endDate;

  if (render) renderPnlCalculator();
}

function applyVolatilityHeatmapInspectorData(day) {
  const inspectorEl = $("vol-heatmap-inspector");
  const tierEl = $("vol-heatmap-insp-tier");
  const dateEl = $("vol-heatmap-insp-date");
  const isoEl = $("vol-heatmap-insp-iso");
  const sigmaEl = $("vol-heatmap-insp-sigma");
  const retEl = $("vol-heatmap-insp-ret");
  const scoreEl = $("vol-heatmap-insp-score");
  const valEl = $("vol-heatmap-insp-val");

  if (inspectorEl) {
    inspectorEl.classList.remove("tone-flat", "tone-low", "tone-moderate", "tone-elevated", "tone-high");
    inspectorEl.classList.add(`tone-${day.tone || "flat"}`);
  }
  if (tierEl) {
    const pillTone = day.tone === "flat" ? "low" : day.tone;
    tierEl.className = `vol-tier-pill ${pillTone}`;
    tierEl.textContent = day.tier.toUpperCase();
  }
  if (dateEl) dateEl.textContent = day.fullDate || day.label;
  if (isoEl) {
    const tradeNote = day.tradesCount > 0
      ? ` · ${day.tradesCount} trade${day.tradesCount === 1 ? "" : "s"}`
      : "";
    isoEl.textContent = `${day.date}${tradeNote}`;
  }
  if (sigmaEl) sigmaEl.textContent = `${day.dailyStdDevPct.toFixed(2)}%/day`;
  if (retEl) {
    const sign = day.dailyReturnPct > 0 ? "+" : "";
    retEl.textContent = `${sign}${day.dailyReturnPct.toFixed(2)}%`;
    retEl.className = day.dailyReturnPct > 0 ? "positive" : day.dailyReturnPct < 0 ? "negative" : "";
  }
  if (scoreEl) scoreEl.textContent = `${day.score}/100`;
  if (valEl) valEl.textContent = formatCurrency(day.value, state.currency);
}

function updateVolatilityHeatmapInspector(day, { animate = true, forceCrossFade = false } = {}) {
  if (!day) return;
  const inspectorEl = $("vol-heatmap-inspector");
  const prevDate = state.lastVolHeatmapInspectedDate;
  const shouldCrossFade = Boolean(
    animate &&
    inspectorEl &&
    (forceCrossFade || (prevDate && prevDate !== day.date))
  );
  state.lastVolHeatmapInspectedDate = day.date;

  if (state.volHeatmapFadeTimer) {
    clearTimeout(state.volHeatmapFadeTimer);
    state.volHeatmapFadeTimer = null;
  }

  if (!shouldCrossFade) {
    inspectorEl?.classList.remove("is-fading");
    applyVolatilityHeatmapInspectorData(day);
    return;
  }

  inspectorEl.classList.add("is-fading");
  state.volHeatmapFadeTimer = setTimeout(() => {
    applyVolatilityHeatmapInspectorData(day);
    requestAnimationFrame(() => {
      inspectorEl.classList.remove("is-fading");
    });
    state.volHeatmapFadeTimer = null;
  }, 105);
}

function renderVolatilityHeatmap(series30d) {
  const grid = $("volatility-heatmap-grid");
  if (!grid) return;

  const heatmap = buildVolatilityHeatmap(series30d, 5);
  const peakEl = $("vol-heatmap-peak");
  const avgEl = $("vol-heatmap-avg");
  const highDaysEl = $("vol-heatmap-high-days");

  if (peakEl) {
    peakEl.textContent = heatmap.peakDay
      ? `${heatmap.peakDay.dailyStdDevPct.toFixed(2)}% (${heatmap.peakDay.label})`
      : "0.00%";
  }
  if (avgEl) avgEl.textContent = `${heatmap.avgStdDevPct.toFixed(2)}%`;
  if (highDaysEl) {
    highDaysEl.textContent = `${heatmap.highRiskDays}/${heatmap.days.length || 30}`;
    highDaysEl.className = heatmap.highRiskDays > 0 ? "negative" : "positive";
  }

  grid.replaceChildren();
  const pinnedDate = state.volHeatmapPinnedDate || null;
  const defaultDay = heatmap.days.find(d => d.date === pinnedDate)
    || (heatmap.peakDay && heatmap.peakDay.dailyStdDevPct > 0 ? heatmap.peakDay : heatmap.days[heatmap.days.length - 1]);

  for (let i = 0; i < heatmap.days.length; i++) {
    const day = heatmap.days[i];
    const isToday = i === heatmap.days.length - 1;
    const isPinned = Boolean(pinnedDate && day.date === pinnedDate);
    const cell = document.createElement("button");
    cell.type = "button";
    cell.className = `vol-heat-cell tone-${day.tone}${isToday ? " is-today" : ""}${isPinned ? " is-selected" : ""}`;
    cell.setAttribute("role", "listitem");
    cell.setAttribute("aria-pressed", String(isPinned));
    cell.setAttribute(
      "aria-label",
      `${day.fullDate}: Daily std dev ${day.dailyStdDevPct.toFixed(2)}%, ${day.tier} risk, score ${day.score} of 100`
    );
    cell.title = `${day.fullDate}\nDaily σ: ${day.dailyStdDevPct.toFixed(2)}% (${day.tier})\nDay Return: ${day.dailyReturnPct >= 0 ? "+" : ""}${day.dailyReturnPct.toFixed(2)}%\nRisk Score: ${day.score}/100`;

    const topRow = el("span", "vol-heat-top");
    topRow.append(el("span", "vol-heat-date", day.label));
    if (day.tradesCount > 0) {
      topRow.append(el("span", "vol-heat-trade-dot", ""));
    }

    const sigmaVal = el(
      "strong",
      "vol-heat-sigma",
      day.dailyStdDevPct >= 0.01 ? `${day.dailyStdDevPct.toFixed(2)}%` : "0.00%"
    );
    const subRow = el("span", "vol-heat-sub", isToday ? "TODAY" : day.weekday.toUpperCase());

    cell.append(topRow, sigmaVal, subRow);

    cell.addEventListener("mouseenter", () => updateVolatilityHeatmapInspector(day, { animate: true }));
    cell.addEventListener("focus", () => updateVolatilityHeatmapInspector(day, { animate: true }));
    cell.addEventListener("click", () => {
      const nextPinned = state.volHeatmapPinnedDate === day.date ? null : day.date;
      state.volHeatmapPinnedDate = nextPinned;
      for (const btn of grid.querySelectorAll(".vol-heat-cell")) {
        btn.classList.remove("is-selected", "is-clicking");
        btn.setAttribute("aria-pressed", "false");
      }
      if (nextPinned === day.date) {
        cell.classList.add("is-selected");
        cell.setAttribute("aria-pressed", "true");
      }
      // Restart smooth scaling pop animation on every click
      void cell.offsetWidth;
      cell.classList.add("is-clicking");
      cell.addEventListener("animationend", () => cell.classList.remove("is-clicking"), { once: true });

      const targetDay = nextPinned
        ? day
        : (heatmap.peakDay && heatmap.peakDay.dailyStdDevPct > 0 ? heatmap.peakDay : heatmap.days[heatmap.days.length - 1]);
      updateVolatilityHeatmapInspector(targetDay || day, { animate: true, forceCrossFade: true });
    });
    grid.append(cell);
  }

  if (defaultDay) {
    updateVolatilityHeatmapInspector(defaultDay, { animate: false });
  }
}

function renderPnlCalculator() {
  const panel = $("pnl-calculator-panel");
  if (!panel) return;

  const activeNowMs = getActiveNowMs();
  const todayKey = toUtcDateKey(activeNowMs);
  if (state.pnlRange.preset !== "custom") {
    // Keep preset window anchored to the current live or replay clock
    if (state.pnlRange.preset === "all") {
      state.pnlRange.startDate = "";
      state.pnlRange.endDate = todayKey;
    } else {
      const days = Number(state.pnlRange.preset) || 30;
      state.pnlRange.startDate = toUtcDateKey(activeNowMs - (days - 1) * 86_400_000);
      state.pnlRange.endDate = todayKey;
    }
    if ($("pnl-start-date")) $("pnl-start-date").value = state.pnlRange.startDate;
    if ($("pnl-end-date")) $("pnl-end-date").value = state.pnlRange.endDate;
  }

  const pnl = computeProfitLoss(getActiveAccount(), getActiveCoins(), {
    startDate: state.pnlRange.startDate,
    endDate: state.pnlRange.endDate,
    nowMs: activeNowMs,
  });

  const totalEl = $("pnl-total-value");
  totalEl.textContent = formatSignedMoney(pnl.totalPnlUsd);
  totalEl.className = pnl.totalPnlUsd >= 0 ? "positive" : "negative";

  const retBadge = $("pnl-return-badge");
  const isPos = pnl.totalPnlUsd >= 0;
  retBadge.className = `trend-pill ${isPos ? "up" : "down"}`;
  retBadge.textContent = `${isPos ? "▲" : "▼"} ${pnl.totalReturnPct >= 0 ? "+" : ""}${pnl.totalReturnPct.toFixed(2)}%`;

  const rangeLabel = pnl.startDate ? `${pnl.startDate} → ${pnl.endDate}` : `Up to ${pnl.endDate}`;
  $("pnl-range-summary").textContent = `${pnl.tradesInRange} order${pnl.tradesInRange === 1 ? "" : "s"} · ${rangeLabel}`;

  const realEl = $("pnl-realized-value");
  realEl.textContent = formatSignedMoney(pnl.realizedUsd);
  realEl.className = pnl.realizedUsd > 0 ? "positive" : pnl.realizedUsd < 0 ? "negative" : "";
  $("pnl-realized-sub").textContent = `${pnl.closedSellsInRange} closed sell${pnl.closedSellsInRange === 1 ? "" : "s"} in range`;

  const unrealEl = $("pnl-unrealized-value");
  unrealEl.textContent = formatSignedMoney(pnl.unrealizedUsd);
  unrealEl.className = pnl.unrealizedUsd > 0 ? "positive" : pnl.unrealizedUsd < 0 ? "negative" : "";
  const pctNote = pnl.totalCostBasisUsd > 0
    ? ` (${pnl.unrealizedPct >= 0 ? "+" : ""}${pnl.unrealizedPct.toFixed(2)}%)`
    : "";
  $("pnl-unrealized-sub").textContent = `Cost basis: ${formatCurrency(pnl.totalCostBasisUsd, state.currency)}${pctNote}`;

  const absReal = Math.abs(pnl.realizedUsd);
  const absUnreal = Math.abs(pnl.unrealizedUsd);
  const absSum = absReal + absUnreal;
  const realShare = absSum > 0 ? Math.round((absReal / absSum) * 100) : 50;
  const unrealShare = absSum > 0 ? 100 - realShare : 50;
  $("pnl-bar-realized").style.width = `${realShare}%`;
  $("pnl-bar-unrealized").style.width = `${unrealShare}%`;
  $("pnl-bar-realized-lbl").textContent = `Realized ${absSum > 0 ? `${realShare}%` : "0%"}`;
  $("pnl-bar-unrealized-lbl").textContent = `Unrealized ${absSum > 0 ? `${unrealShare}%` : "0%"}`;

  $("pnl-winrate-tag").textContent = pnl.winRatePct !== null
    ? `WIN RATE ${pnl.winRatePct.toFixed(0)}%`
    : "WIN RATE —";

  // Update Portfolio Volatility Score (standard deviation of daily returns over 30D or active preset window)
  const volWindowDays = state.pnlRange.preset === "7" ? 7 : state.pnlRange.preset === "90" ? 90 : 30;
  const volSeries = buildPortfolioHistory(
    getActiveAccount(),
    getActiveCoins(),
    getActiveSnapshots(),
    volWindowDays,
    activeNowMs
  );
  const vol = computeVolatilityScore(volSeries);
  const volCardEl = $("pnl-volatility-card");
  const volLabelEl = $("pnl-vol-label");
  const volTierEl = $("pnl-vol-tier");
  const volScoreEl = $("pnl-vol-score");
  const volDetailEl = $("pnl-vol-detail");
  const volMeterEl = $("pnl-vol-meter");
  const volSig = `${volWindowDays}:${vol.score}:${vol.dailyStdDevPct}`;
  const volChanged = state.lastPnlVolSig !== undefined && state.lastPnlVolSig !== volSig;
  state.lastPnlVolSig = volSig;

  if (volLabelEl) volLabelEl.textContent = `VOLATILITY SCORE (${volWindowDays}D σ)`;
  if (volTierEl) {
    volTierEl.className = `vol-tier-pill ${vol.tone}`;
    volTierEl.textContent = vol.label.toUpperCase();
  }
  if (volScoreEl) {
    volScoreEl.replaceChildren(
      document.createTextNode(String(vol.score)),
      el("small", "", "/100")
    );
  }
  if (volDetailEl) {
    volDetailEl.textContent = `σ ${vol.dailyStdDevPct.toFixed(2)}%/day · ${vol.annualizedPct.toFixed(1)}% ann.`;
  }
  if (volCardEl) {
    volCardEl.className = `pnl-volatility-card vol-${vol.tone}`;
  }
  if (volMeterEl) {
    volMeterEl.className = `vol-meter-fill ${vol.tone}`;
    volMeterEl.style.width = `${Math.max(vol.score, vol.score > 0 ? 6 : 0)}%`;
  }
  if (volChanged && (volCardEl || volMeterEl)) {
    if (state.pnlVolPulseTimer) clearTimeout(state.pnlVolPulseTimer);
    requestAnimationFrame(() => {
      volCardEl?.classList.add("vol-updating");
      volMeterEl?.classList.add("vol-updating");
      state.pnlVolPulseTimer = setTimeout(() => {
        volCardEl?.classList.remove("vol-updating");
        volMeterEl?.classList.remove("vol-updating");
      }, 680);
    });
  }

  // Evaluate automated Volatility Score threshold alert & sync alert UI controls
  const volEval = evaluateVolatilityAlert(state.volatilityAlert, vol, activeNowMs);
  if (
    volEval.config.armed !== state.volatilityAlert.armed ||
    volEval.config.lastTriggeredAt !== state.volatilityAlert.lastTriggeredAt
  ) {
    saveVolatilityAlertConfig(volEval.config);
  }
  const volAlertCfg = state.volatilityAlert;
  const volMarkEl = $("pnl-vol-threshold-mark");
  const volToggleEl = $("vol-alert-toggle");
  const volThreshEl = $("vol-alert-threshold");
  const volStatusEl = $("vol-alert-status");
  if (volMarkEl) {
    volMarkEl.style.left = `${volAlertCfg.threshold}%`;
    volMarkEl.hidden = !volAlertCfg.enabled;
  }
  if (volToggleEl) volToggleEl.checked = volAlertCfg.enabled;
  if (volThreshEl && document.activeElement !== volThreshEl) {
    volThreshEl.value = String(volAlertCfg.threshold);
    volThreshEl.disabled = !volAlertCfg.enabled;
  }
  if (volStatusEl) {
    const isBreached = volAlertCfg.enabled && vol.score > volAlertCfg.threshold;
    const statusTone = !volAlertCfg.enabled ? "off" : isBreached ? "breached" : "armed";
    volStatusEl.className = `vol-alert-status ${statusTone}`;
    volStatusEl.textContent = !volAlertCfg.enabled ? "MUTED" : isBreached ? "BREACHED" : "ARMED";
  }
  if (volEval.triggered && volEval.event) {
    showVolatilityAlertToast(volEval.event, volWindowDays);
  }

  // Update Risk-Adjusted Return (Total Net P&L relative to current Volatility Score)
  const adj = computeAdjustedReturn(pnl.totalPnlUsd, pnl.totalReturnPct, vol);
  const adjCardEl = $("pnl-adjusted-return-card");
  const adjTierEl = $("pnl-adj-tier");
  const adjValEl = $("pnl-adj-value");
  const adjRatioEl = $("pnl-adj-ratio");
  const adjSubEl = $("pnl-adj-sub");
  if (adjCardEl) {
    adjCardEl.className = `pnl-adjusted-card adj-${adj.tone}`;
  }
  if (adjTierEl) {
    adjTierEl.className = `adj-tier-pill ${adj.tone}`;
    adjTierEl.textContent = adj.label.toUpperCase();
  }
  if (adjValEl) {
    if (adj.available) {
      adjValEl.className = adj.pnlPerVolPointUsd > 0 ? "positive" : adj.pnlPerVolPointUsd < 0 ? "negative" : "";
      adjValEl.replaceChildren(
        document.createTextNode(formatSignedMoney(adj.pnlPerVolPointUsd)),
        el("small", "", " / vol pt")
      );
    } else {
      adjValEl.className = "";
      adjValEl.textContent = "—";
    }
  }
  if (adjRatioEl) {
    if (adj.available) {
      const sign = adj.returnToVolRatio > 0 ? "+" : "";
      adjRatioEl.className = `pnl-adj-ratio ${adj.returnToVolRatio > 0 ? "positive" : adj.returnToVolRatio < 0 ? "negative" : ""}`;
      adjRatioEl.textContent = `Ret/σ ${sign}${adj.returnToVolRatio.toFixed(2)}×`;
    } else {
      adjRatioEl.className = "pnl-adj-ratio";
      adjRatioEl.textContent = "Ret/σ —";
    }
  }
  if (adjSubEl) {
    adjSubEl.textContent = adj.available
      ? `${formatSignedMoney(pnl.totalPnlUsd)} net P&L ÷ ${vol.score} vol score (${volWindowDays}D)`
      : `Requires >0 volatility score (${volWindowDays}D daily return variance)`;
  }

  // Update 30-Day Volatility Heatmap visual inside the portfolio analytics grid
  const heatmapSeries = volWindowDays === 30
    ? volSeries
    : buildPortfolioHistory(
        getActiveAccount(),
        getActiveCoins(),
        getActiveSnapshots(),
        30,
        activeNowMs
      );
  renderVolatilityHeatmap(heatmapSeries);

  const list = $("pnl-breakdown-list");
  list.replaceChildren();
  if (!pnl.breakdown.length) {
    list.append(el("div", "pnl-empty", "No open positions or closed trades in this date range yet."));
    return;
  }

  for (const item of pnl.breakdown) {
    const row = el("div", "pnl-asset-row");
    const left = el("div", "pnl-asset-left");
    left.append(
      el("strong", "", item.symbol),
      el("small", "", item.openQty > 0 ? `Open: ${item.openQty.toFixed(5)} @ ${usdMoney(item.avgEntryPrice)}` : "Closed position")
    );

    const right = el("div", "pnl-asset-right");
    const netClass = item.totalPnlUsd > 0 ? "positive" : item.totalPnlUsd < 0 ? "negative" : "";
    right.append(
      el("strong", netClass, `Net ${formatSignedMoney(item.totalPnlUsd)}`),
      el("small", "", `R: ${formatSignedMoney(item.realizedUsd)} · U: ${formatSignedMoney(item.unrealizedUsd)}`)
    );
    row.append(left, right);
    list.append(row);
  }
}

/* ---------- Strategy Rules, Correlation Heatmap, DCA Simulator, Export & Cloud Sync ---------- */
function loadStrategyRules() {
  try {
    const raw = JSON.parse(localStorage.getItem(STRATEGY_RULES_STORAGE_KEY) || "[]");
    state.strategyRules = Array.isArray(raw) ? raw.slice(0, 12) : [];
  } catch {
    state.strategyRules = [];
  }
}

function saveStrategyRules(rules) {
  state.strategyRules = (Array.isArray(rules) ? rules : []).slice(0, 12);
  try {
    localStorage.setItem(STRATEGY_RULES_STORAGE_KEY, JSON.stringify(state.strategyRules));
  } catch {
    // ignore storage quota errors
  }
}

function downloadTextFile(filename, content, mimeType = "text/plain;charset=utf-8") {
  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.append(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1_000);
}

function gatherActiveAnalyticsContext() {
  const activeAccount = getActiveAccount();
  const activeCoins = getActiveCoins();
  const activeNowMs = getActiveNowMs();
  const series = buildPortfolioHistory(activeAccount, activeCoins, getActiveSnapshots(), state.chartRangeDays, activeNowMs);
  const pnl = computeProfitLoss(activeAccount, activeCoins, {
    startDate: state.pnlRange.startDate,
    endDate: state.pnlRange.endDate,
    nowMs: activeNowMs,
  });
  const volatility = computeVolatilityScore(series);
  const drawdown = computeDrawdownAndRatios(series);
  const modeLabel = isHistoricMode() ? "Historic Replay" : isLiveExchangeMode() ? "Live Exchange" : "Live Paper";
  return { activeAccount, activeCoins, activeNowMs, series, pnl, volatility, drawdown, modeLabel };
}

function exportTradeLedgerCsv() {
  const { activeAccount, activeNowMs, pnl, volatility, drawdown } = gatherActiveAnalyticsContext();
  const csv = buildTradeLedgerCsv(activeAccount, pnl, volatility, drawdown);
  const dateKey = toUtcDateKey(activeNowMs);
  downloadTextFile(`lg-digital-trade-ledger-${dateKey}.csv`, csv, "text/csv;charset=utf-8");
  showToast(`Exported CSV trade ledger (${activeAccount?.orders?.length || 0} orders).`);
}

function exportPerformanceReport() {
  const { activeAccount, activeNowMs, pnl, volatility, drawdown, modeLabel } = gatherActiveAnalyticsContext();
  const report = buildPerformanceReportText(activeAccount, pnl, volatility, drawdown, {
    modeLabel,
    generatedAt: new Date(activeNowMs).toISOString(),
  });
  const dateKey = toUtcDateKey(activeNowMs);
  downloadTextFile(`lg-digital-pnl-report-${dateKey}.txt`, report, "text/plain;charset=utf-8");
  navigator.clipboard?.writeText(report).catch(() => {});
  showToast("Downloaded P&L & Risk Report (.txt) and copied summary to clipboard.");
}

function renderCorrelationHeatmap() {
  const grid = $("correlation-matrix-grid");
  if (!grid) return;
  const coins = getActiveCoins();
  const result = computeCorrelationMatrix(coins);
  const divEl = $("corr-div-score");
  const avgEl = $("corr-avg-val");
  const highEl = $("corr-high-pair");
  const lowEl = $("corr-low-pair");
  const inspector = $("corr-pair-inspector");

  if (divEl) {
    divEl.textContent = `${result.diversificationScore}/100`;
    divEl.className = result.diversificationScore >= 45 ? "positive" : result.diversificationScore < 20 ? "negative" : "";
  }
  if (avgEl) avgEl.textContent = result.avgPairwiseCorrelation.toFixed(2);
  if (highEl) {
    highEl.textContent = result.highestPair
      ? `${result.highestPair.a}/${result.highestPair.b} (${result.highestPair.r.toFixed(2)})`
      : "—";
  }
  if (lowEl) {
    lowEl.textContent = result.lowestPair
      ? `${result.lowestPair.a}/${result.lowestPair.b} (${result.lowestPair.r.toFixed(2)})`
      : "—";
  }

  grid.replaceChildren();
  if (result.symbols.length < 2) {
    grid.append(el("p", "pnl-empty", "Waiting for at least 2 live assets to compute the Pearson correlation matrix."));
    return;
  }

  const table = document.createElement("table");
  table.className = "corr-table";
  const thead = document.createElement("thead");
  const headRow = document.createElement("tr");
  headRow.append(el("th", "", ""));
  for (const sym of result.symbols) {
    headRow.append(el("th", "", sym));
  }
  thead.append(headRow);
  table.append(thead);

  const tbody = document.createElement("tbody");
  for (let i = 0; i < result.symbols.length; i++) {
    const tr = document.createElement("tr");
    tr.append(el("th", "", result.symbols[i]));
    for (let j = 0; j < result.symbols.length; j++) {
      const td = document.createElement("td");
      const r = result.matrix[i][j];
      const btn = document.createElement("button");
      btn.type = "button";
      const tone = i === j
        ? "diag"
        : r >= 0.7 ? "high-pos"
        : r >= 0.3 ? "mod-pos"
        : r <= -0.5 ? "high-neg"
        : r <= -0.15 ? "mod-neg"
        : "neutral";
      btn.className = `corr-cell-btn ${tone}`;
      btn.textContent = i === j ? "1.00" : `${r >= 0 ? "+" : ""}${r.toFixed(2)}`;
      btn.setAttribute("aria-label", `${result.symbols[i]} vs ${result.symbols[j]} correlation ${r.toFixed(2)}`);

      const inspectPair = () => {
        if (!inspector) return;
        const symA = result.symbols[i];
        const symB = result.symbols[j];
        const label = i === j
          ? "Self-correlation baseline"
          : r >= 0.7 ? "High positive lockstep — concentrated risk"
          : r >= 0.3 ? "Moderate positive co-movement"
          : r <= -0.3 ? "Inverse hedge relationship"
          : "Low correlation — strong diversification benefit";
        inspector.replaceChildren();
        inspector.append(
          el("strong", "", `${symA} × ${symB}: ${r >= 0 ? "+" : ""}${r.toFixed(2)}`),
          document.createTextNode(` · ${label}`)
        );
      };
      btn.addEventListener("mouseenter", inspectPair);
      btn.addEventListener("click", inspectPair);
      td.append(btn);
      tr.append(td);
    }
    tbody.append(tr);
  }
  table.append(tbody);
  grid.append(table);
}

function renderDcaSimulator() {
  const select = $("dca-coin");
  if (!select) return;
  const coins = getActiveCoins();
  if (coins.length) {
    const existingIds = Array.from(select.options).map(o => o.value).join(",");
    const nextIds = coins.map(c => c.id).join(",");
    if (existingIds !== nextIds) {
      select.replaceChildren();
      for (const coin of coins) {
        const opt = document.createElement("option");
        opt.value = coin.id;
        opt.textContent = `${coin.name} (${coin.symbol})`;
        select.append(opt);
      }
    }
    if (!coins.some(c => c.id === state.dcaSim.coinId)) {
      state.dcaSim.coinId = coins[0].id;
    }
    select.value = state.dcaSim.coinId;
  }

  const activeCoin = coins.find(c => c.id === state.dcaSim.coinId) || {
    id: "bitcoin",
    symbol: "BTC",
    price: state.pricesMap.bitcoin || 95_000,
    change: 2.4,
  };

  const sim = simulateDcaAndTrailingStop(activeCoin, {
    symbol: activeCoin.symbol,
    dcaAmountUsd: state.dcaSim.amountUsd,
    cadenceDays: state.dcaSim.cadenceDays,
    trailingStopPct: state.dcaSim.trailingStopPct,
    takeProfitPct: state.dcaSim.takeProfitPct,
    horizonDays: 60,
  });

  if ($("dca-invested-val")) $("dca-invested-val").textContent = formatCurrency(sim.totalInvestedUsd, state.currency);
  if ($("dca-strategy-val")) $("dca-strategy-val").textContent = formatCurrency(sim.strategyFinalUsd, state.currency);
  if ($("dca-bench-val")) $("dca-bench-val").textContent = formatCurrency(sim.buyAndHoldFinalUsd, state.currency);

  const stratRoiEl = $("dca-strategy-roi");
  if (stratRoiEl) {
    stratRoiEl.textContent = `${sim.strategyRoiPct >= 0 ? "+" : ""}${sim.strategyRoiPct.toFixed(2)}% ROI · Max DD ${sim.maxDrawdownPct.toFixed(1)}%`;
    stratRoiEl.className = sim.strategyRoiPct >= 0 ? "positive" : "negative";
  }
  const benchRoiEl = $("dca-bench-roi");
  if (benchRoiEl) {
    benchRoiEl.textContent = `${sim.buyAndHoldRoiPct >= 0 ? "+" : ""}${sim.buyAndHoldRoiPct.toFixed(2)}% ROI`;
    benchRoiEl.className = sim.buyAndHoldRoiPct >= 0 ? "positive" : "negative";
  }
  const alphaEl = $("dca-alpha-pill");
  if (alphaEl) {
    const up = sim.alphaPct >= 0;
    alphaEl.className = `trend-pill ${up ? "up" : "down"}`;
    alphaEl.textContent = `Alpha ${up ? "+" : ""}${sim.alphaPct.toFixed(2)}%`;
  }
  if ($("dca-triggers-meta")) {
    $("dca-triggers-meta").textContent = `${sim.dcaBuysExecuted} DCA buys · ${sim.trailingStopTriggers} trail stops · ${sim.takeProfitTriggers} TP`;
  }

  const rulesList = $("dca-saved-rules-list");
  if (rulesList) {
    rulesList.replaceChildren();
    for (const rule of state.strategyRules) {
      const chip = el("div", "dca-rule-chip");
      chip.append(
        el("span", "", `${rule.symbol} $${rule.dcaAmountUsd}/${rule.cadenceDays}d · TS ${rule.trailingStopPct}% · TP ${rule.takeProfitPct}%`)
      );
      const applyBtn = el("button", "", "Load");
      applyBtn.type = "button";
      applyBtn.addEventListener("click", () => {
        state.dcaSim = {
          coinId: rule.coinId || state.dcaSim.coinId,
          amountUsd: rule.dcaAmountUsd,
          cadenceDays: rule.cadenceDays,
          trailingStopPct: rule.trailingStopPct,
          takeProfitPct: rule.takeProfitPct,
        };
        if ($("dca-amount")) $("dca-amount").value = String(rule.dcaAmountUsd);
        if ($("dca-cadence")) $("dca-cadence").value = String(rule.cadenceDays);
        if ($("dca-trail-pct")) $("dca-trail-pct").value = String(rule.trailingStopPct);
        if ($("dca-tp-pct")) $("dca-tp-pct").value = String(rule.takeProfitPct);
        renderDcaSimulator();
      });
      const delBtn = el("button", "del", "×");
      delBtn.type = "button";
      delBtn.setAttribute("aria-label", `Remove saved rule for ${rule.symbol}`);
      delBtn.addEventListener("click", () => {
        saveStrategyRules(state.strategyRules.filter(r => r.id !== rule.id));
        renderDcaSimulator();
        renderCloudSyncPanel();
      });
      chip.append(applyBtn, delBtn);
      rulesList.append(chip);
    }
  }
}

function buildCloudSyncBundle() {
  const account = state.account || initialAccount();
  return {
    schemaVersion: 1,
    sourceDevice: "web",
    firebaseProjectId: FIREBASE_PROJECT_ID,
    firestoreDatabaseId: FIREBASE_DB_ID,
    exportedAt: new Date().toISOString(),
    account,
    priceAlerts: state.alerts,
    volatilityAlert: state.volatilityAlert,
    strategyRules: state.strategyRules,
  };
}

function renderCloudSyncPanel() {
  const grid = $("cloud-sync-summary-grid");
  if (!grid) return;
  const account = state.account || initialAccount();
  const holdingsCount = Object.values(account.holdings || {}).filter(v => v > 0).length;
  const activeAlerts = state.alerts.filter(a => a.active).length;

  const items = [
    ["PAPER CASH", formatCurrency(account.cash, state.currency)],
    ["HOLDINGS / ORDERS", `${holdingsCount} coins · ${account.orders.length} fills`],
    ["ALERTS & RULES", `${activeAlerts} alerts · ${state.strategyRules.length} DCA`],
  ];
  grid.replaceChildren();
  for (const [label, val] of items) {
    const box = el("div", "cloud-sync-kv");
    box.append(el("span", "", label), el("strong", "", val));
    grid.append(box);
  }
}

function applyImportedSyncBundle(bundle) {
  if (!bundle || typeof bundle !== "object") throw new Error("Invalid sync bundle format.");
  if (bundle.account) {
    const validated = validateAccount(bundle.account);
    savePaperAccount(validated);
  }
  if (Array.isArray(bundle.priceAlerts)) {
    savePriceAlerts(validatePriceAlerts(bundle.priceAlerts));
  }
  if (bundle.volatilityAlert) {
    saveVolatilityAlertConfig(validateVolatilityAlertConfig(bundle.volatilityAlert));
  }
  if (Array.isArray(bundle.strategyRules)) {
    saveStrategyRules(bundle.strategyRules);
  }
  renderPaperDesk();
  renderAllPricing();
}

async function pushPortfolioToFirestoreRest() {
  const uid = $("cloud-uid-input")?.value.trim();
  const token = $("cloud-token-input")?.value.trim();
  const statusEl = $("cloud-sync-status-msg");
  if (!uid || !token) {
    if (statusEl) statusEl.textContent = "Enter both your Firebase User UID and Firebase ID Token to push directly to Firestore.";
    return;
  }
  const account = state.account || initialAccount();
  const coins = getActiveCoins();
  let equity = account.cash;
  for (const [id, units] of Object.entries(account.holdings || {})) {
    const c = coins.find(item => item.id === id);
    if (c && units > 0) equity += (units / 100_000_000) * c.price;
  }
  const nowIso = new Date().toISOString();
  const endpoint = `https://firestore.googleapis.com/v1/projects/${FIREBASE_PROJECT_ID}/databases/${FIREBASE_DB_ID}/documents/users/${encodeURIComponent(uid)}/portfolios/paper_main`;
  const body = {
    fields: {
      userId: { stringValue: uid },
      cashUsd: { doubleValue: Number(account.cash.toFixed(2)) },
      totalEquityUsd: { doubleValue: Number(equity.toFixed(2)) },
      holdingsJson: { stringValue: JSON.stringify(account.holdings || {}) },
      ordersJson: { stringValue: JSON.stringify((account.orders || []).slice(0, 80)) },
      volatilityThreshold: { integerValue: String(state.volatilityAlert.threshold || 55) },
      volatilityAlertEnabled: { booleanValue: Boolean(state.volatilityAlert.enabled) },
      sourceDevice: { stringValue: "web" },
      createdAt: { timestampValue: nowIso },
      updatedAt: { timestampValue: nowIso },
    },
  };
  if (statusEl) statusEl.textContent = "Pushing snapshot to Firebase Firestore…";
  try {
    const checkHeaders = await appCheckHeaders(false);
    const res = await fetch(endpoint, {
      method: "PATCH",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`,
        ...checkHeaders,
      },
      body: JSON.stringify(body),
    });
    if (!res.ok) throw new Error(`Firestore HTTP ${res.status}`);
    const appCheck = getAppCheckStatus();
    const appCheckNote = appCheck.configured
      ? (appCheck.hasToken ? " · App Check OK" : " · App Check pending")
      : " · App Check optional (web key not configured)";
    if (statusEl) statusEl.textContent = `Synced to Firestore at ${new Date().toLocaleTimeString()} · Ready on Android${appCheckNote}.`;
    if ($("cloud-sync-badge")) $("cloud-sync-badge").textContent = "SYNCED";
    showToast("Portfolio pushed to Firebase Firestore.");
  } catch (err) {
    if (statusEl) statusEl.textContent = `Cloud push failed: ${err.message}`;
  }
}

async function pullPortfolioFromFirestoreRest() {
  const uid = $("cloud-uid-input")?.value.trim();
  const token = $("cloud-token-input")?.value.trim();
  const statusEl = $("cloud-sync-status-msg");
  if (!uid || !token) {
    if (statusEl) statusEl.textContent = "Enter both your Firebase User UID and Firebase ID Token to pull from Firestore.";
    return;
  }
  const endpoint = `https://firestore.googleapis.com/v1/projects/${FIREBASE_PROJECT_ID}/databases/${FIREBASE_DB_ID}/documents/users/${encodeURIComponent(uid)}/portfolios/paper_main`;
  if (statusEl) statusEl.textContent = "Pulling snapshot from Firebase Firestore…";
  try {
    const checkHeaders = await appCheckHeaders(false);
    const res = await fetch(endpoint, {
      headers: {
        Authorization: `Bearer ${token}`,
        ...checkHeaders,
      },
    });
    if (!res.ok) throw new Error(`Firestore HTTP ${res.status}`);
    const doc = await res.json();
    const f = doc?.fields || {};
    const cash = Number(f.cashUsd?.doubleValue ?? f.cashUsd?.integerValue ?? state.account?.cash ?? 100_000);
    const volThreshold = Number(f.volatilityThreshold?.integerValue ?? state.volatilityAlert.threshold ?? 55);
    const volEnabled = f.volatilityAlertEnabled?.booleanValue ?? state.volatilityAlert.enabled;
    saveVolatilityAlertConfig(updateVolatilityAlertConfig(state.volatilityAlert, {
      threshold: volThreshold,
      enabled: Boolean(volEnabled),
    }));
    const source = f.sourceDevice?.stringValue || "android";
    if (statusEl) {
      statusEl.textContent = `Pulled cloud snapshot from ${source} (Cash $${cash.toFixed(2)}, Vol alert > ${volThreshold}/100).`;
    }
    renderPaperDesk();
    renderAllPricing();
    showToast("Cloud sync settings pulled from Firebase Firestore.");
  } catch (err) {
    if (statusEl) statusEl.textContent = `Cloud pull failed: ${err.message}`;
  }
}

function appendWebAiMessage(role, text, meta = "") {
  const transcript = $("web-ai-transcript");
  if (!transcript) return;
  const bubble = el("div", `web-ai-msg ${role}`);
  if (meta) bubble.append(el("span", "web-ai-meta", meta));
  bubble.append(document.createTextNode(text));
  transcript.append(bubble);
  transcript.scrollTop = transcript.scrollHeight;
}

function buildWebAiDeskContext() {
  const account = state.account || initialAccount();
  const coins = getActiveCoins().slice(0, 6).map(c => `${c.symbol}: $${Number(c.price || 0).toFixed(2)}`);
  return [
    `Execution mode: ${state.simulationMode}`,
    `Paper cash USD: ${Number(account.cash || 0).toFixed(2)}`,
    `Open holdings: ${Object.keys(account.holdings || {}).length}`,
    `Recent orders: ${(account.orders || []).length}`,
    `Markets: ${coins.join(" · ") || "unavailable"}`
  ].join("\n");
}

let webConfigLoaded = false;
function renderWebAiStatus() {
  if (!webConfigLoaded || $("web-ai-status")?.dataset.locked || $("web-ai-status")?.dataset.complete) return;
  const status = getWebAiStatus();
  const badge = $("web-ai-badge");
  const statusEl = $("web-ai-status");
  if (badge) {
    badge.textContent = status.configured
      ? (status.appCheck.hasToken ? "APP CHECK READY" : "APP CHECK CONFIGURED")
      : "CONFIG NEEDED";
    badge.classList.toggle("live", Boolean(status.configured));
    badge.classList.toggle("error", !status.configured);
  }
  if (statusEl && !statusEl.dataset.locked) {
    statusEl.textContent = status.configured
      ? "Official Firebase App Check SDK ready — send a prompt to verify live AI Chat."
      : "Chat configuration is unavailable. Reload the page to try again.";
  }
}

async function loadFirebaseWebConfig() {
  try {
    const hosted = ["lg-digital.ca", "www.lg-digital.ca"].includes(location.hostname);
    const res = await fetch(hosted ? "/firebase-web-config.json" : "/api/firebase-web-config", { cache: "no-store" });
    if (!res.ok) return;
    const cfg = await res.json();
    if (!cfg || typeof cfg !== "object") return;
    window.__LG_FIREBASE_APPCHECK__ = {
      ...(window.__LG_FIREBASE_APPCHECK__ || {}),
      ...cfg
    };
    if (isAppCheckConfigured()) {
      await ensureAppCheckInitialized().catch(() => null);
    }
  } catch (_) {
    // Report an unavailable configuration below.
  } finally {
    webConfigLoaded = true;
    renderWebAiStatus();
  }
}

async function handleWebAiChatSubmit() {
  const input = $("web-ai-input");
  const statusEl = $("web-ai-status");
  const sendBtn = $("web-ai-send-btn");
  const prompt = input?.value.trim() || "";
  if (!prompt || sendBtn?.disabled) return;
  if (statusEl) {
    statusEl.dataset.locked = "1";
    statusEl.textContent = "Requesting App Check token and Firebase AI response…";
  }
  if (sendBtn) sendBtn.disabled = true;
  appendWebAiMessage("user", prompt, "OPERATOR");
  if (input) input.value = "";
  try {
    await webConfigReady;
    const result = await sendWebAiChat(prompt, buildWebAiDeskContext());
    appendWebAiMessage("assistant", result.text, `ASSISTANT · ${result.model}`);
    if (statusEl) statusEl.textContent = `AI Chat OK via ${result.model} · App Check enforced.`;
    const badge = $("web-ai-badge");
    if (badge) {
      badge.textContent = "AI OK";
      badge.classList.add("live");
      badge.classList.remove("error");
    }
    showToast("Web AI Chat returned a live model response.");
  } catch (err) {
    const message = err && err.message ? err.message : String(err);
    appendWebAiMessage("error", message, "ERROR");
    const badge = $("web-ai-badge");
    if (badge) {
      badge.textContent = "CHAT ERROR";
      badge.classList.remove("live");
      badge.classList.add("error");
    }
    if (statusEl) statusEl.textContent = `AI Chat failed: ${message}`;
  } finally {
    if (sendBtn) sendBtn.disabled = false;
    if (statusEl) {
      delete statusEl.dataset.locked;
      statusEl.dataset.complete = "1";
    }
  }
}

/* ---------- Event Binding ---------- */
function renderAllPricing() {
  renderTicker();
  renderPhonePreview();
  renderMemberships();
  renderConciergeSessions();
  renderMinerGrid();
  renderCart();
  renderPortfolioChart();
  renderPnlCalculator();
  renderCorrelationHeatmap();
  renderDcaSimulator();
  renderCloudSyncPanel();
  renderWebAiStatus();
  if (!$("checkout-modal")?.hidden && $("payment-rail")?.value === "crypto") {
    renderCryptoPaymentPanel();
  }
  if (state.selectedOrder && !$("order-detail-modal")?.hidden) {
    openOrderDetailModal(state.selectedOrder);
  }
}

function bindEvents() {
  document.querySelectorAll(".curr-btn").forEach(btn => {
    btn.addEventListener("click", () => {
      state.currency = btn.dataset.currency === "CAD" ? "CAD" : "USD";
      document.querySelectorAll(".curr-btn").forEach(b => b.classList.toggle("active", b.dataset.currency === state.currency));
      renderAllPricing();
    });
  });

  document.querySelectorAll(".bill-btn").forEach(btn => {
    btn.addEventListener("click", () => {
      state.billing = btn.dataset.billing === "annual" ? "annual" : "monthly";
      document.querySelectorAll(".bill-btn").forEach(b => b.classList.toggle("active", b.dataset.billing === state.billing));
      renderMemberships();
    });
  });

  document.querySelectorAll(".phone-tab").forEach(tab => {
    tab.addEventListener("click", () => {
      state.activePreviewTab = tab.dataset.preview || "dashboard";
      document.querySelectorAll(".phone-tab").forEach(t => {
        const active = t.dataset.preview === state.activePreviewTab;
        t.classList.toggle("active", active);
        t.setAttribute("aria-selected", String(active));
      });
      renderPhonePreview();
    });
  });

  $("kwh-slider").addEventListener("input", event => {
    state.kwhRateUsd = Number(event.target.value) || 0.08;
    document.querySelectorAll(".preset-chip[data-kwh]").forEach(chip => {
      chip.classList.toggle("active", Math.abs(Number(chip.dataset.kwh) - state.kwhRateUsd) < 0.005);
    });
    renderMinerGrid();
    renderPhonePreview();
  });

  document.querySelectorAll(".preset-chip[data-kwh]").forEach(chip => {
    chip.addEventListener("click", () => {
      state.kwhRateUsd = Number(chip.dataset.kwh) || 0.08;
      $("kwh-slider").value = String(state.kwhRateUsd);
      document.querySelectorAll(".preset-chip[data-kwh]").forEach(c => c.classList.toggle("active", c === chip));
      renderMinerGrid();
      renderPhonePreview();
    });
  });

  $("miner-search").addEventListener("input", event => {
    state.search = event.target.value;
    renderMinerGrid();
  });

  $("miner-sort").addEventListener("change", event => {
    state.sort = event.target.value;
    renderMinerGrid();
  });

  document.querySelectorAll("[data-jump-cat]").forEach(link => {
    link.addEventListener("click", () => {
      state.category = link.dataset.jumpCat || "all";
      renderMinerCategories();
      renderMinerGrid();
    });
  });

  $("mobile-menu-btn").addEventListener("click", () => {
    const drawer = $("mobile-drawer");
    const opening = drawer.hidden;
    drawer.hidden = !opening;
    $("mobile-menu-btn").setAttribute("aria-expanded", String(opening));
  });
  $("mobile-drawer").querySelectorAll("a").forEach(a => {
    a.addEventListener("click", () => {
      $("mobile-drawer").hidden = true;
      $("mobile-menu-btn").setAttribute("aria-expanded", "false");
    });
  });

  $("open-cart-btn").addEventListener("click", openCartDrawer);
  $("close-cart-btn").addEventListener("click", closeCartDrawer);
  $("cart-backdrop").addEventListener("click", closeCartDrawer);
  $("shipping-region").addEventListener("change", event => {
    state.shippingRegion = event.target.value;
    renderCart();
  });
  $("proceed-checkout-btn").addEventListener("click", () => openCheckoutModal());
  $("proceed-crypto-btn")?.addEventListener("click", () => openCheckoutModal({ defaultRail: "crypto" }));
  $("close-checkout-btn").addEventListener("click", closeCheckoutModal);
  $("checkout-modal").addEventListener("click", event => {
    if (event.target === $("checkout-modal")) closeCheckoutModal();
  });
  $("payment-rail")?.addEventListener("change", () => {
    if ($("payment-rail").value === "crypto") startCryptoCountdown();
    renderCryptoPaymentPanel();
  });
  document.querySelectorAll("[data-crypto-asset]").forEach(btn => {
    btn.addEventListener("click", () => {
      state.cryptoPay.asset = btn.dataset.cryptoAsset === "USDC" ? "USDC" : "BTC";
      startCryptoCountdown();
      renderCryptoPaymentPanel();
    });
  });
  $("crypto-refresh-rate-btn")?.addEventListener("click", async () => {
    await refreshMarkets();
    startCryptoCountdown();
    renderCryptoPaymentPanel();
    showToast("Crypto payment rate refreshed.");
  });
  $("copy-crypto-amount-btn")?.addEventListener("click", () => {
    if (state.cryptoPay.lastQuote) {
      copyToClipboard(state.cryptoPay.lastQuote.cryptoAmountFormatted, `${state.cryptoPay.lastQuote.asset} amount`);
    }
  });
  $("copy-crypto-addr-btn")?.addEventListener("click", () => {
    if (state.cryptoPay.lastQuote) {
      copyToClipboard(state.cryptoPay.lastQuote.address, `${state.cryptoPay.lastQuote.asset} address`);
    }
  });
  $("confirm-copy-amount-btn")?.addEventListener("click", () => {
    if (state.cryptoPay.confirmedQuote) {
      copyToClipboard(state.cryptoPay.confirmedQuote.cryptoAmountFormatted, `${state.cryptoPay.confirmedQuote.asset} amount`);
    }
  });
  $("confirm-copy-addr-btn")?.addEventListener("click", () => {
    if (state.cryptoPay.confirmedQuote) {
      copyToClipboard(state.cryptoPay.confirmedQuote.address, `${state.cryptoPay.confirmedQuote.asset} address`);
    }
  });
  $("checkout-form").addEventListener("submit", handleCheckoutSubmit);

  $("download-receipt-btn").addEventListener("click", () => {
    if (!state.lastReceiptText) return;
    const blob = new Blob([state.lastReceiptText], { type: "text/plain;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `${state.lastOrderRef || "lg-digital-order"}.txt`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  });

  $("close-specs-btn").addEventListener("click", () => { $("specs-modal").hidden = true; });
  $("specs-modal").addEventListener("click", event => {
    if (event.target === $("specs-modal")) $("specs-modal").hidden = true;
  });
  $("specs-add-btn").addEventListener("click", () => {
    const product = MINER_PRODUCTS.find(p => p.id === state.activeSpecsProductId);
    if (!product) return;
    saveCart(addToCart(state.cart, {
      sku: `miner-${product.id}`,
      name: product.name,
      subtitle: `${product.algorithm} · ${product.hashrate}`,
      type: "hardware",
      unitPriceUsd: product.priceUsd,
    }));
    renderCart();
    $("specs-modal").hidden = true;
    openCartDrawer();
    showToast(`${product.name} added to cart.`);
  });

  document.querySelectorAll("[data-sim-mode]").forEach(btn => {
    btn.addEventListener("click", () => setSimulationMode(btn.dataset.simMode));
  });

  $("replay-scenario")?.addEventListener("change", event => {
    resetReplaySession(event.target.value);
    const sc = getCurrentReplayScenario();
    showToast(`Loaded historic scenario: ${sc.name}.`);
  });

  $("replay-reset-btn")?.addEventListener("click", () => {
    resetReplaySession(state.replay.scenarioId);
    showToast("Historic replay reset to Day 1 ($100,000).");
  });

  $("replay-prev-btn")?.addEventListener("click", () => {
    stopReplayPlayback();
    setReplayStep(state.replay.stepIndex - 1, { evaluateAlerts: false });
  });

  $("replay-next-btn")?.addEventListener("click", () => {
    stopReplayPlayback();
    setReplayStep(state.replay.stepIndex + 1, { evaluateAlerts: true });
  });

  $("replay-play-btn")?.addEventListener("click", () => {
    if (state.replay.playing) {
      stopReplayPlayback();
      renderReplayControls();
    } else {
      startReplayPlayback();
    }
  });

  $("replay-speed")?.addEventListener("change", event => {
    const ms = Number(event.target.value);
    state.replay.speedMs = Number.isFinite(ms) && ms >= 150 ? ms : 700;
    if (state.replay.playing) startReplayPlayback();
  });

  $("replay-scrubber")?.addEventListener("input", event => {
    stopReplayPlayback();
    setReplayStep(Number(event.target.value), { evaluateAlerts: true });
  });

  document.querySelectorAll("[data-feed-source]").forEach(btn => {
    btn.addEventListener("click", () => {
      if (isHistoricMode()) return;
      const next = btn.dataset.feedSource || "aggregated";
      if (state.feedSource === next) return;
      state.feedSource = next;
      syncDeskAssetSelects();
      renderPaperDesk();
      showToast(`Price feed switched to ${getActiveFeedLabel()}.`);
    });
  });

  $("live-venue-select")?.addEventListener("change", event => {
    state.liveExchange.venue = normalizeLiveVenue(event.target.value);
    state.liveExchange.account = null;
    state.liveExchange.syncedAt = 0;
    state.liveExchange.error = null;
    saveDeskModePrefs();
    renderPaperDesk();
    if (getSelectedLiveVenueInfo().configured) {
      syncLiveExchangeAccount({ silent: true });
    }
  });
  $("live-cap-input")?.addEventListener("change", event => setLiveOrderCap(event.target.value));
  document.querySelectorAll("[data-live-cap]").forEach(btn => {
    btn.addEventListener("click", () => setLiveOrderCap(btn.dataset.liveCap));
  });
  $("live-sync-btn")?.addEventListener("click", () => syncLiveExchangeAccount());
  $("live-back-paper-btn")?.addEventListener("click", () => setSimulationMode("live"));

  $("close-live-confirm-btn")?.addEventListener("click", closeLiveOrderConfirmModal);
  $("cancel-live-order-btn")?.addEventListener("click", closeLiveOrderConfirmModal);
  $("live-order-confirm-modal")?.addEventListener("click", event => {
    if (event.target === $("live-order-confirm-modal")) closeLiveOrderConfirmModal();
  });
  $("live-confirm-ack")?.addEventListener("change", event => {
    if ($("confirm-live-order-btn")) {
      $("confirm-live-order-btn").disabled = !event.target.checked || state.liveExchange.dispatching;
    }
  });
  $("confirm-live-order-btn")?.addEventListener("click", confirmAndDispatchLiveOrders);

  $("trade-form").addEventListener("submit", event => {
    event.preventDefault();
    try {
      if (!isDeskTradable()) {
        if (isLiveExchangeMode()) {
          const info = getSelectedLiveVenueInfo();
          throw new Error(info.configured
            ? `Sync your ${info.label} balances and ensure live prices are fresh before trading.`
            : `${info.label} server API keys are not configured in AI Studio Secrets.`);
        }
        throw new Error(isHistoricMode() ? "Historic replay prices unavailable." : "Prices are stale. Refresh before placing an order.");
      }
      const coin = getActiveCoins().find(item => item.id === $("coin").value);
      if (!coin) throw new Error("Select a valid trading asset.");

      if (isLiveExchangeMode()) {
        const side = $("side").value === "SELL" ? "SELL" : "BUY";
        const amountUsd = Math.round(Number($("amount").value) * 100) / 100;
        if (!Number.isFinite(amountUsd) || amountUsd < 1) {
          throw new Error("Enter a valid USD amount of at least $1.00.");
        }
        openLiveOrderConfirmModal([{
          coinId: coin.id,
          symbol: coin.symbol,
          side,
          amountUsd,
          price: coin.price,
        }]);
        return;
      }

      const activeAccount = getActiveAccount();
      if (!activeAccount) throw new Error("Paper account is unavailable.");
      const next = trade(activeAccount, coin, $("side").value, $("amount").value, getActiveNowMs(), {
        source: coin?.source || getActiveFeedLabel(),
        coinbasePrice: coin?.coinbasePrice,
        kucoinPrice: coin?.kucoinPrice,
      });
      saveActiveAccount(next);
      const modeTag = isHistoricMode() ? `Replay (${getCurrentReplayFrame()?.label})` : "Paper";
      $("trade-message").textContent = `${modeTag} ${$("side").value.toLowerCase()} completed at ${usdMoney(coin.price)}. No real order was placed.`;
      $("amount").value = "";
      renderPaperDesk();
    } catch (error) {
      $("trade-message").textContent = error.message || "Could not process order.";
    }
  });

  $("reset").addEventListener("click", () => {
    if (isLiveExchangeMode()) {
      syncLiveExchangeAccount();
      return;
    }
    if (isHistoricMode()) {
      resetReplaySession(state.replay.scenarioId);
      $("trade-message").textContent = "Historic replay sandbox reset to Day 1 ($100,000).";
      showToast("Historic replay sandbox reset to $100,000.");
      return;
    }
    if (!confirm("Reset your paper account to $100,000 and delete all paper holdings and orders in this browser?")) return;
    try {
      savePaperAccount(initialAccount());
      saveSnapshots({});
      $("trade-message").textContent = "Paper account reset to $100,000.";
    } catch {
      $("trade-message").textContent = "Could not reset the paper account. Check browser storage.";
    }
    renderPaperDesk();
  });

  $("refresh").addEventListener("click", refreshMarkets);

  $("open-rebalance-btn")?.addEventListener("click", openRebalanceModal);
  $("close-rebalance-btn")?.addEventListener("click", closeRebalanceModal);
  $("cancel-rebalance-btn")?.addEventListener("click", closeRebalanceModal);
  $("rebalance-modal")?.addEventListener("click", event => {
    if (event.target === $("rebalance-modal")) closeRebalanceModal();
  });
  document.querySelectorAll("[data-rebalance-preset]").forEach(btn => {
    btn.addEventListener("click", () => {
      seedRebalanceTargets(btn.dataset.rebalancePreset || "current");
      renderRebalanceModal();
    });
  });
  $("execute-rebalance-btn")?.addEventListener("click", () => {
    try {
      if (!isDeskTradable()) {
        throw new Error(isHistoricMode() ? "Historic replay prices unavailable." : "Prices are stale or exchange is not synced.");
      }
      const activeAccount = getActiveAccount();
      const activeCoins = getActiveCoins();
      const plan = computeRebalancePlan(activeAccount, activeCoins, state.rebalanceTargets);
      if (!plan.valid) throw new Error(plan.error || "Invalid target allocations.");
      if (!plan.orders.length) throw new Error("No rebalance orders needed.");

      if (isLiveExchangeMode()) {
        const liveBatch = plan.orders.map(o => ({
          coinId: o.coinId,
          symbol: o.symbol,
          side: o.side,
          amountUsd: o.amountUsd,
          price: o.price,
        }));
        closeRebalanceModal();
        openLiveOrderConfirmModal(liveBatch);
        return;
      }

      const { account: nextAccount, executedCount } = executeRebalancePlan(activeAccount, activeCoins, plan.orders, getActiveNowMs(), {
        source: getActiveFeedLabel(),
      });
      saveActiveAccount(nextAccount);
      closeRebalanceModal();
      $("trade-message").textContent = `Rebalance complete: executed ${executedCount} simulated order${executedCount === 1 ? "" : "s"}.`;
      renderPaperDesk();
      showToast(`Executed ${executedCount} simulated rebalance order${executedCount === 1 ? "" : "s"}.`);
    } catch (error) {
      $("rebalance-error").textContent = error.message || "Could not execute rebalance orders.";
      $("rebalance-error").hidden = false;
    }
  });

  $("close-order-detail-btn")?.addEventListener("click", closeOrderDetailModal);
  $("order-modal-close-footer-btn")?.addEventListener("click", closeOrderDetailModal);
  $("order-detail-modal")?.addEventListener("click", event => {
    if (event.target === $("order-detail-modal")) closeOrderDetailModal();
  });
  $("order-modal-trade-btn")?.addEventListener("click", () => {
    const ord = state.selectedOrder;
    if (!ord) return;
    const matched = getActiveCoins().find(c => c.symbol.toUpperCase() === String(ord.symbol || "").toUpperCase());
    if (matched && $("coin")) $("coin").value = matched.id;
    if ($("side")) $("side").value = ord.side === "SELL" ? "SELL" : "BUY";
    closeOrderDetailModal();
    $("trade-form")?.scrollIntoView({ behavior: "smooth", block: "center" });
    $("amount")?.focus();
  });

  $("alert-coin")?.addEventListener("change", updateAlertSpotHint);

  document.querySelectorAll("[data-alert-offset]").forEach(btn => {
    btn.addEventListener("click", () => {
      const delta = Number(btn.dataset.alertOffset);
      if (Number.isFinite(delta)) applyAlertOffset(delta);
    });
  });

  $("alert-form")?.addEventListener("submit", event => {
    event.preventDefault();
    try {
      const hasPrices = getActiveCoins().length > 0 && (isHistoricMode() || state.marketAvailable);
      if (!hasPrices) {
        throw new Error(isHistoricMode() ? "Historic replay prices unavailable." : "Live prices are stale. Refresh prices before creating an alert.");
      }
      const coin = getActiveCoins().find(c => c.id === $("alert-coin").value);
      const direction = $("alert-direction").value;
      const targetVal = $("alert-target").value;
      const { alerts: nextAlerts, created } = createPriceAlert(state.alerts, coin, direction, targetVal, getActiveNowMs());
      savePriceAlerts(nextAlerts);
      $("alert-target").value = "";
      const sign = created.direction === "ABOVE" ? "≥" : "≤";
      setAlertFormMessage(`Alert armed: ${created.symbol} ${sign} ${usdMoney(created.targetPrice)}.`);
      renderPaperDesk();
      showToast(`Price alert set for ${created.symbol} (${sign} ${usdMoney(created.targetPrice)}).`);
    } catch (error) {
      setAlertFormMessage(error.message || "Could not create price alert.", true);
    }
  });

  $("clear-triggered-alerts-btn")?.addEventListener("click", () => {
    savePriceAlerts(clearTriggeredAlerts(state.alerts));
    setAlertFormMessage("Cleared triggered alerts.");
    renderPaperDesk();
  });

  document.querySelectorAll("[data-pnl-preset]").forEach(btn => {
    btn.addEventListener("click", () => {
      applyPnlPreset(btn.dataset.pnlPreset || "30");
    });
  });

  const handleCustomPnlDate = () => {
    const startVal = $("pnl-start-date")?.value || "";
    const endVal = $("pnl-end-date")?.value || "";
    state.pnlRange.preset = "custom";
    state.pnlRange.startDate = startVal;
    state.pnlRange.endDate = endVal;
    if (startVal && endVal && startVal > endVal) {
      state.pnlRange.endDate = startVal;
      if ($("pnl-end-date")) $("pnl-end-date").value = startVal;
    }
    document.querySelectorAll("[data-pnl-preset]").forEach(b => b.classList.remove("active"));
    renderPnlCalculator();
  };
  $("pnl-start-date")?.addEventListener("change", handleCustomPnlDate);
  $("pnl-end-date")?.addEventListener("change", handleCustomPnlDate);

  $("vol-alert-toggle")?.addEventListener("change", event => {
    const enabled = Boolean(event.target.checked);
    saveVolatilityAlertConfig(updateVolatilityAlertConfig(state.volatilityAlert, { enabled }));
    if ($("vol-alert-threshold")) $("vol-alert-threshold").disabled = !enabled;
    renderPnlCalculator();
    showToast(enabled
      ? `Volatility toast alerts enabled (threshold > ${state.volatilityAlert.threshold}/100).`
      : "Volatility toast alerts muted.");
  });

  $("vol-alert-threshold")?.addEventListener("change", event => {
    const parsed = Number(event.target.value);
    const clamped = Number.isFinite(parsed) ? Math.max(1, Math.min(99, Math.round(parsed))) : state.volatilityAlert.threshold;
    event.target.value = String(clamped);
    saveVolatilityAlertConfig(updateVolatilityAlertConfig(state.volatilityAlert, { threshold: clamped }));
    renderPnlCalculator();
    renderCloudSyncPanel();
    showToast(`Volatility alert threshold set to > ${clamped}/100.`);
  });

  $("export-csv-btn")?.addEventListener("click", exportTradeLedgerCsv);
  $("export-report-btn")?.addEventListener("click", exportPerformanceReport);

  $("dca-coin")?.addEventListener("change", event => {
    state.dcaSim.coinId = event.target.value || "bitcoin";
    renderDcaSimulator();
  });
  $("dca-amount")?.addEventListener("input", event => {
    const v = Number(event.target.value);
    if (Number.isFinite(v) && v >= 10) {
      state.dcaSim.amountUsd = v;
      renderDcaSimulator();
    }
  });
  $("dca-cadence")?.addEventListener("change", event => {
    state.dcaSim.cadenceDays = Math.max(1, Number(event.target.value) || 7);
    renderDcaSimulator();
  });
  $("dca-trail-pct")?.addEventListener("input", event => {
    const v = Number(event.target.value);
    if (Number.isFinite(v) && v >= 0.5) {
      state.dcaSim.trailingStopPct = v;
      renderDcaSimulator();
    }
  });
  $("dca-tp-pct")?.addEventListener("input", event => {
    const v = Number(event.target.value);
    if (Number.isFinite(v) && v >= 1) {
      state.dcaSim.takeProfitPct = v;
      renderDcaSimulator();
    }
  });
  $("dca-save-rule-btn")?.addEventListener("click", () => {
    const coins = getActiveCoins();
    const coin = coins.find(c => c.id === state.dcaSim.coinId);
    const rule = {
      id: `rule-${Date.now()}`,
      coinId: state.dcaSim.coinId,
      symbol: (coin?.symbol || state.dcaSim.coinId || "BTC").toUpperCase(),
      dcaAmountUsd: state.dcaSim.amountUsd,
      cadenceDays: state.dcaSim.cadenceDays,
      trailingStopPct: state.dcaSim.trailingStopPct,
      takeProfitPct: state.dcaSim.takeProfitPct,
    };
    saveStrategyRules([rule, ...state.strategyRules]);
    renderDcaSimulator();
    renderCloudSyncPanel();
    showToast(`Saved DCA + Trailing Stop rule for ${rule.symbol}.`);
  });

  $("cloud-sync-copy-btn")?.addEventListener("click", () => {
    const json = JSON.stringify(buildCloudSyncBundle(), null, 2);
    navigator.clipboard?.writeText(json).then(
      () => {
        if ($("cloud-sync-status-msg")) $("cloud-sync-status-msg").textContent = "Sync snapshot JSON copied to clipboard.";
        showToast("Cloud sync snapshot copied to clipboard.");
      },
      () => {
        if ($("cloud-sync-status-msg")) $("cloud-sync-status-msg").textContent = "Clipboard unavailable — use Download Sync JSON.";
      }
    );
  });
  $("cloud-sync-export-btn")?.addEventListener("click", () => {
    const json = JSON.stringify(buildCloudSyncBundle(), null, 2);
    downloadTextFile(`lg-digital-cloud-sync-${toUtcDateKey(Date.now())}.json`, json, "application/json;charset=utf-8");
    if ($("cloud-sync-status-msg")) $("cloud-sync-status-msg").textContent = "Downloaded portable Cloud Sync JSON snapshot.";
    showToast("Downloaded Cloud Sync JSON snapshot.");
  });
  $("cloud-sync-import-btn")?.addEventListener("click", () => {
    $("cloud-sync-file-input")?.click();
  });
  $("cloud-sync-file-input")?.addEventListener("change", async event => {
    const file = event.target.files?.[0];
    if (!file) return;
    try {
      const text = await file.text();
      applyImportedSyncBundle(JSON.parse(text));
      if ($("cloud-sync-status-msg")) $("cloud-sync-status-msg").textContent = `Imported sync snapshot from ${file.name}.`;
      showToast("Imported portfolio & alerts from Sync JSON.");
    } catch (err) {
      if ($("cloud-sync-status-msg")) $("cloud-sync-status-msg").textContent = `Import failed: ${err.message}`;
    } finally {
      event.target.value = "";
    }
  });
  $("cloud-rest-push-btn")?.addEventListener("click", pushPortfolioToFirestoreRest);
  $("cloud-rest-pull-btn")?.addEventListener("click", pullPortfolioFromFirestoreRest);

  $("web-ai-form")?.addEventListener("submit", async event => {
    event.preventDefault();
    await handleWebAiChatSubmit();
  });
  $("web-ai-clear-btn")?.addEventListener("click", () => {
    const transcript = $("web-ai-transcript");
    if (transcript) transcript.replaceChildren();
    if ($("web-ai-status")) {
      delete $("web-ai-status").dataset.complete;
      renderWebAiStatus();
    }
  });

  document.addEventListener("keydown", event => {
    if (event.key === "Escape") {
      closeCartDrawer();
      closeCheckoutModal();
      closeRebalanceModal();
      closeOrderDetailModal();
      closeLiveOrderConfirmModal();
      const specsModal = $("specs-modal");
      if (specsModal) specsModal.hidden = true;
      const lightbox = $("screen-lightbox");
      if (lightbox) lightbox.hidden = true;
    }
  });
}

function initAppScreenGallery() {
  const cards = Array.from(document.querySelectorAll(".app-screen-card"));
  const lightbox = $("screen-lightbox");
  const img = $("screen-lightbox-img");
  const title = $("screen-lightbox-title");
  const prevBtn = $("screen-lightbox-prev");
  const nextBtn = $("screen-lightbox-next");
  const closeBtn = $("screen-lightbox-close");
  if (!cards.length || !lightbox || !img || !title) return;

  let activeIdx = 0;

  function showIndex(idx) {
    activeIdx = ((idx % cards.length) + cards.length) % cards.length;
    const card = cards[activeIdx];
    img.src = card.dataset.screenSrc || "";
    img.alt = card.querySelector("img")?.alt || card.dataset.screenTitle || "LG Digital screenshot";
    title.textContent = card.dataset.screenTitle || "";
    lightbox.hidden = false;
  }

  cards.forEach((card, idx) => {
    card.addEventListener("click", () => showIndex(idx));
  });
  prevBtn?.addEventListener("click", () => showIndex(activeIdx - 1));
  nextBtn?.addEventListener("click", () => showIndex(activeIdx + 1));
  closeBtn?.addEventListener("click", () => {
    lightbox.hidden = true;
  });
  lightbox.addEventListener("click", event => {
    if (event.target === lightbox) lightbox.hidden = true;
  });
  document.addEventListener("keydown", event => {
    if (lightbox.hidden) return;
    if (event.key === "ArrowLeft") showIndex(activeIdx - 1);
    else if (event.key === "ArrowRight") showIndex(activeIdx + 1);
  });
}

/* ---------- Boot ---------- */
initCircuitCanvas();
loadDeskModePrefs();
loadPaperAccount();
loadLiveSnapshots();
loadPriceAlerts();
loadVolatilityAlertConfig();
loadStrategyRules();
loadCart();
applyPnlPreset("30", { render: false });
renderMinerCategories();
renderAllPricing();
renderPaperDesk();
bindEvents();
initAppScreenGallery();
const webConfigReady = loadFirebaseWebConfig();
fetchConciergeBookingUrls();
fetchLiveExchangeStatus().then(() => {
  if (isLiveExchangeMode() && getSelectedLiveVenueInfo().configured) {
    syncLiveExchangeAccount({ silent: true });
  } else {
    renderPaperDesk();
  }
});
refreshMarkets();
setInterval(refreshMarkets, 60_000);
setInterval(renderPaperDesk, 10_000);
