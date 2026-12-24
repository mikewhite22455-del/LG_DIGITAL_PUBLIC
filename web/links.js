/**
 * LG Digital — Shorts & TikTok Link-in-Bio Hub (/links)
 * Hydrates Google Play CTA, social channels, and all 16 partner affiliate URLs live from /api/affiliates.
 */

import {
  DEFAULT_ASIC_HOSTING_PARTNERS,
  DEFAULT_CANADIAN_ONRAMP_PARTNERS,
  DEFAULT_CHARTING_PARTNERS,
  DEFAULT_EXCHANGE_PARTNERS,
  DEFAULT_MINING_POOL_PARTNERS,
  DEFAULT_OPSEC_PARTNERS,
  DEFAULT_TAX_PARTNERS,
  DEFAULT_WALLET_PARTNERS,
} from "./affiliates.js?v=20261215-venues3";

function safeHttps(candidate, fallback = "") {
  const trimmed = String(candidate || "").trim();
  if (/^https:\/\//i.test(trimmed) && !/placeholder/i.test(trimmed)) {
    return trimmed;
  }
  return fallback;
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function mergeById(defaults, remoteList) {
  const byId = new Map(Array.isArray(remoteList) ? remoteList.map(r => [r.id, r]) : []);
  return defaults.map(item => {
    const remote = byId.get(item.id);
    return {
      ...item,
      url: safeHttps(remote?.url, safeHttps(item.affiliateUrl, item.officialUrl)),
    };
  });
}

function renderPartnerPills(containerId, items, tone = "teal") {
  const container = document.getElementById(containerId);
  if (!container) return;
  container.replaceChildren();

  items.forEach(item => {
    const a = el("a", `links-partner-pill ${tone === "gold" ? "tone-gold" : ""}`);
    a.href = item.url;
    a.target = "_blank";
    a.rel = "noopener noreferrer sponsored";

    const top = el("span", "links-partner-name", `${item.name} ↗`);
    const sub = el("small", "links-partner-badge", item.badge || "");
    a.append(top, sub);
    container.appendChild(a);
  });
}

// Social links are verified static markup in links.html. Never replace them with generic platform links.

async function initLinksHub() {
  const exchanges = mergeById(DEFAULT_EXCHANGE_PARTNERS, null);
  const taxAndWallets = [
    ...mergeById(DEFAULT_TAX_PARTNERS, null),
    ...mergeById(DEFAULT_WALLET_PARTNERS, null),
  ];
  const canadianOpsec = [
    ...mergeById(DEFAULT_CANADIAN_ONRAMP_PARTNERS, null),
    ...mergeById(DEFAULT_OPSEC_PARTNERS, null),
    ...mergeById(DEFAULT_CHARTING_PARTNERS, null),
  ];
  const mining = [
    ...mergeById(DEFAULT_MINING_POOL_PARTNERS, null),
    ...mergeById(DEFAULT_ASIC_HOSTING_PARTNERS, null),
  ];

  renderPartnerPills("links-exchanges", exchanges, "teal");
  renderPartnerPills("links-tax-wallets", taxAndWallets, "gold");
  renderPartnerPills("links-canadian-opsec", canadianOpsec, "teal");
  renderPartnerPills("links-mining", mining, "gold");

  try {
    const res = await fetch("/api/affiliates", { headers: { accept: "application/json" } });
    if (!res.ok) return;
    const data = await res.json();

    renderPartnerPills("links-exchanges", mergeById(DEFAULT_EXCHANGE_PARTNERS, data?.partners), "teal");
    renderPartnerPills(
      "links-tax-wallets",
      [
        ...mergeById(DEFAULT_TAX_PARTNERS, data?.taxPartners),
        ...mergeById(DEFAULT_WALLET_PARTNERS, data?.walletPartners),
      ],
      "gold"
    );
    renderPartnerPills(
      "links-canadian-opsec",
      [
        ...mergeById(DEFAULT_CANADIAN_ONRAMP_PARTNERS, data?.canadianOnRamps),
        ...mergeById(DEFAULT_OPSEC_PARTNERS, data?.opsecPartners),
        ...mergeById(DEFAULT_CHARTING_PARTNERS, data?.chartingPartners),
      ],
      "teal"
    );
    renderPartnerPills(
      "links-mining",
      [
        ...mergeById(DEFAULT_MINING_POOL_PARTNERS, data?.miningPoolPartners),
        ...mergeById(DEFAULT_ASIC_HOSTING_PARTNERS, data?.asicHostingPartners),
      ],
      "gold"
    );
  } catch {
    // Keep safe official fallback URLs
  }
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", initLinksHub);
} else {
  initLinksHub();
}
