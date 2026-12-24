/* =========================================================================
   LG DIGITAL — COMMAND CENTER (/command, /start, /mobile)
   Interactive Candlestick + RSI(14) Simulator & Live CAD/USD Markets
   Zero CDN · Strict CSP · Live CoinGecko + /api/markets + /api/affiliates
   ========================================================================= */

const COIN_IDS = {
  BTC: "bitcoin",
  ETH: "ethereum",
  ZEC: "zcash",
  SOL: "solana",
  KAS: "kaspa",
};

const TIMEFRAME_VOL = {
  "15m": 0.0042,
  "1h": 0.0075,
  "4h": 0.0125,
  "1d": 0.021,
};

const state = {
  usdToCad: 1.395,
  currency: "CAD",
  exchange: "ndax",
  pair: "BTC",
  timeframe: "15m",
  runningSim: false,
  chartMode: "candles",
  paperEquityUsd: 17921.15,
  simTimer: null,
  pricesUsd: {
    BTC: 120740.14,
    ETH: 4166.55,
    ZEC: 80.91,
    SOL: 214.8,
    KAS: 0.148,
  },
  changes24h: {
    BTC: 2.41,
    ETH: 3.18,
    ZEC: 1.96,
    SOL: 4.12,
    KAS: 1.24,
  },
  sparklinesUsd: {
    BTC: [115200, 116400, 115900, 117300, 118100, 117600, 118900, 119400, 118800, 119900, 120300, 120740],
    ETH: [3910, 3960, 3930, 4010, 4050, 4025, 4080, 4110, 4095, 4135, 4150, 4166.55],
    ZEC: [76.4, 77.1, 76.8, 77.9, 78.6, 78.2, 79.1, 79.8, 79.5, 80.2, 80.6, 80.91],
    SOL: [198, 201, 203, 202, 206, 208, 207, 210, 212, 211, 213, 214.8],
    KAS: [0.141, 0.142, 0.143, 0.142, 0.144, 0.145, 0.144, 0.146, 0.147, 0.146, 0.147, 0.148],
  },
  candles: [],
  rsiHistory: [],
};

function $(id) {
  return document.getElementById(id);
}

function getQuoteCurrency() {
  return state.exchange === "coinbase" ? "USD" : state.currency;
}

function convertPrice(usdVal, currency = state.currency) {
  return currency === "CAD" ? usdVal * state.usdToCad : usdVal;
}

function formatNumber(val, decimals = 2) {
  return Number(val).toLocaleString("en-CA", {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals,
  });
}

function formatMoney(usdVal, currency = state.currency) {
  const v = convertPrice(usdVal, currency);
  const dec = v < 1 ? 4 : 2;
  return `$${formatNumber(v, dec)}`;
}

function showToast(message) {
  const wrap = $("ccToastWrap");
  if (!wrap) return;
  const node = document.createElement("div");
  node.className = "cc-toast";
  node.textContent = message;
  wrap.append(node);
  window.setTimeout(() => {
    node.style.opacity = "0";
    node.style.transform = "translateY(6px)";
    window.setTimeout(() => node.remove(), 220);
  }, 3000);
}

/* ── Series Generation & RSI(14) Math ── */
function computeRsiSeries(candles) {
  const out = [];
  let avgGain = 0;
  let avgLoss = 0;
  for (let i = 0; i < candles.length; i++) {
    if (i === 0) {
      out.push(52);
      continue;
    }
    const diff = candles[i].close - candles[i - 1].close;
    const gain = diff > 0 ? diff : 0;
    const loss = diff < 0 ? -diff : 0;
    if (i <= 14) {
      avgGain += gain / 14;
      avgLoss += loss / 14;
    } else {
      avgGain = (avgGain * 13 + gain) / 14;
      avgLoss = (avgLoss * 13 + loss) / 14;
    }
    const rs = avgLoss === 0 ? 100 : avgGain / avgLoss;
    const rsi = 100 - 100 / (1 + rs);
    out.push(Math.max(12, Math.min(88, rsi)));
  }
  return out;
}

