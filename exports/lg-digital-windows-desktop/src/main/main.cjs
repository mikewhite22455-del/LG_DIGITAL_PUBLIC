"use strict";

const path = require("node:path");
const fs = require("node:fs");
const { app, BrowserWindow, ipcMain, safeStorage, shell } = require("electron");
const { DeviceKeyVault } = require("./key-vault.cjs");
const {
  verifyMembershipServerSide,
  requestStripeCheckoutUrl,
  requestStripePortalUrl,
  failClosedEntitlement,
} = require("./entitlement-service.cjs");
const {
  LIVE_NETWORK_DISPATCH_LOCKED,
  evaluateLiveTradingGate,
} = require("./exchange-adapters.cjs");
const { runAllExchangeVerifications } = require("./exchange-verification.cjs");
const { FourExchangeAutopilotEngine } = require("./autopilot-engine.cjs");
const { fetchLiveCandles } = require("./live-transport.cjs");
const {
  RIG_PRESETS,
  TOU_POWER_PRESETS,
  ALGORITHM_BASELINES,
  HASHRATE_MULTIPLIERS,
  resolveNiceHashReferralUrl,
  calculateAnyRigEconomics,
} = require("./mining-lab.cjs");
const {
  probeSoloRig,
  scanLanForSoloRigs,
  fetchSoloPoolStats,
  fetchNiceHashReadOnlyOrders,
} = require("./rig-scanner.cjs");

const ALLOWED_EXTERNAL_HOSTS = new Set([
  "checkout.stripe.com",
  "billing.stripe.com",
  "www.nicehash.com",
  "nicehash.com",
  "lg-digital.ca",
  "www.lg-digital.ca",
  "www.kraken.com",
  "www.coinbase.com",
  "ndax.io",
  "www.gemini.com",
  "exchange.gemini.com",
  "www.viabtc.com",
  "viabtc.com",
  "2miners.com",
  "zec.2miners.com",
  "kas.2miners.com",
  "etc.2miners.com",
  "rvn.2miners.com",
  "erg.2miners.com",
  "flux.2miners.com",
  "ckb.2miners.com",
  "solo-btc.2miners.com",
  "solo-ltc.2miners.com",
  "solo-zec.2miners.com",
  "solo-kas.2miners.com",
  "solo.ckpool.org",
  "eusolo.ckpool.org",
  "web.public-pool.io",
  "d-central.tech",
  "www.d-central.tech",
  "www.solosatoshi.com",
  "solosatoshi.com",
  "www.miningrigrentals.com",
  "miningrigrentals.com",
  "braiins.com",
  "www.braiins.com",
  "www.ledger.com",
  "ledger.com",
  "shop.ledger.com",
  "trezor.io",
  "www.trezor.io",
  "affil.trezor.io",
]);

function assertSafeExternalUrl(rawUrl) {
  const parsed = new URL(String(rawUrl || ""));
  if (parsed.protocol !== "https:" || !ALLOWED_EXTERNAL_HOSTS.has(parsed.hostname)) {
    throw new Error(`Blocked external URL '${rawUrl}'. Only approved HTTPS partner/billing hosts are permitted.`);
  }
  return parsed.toString();
}

function detectPrivateOwnerLiveMode() {
  if (process.env.LG_PRIVATE_OWNER_LIVE === "1" || process.env.LG_PRIVATE_OWNER_LIVE === "true") {
    return true;
  }
  try {
    const flagFile = path.join(__dirname, "private-owner-mode.json");
    if (fs.existsSync(flagFile)) {
      const parsed = JSON.parse(fs.readFileSync(flagFile, "utf8"));
      if (parsed?.privateOwnerLiveEnabled === true) return true;
    }
  } catch {
    // Fail closed to standard RC1 mode
  }
  return false;
}

const PRIVATE_OWNER_BUILD = detectPrivateOwnerLiveMode();

let mainWin = null;
let vault = null;
let autopilot = null;

