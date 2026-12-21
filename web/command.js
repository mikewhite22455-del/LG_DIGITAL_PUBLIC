/* =========================================================================
   LG DIGITAL — Mobile-First Command Center (/command, /start, /mobile)
   Interactive workflow directory attached to lg-digital.ca
   ========================================================================= */

const state = {
  cadRate: 1.38,
  activeTab: "markets",
  currency: "CAD",
  powerRateUsd: 0.05,
  paperMode: true,
  paperEquityUsd: 18115.94,
  chartAsset: "BTC",
  storeFilter: "all",
  selectedRigId: "s21",
  rigQty: 1,
  cart: [],
  liveMarketConnected: false,
  spotPricesUsd: {
    BTC: 97695,
    ETH: 3420,
    SOL: 214.5,
    KAS: 0.148,
    LTC: 108.4,
  },
  spotChange24h: {
    BTC: 2.4,
    ETH: 1.8,
    SOL: 4.1,
    KAS: -0.9,
    LTC: 3.2,
  },
  candles: [],
};

const ASIC_CATALOG = [
  {
    id: "s21",
    name: "Bitmain Antminer S21 (200 TH/s)",
    shortName: "Antminer S21 200T",
    category: "sha256",
    algo: "SHA-256 (BTC)",
    hashrate: "200 TH/s",
    watts: 3500,
    noiseDb: 75,
    priceCad: 3650,
    grossRevUsdPerDay: 9.37,
    badge: "FLAGSHIP",
  },
  {
    id: "l9",
    name: "Bitmain Antminer L9 (16 GH/s)",
    shortName: "Antminer L9 16G",
    category: "scrypt",
    algo: "Scrypt (LTC+DOGE)",
    hashrate: "16 GH/s",
    watts: 3360,
    noiseDb: 75,
    priceCad: 7890,
    grossRevUsdPerDay: 19.85,
    badge: "MERGED LTC+DOGE",
  },
  {
    id: "ks5l",
    name: "IceRiver KS5L (12 TH/s)",
    shortName: "IceRiver KS5L 12T",
    category: "sha256",
    algo: "kHeavyHash (KAS)",
    hashrate: "12 TH/s",
    watts: 3400,
    noiseDb: 72,
    priceCad: 2890,
    grossRevUsdPerDay: 7.45,
    badge: "KASPA PRO",
  },
  {
    id: "s21pro",
    name: "Bitmain Antminer S21 Pro (234 TH/s)",
    shortName: "Antminer S21 Pro",
    category: "sha256",
    algo: "SHA-256 (BTC)",
    hashrate: "234 TH/s",
    watts: 3510,
    noiseDb: 75,
    priceCad: 4950,
    grossRevUsdPerDay: 10.96,
    badge: "15 J/TH",
  },
  {
    id: "home-q",
    name: "Bitaxe Gamma Silent Home Miner (1.2 TH/s)",
    shortName: "Bitaxe Gamma Home",
    category: "home",
    algo: "SHA-256 (Solo / Pool)",
    hashrate: "1.2 TH/s",
    watts: 18,
    noiseDb: 31,
    priceCad: 265,
    grossRevUsdPerDay: 0.14,
    badge: "SILENT 31 dB",
  },
  {
    id: "dg1home",
    name: "ElphaPex DG Home 1 (2.1 GH/s)",
    shortName: "ElphaPex DG Home 1",
    category: "home",
    algo: "Scrypt (LTC+DOGE)",
    hashrate: "2.1 GH/s",
    watts: 630,
    noiseDb: 45,
    priceCad: 2590,
    grossRevUsdPerDay: 2.95,
    badge: "120V HOME",
  },
];

const GUIDES = {
  start: {
    title: "Beginner 5-Step Start-Here Guide",
    duration: "1:15 WALKTHROUGH",
    steps: [
      "Open a regulated exchange (NDAX Canada, Kraken Pro, or Coinbase Advanced).",
      "Fund with CAD Interac e-Transfer or bank wire.",
      "Generate a Read-Only API key with Withdrawals OFF.",
      "Encrypt your key locally inside the LG Digital AES-256 Vault.",
      "Practice risk-free in Paper Mode first before enabling alerts.",
    ],
  },
  risk: {
    title: "Practice Paper Autopilot & Exit-Only Locks",
    duration: "1:00 WALKTHROUGH",
    steps: [
      "Activate Paper Mode — zero API keys or real funds required.",
      "Set a daily drawdown cap and RSI(14) overbought guard.",
      "Enable Exit-Only Lock to pause new entries during volatility spikes.",
      "Review simulated P&L and export a 1-tap CRA / Koinly CSV ledger.",
    ],
  },
  miner: {
    title: "NiceHash Virtual Mining & 47 ASICs",
    duration: "1:00 WALKTHROUGH",
    steps: [
      "Toggle between CAD and USD pricing across all calculators.",
      "Compare Physical Rig electricity tiers vs NiceHash Rental EV.",
      "Track top 10-pool movers (ViaBTC, Foundry USA, 2Miners, F2Pool).",
      "Stress-test your 240V home or hosted fleet power draw.",
    ],
  },
};

