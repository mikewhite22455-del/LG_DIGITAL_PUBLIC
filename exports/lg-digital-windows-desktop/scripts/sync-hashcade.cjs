#!/usr/bin/env node
"use strict";

/**
 * Syncs HASHCADE Live Pool & Rigs UI + Engine from web/ into the standalone
 * single-file Desktop bundle (src/renderer/hashcade.html) while preserving all
 * inlined base64 fonts/images, embedded legal modals, and ViaBTC referral links.
 *
 * Idempotent & zero-dependency: safe to re-run anytime web/hashcade* changes.
 */

const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const DESKTOP_ROOT = path.resolve(__dirname, "..");
const REPO_ROOT = path.resolve(DESKTOP_ROOT, "..", "..");
const WEB_DIR = path.join(REPO_ROOT, "web");
const TARGET_HTML = path.join(DESKTOP_ROOT, "src", "renderer", "hashcade.html");

const CSS_START_MARKER = "/* === HASHCADE_LIVE_POOL_CSS_START === */";
const CSS_END_MARKER = "/* === HASHCADE_LIVE_POOL_CSS_END === */";
const LIVE_PANEL_START = "<!-- === HASHCADE_LIVE_POOL_PANEL_START === -->";
const LIVE_PANEL_END = "<!-- === HASHCADE_LIVE_POOL_PANEL_END === -->";
const LIVE_SCRIPT_ID = "hc-live-pool-bundle";

function extractBetween(text, startToken, endToken, label) {
  const s = text.indexOf(startToken);
  if (s === -1) throw new Error(`Missing start token for ${label}: ${startToken}`);
  const e = text.indexOf(endToken, s);
  if (e === -1) throw new Error(`Missing end token for ${label}: ${endToken}`);
  return text.slice(s, e);
}

function stripEsmSyntax(source) {
  let out = source.replace(/^\s*import\s+[\s\S]*?from\s+["'][^"']+["'];?\s*$/gm, "");
  out = out.replace(/^(\s*)export\s+(?=(?:async\s+)?(?:function|const|let|var|class)\b)/gm, "$1");
  return out.trim();
}

function buildLiveMonitorInlineBundle() {
  const poolEngineRaw = fs.readFileSync(path.join(WEB_DIR, "hashcade-pool-engine.mjs"), "utf8");
  const liveMonitorRaw = fs.readFileSync(path.join(WEB_DIR, "hashcade-live-monitor.js"), "utf8");

  const combined = [
    "(function(){",
    '"use strict";',
    stripEsmSyntax(poolEngineRaw),
    stripEsmSyntax(liveMonitorRaw),
    "window.__HC_INIT_LIVE_MONITOR__ = initHashcadeLiveMonitor;",
    "window.__HC_LIVE_ALERT_TONE__ = function(kind){",
    "  try {",
    "    const AC = window.AudioContext || window.webkitAudioContext;",
    "    if (!AC) return;",
    "    const ctx = window.__hcLiveAudioCtx || (window.__hcLiveAudioCtx = new AC());",
    "    if (ctx.state === 'suspended') ctx.resume();",
    "    const notes = kind === 'record' ? [523.25, 659.25, 783.99, 1046.5] : [330, 220, 330];",
    "    notes.forEach((freq, i) => {",
    "      const osc = ctx.createOscillator();",
    "      const gain = ctx.createGain();",
    "      osc.type = kind === 'record' ? 'triangle' : 'sawtooth';",
    "      osc.frequency.value = freq;",
    "      const t0 = ctx.currentTime + i * 0.1;",
    "      gain.gain.setValueAtTime(0.001, t0);",
    "      gain.gain.exponentialRampToValueAtTime(0.09, t0 + 0.02);",
    "      gain.gain.exponentialRampToValueAtTime(0.0001, t0 + 0.14);",
    "      osc.connect(gain); gain.connect(ctx.destination);",
    "      osc.start(t0); osc.stop(t0 + 0.15);",
    "    });",
    "  } catch {}",
    "};",
    "})();",
  ].join("\n");

  new vm.Script(combined, { filename: "hashcade-live-pool-bundle.js" });
  return combined;
}

