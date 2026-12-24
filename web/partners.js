/**
 * LG Digital — B2B Ecosystem & Partner With Us Desk (/partners)
 * Hydrates live ecosystem directory, generates downloadable Partner Fact Sheet,
 * and submits partnership inquiries via POST /api/leads.
 */

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

const PUBLIC_EXCHANGE_IDS = new Set(["kraken", "coinbase", "ndax"]);

const FALLBACK_ECOSYSTEM = {
  exchanges: ["Kraken Pro", "Coinbase Advanced", "Ndax"],
  taxWallets: ["Koinly", "CoinTracker", "Awaken Tax", "Ledger", "Trezor", "Coinkite Coldcard", "Tangem Wallet", "Yubico YubiKey", "Proton VPN"],
  canadian: ["NDAX (Canada)", "Bull Bitcoin", "Newton Crypto", "TradingView Pro"],
  mining: ["F2Pool", "ViaBTC", "Braiins Pool", "Luxor Mining & LuxOS", "NiceHash Marketplace", "HiveOS Fleet Manager", "Compass Mining", "Simple Mining", "D-Central Technologies"],
};

function buildPartnerFactSheet() {
  return [
    "LG DIGITAL — ECOSYSTEM & PARTNER FACT SHEET (V2.5.24 · LIVE ON GOOGLE PLAY)",
    "Google Play: https://play.google.com/store/apps/details?id=com.aistudio.lgdigital.kxrmqp",
    "Website: https://lg-digital.ca | Partner Hub: https://lg-digital.ca/partners",
    "Bio Funnel: https://lg-digital.ca/links | Enterprise: https://lg-digital.ca/enterprise",
    "Direct Contact: lyle.gough@lg-digital.ca",
    "=".repeat(72),
    "",
    "1. PRODUCT OVERVIEW",
    "LG Digital is a Canadian-built, 100% non-custodial Android application and",
    "companion web trading desk featuring:",
    "  - Risk-free Paper Trading Sandbox with live spot quotes (USD & CAD)",
    "  - Android exchange rollout: Kraken Pro, Coinbase Advanced and Ndax (features vary by venue)",
    "  - Built-in Risk Guards: Exit-Only Drawdown Lock, Per-Order Safety Caps,",
    "    Live Spread Guard, RSI(14) & 30-Day Volatility Heatmap",
    "  - 1-Tap CSV Trade Ledger Export (CRA & IRS tax-ready)",
    "  - Verified ASIC Miner Store & Live kWh Profitability Calculator",
    "    (Bitcoin SHA-256, Kaspa kHeavyHash, Scrypt LTC/DOGE)",
    "",
    "2. SECURITY & COMPLIANCE POSTURE",
    "  - Zero Custody: Never holds customer fiat, crypto, or seed phrases.",
    "  - Hardware Vault: Exchange API keys stored locally in AndroidKeyStore",
    "    AES-256-GCM with optional biometric lock.",
    "  - Withdrawals OFF: Use read-only access for account checks and leave withdrawals off.",
    "  - Public Policies: /privacy, /terms, /delete-account + clear sponsored",
    "    partner disclosures across Android and web.",
    "",
    "3. AVAILABLE PARTNERSHIP TRACKS",
    "  - Exchange Broker / API Fee-Rebate Program & Ecosystem Directory Listing",
    "  - Canadian & North American Regulated Fiat On-Ramp Placement",
    "  - Hardware Wallet, Steel Backup, YubiKey & VPN Security Stack Bundles",
    "  - Mining Pool, ASIC Firmware & Colocation Hosting Integration",
    "  - Crypto Tax Software, Charting & Co-Branded Promo Code Campaigns",
    "",
    "4. LIVE PLACEMENT SURFACES",
    "  - Android Home & Setup: 5-Step Beginner's Start-Here Guide (Step-2 Exchange Signup Cards)",
    "  - Android Vault Tab (Exchange, Tax & Cold-Storage Partner Cards)",
    "  - Android Labs Mining & NiceHash Hub (Portal, Live Links, Setup Videos & Pool Cards)",
    "  - lg-digital.ca Homepage, Video Walkthroughs & ASIC Miner Store",
    "  - lg-digital.ca/links (YouTube Shorts, TikTok & Reels Bio Hub)",
    "  - Downloadable 7-Point Paper-to-Live Risk Checklist",
    "  - Privacy-friendly first-party UTM & click attribution reporting",
    "",
    "=".repeat(72),
    "To activate a partner link, Broker ID, or co-branded promo code, email:",
    "lyle.gough@lg-digital.ca",
  ].join("\n");
}

