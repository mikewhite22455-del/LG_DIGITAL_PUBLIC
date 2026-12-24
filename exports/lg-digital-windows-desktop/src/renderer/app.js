"use strict";

/* ============================================================================
 * LG Digital Windows Desktop Renderer
 * - Uses window.lgDesktop IPC bridge inside Electron.
 * - Falls back cleanly to a clearly labeled Browser Preview shim when opened
 *   as a standalone HTML review artifact (never dispatches real orders).
 * - Strictly uses safe DOM creation (textContent / createElement — no innerHTML).
 * ============================================================================ */

(function () {
  const SAMPLE_MARKETS = {
    "BTC/CAD": { price: 132450.0, delta: 2.14, series: [128900, 129450, 130120, 129780, 130950, 131600, 131240, 131980, 132210, 132450] },
    "ETH/CAD": { price: 4920.5, delta: 1.48, series: [4780, 4815, 4802, 4845, 4870, 4862, 4895, 4912, 4904, 4920.5] },
    "SOL/CAD": { price: 274.2, delta: 4.32, series: [256, 259, 261, 260, 264, 268, 267, 271, 273, 274.2] },
    "XRP/CAD": { price: 3.18, delta: -0.65, series: [3.24, 3.22, 3.25, 3.21, 3.19, 3.2, 3.17, 3.16, 3.19, 3.18] },
    "BTC/USD": { price: 95420.0, delta: 2.08, series: [93100, 93500, 93900, 93720, 94300, 94750, 94610, 95020, 95280, 95420] },
    "ETH/USD": { price: 3542.0, delta: 1.35, series: [3455, 3470, 3464, 3495, 3510, 3504, 3521, 3530, 3528, 3542] },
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
      title: "2. Practice in Paper Mode (Default)",
      desc: "Run a simulated spot order on the $10,000 Paper Desk with stop-loss and take-profit rules.",
      targetView: "agent",
      cta: "Open Paper Desk",
    },
    {
      id: "withdrawals_off",
      title: "3. Encrypt Trade-Only Keys (Withdrawals OFF)",
      desc: "Store exchange API credentials locally on this PC with withdrawals disabled. Keys never leave your device.",
      targetView: "livegate",
      cta: "Open Key Vault",
    },
    {
      id: "verify_exchanges",
      title: "4. Pass 3-Exchange Zero-Funds Checks",
      desc: "Certify Kraken Pro, Coinbase Advanced, and NDAX across order, fill, cancel, and disconnect recovery without real funds.",
      targetView: "livegate",
      cta: "Run Checks",
    },
    {
      id: "stripe_membership",
      title: "5. Verify Stripe Pro / Elite Server-Side",
      desc: "Confirm your active Stripe membership through LG Digital's server-written Firestore entitlement bridge.",
      targetView: "membership",
      cta: "Check Stripe Tier",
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
    const state = {
      appVersion: "1.0.0-rc1 (Browser Preview)",
      executionMode: "PAPER",
      stopAllTripped: false,
      stopAllLog: [],
      verificationReport: null,
      entitlement: {
        tier: "free",
        active: false,
        source: null,
        expiresAtMs: 0,
        cancelAtPeriodEnd: false,
        verifiedServerSide: false,
        reason: "Browser review preview — live Stripe verification runs inside the installed Windows app.",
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
      return ["kraken", "coinbase", "ndax"].map((id) => {
        const entry = previewVault.get(id);
        return entry
          ? entry
          : { exchangeId: id, configured: false, maskedKey: "", withdrawalsOffConfirmed: false, encryptionMode: "preview-memory-only", updatedAt: null };
      });
    }

    function computeState() {
      const vaultSummaries = getSummaries();
      const blockers = [];
      if (state.stopAllTripped) blockers.push("STOP ALL emergency kill switch is active.");
      if (!state.verificationReport?.allPassed) {
        blockers.push("Kraken Pro, Coinbase Advanced, and NDAX must all pass zero-funds order, fill, cancel, and recovery checks.");
      }
      if (!state.entitlement.active) blockers.push("Server-verified Stripe Pro or Elite membership is required for Live Spot Trading.");
      if (!vaultSummaries.some((v) => v.configured && v.withdrawalsOffConfirmed)) {
        blockers.push("At least one on-device encrypted exchange key with Withdrawals OFF is required.");
      }
      if (!state.liveOptIn.riskAccepted || state.liveOptIn.typedPhrase !== "START LIVE" || !state.liveOptIn.preflightFresh) {
        blockers.push("Explicit Live-Mode opt-in (fresh preflight + risk checkbox + typing START LIVE) is required.");
      }
      blockers.push("RC1 Build Safety Lock: Live network order dispatch remains hard-locked pending clean Windows PC review and owner release flip.");

      return {
        ...state,
        vaultSummaries,
        liveGate: { unlocked: false, liveNetworkDispatchLocked: true, blockers },
        miningCatalog: {
          rigPresets: PRESETS,
          nicehashReferral: { url: "https://www.nicehash.com/", referralActive: false },
        },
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
        if (payload.withdrawalsOffConfirmed !== true) {
          throw new Error("Confirm Withdrawals & Transfers are DISABLED before saving.");
        }
        previewVault.set(payload.exchangeId, {
          exchangeId: payload.exchangeId,
          configured: true,
          maskedKey: `******${key.slice(-4)}`,
          withdrawalsOffConfirmed: true,
          encryptionMode: "preview-memory-only (DPAPI on Windows)",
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
          exchanges: [
            { id: "kraken", name: "Kraken Pro" },
            { id: "coinbase", name: "Coinbase Advanced" },
            { id: "ndax", name: "NDAX Canada" },
          ].map((ex) => ({
            exchangeId: ex.id,
            displayName: ex.name,
            passed: true,
            checks: {
              order: { passed: true, detail: "Signed limit order accepted in zero-funds simulator." },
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
      async verifyStripeMembership() {
        state.entitlement.reason = "Preview mode fails closed to FREE. Server verification runs in the Windows build once Stripe secrets are deployed.";
        return computeState();
      },
      async startStripeCheckout() {
        throw new Error("Browser Preview: Stripe Checkout launches in the installed Windows app after Stripe secrets are deployed.");
      },
      async openStripePortal() {
        throw new Error("Browser Preview: Stripe Billing Portal launches in the installed Windows app after Stripe secrets are deployed.");
      },
      async submitLiveOptIn(p) {
        state.liveOptIn = {
          riskAccepted: p.riskAccepted === true,
          typedPhrase: String(p.typedPhrase || "").trim().toUpperCase(),
          preflightFresh: p.preflightFresh === true,
        };
        return computeState();
      },
      async triggerStopAll(reason) {
        state.stopAllTripped = true;
        state.executionMode = "PAPER";
        state.liveOptIn = { riskAccepted: false, typedPhrase: "", preflightFresh: false };
        state.stopAllLog.unshift({ at: new Date().toISOString(), reason });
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
    };
  }

  const bridge = window.lgDesktop || createPreviewBridge();
  let desktopState = null;

  // Paper Desk Local State (Default $10,000 CAD)
  const paperDesk = {
    pair: "BTC/CAD",
    side: "BUY",
    timeframe: "1H",
    cash: 10000,
    positions: {}, // pair -> { qty, avgCost }
    realizedPnl: 0,
    journal: [],
  };

  function fmtMoney(v) {
    const n = Number(v) || 0;
    const sign = n < 0 ? "-" : "";
    return `${sign}$${Math.abs(n).toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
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

  function switchView(viewId) {
    document.querySelectorAll(".view-panel").forEach((panel) => {
      panel.classList.toggle("active", panel.id === `view-${viewId}`);
    });
    document.querySelectorAll(".nav-btn").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.view === viewId);
    });
    if (viewId === "agent") drawAgentChart();
    if (viewId === "miner") updateMiningLab();
  }

  function renderTicker() {
    const host = document.getElementById("tickerItems");
    clearEl(host);
    for (const [pair, m] of Object.entries(SAMPLE_MARKETS)) {
      const chip = makeEl("div", "ticker-chip");
      chip.appendChild(makeEl("strong", "", pair));
      chip.appendChild(makeEl("span", "", fmtMoney(m.price)));
      const d = makeEl("span", m.delta >= 0 ? "text-turquoise" : "text-crimson", `${m.delta >= 0 ? "+" : ""}${m.delta.toFixed(2)}%`);
      chip.appendChild(d);
      host.appendChild(chip);
    }
  }

  function renderGlobalState() {
    if (!desktopState) return;

    const modeBadge = document.getElementById("runtimeModeBadge");
    modeBadge.textContent = desktopState.executionMode === "LIVE" ? "LIVE SPOT" : "PAPER MODE";

    const stopBanner = document.getElementById("stopAllBanner");
    stopBanner.classList.toggle("hidden", !desktopState.stopAllTripped);

    const railLockBadge = document.getElementById("railLockBadge");
    const liveGateBadge = document.getElementById("liveGateStatusBadge");
    const unlocked = Boolean(desktopState.liveGate?.unlocked);
    railLockBadge.textContent = unlocked ? "UNLOCKED" : "LOCKED";
    railLockBadge.className = unlocked ? "badge badge-turquoise" : "badge badge-crimson";
    liveGateBadge.textContent = unlocked ? "LIVE READY" : "LIVE ORDERS LOCKED";
    liveGateBadge.className = unlocked ? "badge badge-turquoise" : "badge badge-crimson";

    // Membership pill
    const pill = document.getElementById("membershipPill");
    const pillText = document.getElementById("membershipPillText");
    if (desktopState.entitlement?.active) {
      pill.classList.add("status-pill-active");
      pillText.textContent = `TIER: ${desktopState.entitlement.tier.toUpperCase()} (SERVER VERIFIED)`;
    } else {
      pill.classList.remove("status-pill-active");
      pillText.textContent = "TIER: FREE (PAPER + MINING LAB)";
    }

    // KPI summaries
    const certPassed = Boolean(desktopState.verificationReport?.allPassed);
    const certEl = document.getElementById("kpiCertStatus");
    certEl.textContent = certPassed ? "3/3 PASSED (ZERO FUNDS)" : "READY TO RUN";
    certEl.className = certPassed ? "kpi-value text-turquoise" : "kpi-value text-gold";

    const vaultMode = desktopState.vaultSummaries?.[0]?.encryptionMode || "OS ENCRYPTED";
    document.getElementById("kpiVaultMode").textContent = vaultMode.toUpperCase();

    renderWalkthrough();
    renderCertMatrix();
    renderVaultSummaries();
    renderLiveBlockers();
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
    ];

    const gateLabels = [
      ["order", "ORDER"],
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
        makeEl("span", ex.passed ? "badge badge-turquoise" : "badge badge-gold", ex.passed ? "VERIFIED (ZERO FUNDS)" : "PENDING")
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
    const names = { kraken: "Kraken Pro", coinbase: "Coinbase Advanced", ndax: "NDAX Canada" };
    for (const item of desktopState.vaultSummaries || []) {
      const row = makeEl("div", "vault-row");
      const left = makeEl("div");
      left.appendChild(makeEl("strong", "", names[item.exchangeId] || item.exchangeId));
      const detail = item.configured
        ? ` · ${item.maskedKey} · Withdrawals OFF`
        : " · Not configured (Paper Mode only)";
      left.appendChild(makeEl("span", "mono-dim", detail));
      row.appendChild(left);

      if (item.configured) {
        const delBtn = makeEl("button", "btn btn-outline-crimson", "Remove");
        delBtn.type = "button";
        delBtn.addEventListener("click", async () => {
          desktopState = await bridge.deleteExchangeKey(item.exchangeId);
          renderGlobalState();
        });
        row.appendChild(delBtn);
      } else {
        row.appendChild(makeEl("span", "badge badge-gold", "LOCAL ONLY"));
      }
      host.appendChild(row);
    }
  }

  function renderLiveBlockers() {
    const list = document.getElementById("liveGateBlockers");
    clearEl(list);
    const blockers = desktopState.liveGate?.blockers || [];
    if (!blockers.length) {
      list.appendChild(makeEl("li", "text-turquoise", "All live-mode safety gates cleared."));
      return;
    }
    for (const b of blockers) {
      list.appendChild(makeEl("li", "", b));
    }
  }

  /* ================= PAPER DESK CHART & EXECUTION ================= */
  function drawAgentChart() {
    const canvas = document.getElementById("agentChartCanvas");
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    const market = SAMPLE_MARKETS[paperDesk.pair];
    const pts = market.series;
    const min = Math.min(...pts) * 0.996;
    const max = Math.max(...pts) * 1.004;
    const padL = 18;
    const padR = 76;
    const padT = 22;
    const padB = 28;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;

    // Grid lines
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
      ctx.fillText(fmtMoney(priceLabel), w - padR + 8, y + 4);
    }

    // Spline path
    const coords = pts.map((v, idx) => ({
      x: padL + (plotW / (pts.length - 1)) * idx,
      y: padT + ((max - v) / (max - min)) * plotH,
    }));

    const areaGrad = ctx.createLinearGradient(0, padT, 0, h - padB);
    areaGrad.addColorStop(0, "rgba(0, 255, 240, 0.34)");
    areaGrad.addColorStop(0.65, "rgba(255, 212, 71, 0.08)");
    areaGrad.addColorStop(1, "rgba(3, 20, 27, 0.0)");

    ctx.beginPath();
    ctx.moveTo(coords[0].x, h - padB);
    for (const c of coords) ctx.lineTo(c.x, c.y);
    ctx.lineTo(coords[coords.length - 1].x, h - padB);
    ctx.closePath();
    ctx.fillStyle = areaGrad;
    ctx.fill();

    // Glowing line
    const lineGrad = ctx.createLinearGradient(padL, 0, w - padR, 0);
    lineGrad.addColorStop(0, "#00FFF0");
    lineGrad.addColorStop(1, "#FFD447");
    ctx.strokeStyle = lineGrad;
    ctx.lineWidth = 3;
    ctx.beginPath();
    coords.forEach((c, idx) => (idx === 0 ? ctx.moveTo(c.x, c.y) : ctx.lineTo(c.x, c.y)));
    ctx.stroke();

    // Plot paper fills for current pair
    const fills = paperDesk.journal.filter((j) => j.pair === paperDesk.pair && j.status === "FILLED").slice(0, 6);
    fills.forEach((f, idx) => {
      const anchor = coords[Math.max(1, coords.length - 1 - idx)];
      ctx.beginPath();
      ctx.arc(anchor.x, anchor.y, 6, 0, Math.PI * 2);
      ctx.fillStyle = f.side === "BUY" ? "#00FFF0" : "#FF6B81";
      ctx.fill();
      ctx.strokeStyle = "#03141B";
      ctx.lineWidth = 2;
      ctx.stroke();
    });

    // Latest point beacon
    const last = coords[coords.length - 1];
    ctx.beginPath();
    ctx.arc(last.x, last.y, 8, 0, Math.PI * 2);
    ctx.fillStyle = "rgba(0, 255, 240, 0.25)";
    ctx.fill();
    ctx.beginPath();
    ctx.arc(last.x, last.y, 4, 0, Math.PI * 2);
    ctx.fillStyle = "#FFD447";
    ctx.fill();
  }

  function renderOrderBook() {
    const host = document.getElementById("orderBookBars");
    clearEl(host);
    const px = SAMPLE_MARKETS[paperDesk.pair].price;
    const rows = [
      { side: "ask", price: px * 1.0018, size: "0.42", pct: 74 },
      { side: "ask", price: px * 1.0009, size: "0.29", pct: 52 },
      { side: "bid", price: px * 0.9992, size: "0.51", pct: 86 },
      { side: "bid", price: px * 0.9981, size: "0.36", pct: 61 },
    ];
    for (const r of rows) {
      const row = makeEl("div", "depth-row");
      const fill = makeEl("div", `depth-fill ${r.side === "bid" ? "depth-fill-bid" : "depth-fill-ask"}`);
      fill.style.width = `${r.pct}%`;
      row.appendChild(fill);
      row.appendChild(makeEl("span", r.side === "bid" ? "text-turquoise" : "text-crimson", fmtMoney(r.price)));
      row.appendChild(makeEl("span", "", r.size));
      host.appendChild(row);
    }
  }

  function renderPaperDesk() {
    const m = SAMPLE_MARKETS[paperDesk.pair];
    document.getElementById("activePairPrice").textContent = fmtMoney(m.price);
    const deltaEl = document.getElementById("activePairDelta");
    deltaEl.textContent = `${m.delta >= 0 ? "+" : ""}${m.delta.toFixed(2)}%`;
    deltaEl.className = `delta-pill ${m.delta >= 0 ? "delta-up" : "delta-down"}`;

    let positionVal = 0;
    for (const [pair, pos] of Object.entries(paperDesk.positions)) {
      positionVal += pos.qty * (SAMPLE_MARKETS[pair]?.price || pos.avgCost);
    }
    const totalEquity = paperDesk.cash + positionVal;
    const totalPnl = totalEquity - 10000;
    const pnlPct = (totalPnl / 10000) * 100;

    document.getElementById("paperCashValue").textContent = fmtMoney(paperDesk.cash);
    document.getElementById("paperPositionValue").textContent = fmtMoney(positionVal);
    document.getElementById("paperTotalEquity").textContent = fmtMoney(totalEquity);
    const pnlEl = document.getElementById("paperPnlValue");
    pnlEl.textContent = `${fmtMoney(totalPnl)} (${pnlPct >= 0 ? "+" : ""}${pnlPct.toFixed(2)}%)`;
    pnlEl.className = `mono-kpi ${totalPnl >= 0 ? "text-turquoise" : "text-crimson"}`;

    const tbody = document.getElementById("paperJournalBody");
    clearEl(tbody);
    if (!paperDesk.journal.length) {
      const tr = document.createElement("tr");
      const td = makeEl("td", "mono-dim", "No paper orders yet. Place a simulated BUY or SELL order above.");
      td.colSpan = 9;
      tr.appendChild(td);
      tbody.appendChild(tr);
    } else {
      for (const entry of paperDesk.journal) {
        const tr = document.createElement("tr");
        tr.appendChild(makeEl("td", "", entry.time));
        tr.appendChild(makeEl("td", "", entry.pair));
        tr.appendChild(makeEl("td", entry.side === "BUY" ? "text-turquoise" : "text-crimson", entry.side));
        tr.appendChild(makeEl("td", "", entry.type));
        tr.appendChild(makeEl("td", "", entry.qty.toFixed(5)));
        tr.appendChild(makeEl("td", "", fmtMoney(entry.price)));
        tr.appendChild(makeEl("td", "", `${entry.slPct}% / ${entry.tpPct}%`));
        tr.appendChild(makeEl("td", entry.status === "FILLED" ? "text-turquoise" : "text-gold", entry.status));

        const actionTd = document.createElement("td");
        if (entry.status === "OPEN") {
          const cancelBtn = makeEl("button", "chip-btn", "Cancel");
          cancelBtn.type = "button";
          cancelBtn.addEventListener("click", () => {
            entry.status = "CANCELED";
            renderPaperDesk();
          });
          actionTd.appendChild(cancelBtn);
        } else {
          actionTd.textContent = "—";
        }
        tr.appendChild(actionTd);
        tbody.appendChild(tr);
      }
    }

    renderOrderBook();
    drawAgentChart();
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
    renderTicker();
    renderGlobalState();
    renderRigPresets();
    renderPaperDesk();
    await updateMiningLab();

    // Navigation buttons & hero jump CTAs
    document.querySelectorAll(".nav-btn").forEach((btn) => {
      btn.addEventListener("click", () => switchView(btn.dataset.view));
    });
    document.querySelectorAll("[data-jump]").forEach((btn) => {
      btn.addEventListener("click", () => switchView(btn.dataset.jump));
    });

    // HASHCADE pop-out window & iframe reload controls
    const popoutHashcadeBtn = document.getElementById("openHashcadePopoutBtn");
    if (popoutHashcadeBtn) {
      popoutHashcadeBtn.addEventListener("click", async () => {
        if (typeof bridge.openHashcadeWindow === "function") {
          await bridge.openHashcadeWindow();
        } else {
          window.open("./hashcade.html", "_blank", "noopener,noreferrer");
        }
      });
    }
    const reloadHashcadeBtn = document.getElementById("reloadHashcadeBtn");
    if (reloadHashcadeBtn) {
      reloadHashcadeBtn.addEventListener("click", () => {
        const frame = document.getElementById("hashcadeFrame");
        if (frame) frame.src = "./hashcade.html";
      });
    }

    // Theme switcher
    document.getElementById("themeSelect").addEventListener("change", (e) => {
      document.body.setAttribute("data-theme", e.target.value);
      drawAgentChart();
    });

    // STOP ALL kill switch
    document.getElementById("stopAllBtn").addEventListener("click", async () => {
      desktopState = await bridge.triggerStopAll("User pressed top-bar STOP ALL emergency button.");
      // Also cancel any OPEN simulated paper orders
      paperDesk.journal.forEach((j) => {
        if (j.status === "OPEN") j.status = "CANCELED";
      });
      renderGlobalState();
      renderPaperDesk();
    });

    document.getElementById("resetStopAllBtn").addEventListener("click", async () => {
      desktopState = await bridge.resetStopAll();
      renderGlobalState();
    });

    // Paper Desk controls
    document.getElementById("paperPairSelect").addEventListener("change", (e) => {
      paperDesk.pair = e.target.value;
      document.getElementById("orderLimitPriceInput").value = SAMPLE_MARKETS[paperDesk.pair].price;
      renderPaperDesk();
    });

    document.querySelectorAll(".tf-btn").forEach((btn) => {
      btn.addEventListener("click", () => {
        document.querySelectorAll(".tf-btn").forEach((b) => b.classList.remove("active"));
        btn.classList.add("active");
        paperDesk.timeframe = btn.dataset.tf;
        drawAgentChart();
      });
    });

    document.getElementById("sideBuyBtn").addEventListener("click", () => {
      paperDesk.side = "BUY";
      document.getElementById("sideBuyBtn").classList.add("active");
      document.getElementById("sideSellBtn").classList.remove("active");
    });

    document.getElementById("sideSellBtn").addEventListener("click", () => {
      paperDesk.side = "SELL";
      document.getElementById("sideSellBtn").classList.add("active");
      document.getElementById("sideBuyBtn").classList.remove("active");
    });

    document.getElementById("orderTypeSelect").addEventListener("change", (e) => {
      const isLimit = e.target.value === "LIMIT";
      document.getElementById("limitPriceField").classList.toggle("hidden", !isLimit);
      if (isLimit) {
        document.getElementById("orderLimitPriceInput").value = SAMPLE_MARKETS[paperDesk.pair].price;
      }
    });

    document.querySelectorAll("[data-notional]").forEach((btn) => {
      btn.addEventListener("click", () => {
        document.getElementById("orderNotionalInput").value = btn.dataset.notional;
      });
    });

    document.getElementById("paperOrderForm").addEventListener("submit", async (e) => {
      e.preventDefault();
      const notional = Math.max(10, Number(document.getElementById("orderNotionalInput").value) || 0);
      const type = document.getElementById("orderTypeSelect").value;
      const m = SAMPLE_MARKETS[paperDesk.pair];
      const execPrice = type === "LIMIT" ? Number(document.getElementById("orderLimitPriceInput").value) || m.price : m.price;
      const qty = notional / execPrice;
      const slPct = Number(document.getElementById("orderStopLossInput").value) || 3;
      const tpPct = Number(document.getElementById("orderTakeProfitInput").value) || 6.5;

      let status = type === "MARKET" ? "FILLED" : "OPEN";
      if (status === "FILLED") {
        if (paperDesk.side === "BUY") {
          if (notional > paperDesk.cash) return;
          paperDesk.cash -= notional;
          const prev = paperDesk.positions[paperDesk.pair] || { qty: 0, avgCost: 0 };
          const nextQty = prev.qty + qty;
          paperDesk.positions[paperDesk.pair] = {
            qty: nextQty,
            avgCost: (prev.qty * prev.avgCost + notional) / nextQty,
          };
        } else {
          const prev = paperDesk.positions[paperDesk.pair];
          if (!prev || prev.qty <= 0) return;
          const sellQty = Math.min(prev.qty, qty);
          paperDesk.cash += sellQty * execPrice;
          prev.qty -= sellQty;
          if (prev.qty <= 1e-8) delete paperDesk.positions[paperDesk.pair];
        }
      }

      paperDesk.journal.unshift({
        time: new Date().toLocaleTimeString(),
        pair: paperDesk.pair,
        side: paperDesk.side,
        type,
        qty,
        price: execPrice,
        slPct,
        tpPct,
        status,
      });

      desktopState = await bridge.saveWalkthroughStep("paper_trade", true);
      renderGlobalState();
      renderPaperDesk();
    });

    document.getElementById("resetPaperDeskBtn").addEventListener("click", () => {
      paperDesk.cash = 10000;
      paperDesk.positions = {};
      paperDesk.journal = [];
      renderPaperDesk();
    });

    document.getElementById("simulateTickBtn").addEventListener("click", () => {
      for (const m of Object.values(SAMPLE_MARKETS)) {
        const pct = (Math.random() - 0.48) * 0.008;
        m.price = Number((m.price * (1 + pct)).toFixed(m.price > 100 ? 2 : 4));
        m.delta = Number((m.delta + pct * 100).toFixed(2));
        m.series.push(m.price);
        if (m.series.length > 14) m.series.shift();
      }
      renderTicker();
      renderPaperDesk();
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
      document.getElementById("ndaxUserIdField").classList.toggle("hidden", e.target.value !== "ndax");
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
        fb.textContent = "Encrypted and saved strictly on this device (Withdrawals OFF confirmed).";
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
        ? "Live Mode unlocked."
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