function syncDesktopHashcade() {
  let desktopHtml = fs.readFileSync(TARGET_HTML, "utf8");
  const webHtml = fs.readFileSync(path.join(WEB_DIR, "hashcade.html"), "utf8");
  const webCss = fs.readFileSync(path.join(WEB_DIR, "hashcade.css"), "utf8");

  // 1) Inject/update Live Pool CSS right before </style>
  const liveCssStart = webCss.indexOf(".hc-tabs-bar.hc-tabs-7 {");
  if (liveCssStart === -1) {
    throw new Error("Could not locate .hc-tabs-bar.hc-tabs-7 in web/hashcade.css");
  }
  const liveCssBlock = `\n${CSS_START_MARKER}\n${webCss.slice(liveCssStart).trim()}\n${CSS_END_MARKER}\n`;
  if (desktopHtml.includes(CSS_START_MARKER) && desktopHtml.includes(CSS_END_MARKER)) {
    const startIdx = desktopHtml.indexOf(CSS_START_MARKER);
    const endIdx = desktopHtml.indexOf(CSS_END_MARKER) + CSS_END_MARKER.length;
    desktopHtml = desktopHtml.slice(0, startIdx) + liveCssBlock.trim() + desktopHtml.slice(endIdx);
  } else {
    const styleCloseIdx = desktopHtml.indexOf("</style>");
    if (styleCloseIdx === -1) throw new Error("Missing </style> in desktop hashcade.html");
    desktopHtml = desktopHtml.slice(0, styleCloseIdx) + liveCssBlock + desktopHtml.slice(styleCloseIdx);
  }

  // 2) Extract inlined data URI for solo-radar.jpg from existing hc-tab-tracker button
  const trackerBtnMatch = desktopHtml.match(
    /<button[^>]*id="hc-tab-tracker"[\s\S]*?<img[^>]*src="(data:image\/[^"]+)"[^>]*>/
  );
  if (!trackerBtnMatch) {
    throw new Error("Could not find inlined solo-radar data URI inside hc-tab-tracker");
  }
  const soloRadarDataUri = trackerBtnMatch[1];

  // 3) Upgrade tablist class to hc-tabs-7 and inject/update #hc-tab-livepool button
  desktopHtml = desktopHtml.replace(
    /<nav class="hc-tabs-bar hc-game-deck"/,
    '<nav class="hc-tabs-bar hc-tabs-7 hc-game-deck"'
  );

  const webLiveTabBtn = extractBetween(
    webHtml,
    '<button type="button" role="tab" id="hc-tab-livepool"',
    '<button type="button" role="tab" id="hc-tab-slots"',
    "hc-tab-livepool button"
  )
    .trim()
    .replace("/assets/hashcade/solo-radar.jpg", soloRadarDataUri);

  if (desktopHtml.includes('id="hc-tab-livepool"')) {
    desktopHtml = desktopHtml.replace(
      /<button type="button" role="tab" id="hc-tab-livepool"[\s\S]*?<\/button>/,
      webLiveTabBtn
    );
  } else {
    const slotBtnAnchor = '<button type="button" role="tab" id="hc-tab-slots"';
    if (!desktopHtml.includes(slotBtnAnchor)) {
      throw new Error("Could not locate hc-tab-slots button in desktop hashcade.html");
    }
    desktopHtml = desktopHtml.replace(slotBtnAnchor, `${webLiveTabBtn}\n      ${slotBtnAnchor}`);
  }

  // 4) Extract #hc-panel-livepool + #hc-obs-overlay from web/hashcade.html and inject right before </main>
  const webLivePanelAndObs = extractBetween(
    webHtml,
    '<section id="hc-panel-livepool"',
    "</main>",
    "hc-panel-livepool + hc-obs-overlay"
  ).trim();

  const wrappedLivePanel = `${LIVE_PANEL_START}\n    ${webLivePanelAndObs}\n    ${LIVE_PANEL_END}`;

  if (desktopHtml.includes(LIVE_PANEL_START) && desktopHtml.includes(LIVE_PANEL_END)) {
    const pStart = desktopHtml.indexOf(LIVE_PANEL_START);
    const pEnd = desktopHtml.indexOf(LIVE_PANEL_END) + LIVE_PANEL_END.length;
    desktopHtml = desktopHtml.slice(0, pStart) + wrappedLivePanel + desktopHtml.slice(pEnd);
  } else {
    const mainCloseIdx = desktopHtml.indexOf("</main>");
    if (mainCloseIdx === -1) throw new Error("Missing </main> in desktop hashcade.html");
    desktopHtml =
      desktopHtml.slice(0, mainCloseIdx) + `\n    ${wrappedLivePanel}\n  ` + desktopHtml.slice(mainCloseIdx);
  }

  // 5) Embed or replace the inline <script id="hc-live-pool-bundle"> right before the main <script>
  const liveBundleJs = buildLiveMonitorInlineBundle();
  const liveScriptTag = `<script id="${LIVE_SCRIPT_ID}">\n${liveBundleJs}\n</script>`;

  const existingLiveScriptRe = new RegExp(
    `<script id="${LIVE_SCRIPT_ID}">[\\s\\S]*?<\\/script>\\s*`,
    "m"
  );
  if (existingLiveScriptRe.test(desktopHtml)) {
    desktopHtml = desktopHtml.replace(existingLiveScriptRe, `${liveScriptTag}\n`);
  } else {
    const lastScriptIdx = desktopHtml.lastIndexOf("<script>");
    if (lastScriptIdx === -1) throw new Error("Missing main <script> in desktop hashcade.html");
    desktopHtml =
      desktopHtml.slice(0, lastScriptIdx) + `${liveScriptTag}\n` + desktopHtml.slice(lastScriptIdx);
  }

  // 6) Wire hooks cleanly into the main inline bundle (idempotent replacements)
  const mainScriptStart = desktopHtml.lastIndexOf("<script>") + "<script>".length;
  const mainScriptEnd = desktopHtml.lastIndexOf("</script>");
  let mainJs = desktopHtml.slice(mainScriptStart, mainScriptEnd);

  // 6a. Allow "livepool" in validTab and setActiveTab arrays
  mainJs = mainJs.replaceAll(
    '["slots","wheel","plinko","mines","pickem","tracker"]',
    '["slots","wheel","plinko","mines","pickem","tracker","livepool"]'
  );

  // 6b. Activate liveMonitor when livepool tab is selected
  if (!mainJs.includes("__HC_LIVE_MONITOR__?.onTabActivated")) {
    const tabAnchor = 'valid==="tracker"&&(trackerState.loadedOnce||loadSoloTrackerData(),renderSoloCalculator(),renderAccountChrome(!1))';
    if (!mainJs.includes(tabAnchor)) {
      throw new Error("Could not find tracker activation anchor in setActiveTab");
    }
    mainJs = mainJs.replace(
      tabAnchor,
      '(valid==="tracker"||valid==="livepool")&&(trackerState.loadedOnce||loadSoloTrackerData(),renderSoloCalculator(),renderAccountChrome(!1),valid==="livepool"&&window.__HC_LIVE_MONITOR__?.onTabActivated())'
    );
  }

  // 6c. Initialize liveMonitor in boot() before setActiveTab(account.activeTab)
  if (!mainJs.includes("window.__HC_LIVE_MONITOR__=window.__HC_INIT_LIVE_MONITOR__")) {
    const bootAnchor = "renderAccountChrome(!1),setActiveTab(account.activeTab)";
    if (!mainJs.includes(bootAnchor)) {
      throw new Error("Could not find boot anchor in desktop hashcade.html");
    }
    mainJs = mainJs.replace(
      bootAnchor,
      'renderAccountChrome(!1),window.__HC_LIVE_MONITOR__=window.__HC_INIT_LIVE_MONITOR__?.({getFxState:()=>trackerState,playAlertTone:k=>window.__HC_LIVE_ALERT_TONE__?.(k),showToast:m=>showToast(m)}),setActiveTab(account.activeTab)'
    );
  }

  // 6d. Sync CAD/USD currency switch to liveMonitor
  if (!mainJs.includes("window.__HC_LIVE_MONITOR__?.refreshCurrency()")) {
    const currencyAnchor = 'trackerState.currency=trackerState.currency==="CAD"?"USD":"CAD",renderAccountChrome(!1)';
    if (!mainJs.includes(currencyAnchor)) {
      throw new Error("Could not find currency toggle anchor in desktop hashcade.html");
    }
    mainJs = mainJs.replace(
      currencyAnchor,
      `${currencyAnchor},window.__HC_LIVE_MONITOR__?.refreshCurrency()`
    );
  }

  // 6e. Forward partner config overrides to liveMonitor
  if (!mainJs.includes("window.__HC_LIVE_MONITOR__?.updatePartnerOverrides(data)")) {
    const partnerAnchor = "applyPartnerLinks()}catch{}}";
    if (mainJs.includes(partnerAnchor)) {
      mainJs = mainJs.replace(
        partnerAnchor,
        "applyPartnerLinks(),window.__HC_LIVE_MONITOR__?.updatePartnerOverrides(data)}catch{}}"
      );
    }
  }

  // Strictly syntax-check patched mainJs before writing
  new vm.Script(mainJs, { filename: "hashcade-main-bundle.js" });

  desktopHtml = desktopHtml.slice(0, mainScriptStart) + mainJs + desktopHtml.slice(mainScriptEnd);

  // Sanity assertions before saving
  if (desktopHtml.includes("/assets/hashcade/")) {
    throw new Error("Relative /assets/hashcade/ URL leaked into standalone desktop hashcade.html!");
  }
  if (!desktopHtml.includes("https://www.viabtc.com/signup?refer=2383321")) {
    throw new Error("ViaBTC referral URL missing from desktop hashcade.html!");
  }
  if (!desktopHtml.includes('id="hc-panel-livepool"') || !desktopHtml.includes('id="hc-obs-overlay"')) {
    throw new Error("Expected Live Pool & OBS sections missing from desktop hashcade.html!");
  }

  fs.writeFileSync(TARGET_HTML, desktopHtml, "utf8");
  console.log(
    `[sync-hashcade] Synced ${path.relative(REPO_ROOT, TARGET_HTML)} (${(
      Buffer.byteLength(desktopHtml, "utf8") / 1024
    ).toFixed(1)} KB) — syntax verified OK.`
  );
}

syncDesktopHashcade();