const runtimeState = {
  executionMode: "PAPER", // Paper Mode by default on every launch
  stopAllTripped: false,
  stopAllLog: [],
  verificationReport: null,
  entitlement: PRIVATE_OWNER_BUILD
    ? {
        tier: "elite",
        active: true,
        source: "private_owner_desktop",
        expiresAtMs: 0,
        cancelAtPeriodEnd: false,
        verifiedServerSide: true,
        reason: "Private Owner Desktop Build active (4-Exchange USD & CAD Live Trading enabled after safety opt-in).",
      }
    : failClosedEntitlement("Not yet checked against server."),
  liveOptIn: {
    riskAccepted: false,
    typedPhrase: "",
    preflightFresh: false,
    optedInAt: null,
  },
  walkthrough: {
    paper_trade: false,
    withdrawals_off: false,
    verify_exchanges: false,
    mining_rig: false,
    stripe_membership: PRIVATE_OWNER_BUILD,
  },
};

function getWalkthroughPath() {
  return path.join(app.getPath("userData"), "walkthrough-progress.json");
}

function loadWalkthrough() {
  try {
    const file = getWalkthroughPath();
    if (fs.existsSync(file)) {
      const saved = JSON.parse(fs.readFileSync(file, "utf8"));
      if (saved && typeof saved === "object") {
        Object.assign(runtimeState.walkthrough, saved);
      }
    }
  } catch {
    // Keep clean defaults
  }
}

function saveWalkthrough() {
  try {
    fs.writeFileSync(getWalkthroughPath(), JSON.stringify(runtimeState.walkthrough, null, 2), { mode: 0o600 });
  } catch {
    // Non-fatal
  }
}

function computeLiveGate() {
  const vaultSummaries = vault ? vault.listMaskedSummaries() : [];
  return evaluateLiveTradingGate({
    verificationReport: runtimeState.verificationReport,
    entitlement: runtimeState.entitlement,
    vaultSummaries,
    liveOptIn: runtimeState.liveOptIn,
    stopAllTripped: runtimeState.stopAllTripped,
    liveNetworkDispatchLocked: PRIVATE_OWNER_BUILD ? false : LIVE_NETWORK_DISPATCH_LOCKED,
    privateOwnerBuild: PRIVATE_OWNER_BUILD,
  });
}

function buildPublicState() {
  const vaultSummaries = vault ? vault.listMaskedSummaries() : [];
  const liveGate = computeLiveGate();
  if (!liveGate.unlocked && runtimeState.executionMode === "LIVE") {
    runtimeState.executionMode = "PAPER";
  }

  return {
    appVersion: app.getVersion(),
    privateOwnerBuild: PRIVATE_OWNER_BUILD,
    executionMode: runtimeState.executionMode,
    stopAllTripped: runtimeState.stopAllTripped,
    stopAllLog: runtimeState.stopAllLog.slice(0, 10),
    liveGate,
    verificationReport: runtimeState.verificationReport,
    entitlement: runtimeState.entitlement,
    vaultSummaries,
    walkthrough: runtimeState.walkthrough,
    autopilot: autopilot ? autopilot.getSnapshot() : null,
    miningCatalog: {
      rigPresets: RIG_PRESETS,
      touPresets: TOU_POWER_PRESETS,
      algorithms: ALGORITHM_BASELINES,
      units: Object.keys(HASHRATE_MULTIPLIERS),
      nicehashReferral: resolveNiceHashReferralUrl(),
    },
  };
}

function pushStateToRenderer() {
  if (mainWin && !mainWin.isDestroyed()) {
    try {
      mainWin.webContents.send("lg:stateUpdated", buildPublicState());
    } catch {
      // Renderer closing
    }
  }
}

function createWindow() {
  mainWin = new BrowserWindow({
    width: 1400,
    height: 900,
    minWidth: 1024,
    minHeight: 700,
    backgroundColor: "#03141B",
    title: PRIVATE_OWNER_BUILD
      ? "LG Digital Desktop (PRIVATE LIVE OWNER BUILD) — 4-Exchange USD/CAD Autopilot"
      : "LG Digital Desktop — Adaptive Agent & Adaptive Miner",
    icon: path.join(__dirname, "..", "..", "build", "icon.png"),
    webPreferences: {
      preload: path.join(__dirname, "preload.cjs"),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
    },
  });

  mainWin.setMenuBarVisibility(false);
  mainWin.webContents.setWindowOpenHandler(({ url }) => {
    try {
      shell.openExternal(assertSafeExternalUrl(url));
    } catch {
      // Blocked unapproved URL
    }
    return { action: "deny" };
  });

  mainWin.on("closed", () => {
    mainWin = null;
  });

  mainWin.loadFile(path.join(__dirname, "..", "renderer", "index.html"));
}

