/**
 * LG Digital — Active Smart Share Hub (/share)
 * Shares the public Paper Desk and Android availability page,
 * orders primary CTA for Android vs Desktop/iOS, renders a crisp local QR code,
 * and powers 1-tap native sharing + clipboard copy.
 */

import { createQrSvgElement } from "./qr.mjs";

const CANONICAL_SHARE_URL = "https://lg-digital.ca/share";
const SHARE_TITLE = "LG DIGITAL — Trading Intelligence · Mining Insights";
const SHARE_TEXT =
  "Check out LG Digital — non-custodial crypto trading autopilot (Paper-first + Exit-Only risk guards) and live Adaptive Miner intelligence for Android & Web.";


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
    if (devicePill) devicePill.textContent = "ANDROID DETECTED · GOOGLE PLAY";
    if (leadCopy) {
      leadCopy.textContent =
        "Install LG Digital directly from Google Play, or open the free web Paper Desk in your browser.";
    }
  } else if (actions && webBtn) {
    // On desktop / iOS, promote the instant Web Desk first while keeping Android download immediately visible
    actions.insertBefore(webBtn, actions.firstChild);
    if (playBtn && !playBtn.hidden && apkBtn) {
      actions.insertBefore(playBtn, apkBtn);
    }
  }
}


function initSharePage() {
  const shareUrl = CANONICAL_SHARE_URL;
  const input = document.getElementById("share-url-input");
  if (input) input.value = shareUrl;

  applyDeviceOrdering();
  renderQrCode(shareUrl);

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
