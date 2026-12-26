"use strict";

/* ============================================================================
 * LG Digital Windows Desktop Renderer
 * - Uses window.lgDesktop IPC bridge inside Electron.
 * - Falls back cleanly to a Browser Preview shim when opened as a standalone
 *   review HTML file (never dispatches real orders in browser preview).
 * - Strictly uses safe DOM creation (textContent / createElement — zero innerHTML).
 * ============================================================================ */

(function () {
  const EXCHANGE_LABELS = {
    kraken: "Kraken Pro",
    coinbase: "Coinbase Advanced",
    ndax: "NDAX Canada",
    gemini: "Gemini ActiveTrader",
  };

  const FALLBACK_MARKETS = {
    "BTC/CAD": { price: 132450.0, delta: 2.14, series: [128900, 129450, 130120, 129780, 130950, 131600, 131240, 131980, 132210, 132450] },
    "ETH/CAD": { price: 4920.5, delta: 1.48, series: [4780, 4815, 4802, 4845, 4870, 4862, 4895, 4912, 4904, 4920.5] },
    "SOL/CAD": { price: 274.2, delta: 4.32, series: [256, 259, 261, 260, 264, 268, 267, 271, 273, 274.2] },
    "XRP/CAD": { price: 3.18, delta: -0.65, series: [3.24, 3.22, 3.25, 3.21, 3.19, 3.2, 3.17, 3.16, 3.19, 3.18] },
    "LTC/CAD": { price: 142.5, delta: 1.12, series: [138, 139.2, 139.8, 140.1, 140.6, 141.2, 141.9, 142.5] },
    "DOGE/CAD": { price: 0.442, delta: 3.15, series: [0.415, 0.42, 0.425, 0.422, 0.431, 0.435, 0.439, 0.442] },
    "BTC/USD": { price: 95420.0, delta: 2.08, series: [93100, 93500, 93900, 93720, 94300, 94750, 94610, 95020, 95280, 95420] },
    "ETH/USD": { price: 3542.0, delta: 1.35, series: [3455, 3470, 3464, 3495, 3510, 3504, 3521, 3530, 3528, 3542] },
    "SOL/USD": { price: 198.1, delta: 4.18, series: [185, 188, 190, 189, 192, 194, 195, 197, 198.1] },
    "XRP/USD": { price: 2.29, delta: -0.58, series: [2.33, 2.32, 2.34, 2.31, 2.3, 2.29, 2.28, 2.29] },
    "LTC/USD": { price: 102.9, delta: 1.05, series: [99.8, 100.4, 101.1, 101.5, 102.1, 102.5, 102.9] },
    "DOGE/USD": { price: 0.319, delta: 3.04, series: [0.301, 0.305, 0.309, 0.307, 0.312, 0.315, 0.319] },
  };

  const WALKTHROUGH_STEPS = [
    {
      id: "mining_rig",
      title: "1. Model Your Rig in the Any-Rig Mining Lab",
      desc: "Enter any ASIC, Bitaxe, GPU, or CPU rig + your Ontario/Hydro/custom kWh power rate to compare Direct Pool vs. NiceHash.",
      targetView: "miner",
      cta: "Open Mining Lab",
    },
    {
      id: "paper_trade",
      title: "2. Test USD & CAD Paper Mode First",
      desc: "Run a simulated CAD or USD spot trade on the Adaptive Agent Desk ($10k CAD + $10k USD virtual balances).",
      targetView: "agent",
      cta: "Open Autopilot Desk",
    },
    {
      id: "withdrawals_off",
      title: "3. Encrypt Trade-Only Keys (Withdrawals OFF)",
      desc: "Save Kraken Pro, Coinbase Advanced, NDAX Canada, or Gemini ActiveTrader keys encrypted locally on this PC.",
      targetView: "livegate",
      cta: "Open Key Vault",
    },
    {
      id: "verify_exchanges",
      title: "4. Pass 4-Exchange USD & CAD Certification",
      desc: "Verify Kraken, Coinbase, NDAX, and Gemini across CAD & USD orders, fills, cancels, disconnect recovery, and withdrawal blocks.",
      targetView: "livegate",
      cta: "Run 4-Exchange Checks",
    },
    {
      id: "stripe_membership",
      title: "5. Verify Access & Complete Live Opt-In",
      desc: "In Private Owner Desktop mode, test live exchange connections and type START LIVE to unlock live trading.",
      targetView: "livegate",
      cta: "Open Live Gate",
    },
  ];

  // Browser preview fallback bridge when opened outside Electron (standalone review HTML)
  function createPreviewBridge() {
    const HASHRATE_MULT = { "H/s": 1, "kH/s": 1e3, "MH/s": 1e6, "GH/s": 1e9, "TH/s": 1e12, "PH/s": 1e15 };
    const ALGOS = {
      "SHA-256": { refUnit: "TH/s", usdPerRefUnitDay: 0.054, nicehashMultiplier: 0.985, coins: "BTC / BCH" },
      Scrypt: { refUnit: "GH/s", usdPerRefUnitDay: 1.55, nicehashMultiplier: 0.99, coins: "LTC + DOGE" },
      kHeavyHash: { refUnit: "TH/s", usdPerRefUnitDay: 0.42, nicehashMultiplier: 0.97, coins: "KAS" },
      KawPow: { refUnit: "MH/s", usdPerRefUnitDay: 0.0115, nicehashMultiplier: 1.02, coins: "RVN / NiceHash" },
      Etchash: { refUnit: "MH/s", usdPerRefUnitDay: 0.0085, nicehashMultiplier: 0.98, coins: "ETC" },
      Autolykos2: { refUnit: "MH/s", usdPerRefUnitDay: 0.0042, nicehashMultiplier: 0.97, coins: "ERG" },
      RandomX: { refUnit: "kH/s", usdPerRefUnitDay: 0.048, nicehashMultiplier: 1.01, coins: "XMR (CPU)" },
      Custom: { refUnit: "TH/s", usdPerRefUnitDay: 0.05, nicehashMultiplier: 0.98, coins: "Custom PoW" },
    };
    const PRESETS = [
      { id: "s21_pro", name: "Bitmain Antminer S21 Pro", category: "ASIC", algorithm: "SHA-256", hashrate: 234, unit: "TH/s", watts: 3510, hardwareCostUsd: 4200 },
      { id: "s19k_pro", name: "Bitmain Antminer S19k Pro", category: "ASIC", algorithm: "SHA-256", hashrate: 120, unit: "TH/s", watts: 2760, hardwareCostUsd: 1350 },
      { id: "m60s", name: "MicroBT WhatsMiner M60S", category: "ASIC", algorithm: "SHA-256", hashrate: 186, unit: "TH/s", watts: 3441, hardwareCostUsd: 3100 },
      { id: "antminer_l7", name: "Bitmain Antminer L7", category: "ASIC", algorithm: "Scrypt", hashrate: 9.5, unit: "GH/s", watts: 3425, hardwareCostUsd: 4900 },
      { id: "ks5_pro", name: "Bitmain Antminer KS5 Pro", category: "ASIC", algorithm: "kHeavyHash", hashrate: 21, unit: "TH/s", watts: 3150, hardwareCostUsd: 3800 },
      { id: "bitaxe_gamma", name: "Bitaxe Gamma 601 (Home)", category: "Home Solo", algorithm: "SHA-256", hashrate: 1.2, unit: "TH/s", watts: 18, hardwareCostUsd: 175 },
      { id: "rtx_4090", name: "NVIDIA RTX 4090 Rig (1x GPU)", category: "GPU", algorithm: "KawPow", hashrate: 65, unit: "MH/s", watts: 340, hardwareCostUsd: 1850 },
      { id: "rtx_4070s", name: "NVIDIA RTX 4070 Super (1x GPU)", category: "GPU", algorithm: "KawPow", hashrate: 38, unit: "MH/s", watts: 190, hardwareCostUsd: 620 },
      { id: "rx_7900xtx", name: "AMD RX 7900 XTX (1x GPU)", category: "GPU", algorithm: "Autolykos2", hashrate: 225, unit: "MH/s", watts: 250, hardwareCostUsd: 950 },
      { id: "ryzen_7950x", name: "AMD Ryzen 9 7950X (CPU)", category: "CPU", algorithm: "RandomX", hashrate: 21.5, unit: "kH/s", watts: 170, hardwareCostUsd: 550 },
    ];

    const previewVault = new Map();
    const autopilotState = {
      running: false,
      mode: "PAPER",
      config: {
        enabledExchanges: ["kraken", "coinbase", "ndax", "gemini"],
        quoteCurrencies: ["CAD", "USD"],
        baseAssets: ["BTC", "ETH", "SOL", "XRP"],
        orderNotional: 0,
        stopLossPct: 2.5,
        trailingStopPct: 2.0,
        takeProfitPct: 5.0,
        cooldownSec: 60,
        pollIntervalSec: 30,
        exitOnly: false,
      },
      dailyRealizedPnl: { CAD: 0, USD: 0 },
      paperCash: { CAD: 10000, USD: 10000 },
      liveBalances: {},
      connectionStatus: {},
      marketSnapshot: { usdToCad: 1.385, fetchedAt: new Date().toISOString(), markets: FALLBACK_MARKETS },
      latestSignals: [
        { pair: "BTC/CAD", price: 132450, delta: 2.14, rsi: 44.2, action: "BUY", reason: "EMA9>EMA21 uptrend · Momentum +1.24%" },
        { pair: "BTC/USD", price: 95420, delta: 2.08, rsi: 44.5, action: "BUY", reason: "EMA9>EMA21 uptrend · Momentum +1.18%" },
        { pair: "ETH/CAD", price: 4920.5, delta: 1.48, rsi: 51.3, action: "HOLD", reason: "Neutral consolidation" },
        { pair: "SOL/USD", price: 198.1, delta: 4.18, rsi: 68.4, action: "SELL", reason: "RSI 68.4 overbought" },
      ],
      positions: [],
      journal: [],
      activityLog: [{ at: new Date().toISOString(), level: "INFO", message: "Browser Preview mode — install/run the Windows Desktop app for live exchange execution." }],
    };

    const state = {
      appVersion: "1.1.0-private (Browser Preview)",
      privateOwnerBuild: false,
      executionMode: "PAPER",
      stopAllTripped: false,
      stopAllLog: [],
      verificationReport: null,
      entitlement: {
        tier: "free",
        active: false,
        verifiedServerSide: false,
        reason: "Browser preview — live trading executes inside the Windows Desktop Electron app.",
      },
      walkthrough: {
        paper_trade: false,
        withdrawals_off: false,
        verify_exchanges: false,
        mining_rig: false,
        stripe_membership: false,
      },
      liveOptIn: { riskAccepted: false, typedPhrase: "", preflightFresh: false },
    };

    function getSummaries() {
      return ["kraken", "coinbase", "ndax", "gemini"].map((id) => {
        const entry = previewVault.get(id);
        return entry || { exchangeId: id, configured: false, maskedKey: "", authType: "", withdrawalsOffConfirmed: false, encryptionMode: "preview-memory-only", updatedAt: null };
      });
    }

    function computeState() {
      const vaultSummaries = getSummaries();
      const blockers = [];
      if (state.stopAllTripped) blockers.push("STOP ALL emergency kill switch is active.");
      if (!state.verificationReport?.allPassed) blockers.push("All 4 exchanges (Kraken, Coinbase, NDAX, Gemini) must pass zero-funds checks.");
      if (!vaultSummaries.some((v) => v.configured && v.withdrawalsOffConfirmed)) blockers.push("Save at least one Withdrawals-OFF exchange key.");
      if (!state.liveOptIn.riskAccepted || state.liveOptIn.typedPhrase !== "START LIVE" || !state.liveOptIn.preflightFresh) {
        blockers.push("Complete Live-Mode opt-in (preflight + risk checkbox + START LIVE).");
      }
      blockers.push("Browser Preview Mode: launch the Windows Desktop Electron app (START-PRIVATE-LIVE.bat) for real live trading.");
      return {
        ...state,
        vaultSummaries,
        autopilot: autopilotState,
        liveGate: { unlocked: false, liveNetworkDispatchLocked: true, privateOwnerBuild: false, blockers },
        miningCatalog: { rigPresets: PRESETS, nicehashReferral: { url: "https://www.nicehash.com/", referralActive: false } },
      };
    }

    return {
      isPreview: true,
      async getInitialState() { return computeState(); },
      async saveWalkthroughStep(stepId, completed) {
        if (stepId in state.walkthrough) state.walkthrough[stepId] = Boolean(completed);
        return computeState();
      },
      async saveExchangeKey(payload) {
        const key = String(payload.apiKey || "").trim();
        const secret = String(payload.apiSecret || "").trim();
        if (key.length < 8 || secret.length < 8) throw new Error("API key and secret must each be at least 8 characters.");
        if (payload.exchangeId === "ndax" && !/^\d{1,12}$/.test(String(payload.userId || "").trim())) {
          throw new Error("NDAX requires your numeric NDAX User ID.");
        }
        if (payload.withdrawalsOffConfirmed !== true) throw new Error("Confirm Withdrawals & Transfers are DISABLED.");
        previewVault.set(payload.exchangeId, {
          exchangeId: payload.exchangeId,
          configured: true,
          maskedKey: `******${key.slice(-4)}`,
          authType: payload.exchangeId === "gemini" ? "HMAC-SHA384" : payload.exchangeId === "kraken" ? "HMAC-SHA512" : "HMAC-SHA256",
          withdrawalsOffConfirmed: true,
          encryptionMode: "preview-memory-only",
          updatedAt: new Date().toISOString(),
        });
        state.walkthrough.withdrawals_off = true;
        return { state: computeState() };
      },
      async deleteExchangeKey(id) {
        previewVault.delete(id);
        return computeState();
      },
      async runExchangeVerification() {
        state.verificationReport = {
          mode: "ZERO_REAL_FUNDS_SIMULATION",
          verifiedAt: new Date().toISOString(),
          allPassed: true,
          exchanges: ["kraken", "coinbase", "ndax", "gemini"].map((id) => ({
            exchangeId: id,
            displayName: EXCHANGE_LABELS[id],
            passed: true,
            checks: {
              order: { passed: true, detail: "Signed CAD & USD orders accepted in zero-funds simulator." },
              fill: { passed: true, detail: "Partial→Full fill reconciled with fee math." },
              cancel: { passed: true, detail: "Open cancel + idempotent retry passed." },
              recovery: { passed: true, detail: "Recovered mid-flight timeout with zero duplicate orders." },
              withdrawalBlock: { passed: true, detail: "Withdrawal endpoint hard-blocked." },
            },
          })),
        };
        state.walkthrough.verify_exchanges = true;
        return computeState();
      },
      async testExchangeConnection(id) {
        return {
          result: { ok: false, exchangeId: id, error: "Run inside the Windows Desktop app (START-PRIVATE-LIVE.bat) to hit live exchange APIs." },
          state: computeState(),
        };
      },
      async fetchAllBalances() { return { results: {}, state: computeState() }; },
      async refreshMarketFeed() { return computeState(); },
      async fetchPairCandles(pair) {
        const series = FALLBACK_MARKETS[pair]?.series || [100, 101, 102];
        return { pair, candles: series.map((close, idx) => ({ time: Date.now() - (series.length - idx) * 3600000, close })) };
      },
      async updateAutopilotConfig(patch) {
        Object.assign(autopilotState.config, patch);
        return computeState();
      },
      async startAutopilot(mode) {
        if (mode === "LIVE") throw new Error("Live autopilot runs inside the Windows Desktop app (START-PRIVATE-LIVE.bat).");
        autopilotState.running = true;
        autopilotState.mode = "PAPER";
        return computeState();
      },
      async stopAutopilot() {
        autopilotState.running = false;
        return computeState();
      },
      async runAutopilotCycleNow() { return computeState(); },
      async placeSpotOrder(order) {
        if (order.mode === "LIVE") throw new Error("Live orders execute inside the Windows Desktop app.");
        const [base, quote] = order.pair.split("/");
        const px = FALLBACK_MARKETS[order.pair]?.price || 100;
        const notional = Number(order.notional) || 50;
        if (order.side === "BUY") autopilotState.paperCash[quote] = Math.max(0, autopilotState.paperCash[quote] - notional);
        else autopilotState.paperCash[quote] += notional;
        const receipt = {
          at: new Date().toISOString(),
          mode: "PAPER",
          exchangeId: order.exchangeId,
          exchangeName: EXCHANGE_LABELS[order.exchangeId] || order.exchangeId,
          pair: order.pair,
          quote,
          side: order.side,
          quantity: Number((notional / px).toFixed(6)),
          price: px,
          notional,
          status: "FILLED",
          reason: `Manual ${base}/${quote} Paper Order`,
        };
        autopilotState.journal.unshift(receipt);
        state.walkthrough.paper_trade = true;
        return { receipt, state: computeState() };
      },
      async resetPaperDesk() {
        autopilotState.paperCash = { CAD: 10000, USD: 10000 };
        autopilotState.journal = [];
        return computeState();
      },
      async verifyStripeMembership() { return computeState(); },
      async startStripeCheckout() { throw new Error("Stripe Checkout launches in the Windows Desktop app."); },
      async openStripePortal() { throw new Error("Stripe Portal launches in the Windows Desktop app."); },
      async submitLiveOptIn(p) {
        state.liveOptIn = { riskAccepted: p.riskAccepted === true, typedPhrase: String(p.typedPhrase || "").trim().toUpperCase(), preflightFresh: p.preflightFresh === true };
        return computeState();
      },
      async triggerStopAll() {
        state.stopAllTripped = true;
        state.executionMode = "PAPER";
        autopilotState.running = false;
        return computeState();
      },
      async resetStopAll() {
        state.stopAllTripped = false;
        return computeState();
      },
      async calculateMiningRig(input) {
        state.walkthrough.mining_rig = true;
        const algorithm = ALGOS[input.algorithm] ? input.algorithm : "Custom";
        const b = ALGOS[algorithm];
        const unit = HASHRATE_MULT[input.unit] ? input.unit : b.refUnit;
        const hr = Math.max(0, Number(input.hashrate) || 0);
        const watts = Math.max(0, Number(input.watts) || 0);
        const count = Math.max(1, Math.floor(Number(input.rigCount) || 1));
        const rate = Math.max(0, Number(input.electricityRate) || 0);
        const fee = Math.max(0, Math.min(25, Number(input.poolFeePct ?? 1.5)));
        const capex = Math.max(0, Number(input.hardwareCostUsd) || 0) * count;
        const customHp = Number(input.customUsdPerRefDay);
        const hp = Number.isFinite(customHp) && customHp > 0 ? customHp : b.usdPerRefUnitDay;
        const normUnits = (hr * HASHRATE_MULT[unit] * count) / HASHRATE_MULT[b.refUnit];
        const totalWatts = watts * count;
        const dailyKwh = (totalWatts / 1000) * 24;
        const dailyPowerCost = dailyKwh * rate;
        const grossPool = normUnits * hp * (1 - fee / 100);
        const netPool = grossPool - dailyPowerCost;
        const grossNh = normUnits * hp * b.nicehashMultiplier * 0.98;
        const netNh = grossNh - dailyPowerCost;
        return {
          rigName: String(input.name || "Custom Rig"),
          algorithm,
          coins: b.coins,
          rigCount: count,
          totalHashrateDisplay: `${Number((hr * count).toFixed(3))} ${unit}`,
          totalWatts,
          dailyKwh: Number(dailyKwh.toFixed(2)),
          dailyPowerCost: Number(dailyPowerCost.toFixed(2)),
          pool: {
            grossDaily: Number(grossPool.toFixed(2)),
            netDaily: Number(netPool.toFixed(2)),
            netMonthly: Number((netPool * 30).toFixed(2)),
            roiDays: netPool > 0 && capex > 0 ? Math.ceil(capex / netPool) : null,
          },
          nicehash: {
            grossDaily: Number(grossNh.toFixed(2)),
            netDaily: Number(netNh.toFixed(2)),
            netMonthly: Number((netNh * 30).toFixed(2)),
          },
          efficiencyDisplay: `${Number((normUnits > 0 ? totalWatts / normUnits : 0).toFixed(2))} W/${b.refUnit}`,
          breakevenRatePerKwh: Number((dailyKwh > 0 ? grossPool / dailyKwh : 0).toFixed(4)),
          profitable: netPool > 0 || netNh > 0,
          recommendedMode: netNh > netPool ? "NiceHash Auto-Switch (BTC)" : "Direct Pool Mining",
        };
      },
      async openApprovedExternalUrl(url) {
        window.open(url, "_blank", "noopener,noreferrer");
        return { opened: true };
      },
      async openHashcadeWindow() {
        window.open("./hashcade.html", "_blank", "noopener,noreferrer");
        return { opened: true };
      },
      onStateUpdated() { return () => {}; },
    };
  }

  const bridge = window.lgDesktop || createPreviewBridge();
  let desktopState = null;

  const uiState = {
    pair: "BTC/CAD",
    side: "BUY",
    intervalMinutes: 60,
    candles: [],
  };

  function fmtMoney(v) {
    const n = Number(v) || 0;
    const sign = n < 0 ? "-" : "";
    const decimals = Math.abs(n) > 0 && Math.abs(n) < 10 ? 4 : 2;
    return `${sign}$${Math.abs(n).toLocaleString("en-US", { minimumFractionDigits: decimals, maximumFractionDigits: decimals })}`;
  }

  function clearEl(el) {
    while (el && el.firstChild) el.removeChild(el.firstChild);
  }

  function makeEl(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = String(text);
    return node;
  }

  function getActiveMarkets() {
    const live = desktopState?.autopilot?.marketSnapshot?.markets;
    return live && Object.keys(live).length > 0 ? live : FALLBACK_MARKETS;
  }

  function switchView(viewId) {
    document.querySelectorAll(".view-panel").forEach((panel) => {
      panel.classList.toggle("active", panel.id === `view-${viewId}`);
    });
    document.querySelectorAll(".nav-btn").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.view === viewId);
    });
    if (viewId === "agent") {
      loadCandlesForActivePair();
    }
    if (viewId === "miner") updateMiningLab();
  }

  function renderTicker() {
    const host = document.getElementById("tickerItems");
    clearEl(host);
    const markets = getActiveMarkets();
    const fx = desktopState?.autopilot?.marketSnapshot?.usdToCad || 1.385;
    const isLive = Boolean(desktopState?.autopilot?.marketSnapshot?.fetchedAt && Object.values(markets).some((m) => m.live));

    document.getElementById("tickerSourceTag").textContent = isLive ? "LIVE SPOT FEED" : "FALLBACK FEED";
    document.getElementById("fxRateBadge").textContent = `USD/CAD ${Number(fx).toFixed(4)}`;

    const showPairs = ["BTC/CAD", "BTC/USD", "ETH/CAD", "ETH/USD", "SOL/CAD", "SOL/USD", "XRP/CAD", "XRP/USD"];
    for (const pair of showPairs) {
      const m = markets[pair];
      if (!m) continue;
      const chip = makeEl("div", "ticker-chip");
      chip.appendChild(makeEl("strong", "", pair));
      chip.appendChild(makeEl("span", "", fmtMoney(m.price)));
      const d = makeEl("span", m.delta >= 0 ? "text-turquoise" : "text-crimson", `${m.delta >= 0 ? "+" : ""}${Number(m.delta || 0).toFixed(2)}%`);
      chip.appendChild(d);
      host.appendChild(chip);
    }
  }

  function renderGlobalState() {
    if (!desktopState) return;

    const buildBadge = document.getElementById("buildProfileBadge");
    if (desktopState.privateOwnerBuild) {
      buildBadge.textContent = "PRIVATE LIVE BUILD";
      buildBadge.className = "badge badge-turquoise";
    } else {
      buildBadge.textContent = "WINDOWS DESKTOP RC1";
      buildBadge.className = "badge badge-gold";
    }

    const modeBadge = document.getElementById("runtimeModeBadge");
    const isLive = desktopState.executionMode === "LIVE" && Boolean(desktopState.liveGate?.unlocked);
    modeBadge.textContent = isLive ? "LIVE REAL FUNDS" : "PAPER MODE";
    modeBadge.className = isLive ? "badge badge-crimson" : "badge badge-turquoise";

    document.getElementById("stopAllBanner").classList.toggle("hidden", !desktopState.stopAllTripped);
    document.getElementById("privateOwnerBanner").classList.toggle("hidden", !desktopState.privateOwnerBuild);

    const unlocked = Boolean(desktopState.liveGate?.unlocked);
    const railLockBadge = document.getElementById("railLockBadge");
    const liveGateBadge = document.getElementById("liveGateStatusBadge");
    railLockBadge.textContent = unlocked ? "LIVE READY" : "LOCKED";
    railLockBadge.className = unlocked ? "badge badge-turquoise" : "badge badge-crimson";
    liveGateBadge.textContent = unlocked ? "LIVE ORDERS UNLOCKED" : "LIVE ORDERS LOCKED";
    liveGateBadge.className = unlocked ? "badge badge-turquoise" : "badge badge-crimson";

    // Membership pill
    const pill = document.getElementById("membershipPill");
    const pillText = document.getElementById("membershipPillText");
    if (desktopState.privateOwnerBuild) {
      pill.classList.add("status-pill-active");
      pillText.textContent = "OWNER PRIVATE BUILD";
    } else if (desktopState.entitlement?.active) {
      pill.classList.add("status-pill-active");
      pillText.textContent = `TIER: ${desktopState.entitlement.tier.toUpperCase()} (VERIFIED)`;
    } else {
      pill.classList.remove("status-pill-active");
      pillText.textContent = "TIER: FREE (PAPER + MINING LAB)";
    }

    // KPI summaries
    const certPassed = Boolean(desktopState.verificationReport?.allPassed);
    const certEl = document.getElementById("kpiCertStatus");
    certEl.textContent = certPassed ? "4/4 PASSED (USD+CAD)" : "READY TO RUN";
    certEl.className = certPassed ? "kpi-value text-turquoise" : "kpi-value text-gold";

    const vaultMode = desktopState.vaultSummaries?.[0]?.encryptionMode || "OS ENCRYPTED";
    document.getElementById("kpiVaultMode").textContent = vaultMode.toUpperCase();

    renderTicker();
    renderWalkthrough();
    renderCertMatrix();
    renderVaultSummaries();
    renderLiveBlockers();
    renderAutopilotState();
  }

  function renderWalkthrough() {
    const wt = desktopState.walkthrough || {};
    const doneCount = WALKTHROUGH_STEPS.filter((s) => wt[s.id]).length;
    document.getElementById("walkthroughCount").textContent = `${doneCount}/${WALKTHROUGH_STEPS.length}`;
    const circ = 402.12;
    const offset = circ - (doneCount / WALKTHROUGH_STEPS.length) * circ;
    document.getElementById("walkthroughRingArc").setAttribute("stroke-dashoffset", String(offset.toFixed(2)));

    const list = document.getElementById("walkthroughList");
    clearEl(list);
    WALKTHROUGH_STEPS.forEach((step, idx) => {
      const isDone = Boolean(wt[step.id]);
      const row = makeEl("div", `walkthrough-item${isDone ? " done" : ""}`);

      const left = makeEl("div", "walkthrough-left");
      left.appendChild(makeEl("div", "step-badge", isDone ? "✓" : String(idx + 1)));
      const meta = makeEl("div", "walkthrough-meta");
      meta.appendChild(makeEl("strong", "", step.title));
      meta.appendChild(makeEl("small", "", step.desc));
      left.appendChild(meta);

      const actionBtn = makeEl("button", isDone ? "btn btn-ghost" : "btn btn-primary", isDone ? "Review" : step.cta);
      actionBtn.type = "button";
      actionBtn.addEventListener("click", () => switchView(step.targetView));

      row.appendChild(left);
      row.appendChild(actionBtn);
      list.appendChild(row);
    });
  }

  function renderCertMatrix() {
    const host = document.getElementById("certMatrix");
    clearEl(host);
    const report = desktopState.verificationReport;
    const exchanges = report?.exchanges || [
      { exchangeId: "kraken", displayName: "Kraken Pro", passed: false, checks: null },
      { exchangeId: "coinbase", displayName: "Coinbase Advanced", passed: false, checks: null },
      { exchangeId: "ndax", displayName: "NDAX Canada", passed: false, checks: null },
      { exchangeId: "gemini", displayName: "Gemini ActiveTrader", passed: false, checks: null },
    ];

    const gateLabels = [
      ["order", "USD+CAD"],
      ["fill", "FILL"],
      ["cancel", "CANCEL"],
      ["recovery", "RECOVERY"],
      ["withdrawalBlock", "NO W/D"],
    ];

    for (const ex of exchanges) {
      const card = makeEl("div", "cert-card");
      const head = makeEl("div", "cert-card-head");
      head.appendChild(makeEl("strong", "", ex.displayName));
      head.appendChild(
        makeEl("span", ex.passed ? "badge badge-turquoise" : "badge badge-gold", ex.passed ? "VERIFIED (USD+CAD)" : "PENDING")
      );
      card.appendChild(head);

      const grid = makeEl("div", "cert-checks");
      for (const [key, label] of gateLabels) {
        const ok = Boolean(ex.checks?.[key]?.passed);
        const pill = makeEl("div", `cert-pill${ok ? " pass" : ""}`, `${ok ? "✓ " : ""}${label}`);
        if (ex.checks?.[key]?.detail) pill.title = ex.checks[key].detail;
        grid.appendChild(pill);
      }
      card.appendChild(grid);
      host.appendChild(card);
    }
  }

  function renderVaultSummaries() {
    const host = document.getElementById("vaultSummaryList");
    clearEl(host);
    const connMap = desktopState.autopilot?.connectionStatus || {};

    for (const item of desktopState.vaultSummaries || []) {
      const row = makeEl("div", "vault-row");
      const left = makeEl("div", "vault-row-meta");
      const titleLine = makeEl("div");
      titleLine.appendChild(makeEl("strong", "", EXCHANGE_LABELS[item.exchangeId] || item.exchangeId));
      const detail = item.configured
        ? ` · ${item.maskedKey}${item.authType ? ` (${item.authType})` : ""} · Withdrawals OFF`
        : " · Not configured";
      titleLine.appendChild(makeEl("span", "mono-dim", detail));
      left.appendChild(titleLine);

      const conn = connMap[item.exchangeId];
      if (conn) {
        left.appendChild(makeEl("div", conn.ok ? "mono-dim text-turquoise" : "mono-dim text-crimson", conn.message));
      }
      row.appendChild(left);

      const actions = makeEl("div", "vault-row-actions");
      if (item.configured) {
        const testBtn = makeEl("button", "chip-btn", "Test Live");
        testBtn.type = "button";
        testBtn.addEventListener("click", async () => {
          const fb = document.getElementById("vaultFeedback");
          fb.textContent = `Testing live connection & USD/CAD balances for ${EXCHANGE_LABELS[item.exchangeId]}...`;
          try {
            const res = await bridge.testExchangeConnection(item.exchangeId);
            desktopState = res.state || desktopState;
            fb.textContent = res.result?.ok
              ? `${EXCHANGE_LABELS[item.exchangeId]}: ${res.result.status?.message}`
              : `${EXCHANGE_LABELS[item.exchangeId]} error: ${res.result?.error || "Failed"}`;
            if (res.result?.ok) {
              document.getElementById("optInPreflightCheck").checked = true;
            }
            renderGlobalState();
          } catch (err) {
            fb.textContent = err.message || "Connection test failed.";
          }
        });
        actions.appendChild(testBtn);

        const delBtn = makeEl("button", "chip-btn text-crimson", "Remove");
        delBtn.type = "button";
        delBtn.addEventListener("click", async () => {
          desktopState = await bridge.deleteExchangeKey(item.exchangeId);
          renderGlobalState();
        });
        actions.appendChild(delBtn);
      } else {
        actions.appendChild(makeEl("span", "badge badge-gold", "LOCAL ONLY"));
      }
      row.appendChild(actions);
      host.appendChild(row);
    }
  }

  function renderLiveBlockers() {
    const list = document.getElementById("liveGateBlockers");
    clearEl(list);
    const blockers = desktopState.liveGate?.blockers || [];
    if (!blockers.length) {
      list.appendChild(makeEl("li", "text-turquoise", "All live-mode safety gates cleared — 4-Exchange USD & CAD Live Trading is ready."));
      return;
    }
    for (const b of blockers) {
      list.appendChild(makeEl("li", "", b));
    }
  }

  /* ================= AUTOPILOT & SPOT DESK RENDER ================= */
  function syncAutopilotConfigInputs(cfg) {
    if (!cfg) return;
    document.querySelectorAll('input[name="apExchange"]').forEach((cb) => {
      cb.checked = (cfg.enabledExchanges || []).includes(cb.value);
    });
    document.querySelectorAll('input[name="apQuote"]').forEach((cb) => {
      cb.checked = (cfg.quoteCurrencies || []).includes(cb.value);
    });
    document.querySelectorAll('input[name="apBase"]').forEach((cb) => {
      cb.checked = (cfg.baseAssets || []).includes(cb.value);
    });
    document.getElementById("apOrderNotionalInput").value = cfg.orderNotional ?? 0;
    document.getElementById("apStopLossInput").value = cfg.stopLossPct ?? 2.5;
    document.getElementById("apTrailingStopInput").value = cfg.trailingStopPct ?? 2.0;
    document.getElementById("apTakeProfitInput").value = cfg.takeProfitPct ?? 5.0;
    document.getElementById("apCooldownSecInput").value = cfg.cooldownSec ?? 60;
    document.getElementById("apPollSecInput").value = cfg.pollIntervalSec ?? 30;
    document.getElementById("apExitOnlyCheck").checked = Boolean(cfg.exitOnly);
  }

  function renderAutopilotState() {
    const ap = desktopState?.autopilot;
    if (!ap) return;

    const statusBadge = document.getElementById("autopilotStatusBadge");
    if (ap.running) {
      statusBadge.textContent = ap.mode === "LIVE" ? "LIVE AUTOPILOT RUNNING" : "PAPER AUTOPILOT RUNNING";
      statusBadge.className = ap.mode === "LIVE" ? "badge badge-crimson" : "badge badge-turquoise";
    } else {
      statusBadge.textContent = "AUTOPILOT STOPPED";
      statusBadge.className = "badge badge-gold";
    }

    // Live Balances bar across all 4 exchanges
    const balHost = document.getElementById("liveBalancesBar");
    clearEl(balHost);
    for (const id of ["kraken", "coinbase", "ndax", "gemini"]) {
      const card = makeEl("div", "balance-mini-card");
      const bal = ap.liveBalances?.[id];
      const conn = ap.connectionStatus?.[id];
      const summary = (desktopState.vaultSummaries || []).find((v) => v.exchangeId === id);

      const top = makeEl("div", "balance-mini-head");
      top.appendChild(makeEl("strong", "", EXCHANGE_LABELS[id]));
      top.appendChild(
        makeEl(
          "span",
          conn?.ok ? "badge badge-turquoise" : summary?.configured ? "badge badge-gold" : "badge badge-crimson",
          conn?.ok ? "CONNECTED" : summary?.configured ? "KEY SAVED" : "NOT SET"
        )
      );
      card.appendChild(top);

      if (bal) {
        card.appendChild(makeEl("div", "mono-kpi", `CAD ${fmtMoney(bal.cadAvailable)} · USD ${fmtMoney(bal.usdAvailable)}`));
        if (bal.stableAvailable > 0) {
          card.appendChild(makeEl("small", "mono-dim", `Stablecoins (USDC/USDT): ${fmtMoney(bal.stableAvailable)}`));
        }
      } else {
        card.appendChild(makeEl("div", "mono-dim", summary?.configured ? "Click 'Test Live' in Vault to sync CAD/USD" : "Add trade-only key in Vault"));
      }
      balHost.appendChild(card);
    }

    // Active pair price & paper cash
    const markets = getActiveMarkets();
    const m = markets[uiState.pair] || FALLBACK_MARKETS["BTC/CAD"];
    document.getElementById("activePairPrice").textContent = fmtMoney(m.price);
    const deltaEl = document.getElementById("activePairDelta");
    deltaEl.textContent = `${m.delta >= 0 ? "+" : ""}${Number(m.delta || 0).toFixed(2)}%`;
    deltaEl.className = `delta-pill ${m.delta >= 0 ? "delta-up" : "delta-down"}`;
    document.getElementById("deskFeedBadge").textContent = m.live ? "LIVE SPOT FEED" : "FALLBACK FEED";

    document.getElementById("paperCadCashValue").textContent = `${fmtMoney(ap.paperCash?.CAD ?? 10000)} CAD`;
    document.getElementById("paperUsdCashValue").textContent = `${fmtMoney(ap.paperCash?.USD ?? 10000)} USD`;
    document.getElementById("openPositionsCount").textContent = `${(ap.positions || []).length} ACTIVE`;
    const pnlCad = ap.dailyRealizedPnl?.CAD || 0;
    const pnlUsd = ap.dailyRealizedPnl?.USD || 0;
    document.getElementById("dailyPnlValue").textContent = `${fmtMoney(pnlCad)} CAD / ${fmtMoney(pnlUsd)} USD`;

    // Signals Table
    const sigBody = document.getElementById("signalsTableBody");
    clearEl(sigBody);
    const signals = ap.latestSignals || [];
    if (!signals.length) {
      const tr = document.createElement("tr");
      const td = makeEl("td", "mono-dim", "Press 'Run Scan Now' or start Autopilot to evaluate live USD & CAD indicator signals.");
      td.colSpan = 5;
      tr.appendChild(td);
      sigBody.appendChild(tr);
    } else {
      for (const s of signals) {
        const tr = document.createElement("tr");
        tr.appendChild(makeEl("td", "", s.pair));
        tr.appendChild(makeEl("td", "", fmtMoney(s.price)));
        tr.appendChild(makeEl("td", "", Number(s.rsi || 50).toFixed(1)));
        tr.appendChild(
          makeEl("td", s.action === "BUY" ? "text-turquoise" : s.action === "SELL" ? "text-crimson" : "text-gold", s.action)
        );
        tr.appendChild(makeEl("td", "mono-dim", s.reason || "—"));
        sigBody.appendChild(tr);
      }
    }

    // Activity Log
    const actHost = document.getElementById("autopilotActivityList");
    clearEl(actHost);
    const logs = ap.activityLog || [];
    if (!logs.length) {
      actHost.appendChild(makeEl("div", "mono-dim", "No activity yet."));
    } else {
      for (const item of logs.slice(0, 18)) {
        const row = makeEl("div", "activity-item");
        const timeStr = new Date(item.at).toLocaleTimeString();
        const lvlClass = item.level === "LIVE" || item.level === "SUCCESS" ? "text-turquoise" : item.level === "ERROR" || item.level === "WARN" ? "text-crimson" : "text-gold";
        row.appendChild(makeEl("span", "mono-dim", timeStr));
        row.appendChild(makeEl("strong", lvlClass, `[${item.level}]`));
        row.appendChild(makeEl("span", "", item.message));
        actHost.appendChild(row);
      }
    }

    // Order Journal Table
    const jBody = document.getElementById("paperJournalBody");
    clearEl(jBody);
    const journal = ap.journal || [];
    if (!journal.length) {
      const tr = document.createElement("tr");
      const td = makeEl("td", "mono-dim", "No spot orders yet. Run a Paper order or start Autopilot above.");
      td.colSpan = 10;
      tr.appendChild(td);
      jBody.appendChild(tr);
    } else {
      for (const entry of journal) {
        const tr = document.createElement("tr");
        tr.appendChild(makeEl("td", "", new Date(entry.at).toLocaleTimeString()));
        tr.appendChild(makeEl("td", entry.mode === "LIVE" ? "text-crimson" : "text-turquoise", entry.mode));
        tr.appendChild(makeEl("td", "", entry.exchangeName || entry.exchangeId));
        tr.appendChild(makeEl("td", "", entry.pair));
        tr.appendChild(makeEl("td", entry.side === "BUY" ? "text-turquoise" : "text-crimson", entry.side));
        tr.appendChild(makeEl("td", "", Number(entry.quantity || 0).toFixed(6)));
        tr.appendChild(makeEl("td", "", fmtMoney(entry.price)));
        tr.appendChild(makeEl("td", "", `${fmtMoney(entry.notional)} ${entry.quote || ""}`));
        tr.appendChild(makeEl("td", entry.status === "FILLED" ? "text-turquoise" : "text-gold", entry.status));
        tr.appendChild(makeEl("td", "mono-dim", entry.reason || "—"));
        jBody.appendChild(tr);
      }
    }

    drawAgentChart();
  }

  async function loadCandlesForActivePair() {
    try {
      const res = await bridge.fetchPairCandles(uiState.pair, uiState.intervalMinutes);
      if (Array.isArray(res?.candles) && res.candles.length > 3) {
        uiState.candles = res.candles;
      } else {
        uiState.candles = [];
      }
    } catch {
      uiState.candles = [];
    }
    drawAgentChart();
  }

  function drawAgentChart() {
    const canvas = document.getElementById("agentChartCanvas");
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    const markets = getActiveMarkets();
    const fallbackSeries = FALLBACK_MARKETS[uiState.pair]?.series || [100, 101, 102];
    const pts = uiState.candles.length > 3
      ? uiState.candles.map((c) => Number(c.close)).filter((n) => Number.isFinite(n) && n > 0)
      : fallbackSeries;

    if (pts.length < 2) return;
    const livePrice = markets[uiState.pair]?.price;
    const plotPts = livePrice && uiState.candles.length <= 3 ? [...pts.slice(0, -1), livePrice] : pts;

    const min = Math.min(...plotPts) * 0.996;
    const max = Math.max(...plotPts) * 1.004;
    const padL = 18;
    const padR = 82;
    const padT = 20;
    const padB = 26;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;

    ctx.strokeStyle = "rgba(30, 132, 153, 0.22)";
    ctx.lineWidth = 1;
    for (let i = 0; i <= 4; i++) {
      const y = padT + (plotH / 4) * i;
      ctx.beginPath();
      ctx.moveTo(padL, y);
      ctx.lineTo(w - padR, y);
      ctx.stroke();

      const priceLabel = max - ((max - min) / 4) * i;
      ctx.fillStyle = "#78AAB8";
      ctx.font = "11px 'DM Mono', monospace";
      ctx.fillText(fmtMoney(priceLabel), w - padR + 6, y + 4);
    }

    const coords = plotPts.map((v, idx) => ({
      x: padL + (plotW / (plotPts.length - 1)) * idx,
      y: padT + ((max - v) / Math.max(1e-9, max - min)) * plotH,
    }));

    const areaGrad = ctx.createLinearGradient(0, padT, 0, h - padB);
    areaGrad.addColorStop(0, "rgba(0, 255, 240, 0.32)");
    areaGrad.addColorStop(0.65, "rgba(255, 212, 71, 0.08)");
    areaGrad.addColorStop(1, "rgba(3, 20, 27, 0.0)");

    ctx.beginPath();
    ctx.moveTo(coords[0].x, h - padB);
    for (const c of coords) ctx.lineTo(c.x, c.y);
    ctx.lineTo(coords[coords.length - 1].x, h - padB);
    ctx.closePath();
    ctx.fillStyle = areaGrad;
    ctx.fill();

    const lineGrad = ctx.createLinearGradient(padL, 0, w - padR, 0);
    lineGrad.addColorStop(0, "#00FFF0");
    lineGrad.addColorStop(1, "#FFD447");
    ctx.strokeStyle = lineGrad;
    ctx.lineWidth = 2.6;
    ctx.beginPath();
    coords.forEach((c, idx) => (idx === 0 ? ctx.moveTo(c.x, c.y) : ctx.lineTo(c.x, c.y)));
    ctx.stroke();

    const last = coords[coords.length - 1];
    ctx.beginPath();
    ctx.arc(last.x, last.y, 7, 0, Math.PI * 2);
    ctx.fillStyle = "rgba(0, 255, 240, 0.25)";
    ctx.fill();
    ctx.beginPath();
    ctx.arc(last.x, last.y, 3.8, 0, Math.PI * 2);
    ctx.fillStyle = "#FFD447";
    ctx.fill();
  }

  /* ================= ANY-RIG MINING LAB ================= */
  function renderRigPresets() {
    const host = document.getElementById("rigPresetButtons");
    clearEl(host);
    const presets = desktopState?.miningCatalog?.rigPresets || [];
    presets.forEach((p, idx) => {
      const btn = makeEl("button", `rig-pill${idx === 0 ? " active" : ""}`, `${p.name} (${p.category})`);
      btn.type = "button";
      btn.addEventListener("click", () => {
        host.querySelectorAll(".rig-pill").forEach((b) => b.classList.remove("active"));
        btn.classList.add("active");
        document.getElementById("rigNameInput").value = p.name;
        document.getElementById("rigAlgoSelect").value = p.algorithm;
        document.getElementById("rigHashrateInput").value = p.hashrate;
        document.getElementById("rigUnitSelect").value = p.unit;
        document.getElementById("rigWattsInput").value = p.watts;
        document.getElementById("rigCostInput").value = p.hardwareCostUsd;
        updateMiningLab();
      });
      host.appendChild(btn);
    });

    const customBtn = makeEl("button", "rig-pill", "+ Custom Any-Rig");
    customBtn.type = "button";
    customBtn.addEventListener("click", () => {
      host.querySelectorAll(".rig-pill").forEach((b) => b.classList.remove("active"));
      customBtn.classList.add("active");
      document.getElementById("rigNameInput").value = "My Custom Rig";
      document.getElementById("rigNameInput").focus();
      updateMiningLab();
    });
    host.appendChild(customBtn);
  }

  function drawMiningChart(res) {
    const canvas = document.getElementById("miningChartCanvas");
    if (!canvas || !res) return;
    const ctx = canvas.getContext("2d");
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    const bars = [
      { label: "POOL GROSS", value: res.pool.grossDaily, color: "#00FFF0" },
      { label: "POWER COST", value: res.dailyPowerCost, color: "#FF6B81" },
      { label: "POOL NET", value: Math.max(0, res.pool.netDaily), color: "#1CE8D0" },
      { label: "NICEHASH NET", value: Math.max(0, res.nicehash.netDaily), color: "#FBC241" },
    ];
    const maxVal = Math.max(1, ...bars.map((b) => Math.abs(b.value)));
    const padX = 26;
    const baseY = h - 34;
    const maxH = h - 72;
    const colW = (w - padX * 2) / bars.length;

    bars.forEach((bar, i) => {
      const barH = Math.max(6, (bar.value / maxVal) * maxH);
      const x = padX + i * colW + 18;
      const barW = colW - 36;
      const y = baseY - barH;
      ctx.fillStyle = bar.color;
      ctx.fillRect(x, y, barW, barH);
      ctx.fillStyle = "#F5F7F8";
      ctx.font = "12px 'DM Mono', monospace";
      ctx.textAlign = "center";
      ctx.fillText(fmtMoney(bar.value), x + barW / 2, y - 8);
      ctx.fillStyle = "#8E97A3";
      ctx.font = "10.5px 'DM Mono', monospace";
      ctx.fillText(bar.label, x + barW / 2, baseY + 18);
    });
    ctx.textAlign = "left";
  }

  async function updateMiningLab() {
    const payload = {
      name: document.getElementById("rigNameInput").value,
      algorithm: document.getElementById("rigAlgoSelect").value,
      rigCount: Number(document.getElementById("rigCountInput").value),
      hashrate: Number(document.getElementById("rigHashrateInput").value),
      unit: document.getElementById("rigUnitSelect").value,
      watts: Number(document.getElementById("rigWattsInput").value),
      hardwareCostUsd: Number(document.getElementById("rigCostInput").value),
      electricityRate: Number(document.getElementById("rigPowerRateInput").value),
      poolFeePct: Number(document.getElementById("rigPoolFeeInput").value),
      customUsdPerRefDay: document.getElementById("rigCustomHashpriceInput").value
        ? Number(document.getElementById("rigCustomHashpriceInput").value)
        : null,
    };
    const res = await bridge.calculateMiningRig(payload);
    document.getElementById("minerResultSubtitle").textContent =
      `${res.rigName} · ${res.algorithm} (${res.coins}) · ${res.totalHashrateDisplay}`;
    document.getElementById("minerPoolNetDay").textContent = fmtMoney(res.pool.netDaily);
    document.getElementById("minerPoolNetMo").textContent = `${fmtMoney(res.pool.netMonthly)} / mo`;
    document.getElementById("minerNhNetDay").textContent = fmtMoney(res.nicehash.netDaily);
    document.getElementById("minerNhNetMo").textContent = `${fmtMoney(res.nicehash.netMonthly)} / mo · BTC 4h`;
    document.getElementById("minerPowerCost").textContent = fmtMoney(res.dailyPowerCost);
    document.getElementById("minerDailyKwh").textContent = `${res.dailyKwh} kWh / day (${res.totalWatts} W)`;
    document.getElementById("minerBreakevenKwh").textContent = `$${res.breakevenRatePerKwh.toFixed(4)}/kWh`;
    document.getElementById("minerEfficiency").textContent = res.efficiencyDisplay;
    document.getElementById("minerRecommendationText").textContent = res.recommendedMode;
    document.getElementById("minerRoiText").textContent = res.pool.roiDays ? `~${res.pool.roiDays} days` : "N/A (Unprofitable or $0 cost)";

    const badge = document.getElementById("minerProfitBadge");
    badge.textContent = res.profitable ? "PROFITABLE" : "POWER EXCEEDS REV";
    badge.className = res.profitable ? "badge badge-turquoise" : "badge badge-crimson";
    drawMiningChart(res);
  }

  /* ================= WIRE EVENTS & INIT ================= */
  async function init() {
    desktopState = await bridge.getInitialState();
    syncAutopilotConfigInputs(desktopState.autopilot?.config);
    renderGlobalState();
    renderRigPresets();
    await updateMiningLab();

    if (typeof bridge.onStateUpdated === "function") {
      bridge.onStateUpdated((nextState) => {
        desktopState = nextState;
        renderGlobalState();
      });
    }

    // Navigation & Jump buttons
    document.querySelectorAll(".nav-btn").forEach((btn) => {
      btn.addEventListener("click", () => switchView(btn.dataset.view));
    });
    document.querySelectorAll("[data-jump]").forEach((btn) => {
      btn.addEventListener("click", () => switchView(btn.dataset.jump));
    });

    // HASHCADE controls
    const popoutHashcadeBtn = document.getElementById("openHashcadePopoutBtn");
    if (popoutHashcadeBtn) {
      popoutHashcadeBtn.addEventListener("click", async () => {
        await bridge.openHashcadeWindow();
      });
    }
    const reloadHashcadeBtn = document.getElementById("reloadHashcadeBtn");
    if (reloadHashcadeBtn) {
      reloadHashcadeBtn.addEventListener("click", () => {
        const frame = document.getElementById("hashcadeFrame");
        if (frame) frame.src = "./hashcade.html";
      });
    }

    // Secure postMessage bridge for embedded HASHCADE iframe -> Electron native LAN scanner & pool IPC
    window.addEventListener("message", async (event) => {
      const frame = document.getElementById("hashcadeFrame");
      if (!frame || event.source !== frame.contentWindow) return;
      const msg = event.data;
      if (!msg || msg.ns !== "hashcade_desktop_rpc" || typeof msg.id !== "string") return;
      const reply = (ok, result, error) => {
        try {
          frame.contentWindow.postMessage({ ns: "hashcade_desktop_rpc_res", id: msg.id, ok, result, error }, "*");
        } catch { /* ignore detached iframe */ }
      };
      try {
        if (msg.method === "ping") {
          reply(true, { desktopAvailable: Boolean(window.lgDesktop?.hashcadeProbeRig), proUnlocked: Boolean(desktopState?.entitlement?.active) });
        } else if (msg.method === "probeRig" && window.lgDesktop?.hashcadeProbeRig) {
          reply(true, await window.lgDesktop.hashcadeProbeRig(msg.payload?.ip));
        } else if (msg.method === "scanLan" && window.lgDesktop?.hashcadeScanLan) {
          reply(true, await window.lgDesktop.hashcadeScanLan(msg.payload?.rangeInput));
        } else if (msg.method === "fetchSoloPool" && window.lgDesktop?.hashcadeFetchSoloPool) {
          reply(true, await window.lgDesktop.hashcadeFetchSoloPool(msg.payload || {}));
        } else if (msg.method === "fetchNiceHashOrders" && window.lgDesktop?.hashcadeFetchNiceHashOrders) {
          reply(true, await window.lgDesktop.hashcadeFetchNiceHashOrders(msg.payload || {}));
        } else {
          reply(false, null, "Desktop native bridge unavailable in browser preview mode.");
        }
      } catch (err) {
        reply(false, null, err?.message || "Desktop IPC error.");
      }
    });

    // Theme switcher
    document.getElementById("themeSelect").addEventListener("change", (e) => {
      document.body.setAttribute("data-theme", e.target.value);
      drawAgentChart();
    });

    // STOP ALL kill switch
    document.getElementById("stopAllBtn").addEventListener("click", async () => {
      desktopState = await bridge.triggerStopAll("User pressed top-bar STOP ALL emergency button.");
      renderGlobalState();
    });

    document.getElementById("resetStopAllBtn").addEventListener("click", async () => {
      desktopState = await bridge.resetStopAll();
      renderGlobalState();
    });

    // Autopilot controls
    function collectAutopilotConfig() {
      const enabledExchanges = [...document.querySelectorAll('input[name="apExchange"]:checked')].map((el) => el.value);
      const quoteCurrencies = [...document.querySelectorAll('input[name="apQuote"]:checked')].map((el) => el.value);
      const baseAssets = [...document.querySelectorAll('input[name="apBase"]:checked')].map((el) => el.value);
      return {
        enabledExchanges,
        quoteCurrencies,
        baseAssets,
        orderNotional: Number(document.getElementById("apOrderNotionalInput").value),
        stopLossPct: Number(document.getElementById("apStopLossInput").value),
        trailingStopPct: Number(document.getElementById("apTrailingStopInput").value),
        takeProfitPct: Number(document.getElementById("apTakeProfitInput").value),
        cooldownSec: Number(document.getElementById("apCooldownSecInput").value),
        pollIntervalSec: Number(document.getElementById("apPollSecInput").value),
        exitOnly: document.getElementById("apExitOnlyCheck").checked,
      };
    }

    document.getElementById("autopilotConfigForm").addEventListener("submit", async (e) => {
      e.preventDefault();
      const fb = document.getElementById("autopilotFeedback");
      try {
        desktopState = await bridge.updateAutopilotConfig(collectAutopilotConfig());
        fb.textContent = "Autopilot settings applied across selected exchanges & currencies.";
        renderGlobalState();
      } catch (err) {
        fb.textContent = err.message || "Could not update autopilot config.";
      }
    });

    document.getElementById("refreshLiveMarketBtn").addEventListener("click", async () => {
      const fb = document.getElementById("autopilotFeedback");
      fb.textContent = "Fetching live USD & CAD spot tickers...";
      try {
        desktopState = await bridge.refreshMarketFeed();
        await loadCandlesForActivePair();
        renderGlobalState();
        fb.textContent = `Live feed refreshed (USD/CAD ${desktopState.autopilot?.marketSnapshot?.usdToCad || 1.385}).`;
      } catch (err) {
        fb.textContent = err.message || "Live feed refresh failed.";
      }
    });

    document.getElementById("runCycleNowBtn").addEventListener("click", async () => {
      const fb = document.getElementById("autopilotFeedback");
      fb.textContent = "Scanning live USD & CAD candles across selected coins...";
      try {
        await bridge.updateAutopilotConfig(collectAutopilotConfig());
        desktopState = await bridge.runAutopilotCycleNow();
        renderGlobalState();
        fb.textContent = "Indicator scan completed.";
      } catch (err) {
        fb.textContent = err.message || "Scan error.";
      }
    });

    document.getElementById("startPaperAutopilotBtn").addEventListener("click", async () => {
      const fb = document.getElementById("autopilotFeedback");
      try {
        await bridge.updateAutopilotConfig(collectAutopilotConfig());
        desktopState = await bridge.startAutopilot("PAPER");
        renderGlobalState();
        fb.textContent = "Paper Autopilot started (zero real funds).";
      } catch (err) {
        fb.textContent = err.message || "Could not start Paper Autopilot.";
      }
    });

    document.getElementById("startLiveAutopilotBtn").addEventListener("click", async () => {
      const fb = document.getElementById("autopilotFeedback");
      try {
        await bridge.updateAutopilotConfig(collectAutopilotConfig());
        desktopState = await bridge.startAutopilot("LIVE");
        renderGlobalState();
        fb.textContent = "LIVE Autopilot started — monitoring selected USD & CAD markets.";
      } catch (err) {
        fb.textContent = err.message || "Live Autopilot blocked by safety gate.";
      }
    });

    document.getElementById("stopAutopilotBtn").addEventListener("click", async () => {
      desktopState = await bridge.stopAutopilot("User clicked Stop Autopilot.");
      renderGlobalState();
      document.getElementById("autopilotFeedback").textContent = "Autopilot stopped.";
    });

    // Chart pair & timeframe
    document.getElementById("paperPairSelect").addEventListener("change", (e) => {
      uiState.pair = e.target.value;
      const m = getActiveMarkets()[uiState.pair];
      if (m) document.getElementById("orderLimitPriceInput").value = m.price;
      loadCandlesForActivePair();
      renderAutopilotState();
    });

    document.querySelectorAll(".tf-btn").forEach((btn) => {
      btn.addEventListener("click", () => {
        document.querySelectorAll(".tf-btn").forEach((b) => b.classList.remove("active"));
        btn.classList.add("active");
        uiState.intervalMinutes = Number(btn.dataset.tf) || 60;
        loadCandlesForActivePair();
      });
    });

    // Spot Order Ticket
    document.getElementById("sideBuyBtn").addEventListener("click", () => {
      uiState.side = "BUY";
      document.getElementById("sideBuyBtn").classList.add("active");
      document.getElementById("sideSellBtn").classList.remove("active");
    });

    document.getElementById("sideSellBtn").addEventListener("click", () => {
      uiState.side = "SELL";
      document.getElementById("sideSellBtn").classList.add("active");
      document.getElementById("sideBuyBtn").classList.remove("active");
    });

    document.getElementById("orderTypeSelect").addEventListener("change", (e) => {
      const isLimit = e.target.value === "LIMIT";
      document.getElementById("limitPriceField").classList.toggle("hidden", !isLimit);
      const m = getActiveMarkets()[uiState.pair];
      if (isLimit && m) document.getElementById("orderLimitPriceInput").value = m.price;
    });

    document.querySelectorAll("[data-notional]").forEach((btn) => {
      btn.addEventListener("click", () => {
        document.getElementById("orderNotionalInput").value = btn.dataset.notional;
      });
    });

    const maxBtn = document.getElementById("orderMaxBalanceBtn");
    if (maxBtn) {
      maxBtn.addEventListener("click", () => {
        const [, quote] = uiState.pair.split("/");
        const mode = document.getElementById("orderModeSelect").value;
        const exId = document.getElementById("orderExchangeSelect").value;
        const ap = desktopState?.autopilot;
        let avail = 0;
        if (mode === "LIVE") {
          const bal = ap?.liveBalances?.[exId];
          if (bal) {
            const raw = quote === "CAD" ? bal.cadAvailable : bal.usdAvailable + bal.stableAvailable;
            avail = Number((raw * 0.995).toFixed(2));
          }
        } else {
          avail = Number((ap?.paperCash?.[quote] ?? 10000).toFixed(2));
        }
        document.getElementById("orderNotionalInput").value = avail > 0 ? avail : "";
      });
    }

    document.getElementById("paperOrderForm").addEventListener("submit", async (e) => {
      e.preventDefault();
      const fb = document.getElementById("orderTicketFeedback");
      fb.textContent = "Submitting spot order...";
      try {
        const type = document.getElementById("orderTypeSelect").value;
        const res = await bridge.placeSpotOrder({
          exchangeId: document.getElementById("orderExchangeSelect").value,
          mode: document.getElementById("orderModeSelect").value,
          pair: uiState.pair,
          side: uiState.side,
          type,
          notional: Number(document.getElementById("orderNotionalInput").value),
          limitPrice: type === "LIMIT" ? Number(document.getElementById("orderLimitPriceInput").value) : null,
          reason: "Manual Desk Ticket",
        });
        desktopState = res.state || desktopState;
        fb.textContent = `${res.receipt.mode} ${res.receipt.side} ${res.receipt.pair} on ${res.receipt.exchangeName} · ${res.receipt.status}`;
        renderGlobalState();
      } catch (err) {
        fb.textContent = err.message || "Order rejected.";
      }
    });

    document.getElementById("resetPaperDeskBtn").addEventListener("click", async () => {
      desktopState = await bridge.resetPaperDesk();
      renderGlobalState();
    });

    // Mining Lab inputs
    document.getElementById("touPresetSelect").addEventListener("change", (e) => {
      document.getElementById("rigPowerRateInput").value = e.target.value;
      updateMiningLab();
    });
    document.getElementById("miningForm").addEventListener("input", () => updateMiningLab());
    document.getElementById("openNiceHashBtn").addEventListener("click", async () => {
      const target = desktopState?.miningCatalog?.nicehashReferral?.url || "https://www.nicehash.com/";
      await bridge.openApprovedExternalUrl(target);
    });

    // Vault & Live Gate
    document.getElementById("vaultExchangeSelect").addEventListener("change", (e) => {
      const ex = e.target.value;
      document.getElementById("ndaxUserIdField").classList.toggle("hidden", ex !== "ndax");
      document.getElementById("vaultApiKeyLabel").textContent =
        ex === "coinbase" ? "COINBASE API KEY / CDP KEY NAME (organizations/.../apiKeys/...)" : "TRADE-ONLY API KEY";
      document.getElementById("vaultApiSecretLabel").textContent =
        ex === "coinbase" ? "COINBASE CDP EC PRIVATE KEY PEM (OR LEGACY HMAC SECRET)" : "API SECRET (ENCRYPTED LOCALLY)";
    });

    document.getElementById("syncAllBalancesBtn").addEventListener("click", async () => {
      const fb = document.getElementById("vaultFeedback");
      fb.textContent = "Syncing live USD & CAD balances across all configured exchanges...";
      try {
        const res = await bridge.fetchAllBalances();
        desktopState = res.state || desktopState;
        const count = Object.keys(res.results || {}).length;
        fb.textContent = count > 0 ? `Synced live balances for ${count} configured exchange(s).` : "Save at least one exchange key first.";
        renderGlobalState();
      } catch (err) {
        fb.textContent = err.message || "Balance sync failed.";
      }
    });

    document.getElementById("vaultForm").addEventListener("submit", async (e) => {
      e.preventDefault();
      const fb = document.getElementById("vaultFeedback");
      fb.textContent = "";
      try {
        const res = await bridge.saveExchangeKey({
          exchangeId: document.getElementById("vaultExchangeSelect").value,
          userId: document.getElementById("vaultUserIdInput").value,
          apiKey: document.getElementById("vaultApiKeyInput").value,
          apiSecret: document.getElementById("vaultApiSecretInput").value,
          withdrawalsOffConfirmed: document.getElementById("vaultWithdrawalsOffCheck").checked,
        });
        desktopState = res.state || res;
        document.getElementById("vaultApiKeyInput").value = "";
        document.getElementById("vaultApiSecretInput").value = "";
        fb.textContent = "Encrypted and saved strictly on this device (Withdrawals OFF confirmed). Click 'Test Live' to verify balances.";
        renderGlobalState();
      } catch (err) {
        fb.textContent = err.message || "Could not save credentials.";
      }
    });

    document.getElementById("runCertBtn").addEventListener("click", async () => {
      desktopState = await bridge.runExchangeVerification();
      renderGlobalState();
    });

    document.getElementById("liveOptInForm").addEventListener("submit", async (e) => {
      e.preventDefault();
      desktopState = await bridge.submitLiveOptIn({
        preflightFresh: document.getElementById("optInPreflightCheck").checked,
        riskAccepted: document.getElementById("optInRiskCheck").checked,
        typedPhrase: document.getElementById("optInPhraseInput").value,
      });
      renderGlobalState();
      document.getElementById("optInFeedback").textContent = desktopState.liveGate.unlocked
        ? "LIVE MODE UNLOCKED! You can now start Live Autopilot or submit Live Spot orders."
        : "Opt-in recorded. Live orders remain locked until all remaining blockers above are cleared.";
    });

    // Stripe membership verification & checkout
    document.getElementById("verifyMembershipForm").addEventListener("submit", async (e) => {
      e.preventDefault();
      const fb = document.getElementById("membershipFeedback");
      fb.textContent = "Checking server-side Firestore entitlement...";
      desktopState = await bridge.verifyStripeMembership({
        uid: document.getElementById("verifyUidInput").value.trim(),
        emailVerified: true,
        idToken: document.getElementById("verifyTokenInput").value.trim(),
      });
      renderGlobalState();
      fb.textContent = desktopState.entitlement?.reason || "Check complete.";
    });

    async function handleCheckout(tier) {
      const fb = document.getElementById("membershipFeedback");
      try {
        await bridge.startStripeCheckout({
          tier,
          idToken: document.getElementById("verifyTokenInput").value.trim(),
        });
        fb.textContent = `Opened Stripe Checkout for ${tier.toUpperCase()} in your system browser.`;
      } catch (err) {
        fb.textContent = err.message;
      }
    }

    document.getElementById("checkoutProBtn").addEventListener("click", () => handleCheckout("pro"));
    document.getElementById("checkoutEliteBtn").addEventListener("click", () => handleCheckout("elite"));
    document.getElementById("openPortalBtn").addEventListener("click", async () => {
      const fb = document.getElementById("membershipFeedback");
      try {
        await bridge.openStripePortal({ idToken: document.getElementById("verifyTokenInput").value.trim() });
        fb.textContent = "Opened Stripe Billing Portal in your system browser.";
      } catch (err) {
        fb.textContent = err.message;
      }
    });
  }

  init().catch((err) => console.error("Desktop init error:", err));
})();
