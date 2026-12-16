/**
 * LG Digital — Active Smart Share Hub (/share)
 * Hydrates live Android APK / Google Play URLs from /api/affiliates,
 * orders primary CTA for Android vs Desktop/iOS, renders a crisp local QR code,
 * and powers 1-tap native sharing + clipboard copy.
 */

import { createQrSvgElement } from "./qr.mjs";

const CANONICAL_SHARE_URL = "https://lg-digital.ca/share";
const SHARE_TITLE = "LG DIGITAL — Trading Intelligence · Mining Insights";
const SHARE_TEXT =
  "Check out LG Digital — non-custodial crypto trading autopilot (Paper-first + Exit-Only risk guards) and live Adaptive Miner intelligence for Android & Web.";

function safeHttps(candidate, fallback = "") {
  const trimmed = String(candidate || "").trim();
  if (/^https:\/\//i.test(trimmed) && !/placeholder/i.test(trimmed)) {
    return trimmed;
  }
  return fallback;
}

function isAndroidDevice() {
  const ua = typeof navigator !== "undefined" ? String(navigator.userAgent || "") : "";
  return /android/i.test(ua);
}

function setStatus(message) {
  const el = document.getElementById("share-status-msg");
  if (!el) return;
  el.textContent = message;
}

async function copyShareUrl(url) {
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(url);
      setStatus("Share link copied to clipboard — ready to paste anywhere.");
      return true;
    }
  } catch {
    // Fallback below
  }

  const input = document.getElementById("share-url-input");
  if (input && typeof input.select === "function") {
    input.focus();
    input.select();
    try {
      document.execCommand("copy");
      setStatus("Share link copied to clipboard — ready to paste anywhere.");
      return true;
    } catch {
      // Ignore
    }
  }
  setStatus(`Copy this link: ${url}`);
  return false;
}

function renderQrCode(url) {
  const slot = document.getElementById("share-qr-slot");
  if (!slot) return;
  slot.replaceChildren();
  const svg = createQrSvgElement(url, {
    sizePx: 148,
    fg: "#020A0D",
    bg: "#FFFFFF",
    quietZone: 3,
    label: `QR code linking to ${url}`,
  });
  slot.appendChild(svg);
}

function applyDeviceOrdering() {
  const android = isAndroidDevice();
  const devicePill = document.getElementById("share-device-pill");
  const leadCopy = document.getElementById("share-lead-copy");
  const actions = document.getElementById("share-primary-actions");
  const webBtn = document.getElementById("share-web-btn");
  const apkBtn = document.getElementById("share-apk-btn");
  const playBtn = document.getElementById("share-play-btn");

  if (android) {
    if (devicePill) devicePill.textContent = "ANDROID DETECTED · v2.5.21 READY";
    if (leadCopy) {
      leadCopy.textContent =
        "Android device detected — install the signed LG Digital app in one tap, or open the web paper desk right in your browser.";
    }
  } else if (actions && webBtn) {
    // On desktop / iOS, promote the instant Web Desk first while keeping Android download immediately visible
    actions.insertBefore(webBtn, actions.firstChild);
    if (playBtn && !playBtn.hidden && apkBtn) {
      actions.insertBefore(playBtn, apkBtn);
    }
  }
}

async function hydrateReleaseLinks() {
  const apkBtn = document.getElementById("share-apk-btn");
  const apkTitle = document.getElementById("share-apk-title");
  const apkKicker = document.getElementById("share-apk-kicker");
  const playBtn = document.getElementById("share-play-btn");
  const heroLink = document.getElementById("share-hero-link");

  try {
    const res = await fetch("/api/affiliates", { headers: { accept: "application/json" } });
    if (!res.ok) return;
    const data = await res.json();

    const version = String(data?.appVersion || "2.5.21").trim();
    const apkUrl = safeHttps(data?.androidApkUrl);
    const playUrl = safeHttps(data?.playStoreUrl);

    if (apkUrl && apkBtn) {
      apkBtn.href = apkUrl;
    }
    if (apkKicker) {
      apkKicker.textContent = `ANDROID APP · SIGNED v${version} BUILD`;
    }
    if (apkTitle) {
      apkTitle.textContent = `Download LG Digital Android v${version} ↗`;
    }

    if (playUrl && playBtn) {
      playBtn.href = playUrl;
      playBtn.hidden = false;
      if (isAndroidDevice() && heroLink) {
        heroLink.href = playUrl;
        heroLink.target = "_blank";
        heroLink.rel = "noopener noreferrer";
        heroLink.setAttribute("aria-label", "Download LG Digital on Google Play");
      }
    } else if (isAndroidDevice() && apkUrl && heroLink) {
      heroLink.href = apkUrl;
      heroLink.target = "_blank";
      heroLink.rel = "noopener noreferrer";
      heroLink.setAttribute("aria-label", `Download LG Digital Android v${version}`);
    }
  } catch {
    // Keep static v2.5.21 release fallback
  }
}

function initSharePage() {
  const shareUrl = CANONICAL_SHARE_URL;
  const input = document.getElementById("share-url-input");
  if (input) input.value = shareUrl;

  applyDeviceOrdering();
  renderQrCode(shareUrl);
  hydrateReleaseLinks();

  const copyBtn = document.getElementById("share-copy-btn");
  if (copyBtn) {
    copyBtn.addEventListener("click", async () => {
      const ok = await copyShareUrl(shareUrl);
      if (ok) {
        const prev = copyBtn.textContent;
        copyBtn.textContent = "Copied ✓";
        setTimeout(() => {
          copyBtn.textContent = prev;
        }, 2200);
      }
    });
  }

  const nativeBtn = document.getElementById("share-native-btn");
  if (nativeBtn) {
    nativeBtn.addEventListener("click", async () => {
      if (navigator.share) {
        try {
          await navigator.share({
            title: SHARE_TITLE,
            text: SHARE_TEXT,
            url: shareUrl,
          });
          setStatus("Shared LG Digital link.");
          return;
        } catch (err) {
          if (err && err.name === "AbortError") return;
        }
      }
      await copyShareUrl(shareUrl);
    });
  }
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", initSharePage);
} else {
  initSharePage();
}
