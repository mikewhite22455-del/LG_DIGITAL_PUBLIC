/**
 * LG Digital — Privacy-Friendly Click & UTM Attribution Tracker
 * Records anonymous page views, affiliate partner clicks, CTA conversions, and UTM campaign tags.
 */

const UTM_STORAGE_KEY = "lg_digital_utm_v1";
const REF_STORAGE_KEY = "lg_digital_ref_v1";
const REF_BANNER_DISMISSED_KEY = "lg_digital_ref_dismissed_v1";
const REF_LOGGED_KEY = "lg_digital_ref_logged_v1";
const SAFE_REF_RE = /^[A-Za-z0-9_-]{4,16}$/;

export function readReferralCode() {
  const params = new URLSearchParams(window.location.search);
  const rawParam = (params.get("ref") || "").trim().toUpperCase();
  let code = SAFE_REF_RE.test(rawParam) ? rawParam : "";
  if (code) {
    try {
      sessionStorage.setItem(REF_STORAGE_KEY, code);
    } catch {
      // Ignore private browsing restrictions
    }
    return code;
  }
  try {
    const saved = (sessionStorage.getItem(REF_STORAGE_KEY) || "").trim().toUpperCase();
    return SAFE_REF_RE.test(saved) ? saved : "";
  } catch {
    return "";
  }
}

export function readUtmAttribution() {
  let stored = {};
  try {
    stored = JSON.parse(sessionStorage.getItem(UTM_STORAGE_KEY) || "{}") || {};
  } catch {
    stored = {};
  }
  const params = new URLSearchParams(window.location.search);
  const refCode = readReferralCode();
  const next = {
    utmSource: (params.get("utm_source") || stored.utmSource || (refCode ? "trader_invite" : "")).trim().slice(0, 48),
    utmMedium: (params.get("utm_medium") || stored.utmMedium || (refCode ? "invite_link" : "")).trim().slice(0, 48),
    utmCampaign: (params.get("utm_campaign") || stored.utmCampaign || refCode || "").trim().slice(0, 64),
  };
  if (next.utmSource || next.utmMedium || next.utmCampaign) {
    try {
      sessionStorage.setItem(UTM_STORAGE_KEY, JSON.stringify(next));
    } catch {
      // Ignore private-browsing storage restrictions
    }
  }
  return next;
}

export function trackEvent({ type, target = "", category = "", page = window.location.pathname } = {}) {
  if (!type) return;
  const utm = readUtmAttribution();
  const payload = JSON.stringify({
    type,
    target,
    category,
    page: page || "/",
    utmSource: utm.utmSource,
    utmMedium: utm.utmMedium,
    utmCampaign: utm.utmCampaign,
  });

  try {
    if (typeof navigator !== "undefined" && typeof navigator.sendBeacon === "function") {
      const blob = new Blob([payload], { type: "application/json" });
      if (navigator.sendBeacon("/api/analytics/event", blob)) return;
    }
  } catch {
    // Fall back to keepalive fetch
  }

  fetch("/api/analytics/event", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: payload,
    keepalive: true,
  }).catch(() => {});
}