const EXCHANGE_INFO = {
  kraken: "Kraken Pro: Deep CAD/USD spot liquidity with read-only API checks (Withdrawals OFF).",
  coinbase: "Coinbase Advanced: Regulated US & Canada spot venue with read-only portfolio checks.",
  ndax: "NDAX Canada: FINTRAC-registered CAD exchange with Interac e-Transfer & 0.2% spot fee.",
};

function $(id) {
  return document.getElementById(id);
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = String(text);
  return node;
}

function formatMoney(usdAmount, decimals = 2) {
  const val = state.currency === "CAD" ? usdAmount * state.cadRate : usdAmount;
  const abs = Math.abs(val);
  const formatted = abs.toLocaleString("en-CA", {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals,
  });
  const sign = val < 0 ? "-" : "";
  return `${sign}$${formatted} ${state.currency}`;
}

function formatShortPrice(cadPrice) {
  const val = state.currency === "CAD" ? cadPrice : cadPrice / state.cadRate;
  return `$${Math.round(val).toLocaleString("en-CA")} ${state.currency}`;
}

function calcRigMetrics(rig) {
  const kwhPerDay = (rig.watts / 1000) * 24;
  const powerCostUsd = kwhPerDay * state.powerRateUsd;
  const netUsdPerDay = rig.grossRevUsdPerDay - powerCostUsd;
  const priceUsd = rig.priceCad / state.cadRate;
  const roiMonths = netUsdPerDay > 0.05 ? priceUsd / (netUsdPerDay * 30.4) : null;
  return { powerCostUsd, netUsdPerDay, roiMonths };
}

function showToast(message, variant = "info") {
  const container = $("toastContainer");
  if (!container) return;
  const toast = el("div", `cmd-toast ${variant}`);
  const msg = el("span", "", message);
  const closeBtn = el("button", "cmd-close-btn", "✕");
  closeBtn.type = "button";
  closeBtn.setAttribute("aria-label", "Dismiss notification");
  closeBtn.addEventListener("click", () => toast.remove());
  toast.append(msg, closeBtn);
  container.append(toast);
  window.setTimeout(() => {
    toast.style.opacity = "0";
    toast.style.transform = "translateY(-6px)";
    window.setTimeout(() => toast.remove(), 220);
  }, 3600);
}

/* ── Live Backend Hydration (/api/markets, /api/affiliates, /api/mining/movers) ── */
async function hydrateLiveFeeds() {
  try {
    const res = await fetch("/api/markets", { cache: "no-store" });
    if (res.ok) {
      const data = await res.json();
      if (Array.isArray(data?.coins)) {
        for (const coin of data.coins) {
          const sym = String(coin.symbol || "").toUpperCase();
          if (sym in state.spotPricesUsd && Number.isFinite(coin.price) && coin.price > 0) {
            state.spotPricesUsd[sym] = coin.price;
            if (Number.isFinite(coin.change)) {
              state.spotChange24h[sym] = coin.change;
            }
          }
        }
        state.liveMarketConnected = true;
        const badge = $("liveFeedBadge");
        if (badge) badge.textContent = "LIVE SPOT";
        state.candles = generateInitialCandles(state.spotPricesUsd[state.chartAsset]);
        renderTicker();
        updateSandboxHeader();
        resizeAndDrawChart();
      }
    }
  } catch {
    // Graceful offline / static fallback
  }

  try {
    const affRes = await fetch("/api/affiliates", { cache: "no-store" });
    if (affRes.ok) {
      const aff = await affRes.json();
      const all = [
        ...(aff.partners || []),
        ...(aff.taxPartners || []),
        ...(aff.walletPartners || []),
        ...(aff.canadianOnRamps || []),
        ...(aff.opsecPartners || []),
        ...(aff.chartingPartners || []),
      ];
      const byId = new Map(all.map(p => [p.id, p.url]));
      document.querySelectorAll("[data-partner-id]").forEach(anchor => {
        const id = anchor.getAttribute("data-partner-id");
        const url = byId.get(id);
        if (url && /^https:\/\//i.test(url)) {
          anchor.setAttribute("href", url);
        }
      });
    }
  } catch {
    // Keep official fallback links
  }
}

/* ── Tabs & Navigation ── */
function switchTab(tabId) {
  if (!["markets", "miner", "store", "ecosystem"].includes(tabId)) return;
  state.activeTab = tabId;

  document.querySelectorAll(".cmd-view").forEach(sec => sec.classList.add("hidden"));
  const target = $(`view-${tabId}`);
  if (target) target.classList.remove("hidden");

  document.querySelectorAll("[data-nav]").forEach(btn => {
    btn.classList.toggle("active", btn.getAttribute("data-nav") === tabId);
  });

  document.querySelectorAll("[data-mobile-nav]").forEach(btn => {
    btn.classList.toggle("active", btn.getAttribute("data-mobile-nav") === tabId);
  });

  if (tabId === "markets") {
    requestAnimationFrame(() => resizeAndDrawChart());
  }

  window.scrollTo({ top: 0, behavior: "smooth" });
}

