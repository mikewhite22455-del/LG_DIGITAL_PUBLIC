"use strict";

const { contextBridge, ipcRenderer } = require("electron");

/**
 * Strict preload bridge (contextIsolation: true, sandbox: true).
 * Never exposes raw ipcRenderer, filesystem access, or decrypted exchange secrets.
 */
contextBridge.exposeInMainWorld("lgDesktop", Object.freeze({
  getInitialState: () => ipcRenderer.invoke("lg:getInitialState"),
  saveWalkthroughStep: (stepId, completed) => ipcRenderer.invoke("lg:saveWalkthroughStep", { stepId, completed }),
  saveExchangeKey: (payload) => ipcRenderer.invoke("lg:saveExchangeKey", payload),
  deleteExchangeKey: (exchangeId) => ipcRenderer.invoke("lg:deleteExchangeKey", exchangeId),
  runExchangeVerification: () => ipcRenderer.invoke("lg:runExchangeVerification"),
  testExchangeConnection: (exchangeId) => ipcRenderer.invoke("lg:testExchangeConnection", exchangeId),
  fetchAllBalances: () => ipcRenderer.invoke("lg:fetchAllBalances"),
  refreshMarketFeed: () => ipcRenderer.invoke("lg:refreshMarketFeed"),
  fetchPairCandles: (pair, intervalMinutes) => ipcRenderer.invoke("lg:fetchPairCandles", { pair, intervalMinutes }),
  updateAutopilotConfig: (configPatch) => ipcRenderer.invoke("lg:updateAutopilotConfig", configPatch),
  startAutopilot: (mode) => ipcRenderer.invoke("lg:startAutopilot", { mode }),
  stopAutopilot: (reason) => ipcRenderer.invoke("lg:stopAutopilot", { reason }),
  runAutopilotCycleNow: () => ipcRenderer.invoke("lg:runAutopilotCycleNow"),
  placeSpotOrder: (orderPayload) => ipcRenderer.invoke("lg:placeSpotOrder", orderPayload),
  cancelLiveOrder: (payload) => ipcRenderer.invoke("lg:cancelLiveOrder", payload),
  resetPaperDesk: () => ipcRenderer.invoke("lg:resetPaperDesk"),
  verifyStripeMembership: (authPayload) => ipcRenderer.invoke("lg:verifyStripeMembership", authPayload),
  startStripeCheckout: (payload) => ipcRenderer.invoke("lg:startStripeCheckout", payload),
  openStripePortal: (payload) => ipcRenderer.invoke("lg:openStripePortal", payload),
  submitLiveOptIn: (payload) => ipcRenderer.invoke("lg:submitLiveOptIn", payload),
  triggerStopAll: (reason) => ipcRenderer.invoke("lg:triggerStopAll", { reason }),
  resetStopAll: () => ipcRenderer.invoke("lg:resetStopAll"),
  calculateMiningRig: (rigInput) => ipcRenderer.invoke("lg:calculateMiningRig", rigInput),
  openApprovedExternalUrl: (url) => ipcRenderer.invoke("lg:openApprovedExternalUrl", url),
  openHashcadeWindow: () => ipcRenderer.invoke("lg:openHashcadeWindow"),
  hashcadeProbeRig: (ip) => ipcRenderer.invoke("lg:hashcadeProbeRig", { ip }),
  hashcadeScanLan: (rangeInput) => ipcRenderer.invoke("lg:hashcadeScanLan", { rangeInput }),
  hashcadeFetchSoloPool: (payload) => ipcRenderer.invoke("lg:hashcadeFetchSoloPool", payload),
  hashcadeFetchNiceHashOrders: (payload) => ipcRenderer.invoke("lg:hashcadeFetchNiceHashOrders", payload),
  onStateUpdated: (handler) => {
    if (typeof handler !== "function") return () => {};
    const listener = (_event, state) => handler(state);
    ipcRenderer.on("lg:stateUpdated", listener);
    return () => ipcRenderer.removeListener("lg:stateUpdated", listener);
  },
}));