function downloadFactSheet() {
  const text = buildPartnerFactSheet();
  const blob = new Blob([text], { type: "text/plain;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "LG-Digital-Partner-Fact-Sheet-v2.5.24-rc.txt";
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
  if (typeof window.lgTrackEvent === "function") {
    window.lgTrackEvent({
      type: "cta_click",
      category: "partners",
      target: "download_partner_fact_sheet",
    });
  }
}

// Verified brand artwork is vendored locally so no visitor data is sent to logo hosts.
const PARTNER_LOGOS = {
  kraken: ["kraken.png", "dark", true],
  coinbase: ["coinbase.png", "light", true],
  ndax: ["ndax.png", "light"],
  koinly: ["koinly.png", "light"],
  cointracker: ["cointracker.png", "light", true],
  awaken: ["awaken.png", "dark", true],
  ledger: ["ledger.png", "light"],
  trezor: ["trezor.png", "light"],
  coldcard: ["coldcard.png", "light"],
  tangem: ["tangem.png", "light"],
  yubikey: ["yubikey.png", "dark"],
  proton_vpn: ["proton.png", "dark", true],
  bull_bitcoin: ["bull_bitcoin.png", "light"],
  newton: ["newton.png", "dark"],
  tradingview: ["tradingview.png", "light"],
  f2pool: ["../mining-partners/f2pool.png", "dark"],
  viabtc: ["../mining-partners/viabtc.png", "dark"],
  braiins: ["../mining-partners/braiins.svg", "dark"],
  luxor: ["../mining-partners/luxor.svg", "dark"],
  nicehash: ["../mining-partners/nicehash.svg", "dark"],
  hiveos: ["../mining-partners/hiveos.svg", "dark"],
  compass_mining: ["../mining-partners/compass_mining.svg", "dark"],
  simple_mining: ["../mining-partners/simple_mining.png", "light", true],
  dcentral: ["../mining-partners/dcentral.png", "light", true],
};
const PARTNER_LABEL_IDS = {
  "Kraken Pro": "kraken", "Coinbase Advanced": "coinbase", "Ndax": "ndax",
  "NDAX Canada": "ndax", "NDAX (Canada)": "ndax", "Koinly": "koinly",
  "CoinTracker": "cointracker", "Awaken Tax": "awaken", "Ledger": "ledger",
  "Trezor": "trezor", "Coinkite Coldcard": "coldcard", "Tangem Wallet": "tangem",
  "Yubico YubiKey": "yubikey", "Proton VPN": "proton_vpn", "Bull Bitcoin": "bull_bitcoin",
  "Newton Crypto": "newton", "TradingView Pro": "tradingview", "F2Pool": "f2pool",
  "ViaBTC": "viabtc", "Braiins Pool": "braiins", "Luxor Mining & LuxOS": "luxor",
  "NiceHash Marketplace": "nicehash", "HiveOS Fleet Manager": "hiveos",
  "Compass Mining": "compass_mining", "Simple Mining": "simple_mining",
  "D-Central Technologies": "dcentral",
};

function renderChipBucket(containerId, items) {
  const container = document.getElementById(containerId);
  if (!container) return;
  container.replaceChildren();
  items.forEach(item => {
    const label = typeof item === "string" ? item : item.name;
    const isPartner = Boolean(typeof item === "object" && item.affiliateActive);
    const id = typeof item === "string" ? PARTNER_LABEL_IDS[label] : (item.id || PARTNER_LABEL_IDS[label]);
    const brand = PARTNER_LOGOS[id];
    const chip = el("span", isPartner ? "eco-chip active-partner" : "eco-chip");
    chip.title = label;
    const plate = el("span", brand ? `eco-logo-plate ${brand[1]}` : "eco-logo-plate dark");
    const caption = el("span", "eco-logo-caption", id === "dcentral" ? "D-Central" : label);
    if (brand) {
      const img = document.createElement("img");
      img.className = brand[2] ? "eco-logo-image mark" : "eco-logo-image";
      if (id === "kraken") img.classList.add("wide-mark");
      img.src = `/assets/ecosystem-partners/${brand[0]}`;
      img.alt = brand[2] && id !== "dcentral" ? "" : label;
      if (id === "dcentral") caption.ariaHidden = "true";
      img.loading = "lazy";
      img.decoding = "async";
      if (!brand[2]) caption.hidden = true;
      img.addEventListener("error", () => { img.remove(); caption.hidden = false; caption.ariaHidden = "false"; caption.textContent = label; }, { once: true });
      plate.appendChild(img);
    }
    if (brand?.[2]) plate.classList.add("with-caption");
    plate.appendChild(caption);
    chip.appendChild(plate);
    if (isPartner) chip.appendChild(el("span", "eco-affiliate-tag", "Partner"));
    container.appendChild(chip);
  });
}

async function hydrateEcosystem() {
  renderChipBucket("eco-exchanges", FALLBACK_ECOSYSTEM.exchanges);
  renderChipBucket("eco-tax-wallets", FALLBACK_ECOSYSTEM.taxWallets);
  renderChipBucket("eco-canadian", FALLBACK_ECOSYSTEM.canadian);
  renderChipBucket("eco-mining", FALLBACK_ECOSYSTEM.mining);

  try {
    const res = await fetch("/api/affiliates", { headers: { accept: "application/json" } });
    if (!res.ok) return;
    const data = await res.json();
    if (Array.isArray(data?.partners) && data.partners.length) {
      const visible = data.partners.filter(partner => PUBLIC_EXCHANGE_IDS.has(partner.id));
      if (visible.length) renderChipBucket("eco-exchanges", visible);
    }
    const taxWallets = [
      ...(data?.taxPartners || []),
      ...(data?.walletPartners || []),
      ...(data?.opsecPartners || []),
    ];
    if (taxWallets.length) {
      renderChipBucket("eco-tax-wallets", taxWallets);
    }
    const canadian = [
      ...(data?.canadianOnRamps || []),
      ...(data?.chartingPartners || []),
    ];
    if (canadian.length) {
      renderChipBucket("eco-canadian", canadian);
    }
    const mining = [...(data?.miningPoolPartners || []), ...(data?.asicHostingPartners || [])];
    if (mining.length) {
      renderChipBucket("eco-mining", mining);
    }
  } catch {
    // Keep clean fallback names
  }
}

function readFormValues() {
  return {
    company: (document.getElementById("partner-company")?.value || "").trim(),
    email: (document.getElementById("partner-email")?.value || "").trim(),
    category: document.getElementById("partner-category")?.value || "Exchange / Broker API",
    model: document.getElementById("partner-model")?.value || "Broker API Rev-Share + Directory Listing",
    notes: (document.getElementById("partner-notes")?.value || "").trim(),
    companyWebsite: (document.getElementById("partner-hp")?.value || "").trim(),
  };
}

function buildInquiryBrief(vals) {
  return [
    "LG DIGITAL — PARTNERSHIP INQUIRY BRIEF",
    `Company / Brand: ${vals.company || "(Not specified)"}`,
    `Contact Email: ${vals.email || "(Not specified)"}`,
    `Category: ${vals.category}`,
    `Partnership Model: ${vals.model}`,
    `Notes: ${vals.notes || "None"}`,
    "Source: https://lg-digital.ca/partners",
  ].join("\n");
}

function updateMailtoLink() {
  const link = document.getElementById("partner-mailto-link");
  if (!link) return;
  const vals = readFormValues();
  const subject = `LG Digital Partnership Inquiry — ${vals.company || vals.category}`;
  const body = buildInquiryBrief(vals);
  link.href = `mailto:lyle.gough@lg-digital.ca?subject=${encodeURIComponent(subject)}&body=${encodeURIComponent(body)}`;
}

function bindPartnerPage() {
  ["download-media-kit-top", "download-media-kit-btn", "download-media-kit-side"].forEach(id => {
    document.getElementById(id)?.addEventListener("click", downloadFactSheet);
  });

  ["partner-company", "partner-email", "partner-category", "partner-model", "partner-notes"].forEach(id => {
    document.getElementById(id)?.addEventListener("input", updateMailtoLink);
    document.getElementById(id)?.addEventListener("change", updateMailtoLink);
  });

  document.getElementById("partner-copy-brief-btn")?.addEventListener("click", async () => {
    const status = document.getElementById("partner-copy-status");
    const brief = buildInquiryBrief(readFormValues());
    try {
      await navigator.clipboard.writeText(brief);
      if (status) status.textContent = "Partner inquiry brief copied to clipboard.";
    } catch {
      if (status) status.textContent = "Copy unavailable in this browser — use the Email button below.";
    }
  });

  const form = document.getElementById("partner-inquiry-form");
  form?.addEventListener("submit", async event => {
    event.preventDefault();
    const vals = readFormValues();
    const status = document.getElementById("partner-form-status");
    const submitBtn = document.getElementById("partner-submit-btn");

    if (!vals.company) {
      status.className = "lead-status-msg is-error";
      status.textContent = "Please enter your company or project name.";
      document.getElementById("partner-company")?.focus();
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(vals.email)) {
      status.className = "lead-status-msg is-error";
      status.textContent = "Please enter a valid work or partnerships email.";
      document.getElementById("partner-email")?.focus();
      return;
    }

    submitBtn.disabled = true;
    submitBtn.textContent = "Submitting Inquiry…";
    status.className = "lead-status-msg";
    status.textContent = "";

    const utm = typeof window.lgReadUtm === "function" ? window.lgReadUtm() : {};
    try {
      const res = await fetch("/api/leads", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          email: vals.email,
          name: `${vals.company} (${vals.category})`.slice(0, 80),
          focus: "partnership",
          source: `partners_${vals.model.toLowerCase().replace(/[^a-z0-9]+/g, "_").slice(0, 42)}`,
          page: "/partners",
          companyWebsite: vals.companyWebsite,
          ...utm,
        }),
      });
      const contentType = res.headers.get("content-type") || "";
      const isJson = contentType.includes("application/json");
      const data = isJson ? await res.json().catch(() => ({})) : {};
      const isStaticHostMissingApi = res.status === 404 || res.status === 405 || (!res.ok && !isJson);
      if (!res.ok && !isStaticHostMissingApi) {
        throw new Error(data.error || "Could not submit partnership inquiry.");
      }
      updateMailtoLink();
      status.className = "lead-status-msg";
      if (isStaticHostMissingApi) {
        status.textContent =
          "Your partnership brief is ready! Click 'Email lyle.gough@lg-digital.ca Directly' below to send it from your mail app, or use 'Copy Brief' to paste it into your partner portal.";
        submitBtn.textContent = "Brief Ready to Send ✓";
        submitBtn.disabled = false;
        const mailtoLink = document.getElementById("partner-mailto-link");
        if (mailtoLink?.href) {
          window.location.href = mailtoLink.href;
        }
      } else {
        status.textContent =
          "Partnership inquiry logged with LG Digital! You can also click 'Email lyle.gough@lg-digital.ca Directly' to send any attachments or partner portal links.";
        submitBtn.textContent = "Inquiry Received ✓";
      }
    } catch (err) {
      status.className = "lead-status-msg is-error";
      status.textContent = err.message || "Network error. Please try emailing lyle.gough@lg-digital.ca directly.";
      submitBtn.disabled = false;
      submitBtn.textContent = "Submit Partnership Inquiry →";
    }
  });

  updateMailtoLink();
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", () => {
    hydrateEcosystem();
    bindPartnerPage();
  });
} else {
  hydrateEcosystem();
  bindPartnerPage();
}