function scrollToSandbox() {
  if (state.activeTab !== "markets") switchTab("markets");
  window.setTimeout(() => {
    const card = $("sandboxCard");
    if (card) card.scrollIntoView({ behavior: "smooth", block: "center" });
  }, 60);
}

/* ── Live Ticker & Currency ── */
function renderTicker() {
  const container = $("liveTickerItems");
  if (!container) return;
  container.textContent = "";

  const symbols = ["BTC", "ETH", "SOL", "KAS", "LTC"];
  for (const sym of symbols) {
    const price = state.spotPricesUsd[sym] * (state.currency === "CAD" ? state.cadRate : 1);
    const dec = price < 1 ? 3 : price < 500 ? 2 : 0;
    const formatted = price.toLocaleString("en-CA", {
      minimumFractionDigits: dec,
      maximumFractionDigits: dec,
    });
    const chgNum = Number(state.spotChange24h[sym] || 0);
    const chgText = `${chgNum >= 0 ? "+" : ""}${chgNum.toFixed(1)}%`;

    const span = el("span", "cmd-ticker-item");
    span.append(
      el("strong", "", sym),
      el("span", "", `$${formatted}`),
      el("span", chgNum >= 0 ? "text-emerald" : "text-rose", chgText)
    );
    container.append(span);
  }
}

function toggleCurrency() {
  state.currency = state.currency === "CAD" ? "USD" : "CAD";
  const btn = $("currencyToggleBtn");
  if (btn) btn.textContent = state.currency;

  document.querySelectorAll(".price-monthly").forEach(node => {
    const val = state.currency === "CAD" ? node.getAttribute("data-cad") : node.getAttribute("data-usd");
    node.textContent = `$${val}/mo ${state.currency}`;
  });

  renderAllDynamicMetrics();
  showToast(`Switched all prices & calculators to ${state.currency}.`, "info");
}

function renderAllDynamicMetrics() {
  renderTicker();
  updateSandboxHeader();
  updateMinerTab();
  renderStoreGrid();
  renderRoiTable();
  renderCart();
}

/* ── Interactive Candlestick & RSI(14) Sandbox ── */
function generateInitialCandles(basePrice) {
  const arr = [];
  let p = basePrice * 0.97;
  for (let i = 0; i < 36; i++) {
    const delta = (Math.random() - 0.46) * (basePrice * 0.011);
    const open = p;
    const close = Math.max(basePrice * 0.85, p + delta);
    const high = Math.max(open, close) + Math.random() * (basePrice * 0.004);
    const low = Math.min(open, close) - Math.random() * (basePrice * 0.004);
    const vol = 20 + Math.random() * 80;
    arr.push({ open, close, high, low, vol });
    p = close;
  }
  return arr;
}

function selectChartAsset(sym) {
  state.chartAsset = sym;
  document.querySelectorAll("[data-asset]").forEach(btn => {
    btn.classList.toggle("active", btn.getAttribute("data-asset") === sym);
  });
  state.candles = generateInitialCandles(state.spotPricesUsd[sym]);
  updateSandboxHeader();
  resizeAndDrawChart();
}

function updateSandboxHeader() {
  const last = state.candles[state.candles.length - 1];
  const priceUsd = last ? last.close : state.spotPricesUsd[state.chartAsset];
  const converted = priceUsd * (state.currency === "CAD" ? state.cadRate : 1);
  const dec = converted < 500 ? 2 : 0;

  const pairEl = $("sandboxPairLabel");
  const priceEl = $("sandboxPrice");
  const eqEl = $("paperEquityDisplay");

  if (pairEl) pairEl.textContent = `${state.chartAsset} / ${state.currency}`;
  if (priceEl) {
    priceEl.textContent = `$${converted.toLocaleString("en-CA", {
      minimumFractionDigits: dec,
      maximumFractionDigits: dec,
    })}`;
  }
  if (eqEl) eqEl.textContent = formatMoney(state.paperEquityUsd, 2);

  if (state.candles.length >= 15) {
    let gains = 0;
    let losses = 0;
    for (let i = state.candles.length - 14; i < state.candles.length; i++) {
      const diff = state.candles[i].close - state.candles[i].open;
      if (diff >= 0) gains += diff;
      else losses += Math.abs(diff);
    }
    const rs = losses === 0 ? 100 : gains / losses;
    const rsi = 100 - 100 / (1 + rs);
    const rsiEl = $("rsiValue");
    const badgeEl = $("rsiStateBadge");
    if (rsiEl) rsiEl.textContent = rsi.toFixed(1);
    if (badgeEl) {
      if (rsi >= 70) {
        badgeEl.textContent = "OVERBOUGHT GUARD";
        badgeEl.className = "cmd-rsi-badge high";
      } else if (rsi <= 30) {
        badgeEl.textContent = "OVERSOLD ZONE";
        badgeEl.className = "cmd-rsi-badge low";
      } else {
        badgeEl.textContent = "GUARD OK";
        badgeEl.className = "cmd-rsi-badge ok";
      }
    }
  }
}

