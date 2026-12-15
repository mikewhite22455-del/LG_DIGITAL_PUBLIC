/**
 * LG Digital — White-Label & Team Licensing Interactive Quote Builder (/enterprise)
 */

import { SUPPORT_EMAIL, formatCurrency } from "./store.mjs";

const ENTERPRISE_TIERS = [
  {
    id: "team",
    name: "Team & Community Desk",
    badge: "25 SEATS · FAST LAUNCH",
    setupUsd: 0,
    monthlyUsd: 499,
    extraSeatUsd: 14,
    includedSeats: 25,
    highlighted: false,
    tagline: "Bulk LG Digital Pro/Elite seats for Discord/Telegram trading groups, educators, and family offices.",
    features: [
      "Up to 25 active Android & web desk seats (scalable anytime)",
      "Group onboarding call + shared risk guard preset templates",
      "Unified CSV trade ledger export standards for all members",
      "Priority support desk via lyle.gough@lg-digital.ca",
    ],
  },
  {
    id: "whitelabel",
    name: "White-Label Branded App + Web",
    badge: "MOST POPULAR · YOUR BRAND",
    setupUsd: 2500,
    monthlyUsd: 799,
    extraSeatUsd: 6,
    includedSeats: 100,
    highlighted: true,
    tagline: "Your logo, palette, custom domain, Play Store app ID, and 100% of your own affiliate partner links.",
    features: [
      "Rebranded Android app + custom-domain desktop web companion",
      "Your own affiliate IDs wired across Kraken Pro, Coinbase, NDAX, tax, wallet & mining partners",
      "3-exchange non-custodial trading engine + Exit-Only Drawdown Lock",
      "Ongoing security updates, Play Billing setup & 7–14 day launch delivery",
    ],
  },
  {
    id: "perpetual",
    name: "Perpetual Enterprise License",
    badge: "ONE-TIME · SOURCE HANDOFF",
    setupUsd: 7500,
    monthlyUsd: 0,
    extraSeatUsd: 0,
    includedSeats: 250,
    highlighted: false,
    tagline: "Self-hosted perpetual commercial license for mining operators, prop desks, and fintech brands.",
    features: [
      "Full non-custodial Android + Node.js web repository handoff",
      "Unlimited seats under your own domain, Play account & cloud",
      "Includes optional ASIC Miner Storefront & BTC/USDC QR checkout",
      "Dedicated engineering handoff & architecture walkthrough",
    ],
  },
];

let currency = "USD";
let selectedPlanId = "whitelabel";