function resolveClickTelemetry(el) {
  if (!el) return null;

  const exch = el.closest("a[data-affiliate-exchange]");
  if (exch) {
    return {
      type: "affiliate_click",
      category: "exchange",
      target: exch.getAttribute("data-affiliate-exchange") || "exchange",
    };
  }

  const partner = el.closest("a[data-affiliate-partner]");
  if (partner) {
    return {
      type: "affiliate_click",
      category: "partner",
      target: partner.getAttribute("data-affiliate-partner") || "partner",
    };
  }

  const bioPartner = el.closest("a.links-partner-pill");
  if (bioPartner) {
    const rawName = (bioPartner.querySelector(".links-partner-name")?.textContent || bioPartner.textContent || "partner")
      .replace(/↗/g, "")
      .trim()
      .toLowerCase()
      .replace(/\s+/g, "_");
    return {
      type: "affiliate_click",
      category: "bio_partner",
      target: rawName.slice(0, 48),
    };
  }

  const videoTrigger = el.closest("[data-walkthrough-id]");
  if (videoTrigger) {
    return {
      type: "video_play",
      category: "walkthrough",
      target: videoTrigger.getAttribute("data-walkthrough-id") || "guide",
    };
  }

  const checkoutTrigger = el.closest("#proceed-checkout-btn, #proceed-crypto-btn, [data-add-concierge], [data-add-founder], [data-add-plan]");
  if (checkoutTrigger) {
    const label =
      checkoutTrigger.getAttribute("data-add-concierge") ||
      checkoutTrigger.getAttribute("data-add-plan") ||
      (checkoutTrigger.hasAttribute("data-add-founder") ? "founder_pass" : checkoutTrigger.id || "checkout");
    return {
      type: "checkout_open",
      category: "monetization",
      target: label,
    };
  }

  const explicitTrack = el.closest("[data-track-cta]");
  if (explicitTrack) {
    return {
      type: "cta_click",
      category: explicitTrack.getAttribute("data-track-cat") || "cta",
      target: explicitTrack.getAttribute("data-track-cta") || "cta",
    };
  }

  const linksTile = el.closest("a.link-tile");
  if (linksTile) {
    const href = linksTile.getAttribute("href") || "";
    const target = href.replace(/^\/?#?/, "").replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 48) || "bio_cta";
    return {
      type: "cta_click",
      category: "bio_hub",
      target,
    };
  }

  return null;
}

function mountReferralWelcomeBanner(refCode) {
  if (!refCode) return;
  try {
    if (sessionStorage.getItem(REF_BANNER_DISMISSED_KEY) === "1") return;
  } catch {
    // Continue
  }
  if (document.getElementById("lg-referral-welcome-banner")) return;

  const banner = document.createElement("aside");
  banner.id = "lg-referral-welcome-banner";
  banner.className = "referral-welcome-banner";
  banner.setAttribute("aria-label", "Trader invite welcome banner");

  const inner = document.createElement("div");
  inner.className = "container referral-welcome-inner";

  const left = document.createElement("div");
  left.className = "referral-welcome-copy";

  const pill = document.createElement("span");
  pill.className = "referral-code-pill";
  pill.textContent = `INVITE PASS · ${refCode}`;

  const msg = document.createElement("span");
  msg.textContent = "Invited by a fellow LG Digital trader — start risk-free in Paper Mode or try our free crypto risk calculators.";

  left.append(pill, msg);

  const actions = document.createElement("div");
  actions.className = "referral-welcome-actions";

  const cta = document.createElement("a");
  cta.className = "btn btn-gold btn-sm";
  cta.href = window.location.pathname === "/links" ? "/#live-desk" : "/tools";
  cta.textContent = window.location.pathname === "/links" ? "Launch Paper Desk →" : "Open Free Calculators →";
  cta.setAttribute("data-track-cta", "referral_banner_cta");
  cta.setAttribute("data-track-cat", "referral");

  const dismiss = document.createElement("button");
  dismiss.type = "button";
  dismiss.className = "referral-dismiss-btn";
  dismiss.setAttribute("aria-label", "Dismiss invite welcome banner");
  dismiss.textContent = "×";
  dismiss.addEventListener("click", () => {
    banner.remove();
    try {
      sessionStorage.setItem(REF_BANNER_DISMISSED_KEY, "1");
    } catch {
      // Ignore
    }
  });

  actions.append(cta, dismiss);
  inner.append(left, actions);
  banner.appendChild(inner);
  document.body.prepend(banner);
}

function initAnalytics() {
  window.lgTrackEvent = trackEvent;
  window.lgReadUtm = readUtmAttribution;
  window.lgReadReferral = readReferralCode;

  const refCode = readReferralCode();
  if (refCode) {
    mountReferralWelcomeBanner(refCode);
    let alreadyLogged = false;
    try {
      alreadyLogged = sessionStorage.getItem(REF_LOGGED_KEY) === refCode;
      if (!alreadyLogged) sessionStorage.setItem(REF_LOGGED_KEY, refCode);
    } catch {
      alreadyLogged = false;
    }
    if (!alreadyLogged) {
      trackEvent({
        type: "referral_visit",
        category: "trader_invite",
        target: refCode,
      });
    }
  }

  // Record initial page view once
  trackEvent({
    type: "page_view",
    category: "navigation",
    target: window.location.pathname || "/",
  });

  document.addEventListener("click", event => {
    const info = resolveClickTelemetry(event.target);
    if (info) trackEvent(info);
  });
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", initAnalytics);
} else {
  initAnalytics();
}