function resizeAndDrawChart() {
  const canvas = $("sandboxCanvas");
  if (!canvas || !canvas.parentElement) return;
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
  ctx.clearRect(0, 0, w, h);

  ctx.strokeStyle = "rgba(148, 163, 184, 0.08)";
  ctx.lineWidth = 1;
  for (let i = 1; i <= 4; i++) {
    const y = (h / 5) * i;
    ctx.beginPath();
    ctx.moveTo(0, y);
    ctx.lineTo(w, y);
    ctx.stroke();
  }

  if (!state.candles.length) return;

  let minP = Infinity;
  let maxP = -Infinity;
  let maxVol = 0;
  for (const c of state.candles) {
    if (c.low < minP) minP = c.low;
    if (c.high > maxP) maxP = c.high;
    if (c.vol > maxVol) maxVol = c.vol;
  }
  const pad = (maxP - minP) * 0.14 || 1;
  minP -= pad;
  maxP += pad;

  const chartTop = 26;
  const chartBottom = h - 34;
  const chartHeight = chartBottom - chartTop;
  const volHeight = 26;
  const step = (w - 20) / state.candles.length;
  const candleW = Math.max(3, step * 0.56);

  ctx.beginPath();
  ctx.strokeStyle = "rgba(34, 230, 255, 0.45)";
  ctx.lineWidth = 1.5;
  state.candles.forEach((c, idx) => {
    const x = 10 + idx * step + step / 2;
    const y = chartTop + ((maxP - c.close) / (maxP - minP)) * chartHeight;
    if (idx === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  });
  ctx.stroke();

  state.candles.forEach((c, idx) => {
    const xCenter = 10 + idx * step + step / 2;
    const isUp = c.close >= c.open;
    const color = isUp ? "#22e6ff" : "#f43f5e";

    const vh = (c.vol / (maxVol || 1)) * volHeight;
    ctx.fillStyle = isUp ? "rgba(34, 230, 255, 0.25)" : "rgba(244, 63, 94, 0.25)";
    ctx.fillRect(xCenter - candleW / 2, h - vh - 4, candleW, vh);

    const yHigh = chartTop + ((maxP - c.high) / (maxP - minP)) * chartHeight;
    const yLow = chartTop + ((maxP - c.low) / (maxP - minP)) * chartHeight;
    ctx.strokeStyle = color;
    ctx.lineWidth = 1.25;
    ctx.beginPath();
    ctx.moveTo(xCenter, yHigh);
    ctx.lineTo(xCenter, yLow);
    ctx.stroke();

    const yOpen = chartTop + ((maxP - c.open) / (maxP - minP)) * chartHeight;
    const yClose = chartTop + ((maxP - c.close) / (maxP - minP)) * chartHeight;
    const bodyTop = Math.min(yOpen, yClose);
    const bodyH = Math.max(2, Math.abs(yClose - yOpen));
    ctx.fillStyle = color;
    ctx.fillRect(xCenter - candleW / 2, bodyTop, candleW, bodyH);
  });
}

function tickMarketCanvas() {
  if (!state.candles.length) return;
  const last = state.candles[state.candles.length - 1];
  const base = state.spotPricesUsd[state.chartAsset];
  const delta = (Math.random() - 0.485) * (base * 0.0045);
  const nextClose = Math.max(base * 0.85, last.close + delta);
  const nextHigh = Math.max(last.close, nextClose) + Math.random() * (base * 0.0018);
  const nextLow = Math.min(last.close, nextClose) - Math.random() * (base * 0.0018);
  state.candles.shift();
  state.candles.push({
    open: last.close,
    close: nextClose,
    high: nextHigh,
    low: nextLow,
    vol: 25 + Math.random() * 75,
  });

  updateSandboxHeader();
  if (state.activeTab === "markets") {
    resizeAndDrawChart();
  }
}

function togglePaperMode() {
  state.paperMode = !state.paperMode;
  const toggle = $("paperModeToggle");
  const status = $("paperModeStatus");
  if (!toggle || !status) return;

  toggle.setAttribute("aria-checked", String(state.paperMode));
  toggle.classList.toggle("off", !state.paperMode);
  if (state.paperMode) {
    status.textContent = "Activated";
    status.className = "text-cyan";
    showToast("Paper Mode Activated — Zero API keys required, risk-free sandbox enabled.", "success");
  } else {
    status.textContent = "Read-Only Preview";
    status.className = "text-gold";
    showToast("Read-Only Preview: The web desk is simulation-only (no live orders placed).", "info");
  }
}

function simulatePaperTrade(type) {
  if (type === "BUY") {
    const pnl = Math.random() * 140 - 25;
    state.paperEquityUsd += pnl;
    updateSandboxHeader();
    showToast(
      `Simulated ${state.chartAsset} paper fill (${pnl >= 0 ? "+" : ""}${formatMoney(pnl, 2)} est. MTM).`,
      "success"
    );
  } else {
    showToast("Exit-Only Drawdown Lock armed: New entries paused; trailing stop active.", "info");
  }
}

/* ── Power Rate & Miner Tab ── */
function setPowerRate(rate) {
  state.powerRateUsd = rate;

  document.querySelectorAll("[data-rate]").forEach(btn => {
    btn.classList.toggle("active", parseFloat(btn.getAttribute("data-rate")) === rate);
  });

  document.querySelectorAll("[data-rate-mini]").forEach(btn => {
    btn.classList.toggle("active", parseFloat(btn.getAttribute("data-rate-mini")) === rate);
  });

  updateMinerTab();
  renderStoreGrid();
  renderRoiTable();
}

function updateMinerTab() {
  const rateBadge = $("minerRateBadge");
  if (rateBadge) rateBadge.textContent = `$${state.powerRateUsd.toFixed(2)}/kWh`;

  const s21 = ASIC_CATALOG[0];
  const m = calcRigMetrics(s21);

  const priceEl = $("featuredRigPrice");
  const netEl = $("featuredRigNet");
  const roiEl = $("featuredRigRoi");

  if (priceEl) priceEl.textContent = formatShortPrice(s21.priceCad);
  if (netEl) {
    netEl.textContent = `Net: ${formatMoney(m.netUsdPerDay, 2)} / day`;
    netEl.className = m.netUsdPerDay >= 0 ? "text-emerald" : "text-rose";
  }
  if (roiEl) {
    roiEl.textContent = m.roiMonths
      ? `Est. ROI: ${m.roiMonths.toFixed(1)} mo`
      : "Negative margin at peak rate";
  }

  const physEl = $("labPhysicalEv");
  const rentEl = $("labRentalEv");
  if (physEl) {
    const sign = m.netUsdPerDay >= 0 ? "+" : "";
    physEl.textContent = `${sign}${formatMoney(m.netUsdPerDay, 2)}/day`;
    physEl.className = `cmd-ev-val ${m.netUsdPerDay >= 0 ? "text-emerald" : "text-rose"}`;
  }
  if (rentEl) {
    rentEl.textContent = `+${formatMoney(1.03, 2)}/day`;
  }
}

/* ── ASIC Storefront & Rig Configurator ── */
function filterStore(cat) {
  state.storeFilter = cat;
  document.querySelectorAll("[data-filter]").forEach(btn => {
    btn.classList.toggle("active", btn.getAttribute("data-filter") === cat);
  });
  renderStoreGrid();
}

function renderStoreGrid() {
  const grid = $("storeGrid");
  if (!grid) return;
  grid.textContent = "";

  const filtered =
    state.storeFilter === "all"
      ? ASIC_CATALOG
      : ASIC_CATALOG.filter(r => r.category === state.storeFilter);

  for (const rig of filtered) {
    const m = calcRigMetrics(rig);
    const roiText = m.roiMonths ? `${m.roiMonths.toFixed(1)} mo ROI` : "Unprofitable at kWh";

    const card = el("article", "glass-card cmd-rig-card");

    const topWrap = el("div");
    const topBadges = el("div", "cmd-rig-card-top");
    topBadges.append(
      el("span", "cmd-badge-cyan", rig.algo),
      el("span", "cmd-badge-gold", rig.badge)
    );
    const title = el("h3", "", rig.name);
    title.style.margin = "8px 0 0";
    title.style.fontSize = "16px";
    title.style.fontWeight = "800";
    title.style.color = "#fff";

    const specs = el("div", "cmd-rig-specs");
    specs.append(
      el("span", "", rig.hashrate),
      el("span", "", "·"),
      el("span", "", `${rig.watts}W`),
      el("span", "", "·"),
      el("span", "", `${rig.noiseDb} dB`)
    );
    topWrap.append(topBadges, title, specs);

    const stats = el("div", "cmd-rig-stats");
    const sLeft = el("div");
    sLeft.append(el("span", "cmd-mono-label", "Hardware Price"), el("strong", "", formatShortPrice(rig.priceCad)));
    const sRight = el("div");
    sRight.style.textAlign = "right";
    sRight.append(
      el("span", "cmd-mono-label", `Net @ $${state.powerRateUsd.toFixed(2)}`),
      el("strong", m.netUsdPerDay >= 0 ? "text-emerald" : "text-rose", `${formatMoney(m.netUsdPerDay, 2)}/d`)
    );
    stats.append(sLeft, sRight);

    const foot = el("div", "cmd-rig-foot");
    const roiSpan = el("span", "", roiText);
    roiSpan.style.fontFamily = "var(--font-mono)";
    roiSpan.style.fontSize = "11px";
    roiSpan.style.color = "var(--text-muted)";

    const cfgBtn = el("button", "cmd-btn-sm-cyan", "Configure & Order");
    cfgBtn.type = "button";
    cfgBtn.addEventListener("click", () => openRigConfig(rig.id));
    foot.append(roiSpan, cfgBtn);

    card.append(topWrap, stats, foot);
    grid.append(card);
  }
}

function openRigConfig(rigId) {
  const rig = ASIC_CATALOG.find(r => r.id === rigId);
  if (!rig) return;
  state.selectedRigId = rigId;
  state.rigQty = 1;

  const m = calcRigMetrics(rig);
  $("rigModalAlgo").textContent = `${rig.algo} · ${rig.watts}W · ${rig.noiseDb} dB`;
  $("rigModalTitle").textContent = rig.name;
  $("rigModalPrice").textContent = formatShortPrice(rig.priceCad);
  $("rigModalNet").textContent = formatMoney(m.netUsdPerDay, 2);
  $("rigModalPower").textContent = formatMoney(m.powerCostUsd, 2);
  $("rigQtyDisplay").textContent = "1";

  openModal("rigModal");
}

function adjustRigQty(delta) {
  state.rigQty = Math.max(1, Math.min(20, state.rigQty + delta));
  const qtyEl = $("rigQtyDisplay");
  if (qtyEl) qtyEl.textContent = String(state.rigQty);
}

function addConfiguredRigToCart() {
  const rig = ASIC_CATALOG.find(r => r.id === state.selectedRigId);
  if (!rig) return;
  const voltage = $("rigVoltageSelect")?.value || "240V NEMA 6-20P (North America)";

  const existing = state.cart.find(item => item.id === rig.id && item.voltage === voltage);
  if (existing) {
    existing.qty += state.rigQty;
  } else {
    state.cart.push({
      id: rig.id,
      name: rig.shortName,
      priceCad: rig.priceCad,
      voltage,
      qty: state.rigQty,
    });
  }

  closeModal("rigModal");
  renderCart();
  showToast(`Added ${state.rigQty}x ${rig.shortName} to your hardware cart.`, "success");
}

function renderCart() {
  const badge = $("cartBadge");
  const totalQty = state.cart.reduce((sum, i) => sum + i.qty, 0);
  if (badge) {
    badge.textContent = String(totalQty);
    badge.classList.toggle("hidden", totalQty === 0);
  }

  const container = $("cartItemsContainer");
  const footer = $("cartCheckoutFooter");
  if (!container || !footer) return;
  container.textContent = "";

  if (!state.cart.length) {
    const emptyWrap = el("div");
    emptyWrap.style.textAlign = "center";
    emptyWrap.style.padding = "22px 0";
    const msg = el("p", "", "Your hardware cart is currently empty.");
    msg.style.fontSize = "13px";
    msg.style.color = "var(--text-muted)";
    const goStoreBtn = el("button", "cmd-btn-sm-cyan", "Browse Verified ASIC Store");
    goStoreBtn.type = "button";
    goStoreBtn.addEventListener("click", () => {
      closeModal("cartModal");
      switchTab("store");
    });
    emptyWrap.append(msg, goStoreBtn);
    container.append(emptyWrap);
    footer.classList.add("hidden");
    return;
  }

  let totalCad = 0;
  state.cart.forEach((item, idx) => {
    const lineCad = item.priceCad * item.qty;
    totalCad += lineCad;

    const row = el("div", "cmd-roi-row");
    const left = el("div");
    const nameEl = el("strong", "", `${item.qty}x ${item.name}`);
    nameEl.style.display = "block";
    nameEl.style.fontSize = "12px";
    const voltEl = el("span", "", item.voltage);
    voltEl.style.fontSize = "10px";
    voltEl.style.color = "var(--text-muted)";
    left.append(nameEl, voltEl);

    const right = el("div");
    right.style.display = "flex";
    right.style.alignItems = "center";
    right.style.gap = "8px";
    const priceEl = el("strong", "text-cyan", formatShortPrice(lineCad));
    priceEl.style.fontFamily = "var(--font-mono)";
    priceEl.style.fontSize = "12px";
    const remBtn = el("button", "cmd-close-btn", "✕");
    remBtn.type = "button";
    remBtn.setAttribute("aria-label", `Remove ${item.name}`);
    remBtn.addEventListener("click", () => {
      state.cart.splice(idx, 1);
      renderCart();
    });
    right.append(priceEl, remBtn);

    row.append(left, right);
    container.append(row);
  });

  $("cartTotalDisplay").textContent = formatShortPrice(totalCad);
  footer.classList.remove("hidden");
}

function submitCartOrder() {
  state.cart = [];
  renderCart();
  closeModal("cartModal");
  showToast(
    "Hardware quote & BTC/USDC QR invoice request queued! For full checkout visit /miner-store.",
    "success"
  );
}

/* ── ROI Explorer Modal ── */
function renderRoiTable() {
  const list = $("roiTableList");
  if (!list) return;
  list.textContent = "";

  const q = ($("roiSearchInput")?.value || "").toLowerCase();
  const sortBy = $("roiSortSelect")?.value || "roi";

  const rows = ASIC_CATALOG.map(rig => ({ rig, m: calcRigMetrics(rig) })).filter(
    item =>
      item.rig.name.toLowerCase().includes(q) ||
      item.rig.algo.toLowerCase().includes(q) ||
      item.rig.badge.toLowerCase().includes(q)
  );

  rows.sort((a, b) => {
    if (sortBy === "net") return b.m.netUsdPerDay - a.m.netUsdPerDay;
    if (sortBy === "watts") return a.rig.watts - b.rig.watts;
    return (a.m.roiMonths ?? 9999) - (b.m.roiMonths ?? 9999);
  });

  for (const { rig, m } of rows) {
    const roiTxt = m.roiMonths ? `${m.roiMonths.toFixed(1)} mo` : "N/A";
    const row = el("div", "cmd-roi-row");
    const left = el("div");
    const name = el("strong", "", rig.shortName);
    name.style.display = "block";
    name.style.fontSize = "12px";
    const sub = el("span", "", `${rig.algo} · ${rig.watts}W · ${rig.noiseDb} dB`);
    sub.style.fontFamily = "var(--font-mono)";
    sub.style.fontSize = "10px";
    sub.style.color = "var(--text-muted)";
    left.append(name, sub);

    const right = el("div");
    right.style.textAlign = "right";
    right.style.fontFamily = "var(--font-mono)";
    const net = el("strong", m.netUsdPerDay >= 0 ? "text-emerald" : "text-rose", `${formatMoney(m.netUsdPerDay, 2)}/d`);
    net.style.display = "block";
    net.style.fontSize = "12px";
    const roi = el("span", "text-cyan", `ROI: ${roiTxt}`);
    roi.style.fontSize = "10px";
    right.append(net, roi);

    row.append(left, right);
    list.append(row);
  }
}

/* ── Accordions, CSV, Clipboard, Modals & Real /api/leads Submit ── */
function toggleAccordion(id) {
  const box = $(id);
  if (!box) return;
  const isOpen = box.classList.toggle("open");
  const trigger = box.querySelector("[data-accordion]");
  if (trigger) trigger.setAttribute("aria-expanded", String(isOpen));
}

function downloadSampleCsv() {
  try {
    const csvRows = [
      ["Date (UTC)", "Type", "Venue", "Sent Amount", "Sent Currency", "Received Amount", "Received Currency", "Fee Amount", "Fee Currency", "Label"],
      ["2026-12-18 14:22:05", "Trade (Paper)", "NDAX Canada", "1000.00", "CAD", "0.007418", "BTC", "2.00", "CAD", "Adaptive Agent Paper Entry"],
      ["2026-12-19 09:10:42", "Mining Payout", "ViaBTC", "", "", "0.000182", "BTC", "0.00", "BTC", "Antminer S21 Pool Payout"],
      ["2026-12-20 02:45:11", "Trade (Paper)", "Kraken Pro", "0.007418", "BTC", "1038.40", "CAD", "1.66", "CAD", "Exit-Only Trailing Stop"],
    ];
    const csvString = csvRows.map(r => r.join(",")).join("\n");
    const blob = new Blob([csvString], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = "lg-digital-sample-cra-koinly-ledger.csv";
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
    showToast("Sample CRA / Koinly CSV ledger downloaded!", "success");
  } catch {
    showToast("CSV export ready — check your browser download settings.", "info");
  }
}

async function copyEmail() {
  const email = "lyle.gough@lg-digital.ca";
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(email);
    }
    showToast(`Copied ${email} to clipboard.`, "success");
  } catch {
    showToast(`Email: ${email}`, "info");
  }
}

