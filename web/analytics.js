/**
 * LG Digital — Privacy-Friendly Click & UTM Attribution Tracker
 * Records anonymous page views, affiliate partner clicks, CTA conversions, and UTM campaign tags.
 */

const UTM_STORAGE_KEY = "lg_digital_utm_v1";

export function readUtmAttribution() {
  let stored = {};
  try {
    stored = JSON.parse(sessionStorage.getItem(UTM_STORAGE_KEY) || "{}") || {};
  } catch {
    stored = {};
  }
  const params = new URLSearchParams(window.location.search);
  const next = {
    utmSource: (params.get("utm_source") || stored.utmSource || "").trim().slice(0, 48),
    utmMedium: (params.get("utm_medium") || stored.utmMedium || "").trim().slice(0, 48),
    utmCampaign: (params.get("utm_campaign") || stored.utmCampaign || "").trim().slice(0, 64),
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

function initAnalytics() {
  window.lgTrackEvent = trackEvent;
  window.lgReadUtm = readUtmAttribution;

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
