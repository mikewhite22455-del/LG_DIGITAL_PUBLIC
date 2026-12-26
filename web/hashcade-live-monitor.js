/**
 * LG DIGITAL · HASHCADE — Live Canadian Solo Pool, IP Rig Auto-Discovery, CAD Economics & Partner Hub Controller
 * Strict safe DOM creation (zero innerHTML for untrusted rig/pool strings).
 * Works seamlessly on Web Browser AND Windows Desktop (both pop-out preload and embedded iframe postMessage bridge).
 */

import {
  BTC_DEFAULT_BLOCK_REWARD,
  BTC_DEFAULT_NETWORK_DIFF,
  CANADIAN_HYDRO_PRESETS,
  HASHCADE_POOL_PRESETS,
  TWOMINERS_SOLO_COIN_PORTS,
  buildDualPortStratumConfig,
  calculateBestDiffProgress,
  calculateRigPowerCost,
  formatDifficulty,
  formatHashrateGhs,
  parseBitaxeSystemInfo,
  parseCkpoolStats,
  parseHashcadeOwnPoolStats,
  parsePrivateLanRange,
  parsePublicPoolStats,
  parseTwoMinersSoloStats,
  resolvePartnerLinks,
  validatePrivateLanIp,
  validateSoloPoolAddress,
} from "./hashcade-pool-engine.mjs";

const LIVE_STORAGE_KEY = "hashcade_live_monitor_v1";
const FREE_RIG_LIMIT = 1;

function el(id) {
  return document.getElementById(id);
}