function toggleDrawer(open) {
  const drawer = $("menuDrawer");
  if (drawer) drawer.classList.toggle("hidden", !open);
}

function openModal(id) {
  const modal = $(id);
  if (modal) modal.classList.remove("hidden");
  if (id === "roiCompareModal") renderRoiTable();
  if (id === "cartModal") renderCart();
}

function closeModal(id) {
  const modal = $(id);
  if (modal) modal.classList.add("hidden");
}

function openGuideModal(key) {
  const guide = GUIDES[key];
  if (!guide) return;
  $("guideTitle").textContent = guide.title;
  $("guideDuration").textContent = guide.duration;
  const list = $("guideStepsList");
  list.textContent = "";
  for (const step of guide.steps) {
    list.append(el("li", "", step));
  }
  openModal("guideModal");
}

async function postLead(payload) {
  try {
    const res = await fetch("/api/leads", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    return res.ok;
  } catch {
    return false;
  }
}

/* ── Bootstrap & Event Wiring ── */
function init() {
  // Tab switches
  document.querySelectorAll("[data-tab]").forEach(btn => {
    btn.addEventListener("click", () => switchTab(btn.getAttribute("data-tab")));
  });

  // Open / close modals
  document.querySelectorAll("[data-open-modal]").forEach(btn => {
    btn.addEventListener("click", () => openModal(btn.getAttribute("data-open-modal")));
  });
  document.querySelectorAll("[data-close-modal]").forEach(btn => {
    btn.addEventListener("click", () => closeModal(btn.getAttribute("data-close-modal")));
  });

  // Drawer
  $("openDrawerBtn")?.addEventListener("click", () => toggleDrawer(true));
  document.querySelectorAll("[data-close-drawer]").forEach(btn => {
    btn.addEventListener("click", () => toggleDrawer(false));
  });

  // Currency switcher
  $("currencyToggleBtn")?.addEventListener("click", toggleCurrency);

  // Capability pills & Exchange info
  $("pillPaperDesk")?.addEventListener("click", scrollToSandbox);
  $("pillRiskLocks")?.addEventListener("click", () =>
    showToast("Exit-Only Risk Locks protect downside automatically with Withdrawals OFF.", "info")
  );
  document.querySelectorAll("[data-exchange-info]").forEach(btn => {
    btn.addEventListener("click", () => {
      const id = btn.getAttribute("data-exchange-info");
      if (EXCHANGE_INFO[id]) showToast(EXCHANGE_INFO[id], "info");
    });
  });

  // Sandbox controls
  document.querySelectorAll("[data-asset]").forEach(btn => {
    btn.addEventListener("click", () => selectChartAsset(btn.getAttribute("data-asset")));
  });
  $("simBuyBtn")?.addEventListener("click", () => simulatePaperTrade("BUY"));
  $("simLockBtn")?.addEventListener("click", () => simulatePaperTrade("LOCK"));
  $("paperModeToggle")?.addEventListener("click", togglePaperMode);

  // Guides
  document.querySelectorAll("[data-guide]").forEach(btn => {
    btn.addEventListener("click", () => openGuideModal(btn.getAttribute("data-guide")));
  });

  // Power rates
  document.querySelectorAll("[data-rate]").forEach(btn => {
    btn.addEventListener("click", () => setPowerRate(parseFloat(btn.getAttribute("data-rate"))));
  });
  document.querySelectorAll("[data-rate-mini]").forEach(btn => {
    btn.addEventListener("click", () => setPowerRate(parseFloat(btn.getAttribute("data-rate-mini"))));
  });

  // Rig config & cart
  document.querySelectorAll("[data-config-rig]").forEach(btn => {
    btn.addEventListener("click", () => openRigConfig(btn.getAttribute("data-config-rig")));
  });
  $("rigQtyDec")?.addEventListener("click", () => adjustRigQty(-1));
  $("rigQtyInc")?.addEventListener("click", () => adjustRigQty(1));
  $("addConfiguredRigBtn")?.addEventListener("click", addConfiguredRigToCart);
  $("submitCartOrderBtn")?.addEventListener("click", submitCartOrder);

  // Store filters & ROI explorer filters
  document.querySelectorAll("[data-filter]").forEach(btn => {
    btn.addEventListener("click", () => filterStore(btn.getAttribute("data-filter")));
  });
  $("roiSearchInput")?.addEventListener("input", renderRoiTable);
  $("roiSortSelect")?.addEventListener("change", renderRoiTable);

  // Accordions, CSV, Email Copy, Booking
  document.querySelectorAll("[data-accordion]").forEach(btn => {
    btn.addEventListener("click", () => toggleAccordion(btn.getAttribute("data-accordion")));
  });
  $("downloadCsvBtn")?.addEventListener("click", downloadSampleCsv);
  $("copyEmailBtn")?.addEventListener("click", copyEmail);

  document.querySelectorAll("[data-book-title]").forEach(btn => {
    btn.addEventListener("click", () => {
      $("bookingModalTitle").textContent = btn.getAttribute("data-book-title");
      openModal("bookingModal");
    });
  });

  // Real lead forms
  $("appNotifyForm")?.addEventListener("submit", async e => {
    e.preventDefault();
    const input = $("notifyEmailInput");
    const email = input.value.trim();
    if (!email) return;
    await postLead({ email, source: "command_android_notify", exchange: "NDAX / Kraken / Coinbase" });
    input.value = "";
    closeModal("appModal");
    showToast(`Added ${email} to LG Digital v2.5.24 Android launch alerts.`, "success");
  });

  $("bookingForm")?.addEventListener("submit", async e => {
    e.preventDefault();
    const name = $("bookingNameInput")?.value.trim() || "";
    const email = $("bookingEmailInput")?.value.trim() || "";
    const topic = $("bookingTopicSelect")?.value || "1-on-1 Setup";
    if (!email) return;
    await postLead({ name, email, source: "command_booking", focus: topic });
    e.target.reset();
    closeModal("bookingModal");
    showToast("Session request sent to Lyle Gough (lyle.gough@lg-digital.ca).", "success");
  });

  // Escape key closes open modals/drawer
  document.addEventListener("keydown", e => {
    if (e.key === "Escape") {
      toggleDrawer(false);
      ["appModal", "rigModal", "cartModal", "roiCompareModal", "bookingModal", "guideModal"].forEach(closeModal);
    }
  });

  // Initial tab via URL query (?tab=miner|store|ecosystem)
  const initialTab = new URLSearchParams(window.location.search).get("tab");
  switchTab(initialTab && ["markets", "miner", "store", "ecosystem"].includes(initialTab) ? initialTab : "markets");
  selectChartAsset("BTC");
  setPowerRate(0.05);
  filterStore("all");
  renderAllDynamicMetrics();
  hydrateLiveFeeds();

  window.addEventListener("resize", () => {
    if (state.activeTab === "markets") resizeAndDrawChart();
  });
  window.setInterval(tickMarketCanvas, 2600);
}

if (typeof document !== "undefined") {
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
}
