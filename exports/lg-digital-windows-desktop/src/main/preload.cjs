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
  verifyStripeMembership: (authPayload) => ipcRenderer.invoke("lg:verifyStripeMembership", authPayload),
  startStripeCheckout: (payload) => ipcRenderer.invoke("lg:startStripeCheckout", payload),
  openStripePortal: (payload) => ipcRenderer.invoke("lg:openStripePortal", payload),
  submitLiveOptIn: (payload) => ipcRenderer.invoke("lg:submitLiveOptIn", payload),
  triggerStopAll: (reason) => ipcRenderer.invoke("lg:triggerStopAll", { reason }),
  resetStopAll: () => ipcRenderer.invoke("lg:resetStopAll"),
  calculateMiningRig: (rigInput) => ipcRenderer.invoke("lg:calculateMiningRig", rigInput),
  openApprovedExternalUrl: (url) => ipcRenderer.invoke("lg:openApprovedExternalUrl", url),
  openHashcadeWindow: () => ipcRenderer.invoke("lg:openHashcadeWindow"),
}));