function computeEma(values, period) {
  const k = 2 / (period + 1);
  const out = [];
  let prev = values[0] || 0;
  for (let i = 0; i < values.length; i++) {
    const next = i === 0 ? values[i] : values[i] * k + prev * (1 - k);
    out.push(next);
    prev = next;
  }
  return out;
}

function buildCandlesForPair(sym) {
  const baseUsd = state.pricesUsd[sym] || 100;
  const vol = TIMEFRAME_VOL[state.timeframe] || 0.005;
  const spark = state.sparklinesUsd[sym] || [];
  const count = 42;
  const candles = [];

  let p = spark.length ? spark[0] : baseUsd * 0.96;
  for (let i = 0; i < count; i++) {
    const progress = i / (count - 1);
    const sparkIdx = spark.length ? Math.min(spark.length - 1, Math.floor(progress * (spark.length - 1))) : -1;
    const target = sparkIdx >= 0 ? spark[sparkIdx] : baseUsd;
    const pull = (target - p) * 0.34;
    const wave = Math.sin(i * 0.55) * baseUsd * vol * 0.65 + (Math.random() - 0.48) * baseUsd * vol;
    const open = p;
    const close = i === count - 1 ? baseUsd : Math.max(baseUsd * 0.6, open + pull + wave);
    const wick = baseUsd * vol * (0.35 + Math.random() * 0.65);
    const high = Math.max(open, close) + wick;
    const low = Math.max(0.0001, Math.min(open, close) - wick);
    candles.push({ open, close, high, low });
    p = close;
  }

  state.candles = candles;
  state.rsiHistory = computeRsiSeries(candles);
}

function stepSimulationCandle() {
  if (!state.candles.length) return;
  const last = state.candles[state.candles.length - 1];
  const baseUsd = state.pricesUsd[state.pair] || last.close;
  const vol = TIMEFRAME_VOL[state.timeframe] || 0.005;
  const drift = (Math.random() - 0.475) * baseUsd * vol;
  const meanRevert = (baseUsd - last.close) * 0.08;
  const open = last.close;
  const close = Math.max(baseUsd * 0.72, open + drift + meanRevert);
  const wick = baseUsd * vol * (0.28 + Math.random() * 0.55);
  const high = Math.max(open, close) + wick;
  const low = Math.max(0.0001, Math.min(open, close) - wick);

  state.candles.shift();
  state.candles.push({ open, close, high, low });
  state.rsiHistory = computeRsiSeries(state.candles);

  if (state.runningSim) {
    const latestRsi = state.rsiHistory[state.rsiHistory.length - 1] || 50;
    const deltaPct = (close - open) / (open || 1);
    const positionFactor = latestRsi >= 70 ? 0.15 : 1;
    state.paperEquityUsd = Math.max(5000, state.paperEquityUsd * (1 + deltaPct * 0.25 * positionFactor));
  }

  updateSandboxMeta();
  drawSandboxChart();
  drawRsiChart();
}

