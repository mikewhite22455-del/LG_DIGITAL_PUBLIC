/**
 * LG Digital — 6-Exchange Compatible Partner & Affiliate Signup Hub
 *
 * HOW TO ACTIVATE YOUR AFFILIATE LINKS ON LG-DIGITAL.CA:
 * Option A (Recommended — Zero Code Edits):
 *   Set any of these environment variables in Render -> lg-digital-ca -> Environment:
 *     KRAKEN_AFFILIATE_URL
 *     COINBASE_AFFILIATE_URL
 *     KUCOIN_AFFILIATE_URL
 *     BITSTAMP_AFFILIATE_URL
 *     BINANCE_AFFILIATE_URL
 *     GEMINI_AFFILIATE_URL
 *   The server exposes them live via /api/affiliates and this module wires every button automatically.
 *
 * Option B (Direct Fallback):
 *   Paste any approved https:// affiliate URL directly into `affiliateUrl` below.
 */

export const AFFILIATE_DISCLOSURE =
  "Partner Disclosure: Some exchange signup links on lg-digital.ca may be affiliate partner links. LG Digital may earn a referral commission at no extra cost to you when you open an account. Always create trade-only API keys with Withdrawals disabled.";

export const DEFAULT_EXCHANGE_PARTNERS = [
  {
    id: "kraken",
    name: "Kraken Pro",
    badge: "NATIVE STOP-LOSS · CAD & USD",
    highlight: "Supports native exchange stop-loss orders, CAD & USD spot pairs, and deep North American liquidity.",
    scopeHint: "API Scope: Query + Create/Cancel Orders · Withdrawals OFF",
    officialUrl: "https://www.kraken.com/sign-up",
    affiliateUrl: "",
  },
  {
    id: "coinbase",
    name: "Coinbase Advanced",
    badge: "REGULATED US & CANADA",
    highlight: "Publicly traded exchange with fast CAD/USD bank funding and Advanced Trade API support.",
    scopeHint: "API Scope: View + Spot Trade · Transfers OFF",
    officialUrl: "https://www.coinbase.com/signup",
    affiliateUrl: "",
  },
  {
    id: "kucoin",
    name: "KuCoin Spot",
    badge: "700+ ALTCOINS · INCLUDES KAS",
    highlight: "Huge altcoin catalog including Kaspa (KAS/USDT) and fast global spot liquidity.",
    scopeHint: "API Scope: General + Spot Trade · Withdrawals OFF",
    officialUrl: "https://www.kucoin.com/ucenter/signup",
    affiliateUrl: "",
  },
  {
    id: "bitstamp",
    name: "Bitstamp",
    badge: "EST. 2011 · REGULATED SPOT",
    highlight: "One of the longest-running regulated exchanges with transparent USD & EUR spot books.",
    scopeHint: "API Scope: Balance + Market Orders · Withdrawals OFF",
    officialUrl: "https://www.bitstamp.net/onboarding/register/account-type",
    affiliateUrl: "",
  },
  {
    id: "binance",
    name: "Binance Spot",
    badge: "HIGH GLOBAL VOLUME",
    highlight: "Tightest global USDT/USDC spot spreads and hundreds of high-liquidity trading pairs.",
    scopeHint: "API Scope: Read + Spot Trading · Withdrawals OFF",
    officialUrl: "https://accounts.binance.com/register",
    affiliateUrl: "",
  },
  {
    id: "gemini",
    name: "Gemini",
    badge: "SOC 2 CUSTODY · US & CANADA",
    highlight: "Regulated spot exchange with strict Trader-only API scopes and clean USD spot pairs.",
    scopeHint: "API Scope: Auditor + Trader · Fund Management OFF",
    officialUrl: "https://exchange.gemini.com/register",
    affiliateUrl: "",
  },
];

function safeHttpsUrl(candidate, fallback) {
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

function renderAffiliateHubs(partners) {
  const hubs = document.querySelectorAll("[data-affiliate-hub]");
  hubs.forEach(container => {
    const mode = container.getAttribute("data-affiliate-hub") || "full";
    container.innerHTML = "";

    const header = el("div", "affiliate-hub-head");
    const kicker = el("p", "eyebrow", "OPEN A COMPATIBLE EXCHANGE ACCOUNT · 6 SUPPORTED VENUES");
    const title = el(
      mode === "compact" ? "h3" : "h2",
      "",
      mode === "compact" ? "Need an exchange account to get started?" : "Open a Compatible Exchange Account"
    );
    const sub = el(
      "p",
      "affiliate-hub-sub",
      "LG Digital is 100% non-custodial — your funds stay on your own exchange. Open an account on any of the 6 venues below, create a trade-only API key (Withdrawals OFF), and connect in under 60 seconds."
    );
    header.append(kicker, title, sub);
    container.appendChild(header);

    const grid = el("div", "affiliate-grid");
    partners.forEach(p => {
      const card = el("article", "affiliate-card");
      const top = el("div", "affiliate-card-top");
      top.appendChild(el("h4", "", p.name));
      top.appendChild(el("span", "affiliate-badge", p.badge));
      card.appendChild(top);

      card.appendChild(el("p", "affiliate-desc", p.highlight));
      card.appendChild(el("small", "affiliate-scope", p.scopeHint));

      const cta = el("a", "btn btn-teal btn-sm affiliate-cta", `Open ${p.name} Account ↗`);
      cta.href = p.url;
      cta.target = "_blank";
      cta.rel = "noopener noreferrer sponsored";
      cta.setAttribute("data-affiliate-exchange", p.id);
      card.appendChild(cta);

      grid.appendChild(card);
    });
    container.appendChild(grid);

    const disclosure = el("p", "affiliate-disclosure", AFFILIATE_DISCLOSURE);
    container.appendChild(disclosure);
  });

  // Also update any standalone inline affiliate anchors if present
  document.querySelectorAll("a[data-affiliate-exchange]").forEach(anchor => {
    const id = anchor.getAttribute("data-affiliate-exchange");
    const match = partners.find(p => p.id === id);
    if (match) {
      anchor.href = match.url;
      anchor.rel = "noopener noreferrer sponsored";
    }
  });
}

async function loadAffiliatePartners() {
  const localPartners = DEFAULT_EXCHANGE_PARTNERS.map(p => ({
    ...p,
    url: safeHttpsUrl(p.affiliateUrl, p.officialUrl),
  }));

  // Render immediately so there is zero layout flash
  renderAffiliateHubs(localPartners);

  try {
    const res = await fetch("/api/affiliates", { headers: { accept: "application/json" } });
    if (!res.ok) return;
    const data = await res.json();
    if (!data || !Array.isArray(data.partners)) return;
    const byId = new Map(data.partners.map(item => [item.id, item]));
    const merged = localPartners.map(p => {
      const remote = byId.get(p.id);
      return remote && remote.url
        ? { ...p, url: safeHttpsUrl(remote.url, p.url), affiliateActive: Boolean(remote.affiliateActive) }
        : p;
    });
    renderAffiliateHubs(merged);
  } catch {
    // Keep default official signup links gracefully on offline/network errors
  }
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", loadAffiliatePartners);
} else {
  loadAffiliatePartners();
}
