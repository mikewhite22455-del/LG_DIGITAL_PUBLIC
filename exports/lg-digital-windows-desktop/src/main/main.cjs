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
const {
  RIG_PRESETS,
  TOU_POWER_PRESETS,
  ALGORITHM_BASELINES,
  HASHRATE_MULTIPLIERS,
  resolveNiceHashReferralUrl,
  calculateAnyRigEconomics,
} = require("./mining-lab.cjs");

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
]);

function assertSafeExternalUrl(rawUrl) {
  const parsed = new URL(String(rawUrl || ""));
  if (parsed.protocol !== "https:" || !ALLOWED_EXTERNAL_HOSTS.has(parsed.hostname)) {
    throw new Error(`Blocked external URL '${rawUrl}'. Only approved HTTPS partner/billing hosts are permitted.`);
  }
  return parsed.toString();
}

let vault = null;
const runtimeState = {
  executionMode: "PAPER", // Paper Mode by default on every launch
  stopAllTripped: false,
  stopAllLog: [],
  verificationReport: null,
  entitlement: failClosedEntitlement("Not yet checked against server."),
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
    stripe_membership: false,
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

function buildPublicState() {
  const vaultSummaries = vault ? vault.listMaskedSummaries() : [];
  const liveGate = evaluateLiveTradingGate({
    verificationReport: runtimeState.verificationReport,
    entitlement: runtimeState.entitlement,
    vaultSummaries,
    liveOptIn: runtimeState.liveOptIn,
    stopAllTripped: runtimeState.stopAllTripped,
    liveNetworkDispatchLocked: LIVE_NETWORK_DISPATCH_LOCKED,
  });

  return {
    appVersion: app.getVersion(),
    executionMode: runtimeState.executionMode,
    stopAllTripped: runtimeState.stopAllTripped,
    stopAllLog: runtimeState.stopAllLog.slice(0, 10),
    liveGate,
    verificationReport: runtimeState.verificationReport,
    entitlement: runtimeState.entitlement,
    vaultSummaries,
    walkthrough: runtimeState.walkthrough,
    miningCatalog: {
      rigPresets: RIG_PRESETS,
      touPresets: TOU_POWER_PRESETS,
      algorithms: ALGORITHM_BASELINES,
      units: Object.keys(HASHRATE_MULTIPLIERS),
      nicehashReferral: resolveNiceHashReferralUrl(),
    },
  };
}

function createWindow() {
  const win = new BrowserWindow({
    width: 1360,
    height: 880,
    minWidth: 1024,
    minHeight: 700,
    backgroundColor: "#03141B",
    title: "LG Digital Desktop — Adaptive Agent & Adaptive Miner",
    icon: path.join(__dirname, "..", "..", "build", "icon.png"),
    webPreferences: {
      preload: path.join(__dirname, "preload.cjs"),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
    },
  });

  win.setMenuBarVisibility(false);
  win.webContents.setWindowOpenHandler(({ url }) => {
    try {
      shell.openExternal(assertSafeExternalUrl(url));
    } catch {
      // Blocked unapproved URL
    }
    return { action: "deny" };
  });

  win.loadFile(path.join(__dirname, "..", "renderer", "index.html"));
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
    // Live dispatch remains locked if any gate or RC1 build safety lock is active
    const nextState = buildPublicState();
    runtimeState.executionMode = nextState.liveGate.unlocked ? "LIVE" : "PAPER";
    return buildPublicState();
  });

  ipcMain.handle("lg:triggerStopAll", (_event, payload) => {
    runtimeState.stopAllTripped = true;
    runtimeState.executionMode = "PAPER";
    runtimeState.liveOptIn = { riskAccepted: false, typedPhrase: "", preflightFresh: false, optedInAt: null };
    runtimeState.stopAllLog.unshift({
      at: new Date().toISOString(),
      reason: String(payload?.reason || "User activated STOP ALL emergency kill switch."),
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

  ipcMain.handle("lg:openHashcadeWindow", () => {
    const arcadeWin = new BrowserWindow({
      width: 1280,
      height: 860,
      minWidth: 960,
      minHeight: 680,
      backgroundColor: "#020A0D",
      title: "HASHCADE — Free-to-Play Mining Arcade & Solo Odds",
      icon: path.join(__dirname, "..", "..", "build", "icon.png"),
      webPreferences: {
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
  vault = new DeviceKeyVault({
    baseDir: path.join(app.getPath("userData"), "vault"),
    safeStorage,
  });
  loadWalkthrough();
  registerIpc();
  createWindow();

  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") app.quit();
});