/* ── Canvas Rendering: Main Candlestick + Dual EMA + Right Price Axis ── */
function drawSandboxChart() {
  const canvas = $("sandboxCanvas");
  if (!canvas || !canvas.parentElement || !state.candles.length) return;

  const rect = canvas.parentElement.getBoundingClientRect();
  if (rect.width === 0 || rect.height === 0) return;

  const dpr = window.devicePixelRatio || 1;
  canvas.width = Math.floor(rect.width * dpr);
  canvas.height = Math.floor(rect.height * dpr);
  const ctx = canvas.getContext("2d");
  if (!ctx) return;
  ctx.scale(dpr, dpr);

  const w = rect.width;
  const h = rect.height;
  const quoteCurr = getQuoteCurrency();
  const mult = quoteCurr === "CAD" ? state.usdToCad : 1;
  const axisW = 66;
  const plotW = Math.max(60, w - axisW - 8);
  const topPad = 10;
  const bottomPad = 12;
  const plotH = Math.max(40, h - topPad - bottomPad);

  ctx.clearRect(0, 0, w, h);

  let minP = Infinity;
  let maxP = -Infinity;
  for (const c of state.candles) {
    if (c.low * mult < minP) minP = c.low * mult;
    if (c.high * mult > maxP) maxP = c.high * mult;
  }
  const pad = (maxP - minP) * 0.14 || 1;
  minP -= pad;
  maxP += pad;

  const yFor = price => topPad + ((maxP - price) / (maxP - minP)) * plotH;

  // Gridlines & Right Price Scale
  ctx.font = '600 10px "DM Mono", monospace';
  ctx.textBaseline = "middle";
  const rows = 4;
  for (let i = 0; i <= rows; i++) {
    const y = topPad + (plotH / rows) * i;
    const priceVal = maxP - ((maxP - minP) / rows) * i;
    ctx.strokeStyle = "rgba(148, 163, 184, 0.12)";
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(0, y);
    ctx.lineTo(plotW, y);
    ctx.stroke();

    ctx.fillStyle = "#94a3b8";
    const dec = priceVal < 1 ? 4 : priceVal < 500 ? 2 : 0;
    ctx.fillText(formatNumber(priceVal, dec), plotW + 6, y);
  }

  const closes = state.candles.map(c => c.close * mult);
  const emaFast = computeEma(closes, 7);
  const emaSlow = computeEma(closes, 18);
  const step = plotW / state.candles.length;
  const candleW = Math.max(3, step * 0.56);

  // Candles or Area mode
  if (state.chartMode === "candles") {
    state.candles.forEach((c, idx) => {
      const xCenter = idx * step + step / 2;
      const open = c.open * mult;
      const close = c.close * mult;
      const high = c.high * mult;
      const low = c.low * mult;
      const isUp = close >= open;
      const color = isUp ? "#22c55e" : "#ef4444";

      ctx.strokeStyle = color;
      ctx.lineWidth = 1.25;
      ctx.beginPath();
      ctx.moveTo(xCenter, yFor(high));
      ctx.lineTo(xCenter, yFor(low));
      ctx.stroke();

      const yOpen = yFor(open);
      const yClose = yFor(close);
      const bodyTop = Math.min(yOpen, yClose);
      const bodyH = Math.max(2, Math.abs(yClose - yOpen));
      ctx.fillStyle = color;
      ctx.fillRect(xCenter - candleW / 2, bodyTop, candleW, bodyH);
    });
  } else {
    ctx.beginPath();
    closes.forEach((val, idx) => {
      const x = idx * step + step / 2;
      const y = yFor(val);
      if (idx === 0) ctx.moveTo(x, y);
      else ctx.lineTo(x, y);
    });
    ctx.strokeStyle = "#22e6ff";
    ctx.lineWidth = 2;
    ctx.stroke();
  }

  // Dual EMA Overlays (Cyan fast + Gold slow)
  const drawLine = (series, stroke) => {
    ctx.beginPath();
    series.forEach((val, idx) => {
      const x = idx * step + step / 2;
      const y = yFor(val);
      if (idx === 0) ctx.moveTo(x, y);
      else ctx.lineTo(x, y);
    });
    ctx.strokeStyle = stroke;
    ctx.lineWidth = 1.45;
    ctx.stroke();
  };
  drawLine(emaFast, "rgba(34, 230, 255, 0.85)");
  drawLine(emaSlow, "rgba(251, 191, 36, 0.85)");

  // Highlighted Live Price Pill on Right Axis
  const latest = closes[closes.length - 1];
  const latestY = Math.max(10, Math.min(h - 10, yFor(latest)));
  ctx.strokeStyle = "rgba(34, 197, 94, 0.35)";
  ctx.setLineDash([3, 3]);
  ctx.beginPath();
  ctx.moveTo(0, latestY);
  ctx.lineTo(plotW, latestY);
  ctx.stroke();
  ctx.setLineDash([]);

  ctx.fillStyle = "#22c55e";
  const pillX = plotW + 2;
  const pillY = latestY - 9;
  const pillW = axisW - 2;
  const pillH = 18;
  ctx.beginPath();
  ctx.roundRect(pillX, pillY, pillW, pillH, 4);
  ctx.fill();

  ctx.fillStyle = "#03150a";
  ctx.font = '700 9.5px "DM Mono", monospace';
  const latestDec = latest < 1 ? 4 : latest < 500 ? 2 : 2;
  ctx.fillText(formatNumber(latest, latestDec), pillX + 4, latestY);
}