function $(id) {
  return document.getElementById(id);
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function renderTiers() {
  const grid = $("ent-tier-grid");
  if (!grid) return;
  grid.replaceChildren();

  ENTERPRISE_TIERS.forEach(tier => {
    const card = el("article", `tier-card${tier.highlighted ? " highlighted" : ""}`);
    card.append(el("span", "tier-badge", tier.badge));
    card.append(el("h3", "", tier.name));
    card.append(el("p", "tier-tagline", tier.tagline));

    const priceWrap = el("div", "tier-price");
    if (tier.monthlyUsd > 0) {
      priceWrap.append(el("strong", "", formatCurrency(tier.monthlyUsd, currency, 0)));
      priceWrap.append(el("span", "", "/ month"));
    } else {
      priceWrap.append(el("strong", "", `${formatCurrency(tier.setupUsd, currency, 0)}+`));
      priceWrap.append(el("span", "", "one-time"));
    }
    card.append(priceWrap);

    const sub = tier.setupUsd > 0 && tier.monthlyUsd > 0
      ? `+ ${formatCurrency(tier.setupUsd, currency, 0)} one-time branding & launch setup`
      : tier.monthlyUsd > 0
        ? `Includes ${tier.includedSeats} seats · $0 setup fee`
        : "Perpetual commercial license · Zero recurring royalties";
    card.append(el("div", "tier-subprice", sub));

    const ul = el("ul", "tier-features");
    tier.features.forEach(f => ul.append(el("li", "", f)));
    card.append(ul);

    const btn = el(
      "button",
      `btn btn-block ${tier.highlighted ? "btn-gold" : "btn-teal"}`,
      `Configure ${tier.name}`
    );
    btn.type = "button";
    btn.addEventListener("click", () => {
      selectedPlanId = tier.id;
      const select = $("ent-plan");
      if (select) select.value = tier.id;
      updateQuote();
      $("quote-builder")?.scrollIntoView({ behavior: "smooth" });
    });
    card.append(btn);
    grid.append(card);
  });
}

function computeEstimate() {
  const planId = $("ent-plan")?.value || selectedPlanId;
  const tier = ENTERPRISE_TIERS.find(t => t.id === planId) || ENTERPRISE_TIERS[1];
  const seats = Number($("ent-seats")?.value || 50);
  const extraSeats = Math.max(0, seats - tier.includedSeats);

  let setupUsd = tier.setupUsd;
  let monthlyUsd = tier.monthlyUsd + extraSeats * tier.extraSeatUsd;
  const lines = [
    `Base License: ${tier.name} (${tier.includedSeats} seats included)`,
  ];

  if (extraSeats > 0 && tier.extraSeatUsd > 0) {
    lines.push(`Additional ${extraSeats} seat(s) @ ${formatCurrency(tier.extraSeatUsd, currency, 0)}/seat/mo`);
  }
  if ($("addon-affiliates")?.checked) {
    lines.push("Custom 16-Partner Affiliate Env Wiring (Included)");
  }
  if ($("addon-miner-store")?.checked) {
    setupUsd += 450;
    lines.push(`Branded ASIC Miner Storefront + kWh Calculator (+${formatCurrency(450, currency, 0)} setup)`);
  }
  if ($("addon-exchange")?.checked) {
    setupUsd += 950;
    lines.push(`Custom Exchange / Webhook Adapter (+${formatCurrency(950, currency, 0)} setup)`);
  }
  if ($("addon-onboarding")?.checked) {
    setupUsd += 350;
    lines.push(`2-Hour Live Team Onboarding Workshop (+${formatCurrency(350, currency, 0)} one-time)`);
  }

  return { tier, seats, setupUsd, monthlyUsd, lines };
}

function buildQuoteBrief(est) {
  const org = ($("ent-org")?.value || "").trim() || "(Your Organization)";
  const email = ($("ent-email")?.value || "").trim() || "(Your Work Email)";
  const notes = ($("ent-notes")?.value || "").trim() || "No extra notes provided.";

  return [
    "LG DIGITAL — WHITE-LABEL / TEAM LICENSING BRIEF",
    "------------------------------------------------",
    `Organization: ${org}`,
    `Contact Email: ${email}`,
    `Currency: ${currency}`,
    `Selected Model: ${est.tier.name}`,
    `Estimated Seats: ${est.seats}`,
    `Estimated Setup / One-Time: ${formatCurrency(est.setupUsd, currency, 0)}`,
    `Estimated Monthly License: ${est.monthlyUsd > 0 ? `${formatCurrency(est.monthlyUsd, currency, 0)} / mo` : "One-Time Perpetual ($0/mo)"}`,
    "",
    "Included Scope:",
    ...est.lines.map(l => `- ${l}`),
    "",
    `Timeline & Notes: ${notes}`,
  ].join("\n");
}

function updateQuote() {
  const est = computeEstimate();
  if ($("ent-seats-label")) $("ent-seats-label").textContent = `${est.seats} seats`;
  if ($("ent-sum-title")) $("ent-sum-title").textContent = est.tier.name;
  if ($("ent-sum-setup")) $("ent-sum-setup").textContent = formatCurrency(est.setupUsd, currency, 0);
  if ($("ent-sum-monthly")) {
    $("ent-sum-monthly").textContent = est.monthlyUsd > 0
      ? `${formatCurrency(est.monthlyUsd, currency, 0)} / mo`
      : "$0 / mo (Perpetual)";
  }

  const list = $("ent-sum-lines");
  if (list) {
    list.replaceChildren();
    est.lines.forEach(line => list.append(el("li", "", line)));
  }

  const brief = buildQuoteBrief(est);
  const mailto = $("ent-mailto-btn");
  if (mailto) {
    const subject = encodeURIComponent(`LG Digital Licensing Inquiry — ${est.tier.name}`);
    const body = encodeURIComponent(brief);
    mailto.href = `mailto:${SUPPORT_EMAIL}?subject=${subject}&body=${body}`;
  }
}

async function hydrateEnterpriseCallUrl() {
  try {
    const res = await fetch("/api/affiliates", { headers: { accept: "application/json" } });
    if (!res.ok) return;
    const data = await res.json();
    const callUrl = String(data?.enterpriseCallUrl || "").trim();
    if (/^https:\/\//i.test(callUrl)) {
      const heroBtn = $("ent-hero-call-btn");
      if (heroBtn) {
        heroBtn.href = callUrl;
        heroBtn.target = "_blank";
        heroBtn.rel = "noopener noreferrer";
      }
      const sumCallBtn = $("ent-call-btn");
      if (sumCallBtn) {
        sumCallBtn.href = callUrl;
        sumCallBtn.target = "_blank";
        sumCallBtn.rel = "noopener noreferrer";
        sumCallBtn.textContent = "Schedule Free 15-Min Discovery Call ↗";
      }
    }
  } catch {
    // Keep clean mailto and concierge fallbacks
  }
}

function initEnterprisePage() {
  renderTiers();
  updateQuote();
  hydrateEnterpriseCallUrl();

  document.querySelectorAll("[data-ent-currency]").forEach(btn => {
    btn.addEventListener("click", () => {
      currency = btn.getAttribute("data-ent-currency") === "CAD" ? "CAD" : "USD";
      document.querySelectorAll("[data-ent-currency]").forEach(b => {
        b.classList.toggle("active", b.getAttribute("data-ent-currency") === currency);
      });
      renderTiers();
      updateQuote();
    });
  });

  ["ent-plan", "ent-seats", "addon-affiliates", "addon-miner-store", "addon-exchange", "addon-onboarding", "ent-org", "ent-email", "ent-notes"].forEach(id => {
    const node = $(id);
    if (!node) return;
    node.addEventListener("input", updateQuote);
    node.addEventListener("change", updateQuote);
  });

  $("ent-copy-btn")?.addEventListener("click", () => {
    const brief = buildQuoteBrief(computeEstimate());
    const status = $("ent-copy-status");
    navigator.clipboard?.writeText(brief).then(
      () => {
        if (status) status.textContent = "Quote brief copied — paste into email, Telegram, or Slack.";
      },
      () => {
        if (status) status.textContent = "Clipboard unavailable — use Email Licensing Brief above.";
      }
    );
  });
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", initEnterprisePage);
} else {
  initEnterprisePage();
}