function registerIpc() {
  ipcMain.handle("lg:getInitialState", () => buildPublicState());

  ipcMain.handle("lg:saveWalkthroughStep", (_event, { stepId, completed }) => {
    if (Object.prototype.hasOwnProperty.call(runtimeState.walkthrough, stepId)) {
      runtimeState.walkthrough[stepId] = Boolean(completed);
      saveWalkthrough();
    }
    return buildPublicState();
  });

  ipcMain.handle("lg:saveExchangeKey", (_event, payload) => {
    const summary = vault.saveCredentials(payload || {});
    runtimeState.walkthrough.withdrawals_off = true;
    saveWalkthrough();
    return { summary, state: buildPublicState() };
  });

  ipcMain.handle("lg:deleteExchangeKey", (_event, exchangeId) => {
    vault.deleteCredentials(exchangeId);
    return buildPublicState();
  });

  ipcMain.handle("lg:runExchangeVerification", async () => {
    const report = await runAllExchangeVerifications();
    runtimeState.verificationReport = report;
    if (report.allPassed) {
      runtimeState.walkthrough.verify_exchanges = true;
      saveWalkthrough();
    }
    return buildPublicState();
  });

  ipcMain.handle("lg:testExchangeConnection", async (_event, exchangeId) => {
    const result = await autopilot.testExchangeConnection(exchangeId);
    if (result.ok) {
      runtimeState.liveOptIn.preflightFresh = true;
    }
    return { result, state: buildPublicState() };
  });

  ipcMain.handle("lg:fetchAllBalances", async () => {
    const results = await autopilot.fetchAllConfiguredBalances();
    const anyOk = Object.values(results).some((r) => r?.ok);
    if (anyOk) runtimeState.liveOptIn.preflightFresh = true;
    return { results, state: buildPublicState() };
  });

  ipcMain.handle("lg:refreshMarketFeed", async () => {
    await autopilot.refreshMarketData();
    return buildPublicState();
  });

  ipcMain.handle("lg:fetchPairCandles", async (_event, { pair, intervalMinutes }) => {
    const candles = await fetchLiveCandles(pair, { intervalMinutes });
    return { pair, candles };
  });

  ipcMain.handle("lg:updateAutopilotConfig", (_event, configPatch) => {
    autopilot.updateConfig(configPatch || {});
    return buildPublicState();
  });

  ipcMain.handle("lg:startAutopilot", (_event, { mode } = {}) => {
    const requestedMode = String(mode || "PAPER").toUpperCase() === "LIVE" ? "LIVE" : "PAPER";
    autopilot.start({ mode: requestedMode });
    runtimeState.executionMode = requestedMode;
    return buildPublicState();
  });

  ipcMain.handle("lg:stopAutopilot", (_event, { reason } = {}) => {
    autopilot.stop(reason || "Autopilot stopped by user.");
    return buildPublicState();
  });

  ipcMain.handle("lg:runAutopilotCycleNow", async () => {
    await autopilot.runCycle();
    return buildPublicState();
  });

  ipcMain.handle("lg:placeSpotOrder", async (_event, orderPayload) => {
    const receipt = await autopilot.placeOrder(orderPayload || {});
    if (receipt.mode === "PAPER") {
      runtimeState.walkthrough.paper_trade = true;
      saveWalkthrough();
    }
    return { receipt, state: buildPublicState() };
  });

  ipcMain.handle("lg:cancelLiveOrder", async (_event, payload) => {
    const result = await autopilot.cancelLiveOrder(payload || {});
    return { result, state: buildPublicState() };
  });

  ipcMain.handle("lg:resetPaperDesk", () => {
    autopilot.resetPaperAccount();
    return buildPublicState();
  });

  ipcMain.handle("lg:verifyStripeMembership", async (_event, authPayload) => {
    runtimeState.entitlement = await verifyMembershipServerSide(authPayload || {});
    if (runtimeState.entitlement.active) {
      runtimeState.walkthrough.stripe_membership = true;
      saveWalkthrough();
    }
    return buildPublicState();
  });

  ipcMain.handle("lg:startStripeCheckout", async (_event, payload) => {
    const result = await requestStripeCheckoutUrl(payload || {});
    await shell.openExternal(assertSafeExternalUrl(result.url));
    return result;
  });

  ipcMain.handle("lg:openStripePortal", async (_event, payload) => {
    const result = await requestStripePortalUrl(payload || {});
    await shell.openExternal(assertSafeExternalUrl(result.url));
    return result;
  });

  ipcMain.handle("lg:submitLiveOptIn", (_event, payload) => {
    const p = payload || {};
    runtimeState.liveOptIn = {
      riskAccepted: p.riskAccepted === true,
      typedPhrase: String(p.typedPhrase || "").trim().toUpperCase(),
      preflightFresh: p.preflightFresh === true,
      optedInAt: new Date().toISOString(),
    };
    const nextState = buildPublicState();
    runtimeState.executionMode = nextState.liveGate.unlocked ? "LIVE" : "PAPER";
    return buildPublicState();
  });

  ipcMain.handle("lg:triggerStopAll", async (_event, payload) => {
    const reason = String(payload?.reason || "User activated STOP ALL emergency kill switch.");
    runtimeState.stopAllTripped = true;
    runtimeState.executionMode = "PAPER";
    runtimeState.liveOptIn = { riskAccepted: false, typedPhrase: "", preflightFresh: false, optedInAt: null };
    const stopRes = autopilot ? await autopilot.emergencyStopAll(reason) : { cancelSummary: [] };
    runtimeState.stopAllLog.unshift({
      at: new Date().toISOString(),
      reason,
      cancelSummary: stopRes.cancelSummary || [],
    });
    return buildPublicState();
  });

  ipcMain.handle("lg:resetStopAll", () => {
    runtimeState.stopAllTripped = false;
    runtimeState.executionMode = "PAPER";
    return buildPublicState();
  });

  ipcMain.handle("lg:calculateMiningRig", (_event, rigInput) => {
    runtimeState.walkthrough.mining_rig = true;
    saveWalkthrough();
    return calculateAnyRigEconomics(rigInput || {});
  });

  ipcMain.handle("lg:openApprovedExternalUrl", async (_event, url) => {
    const safeUrl = assertSafeExternalUrl(url);
    await shell.openExternal(safeUrl);
    return { opened: true, url: safeUrl };
  });

  ipcMain.handle("lg:hashcadeProbeRig", async (_event, payload) => {
    return probeSoloRig(payload?.ip);
  });

  ipcMain.handle("lg:hashcadeScanLan", async (_event, payload) => {
    return scanLanForSoloRigs(payload?.rangeInput);
  });

  ipcMain.handle("lg:hashcadeFetchSoloPool", async (_event, payload) => {
    return fetchSoloPoolStats(payload || {});
  });

  ipcMain.handle("lg:hashcadeFetchNiceHashOrders", async (_event, payload) => {
    return fetchNiceHashReadOnlyOrders(payload || {});
  });

  ipcMain.handle("lg:openHashcadeWindow", () => {
    const arcadeWin = new BrowserWindow({
      width: 1280,
      height: 860,
      minWidth: 960,
      minHeight: 680,
      backgroundColor: "#020A0D",
      title: "HASHCADE — Solo Mining Pool, Live Rig Monitor & Arcade",
      icon: path.join(__dirname, "..", "..", "build", "icon.png"),
      webPreferences: {
        preload: path.join(__dirname, "preload.cjs"),
        contextIsolation: true,
        nodeIntegration: false,
        sandbox: true,
        webSecurity: true,
      },
    });
    arcadeWin.setMenuBarVisibility(false);
    arcadeWin.webContents.setWindowOpenHandler(({ url }) => {
      try {
        shell.openExternal(assertSafeExternalUrl(url));
      } catch {
        // Blocked unapproved URL
      }
      return { action: "deny" };
    });
    arcadeWin.loadFile(path.join(__dirname, "..", "renderer", "hashcade.html"));
    return { opened: true };
  });
}

app.whenReady().then(() => {
  const userDataDir = app.getPath("userData");
  vault = new DeviceKeyVault({
    baseDir: path.join(userDataDir, "vault"),
    safeStorage,
  });
  autopilot = new FourExchangeAutopilotEngine({
    vault,
    stateDir: path.join(userDataDir, "autopilot"),
    getLiveGate: computeLiveGate,
    onStateChange: pushStateToRenderer,
  });
  loadWalkthrough();
  registerIpc();
  createWindow();

  // Warm live USD/CAD spot prices in background (strictly public read-only)
  autopilot.refreshMarketData().catch(() => {});

  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on("before-quit", () => {
  if (autopilot) autopilot.stop("Application closing.");
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") app.quit();
});