/* ── Canvas Rendering: RSI(14) Sub-Chart ── */
function drawRsiChart() {
  const canvas = $("rsiCanvas");
  if (!canvas || !canvas.parentElement || !state.rsiHistory.length) return;

  const rect = canvas.parentElement.getBoundingClientRect();
  if (rect.width === 0 || rect.height === 0) return;

  const dpr = window.devicePixelRatio || 1;
  canvas.width = Math.floor(rect.width * dpr);
  canvas.height = Math.floor(rect.height * dpr);
  const ctx = canvas.getContext("2d");
  if (!ctx) return;
  ctx.scale(dpr, dpr);

  const w = rect.width;
  const h = rect.height;
  const axisW = 30;
  const plotW = Math.max(60, w - axisW);
  const yForRsi = v => 6 + ((90 - v) / 80) * (h - 12);

  ctx.clearRect(0, 0, w, h);

  // Reference bands: 70, 50, 30
  ctx.font = '600 9.5px "DM Mono", monospace';
  ctx.textBaseline = "middle";
  for (const lvl of [70, 50, 30]) {
    const y = yForRsi(lvl);
    ctx.strokeStyle = lvl === 50 ? "rgba(148, 163, 184, 0.22)" : "rgba(192, 132, 252, 0.24)";
    ctx.setLineDash(lvl === 50 ? [] : [3, 3]);
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(0, y);
    ctx.lineTo(plotW, y);
    ctx.stroke();
    ctx.setLineDash([]);

    ctx.fillStyle = "#94a3b8";
    ctx.fillText(String(lvl), plotW + 6, y);
  }

  // Glowing purple RSI line
  const step = plotW / Math.max(1, state.rsiHistory.length - 1);
  ctx.beginPath();
  state.rsiHistory.forEach((val, idx) => {
    const x = idx * step;
    const y = yForRsi(val);
    if (idx === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  });
  ctx.strokeStyle = "#c084fc";
  ctx.lineWidth = 2;
  ctx.shadowColor = "rgba(192, 132, 252, 0.7)";
  ctx.shadowBlur = 8;
  ctx.stroke();
  ctx.shadowBlur = 0;
}

/* ── Canvas Rendering: Live Market Overview Sparklines ── */
function drawSparkline(sym) {
  const canvas = $(`spark-${sym}`);
  if (!canvas || !canvas.parentElement) return;
  const points = state.sparklinesUsd[sym] || [];
  if (points.length < 2) return;

  const rect = canvas.parentElement.getBoundingClientRect();
  if (rect.width === 0 || rect.height === 0) return;

  const dpr = window.devicePixelRatio || 1;
  canvas.width = Math.floor(rect.width * dpr);
  canvas.height = Math.floor(rect.height * dpr);
  const ctx = canvas.getContext("2d");
  if (!ctx) return;
  ctx.scale(dpr, dpr);

  const w = rect.width;
  const h = rect.height;
  const min = Math.min(...points);
  const max = Math.max(...points);
  const span = max - min || 1;
  const isPos = (state.changes24h[sym] || 0) >= 0;
  const lineColor = isPos ? "#22c55e" : "#f43f5e";

  ctx.clearRect(0, 0, w, h);

  const coords = points.map((p, idx) => ({
    x: (idx / (points.length - 1)) * w,
    y: h - 6 - ((p - min) / span) * (h - 14),
  }));

  // Gradient area fill
  const grad = ctx.createLinearGradient(0, 0, 0, h);
  grad.addColorStop(0, isPos ? "rgba(34, 197, 94, 0.42)" : "rgba(244, 63, 94, 0.42)");
  grad.addColorStop(1, "rgba(34, 197, 94, 0)");

  ctx.beginPath();
  ctx.moveTo(coords[0].x, h);
  coords.forEach(pt => ctx.lineTo(pt.x, pt.y));
  ctx.lineTo(coords[coords.length - 1].x, h);
  ctx.closePath();
  ctx.fillStyle = grad;
  ctx.fill();

  // Stroke line
  ctx.beginPath();
  coords.forEach((pt, idx) => {
    if (idx === 0) ctx.moveTo(pt.x, pt.y);
    else ctx.lineTo(pt.x, pt.y);
  });
  ctx.strokeStyle = lineColor;
  ctx.lineWidth = 2.4;
  ctx.shadowColor = isPos ? "rgba(74, 222, 128, 0.75)" : "rgba(244, 63, 94, 0.75)";
  ctx.shadowBlur = 8;
  ctx.stroke();
  ctx.shadowBlur = 0;
}

/* ── UI Synchronization ── */
function updateSandboxMeta() {
  const quoteCurr = getQuoteCurrency();
  const lastCandle = state.candles[state.candles.length - 1];
  const priceUsd = lastCandle ? lastCandle.close : state.pricesUsd[state.pair];
  const converted = convertPrice(priceUsd, quoteCurr);
  const dec = converted < 1 ? 4 : 2;
  const chg = state.changes24h[state.pair] || 0;
  const rsi = state.rsiHistory[state.rsiHistory.length - 1] || 55;

  const pairEl = $("chartPairLabel");
  const priceEl = $("chartPriceVal");
  const chgEl = $("chartChangeVal");
  const rsiEl = $("rsiValue");
  const rsiTag = $("rsiGuardTag");
  const readoutEl = $("simReadout");

  if (pairEl) pairEl.textContent = `${state.pair}/${quoteCurr} (Sim)`;
  if (priceEl) priceEl.textContent = formatNumber(converted, dec);
  if (chgEl) {
    chgEl.textContent = `${chg >= 0 ? "+" : ""}${chg.toFixed(2)}%`;
    chgEl.className = `cc-chart-change ${chg >= 0 ? "pos" : "neg"}`;
  }
  if (rsiEl) rsiEl.textContent = rsi.toFixed(1);

  let guardLabel = "RSI Neutral";
  if (rsiTag) {
    if (rsi >= 70) {
      guardLabel = "Exit-Only Guard";
      rsiTag.textContent = "OVERBOUGHT GUARD";
      rsiTag.className = "cc-rsi-tag high";
    } else if (rsi <= 30) {
      guardLabel = "Oversold Entry Zone";
      rsiTag.textContent = "OVERSOLD ZONE";
      rsiTag.className = "cc-rsi-tag low";
    } else {
      guardLabel = "RSI Neutral";
      rsiTag.textContent = "GUARD OK";
      rsiTag.className = "cc-rsi-tag ok";
    }
  }

  if (readoutEl) {
    const eqText = `${formatMoney(state.paperEquityUsd, quoteCurr)} ${quoteCurr}`;
    readoutEl.textContent = "";
    readoutEl.append(
      document.createTextNode("Guard: "),
      Object.assign(document.createElement("strong"), { textContent: guardLabel }),
      document.createTextNode(` · Paper Equity ${eqText}`)
    );
  }
}

function updateOverviewCards() {
  for (const sym of ["BTC", "ETH", "ZEC"]) {
    const pairLabel = document.querySelector(`[data-coin-pair="${sym}"]`);
    const priceEl = $(`price-${sym}`);
    const chgEl = $(`change-${sym}`);
    const card = document.querySelector(`[data-coin-card="${sym}"]`);

    if (pairLabel) pairLabel.textContent = `${sym} / ${state.currency}`;
    if (priceEl) priceEl.textContent = formatMoney(state.pricesUsd[sym], state.currency);
    if (chgEl) {
      const c = state.changes24h[sym] || 0;
      chgEl.textContent = `${c >= 0 ? "+" : ""}${c.toFixed(2)}% ${c >= 0 ? "▲" : "▼"}`;
      chgEl.className = `cc-coin-change ${c >= 0 ? "pos" : "neg"}`;
    }
    if (card) {
      card.classList.toggle("active", state.pair === sym);
    }
    drawSparkline(sym);
  }
}

function updatePairDropdownLabels() {
  const quoteCurr = getQuoteCurrency();
  const select = $("simPairSelect");
  if (!select) return;
  for (const opt of select.options) {
    opt.textContent = `${opt.value}/${quoteCurr}`;
  }
}

function selectPair(sym) {
  if (!(sym in state.pricesUsd)) return;
  state.pair = sym;
  const select = $("simPairSelect");
  if (select) select.value = sym;
  buildCandlesForPair(sym);
  updateSandboxMeta();
  updateOverviewCards();
  drawSandboxChart();
  drawRsiChart();
}

function toggleSimulation() {
  state.runningSim = !state.runningSim;
  const btn = $("runSimBtn");
  const icon = $("runSimIcon");
  const label = $("runSimLabel");
  const statusText = $("simStatusText");

  if (btn) {
    btn.classList.toggle("running", state.runningSim);
    btn.setAttribute("aria-pressed", String(state.runningSim));
  }
  if (icon) icon.textContent = state.runningSim ? "❚❚" : "▶";
  if (label) label.textContent = state.runningSim ? "Pause Simulation" : "Run Simulation";
  if (statusText) statusText.textContent = state.runningSim ? "SIM RUNNING" : "LIVE SIM";

  restartSimTimer();
  showToast(
    state.runningSim
      ? `Adaptive Agent simulator running on ${state.pair}/${getQuoteCurrency()} (${state.timeframe}).`
      : "Adaptive Agent simulation paused."
  );
}

function restartSimTimer() {
  if (state.simTimer) window.clearInterval(state.simTimer);
  const ms = state.runningSim ? 700 : 2800;
  state.simTimer = window.setInterval(stepSimulationCandle, ms);
}

/* ── Live Market Data & Affiliate Hydration ── */
async function hydrateLiveFeeds() {
  // 1. Live USD/CAD exchange rate
  try {
    const fxRes = await fetch("/api/mining/fx", { cache: "no-store" });
    if (fxRes.ok) {
      const fx = await fxRes.json();
      if (Number.isFinite(fx?.usdToCad) && fx.usdToCad > 0.5) {
        state.usdToCad = fx.usdToCad;
      }
    }
  } catch {
    // Keep baseline CAD rate
  }

  // 2. Live BTC, ETH, ZEC, SOL, KAS spot prices & 7D sparklines
  let liveLoaded = false;
  try {
    const cgUrl =
      "https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd&ids=bitcoin,ethereum,zcash,solana,kaspa&sparkline=true&price_change_percentage=24h";
    const res = await fetch(cgUrl, { cache: "no-store" });
    if (res.ok) {
      const rows = await res.json();
      if (Array.isArray(rows) && rows.length) {
        for (const row of rows) {
          const sym = String(row.symbol || "").toUpperCase();
          if (sym in state.pricesUsd && Number.isFinite(row.current_price) && row.current_price > 0) {
            state.pricesUsd[sym] = row.current_price;
            if (Number.isFinite(row.price_change_percentage_24h)) {
              state.changes24h[sym] = row.price_change_percentage_24h;
            }
            const spark = row.sparkline_in_7d?.price;
            if (Array.isArray(spark) && spark.length > 6) {
              state.sparklinesUsd[sym] = spark.slice(-28);
            }
            liveLoaded = true;
          }
        }
      }
    }
  } catch {
    // Fall back to /api/markets
  }

  if (!liveLoaded) {
    try {
      const res = await fetch("/api/markets", { cache: "no-store" });
      if (res.ok) {
        const data = await res.json();
        if (Array.isArray(data?.coins)) {
          for (const coin of data.coins) {
            const sym = String(coin.symbol || "").toUpperCase();
            if (sym in state.pricesUsd && Number.isFinite(coin.price) && coin.price > 0) {
              state.pricesUsd[sym] = coin.price;
              if (Number.isFinite(coin.change)) state.changes24h[sym] = coin.change;
              if (Array.isArray(coin.sparkline) && coin.sparkline.length > 4) {
                state.sparklinesUsd[sym] = coin.sparkline.slice(-28);
              }
              liveLoaded = true;
            }
          }
        }
      }
    } catch {
      // Keep graceful baseline quotes
    }
  }

  if (liveLoaded) {
    const status = $("liveFeedStatus");
    if (status) status.textContent = "Live Data";
    buildCandlesForPair(state.pair);
    updateSandboxMeta();
    updateOverviewCards();
    drawSandboxChart();
    drawRsiChart();
  }

  // 3. Hydrate exchange partner affiliate URLs from /api/affiliates
  try {
    const affRes = await fetch("/api/affiliates", { cache: "no-store" });
    if (affRes.ok) {
      const aff = await affRes.json();
      const partners = [...(aff.partners || []), ...(aff.canadianOnRamps || [])];
      const byId = new Map(partners.map(p => [p.id, p.url]));
      document.querySelectorAll("[data-partner-id]").forEach(link => {
        const id = link.getAttribute("data-partner-id");
        const url = byId.get(id);
        if (url && /^https:\/\//i.test(url)) {
          link.setAttribute("href", url);
        }
      });
    }
  } catch {
    // Keep official exchange URLs
  }
}

/* ── Bootstrap ── */
function init() {
  // Mobile menu toggle
  const menuBtn = $("ccMenuToggle");
  const mobileMenu = $("ccMobileMenu");
  menuBtn?.addEventListener("click", () => {
    const isHidden = mobileMenu.classList.toggle("hidden");
    menuBtn.setAttribute("aria-expanded", String(!isHidden));
  });

  // Exchange / Pair / Timeframe controls
  $("simExchangeSelect")?.addEventListener("change", e => {
    state.exchange = e.target.value;
    updatePairDropdownLabels();
    updateSandboxMeta();
    drawSandboxChart();
  });

  $("simPairSelect")?.addEventListener("change", e => {
    selectPair(e.target.value);
  });

  $("simTimeframeSelect")?.addEventListener("change", e => {
    state.timeframe = e.target.value;
    buildCandlesForPair(state.pair);
    updateSandboxMeta();
    drawSandboxChart();
    drawRsiChart();
  });

  $("runSimBtn")?.addEventListener("click", toggleSimulation);

  $("toggleChartModeBtn")?.addEventListener("click", () => {
    state.chartMode = state.chartMode === "candles" ? "line" : "candles";
    drawSandboxChart();
    showToast(`Switched simulator chart to ${state.chartMode === "candles" ? "Candlesticks" : "Price Line"}.`);
  });

  $("resetSimBtn")?.addEventListener("click", () => {
    state.paperEquityUsd = 17921.15;
    buildCandlesForPair(state.pair);
    updateSandboxMeta();
    drawSandboxChart();
    drawRsiChart();
    showToast("Sandbox simulator reset.");
  });

  // Currency toggle
  $("currencyToggleBtn")?.addEventListener("click", () => {
    state.currency = state.currency === "CAD" ? "USD" : "CAD";
    const btn = $("currencyToggleBtn");
    if (btn) btn.textContent = state.currency;
    updatePairDropdownLabels();
    updateOverviewCards();
    updateSandboxMeta();
    drawSandboxChart();
  });

  // Clicking a Live Market Overview coin card loads it into Sandbox
  document.querySelectorAll("[data-coin-card]").forEach(card => {
    card.addEventListener("click", () => {
      const sym = card.getAttribute("data-coin-card");
      selectPair(sym);
      showToast(`Loaded ${sym}/${getQuoteCurrency()} into Adaptive Agent Sandbox.`);
    });
  });

  // Initial render
  buildCandlesForPair(state.pair);
  updatePairDropdownLabels();
  updateSandboxMeta();
  updateOverviewCards();
  requestAnimationFrame(() => {
    drawSandboxChart();
    drawRsiChart();
    for (const sym of ["BTC", "ETH", "ZEC"]) drawSparkline(sym);
  });

  window.addEventListener("resize", () => {
    drawSandboxChart();
    drawRsiChart();
    for (const sym of ["BTC", "ETH", "ZEC"]) drawSparkline(sym);
  });

  restartSimTimer();
  hydrateLiveFeeds();
}

if (typeof document !== "undefined") {
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
}