/* ── Desktop IPC Bridge (Direct Preload OR Embedded Iframe postMessage) ── */
function createDesktopBridge() {
  let iframeBridgeReady = false;
  let proUnlocked = false;
  const pending = new Map();

  if (typeof window !== "undefined") {
    window.addEventListener("message", (event) => {
      const msg = event.data;
      if (!msg || msg.ns !== "hashcade_desktop_rpc_res" || !pending.has(msg.id)) return;
      const { resolve } = pending.get(msg.id);
      pending.delete(msg.id);
      resolve(msg);
    });
  }

  function invokeIframe(method, payload) {
    return new Promise((resolve) => {
      if (typeof window === "undefined" || window.parent === window) {
        resolve({ ok: false, error: "Not inside desktop iframe." });
        return;
      }
      const id = `hc-rpc-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
      const timer = window.setTimeout(() => {
        pending.delete(id);
        resolve({ ok: false, error: "Desktop bridge timed out." });
      }, 15000);
      pending.set(id, {
        resolve: (msg) => {
          window.clearTimeout(timer);
          resolve(msg);
        },
      });
      try {
        window.parent.postMessage({ ns: "hashcade_desktop_rpc", id, method, payload }, "*");
      } catch {
        window.clearTimeout(timer);
        pending.delete(id);
        resolve({ ok: false, error: "Desktop bridge unavailable." });
      }
    });
  }

  async function detect() {
    if (typeof window !== "undefined" && window.lgDesktop?.hashcadeProbeRig) {
      iframeBridgeReady = true;
      try {
        const init = await window.lgDesktop.getInitialState?.();
        proUnlocked = Boolean(init?.entitlement?.active);
      } catch { /* ignore */ }
      return { desktopAvailable: true, proUnlocked };
    }
    if (typeof window !== "undefined" && window.parent !== window) {
      const ping = await invokeIframe("ping", {});
      if (ping.ok && ping.result?.desktopAvailable) {
        iframeBridgeReady = true;
        proUnlocked = Boolean(ping.result?.proUnlocked);
        return { desktopAvailable: true, proUnlocked };
      }
    }
    return { desktopAvailable: false, proUnlocked: false };
  }

  return {
    detect,
    isDesktop: () => Boolean((typeof window !== "undefined" && window.lgDesktop?.hashcadeProbeRig) || iframeBridgeReady),
    isProUnlocked: () => proUnlocked,
    async probeRig(ip) {
      if (window.lgDesktop?.hashcadeProbeRig) return window.lgDesktop.hashcadeProbeRig(ip);
      if (iframeBridgeReady) {
        const r = await invokeIframe("probeRig", { ip });
        return r.ok ? r.result : { found: false, ip, error: r.error };
      }
      return null;
    },
    async scanLan(rangeInput) {
      if (window.lgDesktop?.hashcadeScanLan) return window.lgDesktop.hashcadeScanLan(rangeInput);
      if (iframeBridgeReady) {
        const r = await invokeIframe("scanLan", { rangeInput });
        return r.ok ? r.result : { ok: false, error: r.error, rigs: [], scanned: 0 };
      }
      return null;
    },
    async fetchSoloPool(payload) {
      if (window.lgDesktop?.hashcadeFetchSoloPool) return window.lgDesktop.hashcadeFetchSoloPool(payload);
      if (iframeBridgeReady) {
        const r = await invokeIframe("fetchSoloPool", payload);
        return r.ok ? r.result : { ok: false, error: r.error };
      }
      return null;
    },
    async fetchNiceHashOrders(payload) {
      if (window.lgDesktop?.hashcadeFetchNiceHashOrders) return window.lgDesktop.hashcadeFetchNiceHashOrders(payload);
      if (iframeBridgeReady) {
        const r = await invokeIframe("fetchNiceHashOrders", payload);
        return r.ok ? r.result : { ok: false, error: r.error };
      }
      return null;
    },
  };
}

export function initHashcadeLiveMonitor({ getFxState, playAlertTone, showToast }) {
  const panel = el("hc-panel-livepool");
  if (!panel) return { refreshCurrency: () => {}, updatePartnerOverrides: () => {}, onTabActivated: () => {} };

  const desktopBridge = createDesktopBridge();

  const saved = (() => {
    try {
      return JSON.parse(window.localStorage.getItem(LIVE_STORAGE_KEY) || "{}");
    } catch {
      return {};
    }
  })();

  const state = {
    poolId: HASHCADE_POOL_PRESETS.some((p) => p.id === saved.poolId) ? saved.poolId : "hashcade_ca_solo",
    coin: TWOMINERS_SOLO_COIN_PORTS[saved.coin] ? saved.coin : "btc",
    customHost: typeof saved.customHost === "string" && saved.customHost ? saved.customHost : "ca-solo.lg-digital.ca",
    customStatsUrl: typeof saved.customStatsUrl === "string" ? saved.customStatsUrl : "",
    walletAddress: typeof saved.walletAddress === "string" ? saved.walletAddress : "",
    workerName: typeof saved.workerName === "string" && saved.workerName ? saved.workerName : "hashcade1",
    hydroId: CANADIAN_HYDRO_PRESETS.some((h) => h.id === saved.hydroId) ? saved.hydroId : "qc",
    pollIntervalSec: [0, 10, 15, 30].includes(Number(saved.pollIntervalSec)) ? Number(saved.pollIntervalSec) : 15,
    soundAlerts: saved.soundAlerts !== false,
    proOverride: Boolean(saved.proOverride),
    rigIps: Array.isArray(saved.rigIps) ? saved.rigIps.filter((ip) => validatePrivateLanIp(ip).valid).slice(0, 64) : [],
    rigsByIp: new Map(),
    poolStats: null,
    nicehashOrders: [],
    bestDiffRecord: Number(saved.bestDiffRecord) || 0,
    waveSamples: [],
    sparkBlips: [],
    partnerOverrides: {},
    pollTimer: null,
    scanning: false,
    obsMode: false,
  };

  function persist() {
    try {
      window.localStorage.setItem(
        LIVE_STORAGE_KEY,
        JSON.stringify({
          poolId: state.poolId,
          coin: state.coin,
          customHost: state.customHost,
          customStatsUrl: state.customStatsUrl,
          walletAddress: state.walletAddress,
          workerName: state.workerName,
          hydroId: state.hydroId,
          pollIntervalSec: state.pollIntervalSec,
          soundAlerts: state.soundAlerts,
          proOverride: state.proOverride,
          rigIps: state.rigIps,
          bestDiffRecord: state.bestDiffRecord,
        }),
      );
    } catch { /* ignore storage quota */ }
  }

  function fx() {
    const f = getFxState ? getFxState() : { currency: "CAD", btcUsd: 100000, usdToCad: 1.38 };
    return {
      currency: f.currency === "USD" ? "USD" : "CAD",
      btcUsd: Number(f.btcUsd) > 0 ? Number(f.btcUsd) : 100000,
      usdToCad: Number(f.usdToCad) > 0 ? Number(f.usdToCad) : 1.38,
    };
  }

  function isProActive() {
    return desktopBridge.isProUnlocked() || state.proOverride;
  }

  function currentHydro() {
    return CANADIAN_HYDRO_PRESETS.find((h) => h.id === state.hydroId) || CANADIAN_HYDRO_PRESETS[0];
  }

  function fmtFiat(usdAmount) {
    const f = fx();
    const val = f.currency === "CAD" ? usdAmount * f.usdToCad : usdAmount;
    return `$${val.toLocaleString("en-US", { maximumFractionDigits: val >= 1000 ? 0 : 2 })} ${f.currency}`;
  }

  function setStatusBanner(id, message, tone = "") {
    const node = el(id);
    if (!node) return;
    if (!message) {
      node.hidden = true;
      node.textContent = "";
      return;
    }
    node.hidden = false;
    node.className = `hc-alert-banner${tone ? ` ${tone}` : ""}`;
    node.textContent = message;
  }

  async function copyText(text, btn) {
    const orig = btn?.textContent || "Copy";
    try {
      await navigator.clipboard.writeText(text);
      if (btn) {
        btn.textContent = "✓ Copied";
        window.setTimeout(() => { btn.textContent = orig; }, 1600);
      }
      showToast?.("Copied to clipboard!");
    } catch {
      showToast?.(text);
    }
  }

  /* ── Render Jackpot, Hydro & Dual-Port Stratum Cards ── */
  function renderTopEconomicsAndStratum() {
    const f = fx();
    const hydro = currentHydro();
    const jackpotUsd = BTC_DEFAULT_BLOCK_REWARD * f.btcUsd;
    const jackpotEl = el("hc-live-jackpot-fiat");
    if (jackpotEl) {
      jackpotEl.textContent = `${BTC_DEFAULT_BLOCK_REWARD} BTC ≈ ${fmtFiat(jackpotUsd)}`;
    }
    const hydroBadge = el("hc-live-hydro-rate");
    if (hydroBadge) {
      const rateDisplay = f.currency === "CAD"
        ? `$${hydro.kwhCad.toFixed(3)} CAD/kWh`
        : `$${(hydro.kwhCad / f.usdToCad).toFixed(3)} USD/kWh`;
      hydroBadge.textContent = `${hydro.label} · ${rateDisplay}`;
    }

    const coinRow = el("hc-live-coin-wrap");
    if (coinRow) coinRow.hidden = state.poolId !== "twominers_solo";
    const ownPoolRow = el("hc-live-ownpool-wrap");
    if (ownPoolRow) ownPoolRow.hidden = state.poolId !== "hashcade_ca_solo";

    const preset = HASHCADE_POOL_PRESETS.find((p) => p.id === state.poolId) || HASHCADE_POOL_PRESETS[0];
    const descEl = el("hc-live-pool-desc");
    if (descEl) descEl.textContent = preset.description;
    const feeEl = el("hc-live-pool-fee-badge");
    if (feeEl) feeEl.textContent = preset.badge;

    const cfg = buildDualPortStratumConfig({
      poolId: state.poolId,
      coin: state.coin,
      customHost: state.customHost,
      walletAddress: state.walletAddress,
      workerName: state.workerName,
    });

    if (el("hc-stratum-std-url")) el("hc-stratum-std-url").textContent = cfg.standard.stratumUrl;
    if (el("hc-stratum-std-user")) el("hc-stratum-std-user").textContent = cfg.standard.username;
    if (el("hc-stratum-std-pass")) el("hc-stratum-std-pass").textContent = cfg.standard.password;
    if (el("hc-stratum-std-best")) el("hc-stratum-std-best").textContent = cfg.standard.bestFor;

    if (el("hc-stratum-nh-url")) el("hc-stratum-nh-url").textContent = cfg.nicehash.stratumUrl;
    if (el("hc-stratum-nh-host")) el("hc-stratum-nh-host").textContent = `${cfg.nicehash.hostOnly}  ·  Port ${cfg.nicehash.port}`;
    if (el("hc-stratum-nh-user")) el("hc-stratum-nh-user").textContent = cfg.nicehash.username;
    if (el("hc-stratum-nh-notes")) el("hc-stratum-nh-notes").textContent = cfg.nicehash.verifierNotes;
  }

  /* ── Render Live Pool Stats ── */
  function renderPoolTelemetry() {
    const s = state.poolStats;
    if (el("hc-lp-hashrate")) el("hc-lp-hashrate").textContent = s ? s.hashrateText : "—";
    if (el("hc-lp-workers")) el("hc-lp-workers").textContent = s ? String(s.workersOnline ?? 0) : "—";
    if (el("hc-lp-bestdiff")) el("hc-lp-bestdiff").textContent = s ? s.bestDiffText : "—";
    if (el("hc-lp-shares")) el("hc-lp-shares").textContent = s ? Number(s.shares || 0).toLocaleString("en-US") : "—";
    if (el("hc-lp-mode-pill")) {
      el("hc-lp-mode-pill").textContent = s ? `MODE: ${(s.poolMode || "solo").toUpperCase()}` : "PHASE 1: SOLO";
    }

    const pillsWrap = el("hc-lp-workers-list");
    if (pillsWrap) {
      pillsWrap.replaceChildren();
      const workers = Array.isArray(s?.workers) ? s.workers : [];
      if (!workers.length) {
        const empty = document.createElement("span");
        empty.className = "hc-live-muted-note";
        empty.textContent = s
          ? "Pool responded — point a rig or NiceHash order at the Stratum port above to see live workers."
          : "Enter your payout wallet and click Check Live Pool to stream shares & best difficulty.";
        pillsWrap.appendChild(empty);
      } else {
        for (const w of workers) {
          const pill = document.createElement("span");
          pill.className = "hc-worker-pill";
          const lamp = document.createElement("span");
          lamp.className = `hc-lamp ${w.online ? "online" : "offline"}`;
          const txt = document.createElement("span");
          txt.textContent = `${w.name} · ${w.hashrateText}${w.bestDiffText && w.bestDiffText !== "—" ? ` · Best ${w.bestDiffText}` : ""}`;
          pill.append(lamp, txt);
          pillsWrap.appendChild(pill);
        }
      }
    }
  }

  /* ── Aggregate Telemetry + Block-Shot Meter + OBS Overlay + Canvas ── */
  function computeAggregateTelemetry() {
    let totalRigGhs = 0;
    let totalRigPowerW = 0;
    let onlineRigs = 0;
    let overheatRigs = 0;
    let bestDiff = state.poolStats?.bestDiff || 0;

    for (const rig of state.rigsByIp.values()) {
      if (rig.status !== "offline") {
        onlineRigs += 1;
        totalRigGhs += Number(rig.hashrateGhs) || 0;
        totalRigPowerW += Number(rig.powerW) || 0;
      }
      if (rig.status === "overheat") overheatRigs += 1;
      if ((Number(rig.bestDiff) || 0) > bestDiff) bestDiff = Number(rig.bestDiff);
    }
    const totalGhs = Math.max(totalRigGhs, Number(state.poolStats?.hashrateGhs) || 0);
    return { totalGhs, totalRigGhs, totalRigPowerW, onlineRigs, overheatRigs, bestDiff };
  }

  function renderBlockShotAndObs() {
    const agg = computeAggregateTelemetry();
    const prog = calculateBestDiffProgress(agg.bestDiff, BTC_DEFAULT_NETWORK_DIFF);
    const f = fx();

    if (agg.bestDiff > state.bestDiffRecord && agg.bestDiff > 0) {
      const hadPrev = state.bestDiffRecord > 0;
      state.bestDiffRecord = agg.bestDiff;
      persist();
      if (hadPrev) {
        state.sparkBlips.push({ t: Date.now(), label: `NEW BEST ${prog.bestDiffText}!` });
        if (state.soundAlerts) playAlertTone?.("record");
        showToast?.(`🏆 NEW BEST SHARE RECORD: ${prog.bestDiffText}!`);
      }
    }

    if (el("hc-bs-best")) el("hc-bs-best").textContent = prog.bestDiffText;
    if (el("hc-bs-net")) el("hc-bs-net").textContent = prog.networkDiffText;
    if (el("hc-bs-gap")) el("hc-bs-gap").textContent = prog.gapFactorText;
    if (el("hc-bs-fill")) el("hc-bs-fill").style.width = `${prog.logMeterPct}%`;
    if (el("hc-bs-total-hr")) el("hc-bs-total-hr").textContent = formatHashrateGhs(agg.totalGhs);

    // Sync OBS Streamer Overlay HUD
    if (el("hc-obs-hashrate")) el("hc-obs-hashrate").textContent = formatHashrateGhs(agg.totalGhs);
    if (el("hc-obs-bestdiff")) el("hc-obs-bestdiff").textContent = `${prog.bestDiffText} / ${prog.networkDiffText}`;
    if (el("hc-obs-rigs")) el("hc-obs-rigs").textContent = `${agg.onlineRigs} rig${agg.onlineRigs === 1 ? "" : "s"} online`;
    if (el("hc-obs-jackpot")) el("hc-obs-jackpot").textContent = fmtFiat(BTC_DEFAULT_BLOCK_REWARD * f.btcUsd);

    drawWaveCanvas(agg.totalGhs);
  }

  function drawWaveCanvas(currentGhs = 0) {
    const canvas = el("hc-live-wave-canvas");
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    // Background grid
    ctx.fillStyle = "#020A0D";
    ctx.fillRect(0, 0, w, h);
    ctx.strokeStyle = "rgba(66, 217, 213, 0.14)";
    ctx.lineWidth = 1;
    for (let x = 0; x < w; x += 44) {
      ctx.beginPath();
      ctx.moveTo(x, 0);
      ctx.lineTo(x, h);
      ctx.stroke();
    }
    for (let y = 0; y < h; y += 34) {
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(w, y);
      ctx.stroke();
    }

    const samples = state.waveSamples.length ? state.waveSamples : [0, 0, 0, 0, 0, 0];
    const maxVal = Math.max(1, ...samples, currentGhs) * 1.2;

    // Area gradient under live hashrate line
    const grad = ctx.createLinearGradient(0, 12, 0, h);
    grad.addColorStop(0, "rgba(69, 244, 238, 0.35)");
    grad.addColorStop(1, "rgba(66, 217, 213, 0.02)");

    ctx.beginPath();
    samples.forEach((val, idx) => {
      const px = samples.length === 1 ? w : (idx / (samples.length - 1)) * (w - 20) + 10;
      const py = h - 16 - (Math.max(0, val) / maxVal) * (h - 34);
      if (idx === 0) ctx.moveTo(px, py);
      else ctx.lineTo(px, py);
    });
    ctx.lineTo(w - 10, h - 10);
    ctx.lineTo(10, h - 10);
    ctx.closePath();
    ctx.fillStyle = grad;
    ctx.fill();

    // Glowing turquoise waveform stroke
    ctx.beginPath();
    samples.forEach((val, idx) => {
      const px = samples.length === 1 ? w : (idx / (samples.length - 1)) * (w - 20) + 10;
      const py = h - 16 - (Math.max(0, val) / maxVal) * (h - 34);
      if (idx === 0) ctx.moveTo(px, py);
      else ctx.lineTo(px, py);
    });
    ctx.strokeStyle = "#45F4EE";
    ctx.lineWidth = 2.6;
    ctx.stroke();

    // Latest point pulse dot
    const lastVal = samples[samples.length - 1] || 0;
    const lx = w - 10;
    const ly = h - 16 - (Math.max(0, lastVal) / maxVal) * (h - 34);
    ctx.beginPath();
    ctx.arc(lx, ly, 5, 0, Math.PI * 2);
    ctx.fillStyle = "#FFDA7B";
    ctx.fill();

    // Live readout badge inside canvas
    ctx.fillStyle = "#F4DD9A";
    ctx.font = "700 13px 'DM Mono', monospace";
    ctx.fillText(`LIVE TELEMETRY · ${formatHashrateGhs(currentGhs)}`, 14, 22);
    ctx.fillStyle = "#8EAFBA";
    ctx.font = "600 11px 'DM Mono', monospace";
    ctx.fillText(`SAMPLES: ${state.waveSamples.length}`, w - 104, 22);
  }

  /* ── Render Live Rig Cards (100% Safe DOM creation via textContent) ── */
  function renderRigCards() {
    const grid = el("hc-live-rigs-grid");
    if (!grid) return;
    grid.replaceChildren();

    const f = fx();
    const hydro = currentHydro();
    const rigs = Array.from(state.rigsByIp.values());

    if (el("hc-rig-count-pill")) {
      const limitLabel = isProActive() ? "UNLIMITED (PRO)" : `FREE TIER: ${state.rigIps.length}/${FREE_RIG_LIMIT} RIG`;
      el("hc-rig-count-pill").textContent = `${rigs.length} connected · ${limitLabel}`;
    }

    if (!rigs.length) {
      const empty = document.createElement("div");
      empty.className = "hc-live-empty";
      const h = document.createElement("strong");
      h.textContent = "No solo mining rigs connected yet";
      const p = document.createElement("p");
      p.textContent = desktopBridge.isDesktop()
        ? "Enter your Bitaxe or Antminer local IP (e.g., 192.168.1.42) or click Auto-Scan LAN (192.168.1.0/24) to pick up all solo rigs on your network."
        : "Enter a local Bitaxe IP on HTTP, or open the LG Digital Windows Desktop App for automatic LAN subnet scanning + Antminer/WhatsMiner TCP :4028 telemetry.";
      empty.append(h, p);
      grid.appendChild(empty);
      return;
    }

    for (const rig of rigs) {
      const card = document.createElement("article");
      card.className = `hc-rig-card status-${rig.status || "online"}`;

      const head = document.createElement("div");
      head.className = "hc-rig-head";

      const titleWrap = document.createElement("div");
      const nameRow = document.createElement("div");
      nameRow.className = "hc-rig-title-row";
      const led = document.createElement("span");
      led.className = `hc-lamp ${rig.status === "offline" ? "offline" : rig.status === "overheat" ? "overheat" : "online"}`;
      const nameEl = document.createElement("strong");
      nameEl.textContent = rig.hostname || rig.ip;
      const protoEl = document.createElement("span");
      protoEl.className = "hc-rig-proto-badge";
      protoEl.textContent = rig.protocolLabel || "Solo Rig";
      nameRow.append(led, nameEl, protoEl);

      const subEl = document.createElement("div");
      subEl.className = "hc-rig-sub";
      subEl.textContent = `${rig.model || "Solo Miner"} · ${rig.ip} · Uptime ${rig.uptimeText || "—"}`;
      titleWrap.append(nameRow, subEl);

      const actions = document.createElement("div");
      actions.className = "hc-rig-actions";
      const refreshBtn = document.createElement("button");
      refreshBtn.type = "button";
      refreshBtn.className = "hc-rig-mini-btn";
      refreshBtn.textContent = "↻";
      refreshBtn.setAttribute("aria-label", `Refresh rig ${rig.ip}`);
      refreshBtn.addEventListener("click", () => pollSingleRig(rig.ip, true));

      const removeBtn = document.createElement("button");
      removeBtn.type = "button";
      removeBtn.className = "hc-rig-mini-btn danger";
      removeBtn.textContent = "✕";
      removeBtn.setAttribute("aria-label", `Remove rig ${rig.ip}`);
      removeBtn.addEventListener("click", () => {
        state.rigIps = state.rigIps.filter((x) => x !== rig.ip);
        state.rigsByIp.delete(rig.ip);
        persist();
        renderRigCards();
        renderBlockShotAndObs();
      });
      actions.append(refreshBtn, removeBtn);
      head.append(titleWrap, actions);

      const kpis = document.createElement("div");
      kpis.className = "hc-rig-kpis";
      const powerCost = calculateRigPowerCost({
        powerW: rig.powerW,
        kwhRateCad: hydro.kwhCad,
        currency: f.currency,
        usdToCad: f.usdToCad,
      });

      const stats = [
        ["Hashrate", rig.hashrateText || "0 GH/s"],
        ["Best Share", rig.bestDiffText || "0"],
        ["Shares", `${rig.sharesAccepted ?? 0} / ${rig.sharesRejected ?? 0} rej`],
        ["Temp · Fan", `${rig.tempC || 0}°C · ${rig.fanRpm || 0} RPM`],
        ["Power Cost", rig.powerW > 0 ? `${rig.powerW}W · ${powerCost.displayDaily}` : "—"],
        ["Pool", rig.poolUrl || "—"],
      ];
      for (const [k, v] of stats) {
        const cell = document.createElement("div");
        cell.className = "hc-rig-stat";
        const sLbl = document.createElement("small");
        sLbl.textContent = k;
        const sVal = document.createElement("strong");
        sVal.textContent = v;
        cell.append(sLbl, sVal);
        kpis.appendChild(cell);
      }

      // Heat bar
      const tempPct = Math.min(100, Math.max(8, Math.round(((Number(rig.tempC) || 0) / 95) * 100)));
      const heatWrap = document.createElement("div");
      heatWrap.className = "hc-rig-heatbar";
      const heatFill = document.createElement("div");
      heatFill.className = `hc-rig-heatfill${(Number(rig.tempC) || 0) >= 75 ? " hot" : ""}`;
      heatFill.style.width = `${tempPct}%`;
      heatWrap.appendChild(heatFill);

      card.append(head, kpis, heatWrap);
      grid.appendChild(card);
    }
  }

  /* ── Render 6-Partner Affiliate Hub ── */
  function renderPartnersHub() {
    const grid = el("hc-live-partners-grid");
    if (!grid) return;
    grid.replaceChildren();

    const partners = resolvePartnerLinks(state.partnerOverrides);
    for (const p of partners) {
      const tile = document.createElement("article");
      tile.className = `hc-partner-tile${p.canadian ? " is-canadian" : ""}`;

      const tag = document.createElement("span");
      tag.className = "hc-partner-tag";
      tag.textContent = p.badge;

      const h3 = document.createElement("h3");
      h3.textContent = p.name;

      const desc = document.createElement("p");
      desc.textContent = p.summary;

      const foot = document.createElement("div");
      foot.className = "hc-partner-foot";

      const meta = document.createElement("small");
      meta.textContent = p.affiliateActive ? `${p.commissionNote} · Partner Active` : p.commissionNote;

      const link = document.createElement("a");
      link.className = p.category === "hashpower" ? "hc-nh-signup-btn" : "hc-sec-btn hc-partner-btn";
      link.href = p.url;
      link.target = "_blank";
      link.rel = p.affiliateActive ? "noopener noreferrer sponsored" : "noopener noreferrer";
      link.setAttribute("data-affiliate-partner", p.id);
      link.textContent = p.ctaLabel;

      foot.append(meta, link);
      tile.append(tag, h3, desc, foot);
      grid.appendChild(tile);
    }

    // Also update the NiceHash & MRR quick buttons inside the Stratum NiceHash card
    const byId = Object.fromEntries(partners.map((p) => [p.id, p]));
    if (el("hc-stratum-buy-nh") && byId.nicehash) el("hc-stratum-buy-nh").href = byId.nicehash.url;
    if (el("hc-stratum-buy-mrr") && byId.miningrigrentals) el("hc-stratum-buy-mrr").href = byId.miningrigrentals.url;
    if (el("hc-wallet-ledger-cta") && byId.ledger) el("hc-wallet-ledger-cta").href = byId.ledger.url;
    if (el("hc-wallet-trezor-cta") && byId.trezor) el("hc-wallet-trezor-cta").href = byId.trezor.url;
  }

  /* ── Network Operations: Live Solo Pool + Local Rig Probing + LAN Auto-Scan ── */
  async function fetchLiveSoloPool(showLoading = true) {
    const check = validateSoloPoolAddress(state.poolId === "twominers_solo" ? state.coin : "btc", state.walletAddress);
    if (!check.valid) {
      setStatusBanner("hc-lp-status", check.error, "error");
      return;
    }
    if (showLoading) {
      setStatusBanner("hc-lp-status", "Syncing live solo pool telemetry…", "");
    }
    try {
      let parsed = null;
      if (desktopBridge.isDesktop()) {
        const res = await desktopBridge.fetchSoloPool({
          pool: state.poolId,
          coin: state.coin,
          address: check.address,
          customStatsUrl: state.customStatsUrl,
        });
        if (!res?.ok) throw new Error(res?.error || "Solo pool feed unavailable.");
        if (res.configured === false) {
          setStatusBanner("hc-lp-status", res.message, "warn");
          return;
        }
        if (state.poolId === "ckpool_solo" || state.poolId === "ckpool_eu_solo") {
          parsed = parseCkpoolStats(check.address, res.raw, state.poolId);
        } else if (state.poolId === "public_pool") {
          parsed = parsePublicPoolStats(check.address, res.raw);
        } else if (state.poolId === "twominers_solo") {
          parsed = parseTwoMinersSoloStats(state.coin, check.address, res.raw);
        } else {
          parsed = parseHashcadeOwnPoolStats(check.address, res.raw);
        }
      } else {
        const qs = new URLSearchParams({
          pool: state.poolId,
          coin: state.coin,
          address: check.address,
        });
        let backendHandled = false;
        try {
          const res = await fetch(`/api/hashcade/solo-pool?${qs.toString()}`, {
            headers: { Accept: "application/json" },
            signal: AbortSignal.timeout(8000),
          });
          const ct = String(res.headers.get("content-type") || "");
          if (ct.includes("application/json")) {
            const data = await res.json();
            if (!res.ok) throw new Error(data?.error || `HTTP ${res.status}`);
            if (data?.configured === false) {
              setStatusBanner("hc-lp-status", data.message, "warn");
              return;
            }
            parsed = data;
            backendHandled = true;
          }
        } catch (backendErr) {
          if (backendErr && !/404|Unexpected token|Standalone preview/i.test(String(backendErr.message || ""))) {
            throw backendErr;
          }
        }

        // Static hosting fallback (e.g. GitHub Pages standalone repo): query CORS-friendly public/own HTTPS pool endpoints directly
        if (!backendHandled) {
          const safeAddr = encodeURIComponent(check.address);
          let directUrl = "";
          let parser = null;
          if (state.poolId === "public_pool") {
            directUrl = `https://web.public-pool.io:40557/api/client/${safeAddr}`;
            parser = (raw) => parsePublicPoolStats(check.address, raw);
          } else if (state.poolId === "twominers_solo") {
            const entry = TWOMINERS_SOLO_COIN_PORTS[state.coin] || TWOMINERS_SOLO_COIN_PORTS.btc;
            directUrl = `https://${entry.host}/api/accounts/${safeAddr}`;
            parser = (raw) => parseTwoMinersSoloStats(state.coin, check.address, raw);
          } else if (state.poolId === "ckpool_solo" || state.poolId === "ckpool_eu_solo") {
            const host = state.poolId === "ckpool_eu_solo" ? "eusolo.ckpool.org" : "solo.ckpool.org";
            directUrl = `https://${host}/users/${safeAddr}`;
            parser = (raw) => parseCkpoolStats(check.address, raw, state.poolId);
          } else if (state.poolId === "hashcade_ca_solo") {
            const base = String(state.customStatsUrl || "").trim().replace(/\/+$/, "");
            if (!base) {
              setStatusBanner(
                "hc-lp-status",
                "Deploy the included pool-kit/ Docker stack on your Canadian VPS and paste its HTTPS Stats URL above—or select Public Pool or 2Miners SOLO for instant browser stats.",
                "warn",
              );
              return;
            }
            let parsedUrl;
            try {
              parsedUrl = new URL(base);
            } catch {
              throw new Error("Enter a valid public HTTPS Stats URL for your HASHCADE pool.");
            }
            const h = parsedUrl.hostname.toLowerCase();
            if (
              parsedUrl.protocol !== "https:" ||
              h === "localhost" ||
              h.endsWith(".local") ||
              h.endsWith(".internal") ||
              h.startsWith("127.") ||
              h.startsWith("169.254.") ||
              validatePrivateLanIp(h).valid
            ) {
              throw new Error("Pool Stats URL must be a public HTTPS hostname.");
            }
            directUrl = `${parsedUrl.origin}${parsedUrl.pathname.replace(/\/+$/, "")}/api/miners/${safeAddr}`;
            parser = (raw) => parseHashcadeOwnPoolStats(check.address, raw);
          }

          try {
            const directRes = await fetch(directUrl, {
              method: "GET",
              headers: { Accept: "application/json" },
              signal: AbortSignal.timeout(8000),
            });
            if (!directRes.ok) {
              throw new Error(
                directRes.status === 404
                  ? "No active shares found for this payout address on the selected pool yet."
                  : `Solo pool returned HTTP ${directRes.status}.`,
              );
            }
            const raw = await directRes.json();
            parsed = parser(raw);
          } catch (directErr) {
            if (state.poolId === "ckpool_solo" || state.poolId === "ckpool_eu_solo") {
              throw new Error(
                "CKPool blocks direct browser requests on static hosting. Switch to Public Pool, 2Miners SOLO, your own HASHCADE HTTPS Pool Stats URL, or open the Windows Desktop App for CKPool live polling.",
              );
            }
            throw directErr;
          }
        }
      }

      state.poolStats = parsed;
      setStatusBanner("hc-lp-status", "", "");
      renderPoolTelemetry();
      pushWaveSample();
      renderBlockShotAndObs();
    } catch (err) {
      setStatusBanner("hc-lp-status", err?.message || "Could not load live solo pool stats right now.", "warn");
    }
  }

  async function probeRigViaBrowserHttp(ip) {
    try {
      const res = await fetch(`http://${ip}/api/system/info`, {
        method: "GET",
        mode: "cors",
        signal: AbortSignal.timeout(1800),
      });
      if (!res.ok) return { found: false, ip, error: `HTTP ${res.status} from ${ip}` };
      const raw = await res.json();
      const rig = parseBitaxeSystemInfo(ip, raw);
      if (!rig) return { found: false, ip, error: `Device at ${ip} did not return AxeOS JSON.` };
      return { found: true, rig };
    } catch {
      const isHttps = typeof window !== "undefined" && window.location?.protocol === "https:";
      return {
        found: false,
        ip,
        error: isHttps
          ? `Browser HTTPS security blocks direct http://${ip} LAN requests. Open the LG Digital Windows Desktop App for automatic Bitaxe + Antminer (:4028) LAN monitoring.`
          : `Could not reach Bitaxe API at http://${ip}/api/system/info (check LAN IP or use LG Digital Desktop App for Antminer/CGMiner TCP :4028).`,
      };
    }
  }

  async function pollSingleRig(ip, announce = false) {
    const check = validatePrivateLanIp(ip);
    if (!check.valid) {
      if (announce) setStatusBanner("hc-rig-status", check.error, "error");
      return false;
    }

    const res = desktopBridge.isDesktop()
      ? await desktopBridge.probeRig(check.ip)
      : await probeRigViaBrowserHttp(check.ip);

    if (res?.found && res.rig) {
      const prev = state.rigsByIp.get(check.ip);
      state.rigsByIp.set(check.ip, res.rig);
      if (!state.rigIps.includes(check.ip)) {
        state.rigIps.push(check.ip);
        persist();
      }
      if (res.rig.status === "overheat" && prev?.status !== "overheat") {
        if (state.soundAlerts) playAlertTone?.("warn");
        showToast?.(`🔥 OVERHEAT ALERT: ${res.rig.hostname} reached ${res.rig.tempC}°C!`);
      }
      if (announce) {
        setStatusBanner("hc-rig-status", `Connected ${res.rig.protocolLabel} at ${check.ip} (${res.rig.hashrateText})`, "");
      }
      renderRigCards();
      pushWaveSample();
      renderBlockShotAndObs();
      return true;
    }

    // Mark existing rig offline if previously connected
    if (state.rigsByIp.has(check.ip)) {
      const old = state.rigsByIp.get(check.ip);
      if (old.status !== "offline") {
        if (state.soundAlerts) playAlertTone?.("warn");
        showToast?.(`⚠ RIG OFFLINE: ${old.hostname || check.ip} stopped responding.`);
      }
      state.rigsByIp.set(check.ip, { ...old, status: "offline", hashrateGhs: 0, hashrateText: "Offline" });
      renderRigCards();
      renderBlockShotAndObs();
    } else if (announce) {
      setStatusBanner("hc-rig-status", res?.error || `No solo rig responded at ${check.ip}.`, "warn");
    }
    return false;
  }

  async function handleConnectSingleRig(event) {
    event.preventDefault();
    const rawIp = el("hc-rig-ip-input")?.value || "";
    const check = validatePrivateLanIp(rawIp);
    if (!check.valid) {
      setStatusBanner("hc-rig-status", check.error, "error");
      return;
    }
    if (!isProActive() && !state.rigIps.includes(check.ip) && state.rigIps.length >= FREE_RIG_LIMIT) {
      setStatusBanner(
        "hc-rig-status",
        `Free tier monitors ${FREE_RIG_LIMIT} local rig IP. Unlock Founder Pass / Pro for unlimited LAN rigs, /24 auto-scan, and alerts.`,
        "warn",
      );
      return;
    }
    setStatusBanner("hc-rig-status", `Probing solo rig at ${check.ip}…`, "");
    await pollSingleRig(check.ip, true);
  }

  async function handleLanAutoScan(event) {
    event.preventDefault();
    if (state.scanning) return;
    const rawRange = el("hc-rig-subnet-input")?.value || "192.168.1.0/24";
    const parsed = parsePrivateLanRange(rawRange);
    if (!parsed.valid) {
      setStatusBanner("hc-rig-status", parsed.error, "error");
      return;
    }
    if (!desktopBridge.isDesktop()) {
      setStatusBanner(
        "hc-rig-status",
        "Full /24 LAN auto-discovery (Bitaxe HTTP + Antminer/WhatsMiner TCP :4028) runs natively inside the LG Digital Windows Desktop App.",
        "warn",
      );
      return;
    }
    if (!isProActive() && parsed.ips.length > 1) {
      setStatusBanner(
        "hc-rig-status",
        "Auto-Scanning a full LAN subnet requires Founder Pass / Pro (or the Private Owner Desktop build). Free tier supports 1 single rig IP.",
        "warn",
      );
      return;
    }

    state.scanning = true;
    const btn = el("hc-rig-scan-btn");
    if (btn) {
      btn.disabled = true;
      btn.textContent = `Scanning ${parsed.ips.length} IPs…`;
    }
    setStatusBanner("hc-rig-status", `Scanning private LAN ${parsed.label} (${parsed.ips.length} hosts) for Bitaxe & ASIC rigs…`, "");

    try {
      const res = await desktopBridge.scanLan(rawRange);
      if (!res?.ok) {
        setStatusBanner("hc-rig-status", res?.error || "LAN scan failed.", "error");
      } else {
        for (const rig of res.rigs || []) {
          state.rigsByIp.set(rig.ip, rig);
          if (!state.rigIps.includes(rig.ip)) state.rigIps.push(rig.ip);
        }
        persist();
        renderRigCards();
        pushWaveSample();
        renderBlockShotAndObs();
        setStatusBanner(
          "hc-rig-status",
          res.rigs.length
            ? `Discovered ${res.rigs.length} solo mining rig${res.rigs.length === 1 ? "" : "s"} across ${res.scanned} LAN hosts!`
            : `Scanned ${res.scanned} hosts on ${res.range} — no Bitaxe (:80) or ASIC CGMiner (:4028) rigs responded.`,
          res.rigs.length ? "" : "warn",
        );
      }
    } finally {
      state.scanning = false;
      if (btn) {
        btn.disabled = false;
        btn.textContent = "🔍 Auto-Scan LAN";
      }
    }
  }

  async function handleNiceHashOrderSync(event) {
    event.preventDefault();
    if (!desktopBridge.isDesktop()) {
      setStatusBanner("hc-nh-orders-status", "Read-only NiceHash Order API sync runs inside the LG Digital Windows Desktop App.", "warn");
      return;
    }
    const orgId = el("hc-nh-org-id")?.value || "";
    const apiKey = el("hc-nh-api-key")?.value || "";
    const apiSecret = el("hc-nh-api-secret")?.value || "";
    setStatusBanner("hc-nh-orders-status", "Checking active NiceHash hashpower orders (read-only)…", "");
    const res = await desktopBridge.fetchNiceHashOrders({ orgId, apiKey, apiSecret });
    if (!res?.ok) {
      setStatusBanner("hc-nh-orders-status", res?.error || "Could not load NiceHash orders.", "error");
      return;
    }
    state.nicehashOrders = res.orders || [];
    setStatusBanner(
      "hc-nh-orders-status",
      state.nicehashOrders.length
        ? `Synced ${state.nicehashOrders.length} active NiceHash hashpower order(s).`
        : "Connected to NiceHash — no active hashpower orders running right now.",
      "",
    );
    renderNiceHashOrders();
  }

  function renderNiceHashOrders() {
    const list = el("hc-nh-orders-list");
    if (!list) return;
    list.replaceChildren();
    const f = fx();
    for (const o of state.nicehashOrders) {
      const row = document.createElement("div");
      row.className = "hc-nh-order-row";
      const left = document.createElement("strong");
      left.textContent = `${o.algorithm} · ${o.acceptedSpeed.toFixed(2)} speed (${o.rigsCount} rigs)`;
      const right = document.createElement("span");
      right.textContent = `${o.poolHost}:${o.poolPort} · Spent ${o.payedAmountBtc.toFixed(6)} BTC (${fmtFiat(o.payedAmountBtc * f.btcUsd)}) · ${o.alive ? "ALIVE" : "STANDBY"}`;
      row.append(left, right);
      list.appendChild(row);
    }
  }

  function pushWaveSample() {
    const agg = computeAggregateTelemetry();
    state.waveSamples.push(agg.totalGhs);
    if (state.waveSamples.length > 30) state.waveSamples.shift();
  }

  function restartPollingLoop() {
    if (state.pollTimer) {
      window.clearInterval(state.pollTimer);
      state.pollTimer = null;
    }
    if (!state.pollIntervalSec) return;
    state.pollTimer = window.setInterval(() => {
      if (el("hc-panel-livepool")?.hidden) return;
      if (state.walletAddress && validateSoloPoolAddress(state.poolId === "twominers_solo" ? state.coin : "btc", state.walletAddress).valid) {
        fetchLiveSoloPool(false);
      }
      for (const ip of state.rigIps) {
        pollSingleRig(ip, false);
      }
    }, state.pollIntervalSec * 1000);
  }

  function hydrateInputs() {
    if (el("hc-live-pool-select")) el("hc-live-pool-select").value = state.poolId;
    if (el("hc-live-coin-select")) el("hc-live-coin-select").value = state.coin;
    if (el("hc-live-custom-host")) el("hc-live-custom-host").value = state.customHost;
    if (el("hc-live-custom-stats-url")) el("hc-live-custom-stats-url").value = state.customStatsUrl;
    if (el("hc-live-wallet-input")) el("hc-live-wallet-input").value = state.walletAddress;
    if (el("hc-live-worker-input")) el("hc-live-worker-input").value = state.workerName;
    if (el("hc-live-hydro-select")) el("hc-live-hydro-select").value = state.hydroId;
    if (el("hc-live-poll-select")) el("hc-live-poll-select").value = String(state.pollIntervalSec);
    if (el("hc-live-alert-sfx")) el("hc-live-alert-sfx").checked = state.soundAlerts;
  }

  /* ── Wire Event Handlers ── */
  hydrateInputs();

  el("hc-live-pool-select")?.addEventListener("change", (e) => {
    state.poolId = e.target.value;
    persist();
    renderTopEconomicsAndStratum();
  });
  el("hc-live-coin-select")?.addEventListener("change", (e) => {
    state.coin = e.target.value;
    persist();
    renderTopEconomicsAndStratum();
  });
  el("hc-live-custom-host")?.addEventListener("input", (e) => {
    state.customHost = e.target.value;
    persist();
    renderTopEconomicsAndStratum();
  });
  el("hc-live-custom-stats-url")?.addEventListener("input", (e) => {
    state.customStatsUrl = e.target.value.trim();
    persist();
  });
  el("hc-live-wallet-input")?.addEventListener("input", (e) => {
    state.walletAddress = e.target.value.trim();
    persist();
    renderTopEconomicsAndStratum();
  });
  el("hc-live-worker-input")?.addEventListener("input", (e) => {
    state.workerName = e.target.value;
    persist();
    renderTopEconomicsAndStratum();
  });
  el("hc-live-hydro-select")?.addEventListener("change", (e) => {
    state.hydroId = e.target.value;
    persist();
    renderTopEconomicsAndStratum();
    renderRigCards();
  });
  el("hc-live-poll-select")?.addEventListener("change", (e) => {
    state.pollIntervalSec = Number(e.target.value) || 0;
    persist();
    restartPollingLoop();
  });
  el("hc-live-alert-sfx")?.addEventListener("change", (e) => {
    state.soundAlerts = Boolean(e.target.checked);
    persist();
  });

  el("hc-live-pool-check-btn")?.addEventListener("click", () => fetchLiveSoloPool(true));

  // 1-click Copy buttons for Standard (:3333) & NiceHash (:4444) Stratum cards
  el("hc-copy-std-url")?.addEventListener("click", (e) => copyText(el("hc-stratum-std-url")?.textContent || "", e.currentTarget));
  el("hc-copy-std-user")?.addEventListener("click", (e) => copyText(el("hc-stratum-std-user")?.textContent || "", e.currentTarget));
  el("hc-copy-nh-url")?.addEventListener("click", (e) => copyText(el("hc-stratum-nh-url")?.textContent || "", e.currentTarget));
  el("hc-copy-nh-user")?.addEventListener("click", (e) => copyText(el("hc-stratum-nh-user")?.textContent || "", e.currentTarget));

  // Local Rig IP & LAN Auto-Scan forms
  el("hc-rig-single-form")?.addEventListener("submit", handleConnectSingleRig);
  el("hc-rig-subnet-form")?.addEventListener("submit", handleLanAutoScan);
  el("hc-nh-orders-form")?.addEventListener("submit", handleNiceHashOrderSync);

  // OBS Streamer Overlay Toggle
  el("hc-obs-toggle-btn")?.addEventListener("click", () => {
    state.obsMode = !state.obsMode;
    const ov = el("hc-obs-overlay");
    if (ov) ov.hidden = !state.obsMode;
    renderBlockShotAndObs();
  });
  el("hc-obs-close-btn")?.addEventListener("click", () => {
    state.obsMode = false;
    if (el("hc-obs-overlay")) el("hc-obs-overlay").hidden = true;
  });

  // Detect Desktop native bridge
  desktopBridge.detect().then(({ desktopAvailable, proUnlocked }) => {
    const envPill = el("hc-live-env-pill");
    if (envPill) {
      envPill.textContent = desktopAvailable
        ? "🖥 Windows Desktop Native LAN Scanner Active (Bitaxe HTTP + ASIC TCP :4028)"
        : "🌐 Browser Mode (Direct HTTP Bitaxe · Use LG Digital Desktop App for Full LAN Auto-Scan & Antminer :4028)";
      envPill.classList.toggle("desktop-active", desktopAvailable);
    }
    if (proUnlocked && el("hc-pro-banner")) {
      el("hc-pro-banner").hidden = true;
    }
    renderRigCards();
    if (state.rigIps.length) {
      state.rigIps.forEach((ip) => pollSingleRig(ip, false));
    }
  });

  renderTopEconomicsAndStratum();
  renderPoolTelemetry();
  renderRigCards();
  renderPartnersHub();
  renderBlockShotAndObs();
  restartPollingLoop();

  return {
    refreshCurrency() {
      renderTopEconomicsAndStratum();
      renderRigCards();
      renderNiceHashOrders();
      renderBlockShotAndObs();
    },
    updatePartnerOverrides(partnerApiPayload) {
      if (!partnerApiPayload || typeof partnerApiPayload !== "object") return;
      state.partnerOverrides = partnerApiPayload.partners || {};
      if (partnerApiPayload.hashcadePool?.host && !saved.customHost) {
        state.customHost = partnerApiPayload.hashcadePool.host;
        if (el("hc-live-custom-host")) el("hc-live-custom-host").value = state.customHost;
        renderTopEconomicsAndStratum();
      }
      renderPartnersHub();
    },
    onTabActivated() {
      renderTopEconomicsAndStratum();
      renderBlockShotAndObs();
    },
  };
}
