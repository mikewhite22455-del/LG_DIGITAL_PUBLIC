/**
 * LG Digital — Owner Growth, Click Attribution & Lead Export Desk (/owner)
 * Stores Bearer session token in JS memory only (never localStorage/sessionStorage).
 */

let authToken = "";
let authMode = "login"; // "setup" | "env" | "claimed"

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function setError(message) {
  const box = document.getElementById("owner-auth-error");
  if (!box) return;
  if (!message) {
    box.hidden = true;
    box.textContent = "";
  } else {
    box.hidden = false;
    box.textContent = message;
  }
}

function renderBarList(containerId, items, emptyText) {
  const container = document.getElementById(containerId);
  if (!container) return;
  container.replaceChildren();
  if (!Array.isArray(items) || !items.length) {
    container.appendChild(el("p", "owner-empty", emptyText));
    return;
  }
  const maxVal = Math.max(1, ...items.map(i => Number(i.count) || 0));
  items.slice(0, 12).forEach(item => {
    const row = el("div", "owner-bar-row");
    const head = el("div", "owner-bar-head");
    head.append(el("span", "owner-bar-label", item.key), el("strong", "owner-bar-count", String(item.count)));
    const track = el("div", "owner-bar-track");
    const fill = el("div", "owner-bar-fill");
    fill.style.width = `${Math.max(4, Math.round((item.count / maxVal) * 100))}%`;
    track.appendChild(fill);
    row.append(head, track);
    container.appendChild(row);
  });
}

function renderDashboard(data) {
  const kpis = data.kpis || {};
  document.getElementById("kpi-leads").textContent = String(kpis.totalLeads ?? 0);
  document.getElementById("kpi-conv").textContent = `${Number(kpis.conversionRatePct || 0).toFixed(2)}% view-to-lead rate`;
  document.getElementById("kpi-affiliates").textContent = String(kpis.affiliateClicks ?? 0);
  document.getElementById("kpi-views").textContent = String(kpis.pageViews ?? 0);
  document.getElementById("kpi-ctas").textContent = `${kpis.ctaClicks ?? 0} CTA · ${kpis.checkoutOpens ?? 0} checkout opens`;
  document.getElementById("kpi-downloads").textContent = String(kpis.checklistDownloads ?? 0);

  const webhookMeta = document.getElementById("owner-webhook-pill");
  if (webhookMeta) {
    webhookMeta.textContent = data.webhookConfigured
      ? "Lead webhook forwarding: ACTIVE (new leads forward automatically via HTTPS)"
      : "Lead webhook forwarding: Optional (set LEAD_WEBHOOK_URL in Render to auto-forward to Zapier/Beehiiv/Slack)";
  }

  renderBarList(
    "owner-targets-list",
    data.topTargets,
    "No affiliate or CTA clicks recorded yet. Visit lg-digital.ca or /links to generate live telemetry."
  );

  const combinedUtm = [
    ...(data.utmSources || []).map(x => ({ key: `source: ${x.key}`, count: x.count })),
    ...(data.utmCampaigns || []).map(x => ({ key: `campaign: ${x.key}`, count: x.count })),
  ].sort((a, b) => b.count - a.count);
  renderBarList(
    "owner-utm-list",
    combinedUtm,
    "No UTM campaigns yet. Tag Shorts links like lg-digital.ca/links?utm_source=youtube&utm_campaign=paper_short."
  );

  const dailyBody = document.getElementById("owner-daily-tbody");
  dailyBody.replaceChildren();
  const days = Array.isArray(data.dailyTrend) ? [...data.dailyTrend].reverse() : [];
  if (!days.length) {
    const tr = el("tr");
    const td = el("td", "", "No daily telemetry yet.");
    td.colSpan = 4;
    tr.appendChild(td);
    dailyBody.appendChild(tr);
  } else {
    days.forEach(d => {
      const tr = el("tr");
      tr.append(
        el("td", "", d.date),
        el("td", "", String(d.views ?? 0)),
        el("td", "", String(d.clicks ?? 0)),
        el("td", "positive", String(d.leads ?? 0))
      );
      dailyBody.appendChild(tr);
    });
  }

  const leads = Array.isArray(data.leads) ? data.leads : [];
  document.getElementById("owner-leads-count-pill").textContent = `${leads.length} LEADS`;
  const leadsBody = document.getElementById("owner-leads-tbody");
  leadsBody.replaceChildren();
  if (!leads.length) {
    const tr = el("tr");
    const td = el("td", "", "No leads captured yet. Visitors who unlock the free Paper-to-Live Risk Checklist will appear here.");
    td.colSpan = 5;
    tr.appendChild(td);
    leadsBody.appendChild(tr);
  } else {
    leads.forEach(l => {
      const tr = el("tr");
      const utmLabel = [l.utmSource, l.utmCampaign].filter(Boolean).join(" / ") || "direct";
      const created = l.createdAt ? new Date(l.createdAt).toLocaleString() : "—";
      tr.append(
        el("td", "asset", l.email),
        el("td", "", l.focus || "general"),
        el("td", "", l.source || "checklist"),
        el("td", "", utmLabel),
        el("td", "", created)
      );
      leadsBody.appendChild(tr);
    });
  }
}

async function loadSummary() {
  if (!authToken) return;
  const res = await fetch("/api/owner/summary", {
    headers: {
      accept: "application/json",
      Authorization: `Bearer ${authToken}`,
    },
  });
  if (res.status === 401) {
    authToken = "";
    showAuthGate();
    setError("Session expired. Please sign in again.");
    return;
  }
  if (!res.ok) throw new Error("Could not fetch owner analytics.");
  const data = await res.json();
  document.getElementById("owner-auth-card").hidden = true;
  document.getElementById("owner-dashboard").hidden = false;
  document.getElementById("owner-refresh-btn").hidden = false;
  document.getElementById("owner-logout-btn").hidden = false;
  renderDashboard(data);
}

function showAuthGate() {
  document.getElementById("owner-auth-card").hidden = false;
  document.getElementById("owner-dashboard").hidden = true;
  document.getElementById("owner-refresh-btn").hidden = true;
  document.getElementById("owner-logout-btn").hidden = true;
}

async function initAuthGate() {
  try {
    const res = await fetch("/api/owner/auth/status", { headers: { accept: "application/json" } });
    const isJson = (res.headers.get("content-type") || "").includes("application/json");
    if (!res.ok || !isJson) {
      const title = document.getElementById("owner-auth-title");
      const copy = document.getElementById("owner-auth-copy");
      if (title) title.textContent = "Server Analytics Desk (Optional Node Backend)";
      if (copy) {
        copy.textContent =
          "lg-digital.ca is currently running on fast static Firebase Hosting. Use the 1-Click Affiliate Email Launchpad above anytime; server-side click/lead analytics activate automatically if you connect the Node API backend.";
      }
      return;
    }
    const data = await res.json();
    authMode = data.mode || "login";

    const title = document.getElementById("owner-auth-title");
    const copy = document.getElementById("owner-auth-copy");
    const submitBtn = document.getElementById("owner-auth-submit");
    const confirmWrap = document.getElementById("owner-confirm-wrap");
    const form = document.getElementById("owner-auth-form");

    if (authMode === "setup") {
      title.textContent = "Claim Owner Analytics Passcode";
      copy.textContent =
        "First-run setup: choose a strong owner passcode (10+ characters) to lock this analytics & lead export desk. You can also override it anytime via OWNER_ADMIN_KEY in Render Secrets.";
      submitBtn.textContent = "Claim Owner Passcode & Open Desk";
      confirmWrap.hidden = false;
      document.getElementById("owner-passcode-confirm").required = true;
    } else {
      title.textContent = "Unlock Growth & Leads Desk";
      copy.textContent =
        authMode === "env"
          ? "Protected by your OWNER_ADMIN_KEY environment secret. Enter your owner passcode to inspect click attribution and export email leads."
          : "Enter your claimed owner passcode to inspect click attribution and export email leads.";
      submitBtn.textContent = "Unlock Analytics Desk";
      confirmWrap.hidden = true;
      document.getElementById("owner-passcode-confirm").required = false;
    }
    form.hidden = false;
  } catch {
    const copy = document.getElementById("owner-auth-copy");
    if (copy) {
      copy.textContent = "Server analytics endpoint is offline on static hosting. Your 1-Click Affiliate Email Launchpad above works directly from your browser.";
    }
  }
}

async function exportLeadsCsv() {
  if (!authToken) return;
  const res = await fetch("/api/owner/leads.csv", {
    headers: { Authorization: `Bearer ${authToken}` },
  });
  if (!res.ok) return;
  const csv = await res.text();
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `lg-digital-leads-${new Date().toISOString().slice(0, 10)}.csv`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function bindEvents() {
  const form = document.getElementById("owner-auth-form");
  form?.addEventListener("submit", async event => {
    event.preventDefault();
    setError("");
    const pass = document.getElementById("owner-passcode-input").value;
    const confirmPass = document.getElementById("owner-passcode-confirm").value;

    if (authMode === "setup") {
      if (pass.length < 10) {
        setError("Choose a passcode of at least 10 characters.");
        return;
      }
      if (pass !== confirmPass) {
        setError("Passcodes do not match.");
        return;
      }
    }

    const endpoint = authMode === "setup" ? "/api/owner/auth/setup" : "/api/owner/auth/login";
    try {
      const res = await fetch(endpoint, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ passcode: pass }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        throw new Error(data.error || "Authentication failed.");
      }
      authToken = data.token || "";
      document.getElementById("owner-passcode-input").value = "";
      document.getElementById("owner-passcode-confirm").value = "";
      await loadSummary();
    } catch (err) {
      setError(err.message || "Authentication failed.");
    }
  });

  document.getElementById("owner-refresh-btn")?.addEventListener("click", () => {
    loadSummary().catch(() => {});
  });

  document.getElementById("owner-export-csv-btn")?.addEventListener("click", () => {
    exportLeadsCsv().catch(() => {});
  });

  document.getElementById("owner-logout-btn")?.addEventListener("click", async () => {
    if (authToken) {
      fetch("/api/owner/auth/logout", {
        method: "POST",
        headers: { Authorization: `Bearer ${authToken}` },
      }).catch(() => {});
    }
    authToken = "";
    showAuthGate();
    await initAuthGate();
  });
}

const OUTREACH_STORAGE_KEY = "lg_owner_outreach_sent_v1";

const AFFILIATE_OUTREACH_CAMPAIGNS = [
  {
    id: "ndax",
    partner: "1. NDAX Canada",
    category: "Canadian CAD Exchange · Interac e-Transfer",
    to: "support@ndax.io",
    portalUrl: "https://ndax.io/affiliate-program",
    subject: "Canadian App Integration + Affiliate Partnership — LG Digital (Android & Web)",
    body: `Hi NDAX Partnerships Team,

I'm Lyle Gough, founder of LG Digital (https://lg-digital.ca) — a Canadian-built, 100% non-custodial Android trading desk and companion web app for everyday crypto traders and home miners.

We have already integrated NDAX Canada directly inside LG Digital:
- Dedicated NDAX Canada market quotes and live CAD/USD pricing
- Direct NDAX account onboarding inside our 5-Step Beginner's Start-Here Guide (Interac e-Transfer CAD flow) and Exchange Configuration screen
- Trade-only API setup with Withdrawals OFF, encrypted locally on-device using Android Keystore AES-256-GCM (we never hold keys or funds)
- Built-in Paper Mode practice, Exit-Only Drawdown protection, and 1-tap CSV export for Canadian tax reporting

We are finalizing our Google Play release and would love to:
1. Join the NDAX Affiliate Program so we can route Canadian signups from our app and lg-digital.ca through an approved referral link, and
2. Explore listing LG Digital as a compatible non-custodial trading tool for NDAX users.

Partner overview & compliance summary: https://lg-digital.ca/partners

Happy to share a test APK or jump on a quick 10-minute call. What is the best next step on your end?

Best regards,
Lyle Gough
Founder, LG Digital
lyle.gough@lg-digital.ca | https://lg-digital.ca/partners`,
  },
  {
    id: "kraken",
    partner: "2. Kraken Pro",
    category: "Flagship Exchange · Affiliate & API Broker",
    to: "partnerships@kraken.com",
    portalUrl: "https://www.kraken.com/features/affiliate-program",
    subject: "Kraken Pro Integration & Affiliate / Broker Inquiry — LG Digital (Android & Web)",
    body: `Hi Kraken Partnerships Team,

I'm Lyle Gough, founder of LG Digital (https://lg-digital.ca), a Canadian-built, non-custodial crypto trading and risk-management desk for Android and web.

Kraken Pro is our flagship exchange integration inside LG Digital, including:
- Live Kraken spot market feeds, multi-timeframe strategy backtesting, and Paper Mode practice
- Optional exchange-native resting stop-loss orders and live pre-trade spread guards
- Guided trade-only API key onboarding (Withdrawals OFF) with on-device QR scanning and Android Keystore AES-256-GCM local encryption
- Ready-to-enable Kraken partner attribution (userref / referral links) across our Android Beginner's Guide, Exchange Vault, and website

We keep strict FTC/Competition Bureau partner disclosures visible on every screen, make zero guaranteed-profit claims, and never bid on Kraken brand keywords.

We would love to join the Kraken Affiliate Program (and explore API Broker attribution as volume grows) ahead of our Google Play public launch.

Partner & security overview: https://lg-digital.ca/partners

Could you point me to the right application link or team member to review our integration?

Best regards,
Lyle Gough
Founder, LG Digital
lyle.gough@lg-digital.ca | https://lg-digital.ca/partners`,
  },
  {
    id: "nicehash",
    partner: "3. NiceHash BD & Marketing",
    category: "Mining Marketplace · Hashrate Lab",
    to: "info@nicehash.com",
    cc: "marketing@nicehash.com",
    portalUrl: "https://www.nicehash.com/mining-affiliate/apply",
    subject: "Product Feedback + Partnership Inquiry — LG Digital NiceHash Toolkit & Hashrate Lab",
    body: `Hi NiceHash Business Development & Partnerships Team,

I'm Lyle Gough, founder of LG Digital (https://lg-digital.ca) — a Canadian non-custodial Android trading and mining-tools desk (com.aistudio.lgdigital.kxrmqp).

We built a dedicated NiceHash Toolkit inside LG Digital alongside a public web companion (https://lg-digital.ca/hashrate-lab) that helps miners and hashrate buyers:
- Scan NiceHash public marketplace APIs to compare live algorithm payouts and buyer edges
- Run educational Hashrate Buyer Lab & order-book simulations (fees, variance, and break-even math)
- Use a built-in NiceHash Web Portal with Desktop/Mobile toggle, live link diagnostics, and guided setup help (QuickMiner, Stratum Generator, 4-hour BTC payout guides)
- Deep-link straight to NiceHash.com to open accounts or place orders (we never perform on-device mining, never hold funds, and never call private withdrawal or order APIs)

I'd love to connect on two things:
1. Quick product feedback on our NiceHash framing and brand compliance, and
2. Affiliate/referral tracking or third-party tool listing options for miners and buyers we send to NiceHash.

Live web preview: https://lg-digital.ca/hashrate-lab
Partner overview: https://lg-digital.ca/partners

Happy to send screenshots or an Android test build. Who is the best person on your side to chat with?

Best regards,
Lyle Gough
Founder, LG Digital
lyle.gough@lg-digital.ca | https://lg-digital.ca/partners`,
  },
  {
    id: "koinly",
    partner: "4. Koinly Crypto Tax",
    category: "Fastest Approval · CRA & IRS Tax Affiliate",
    to: "partners@koinly.io",
    portalUrl: "https://koinly.io/affiliate/",
    subject: "Affiliate Partnership — LG Digital 1-Tap CSV Tax Ledger (Canada / US Android App)",
    body: `Hi Koinly Partnerships Team,

I'm Lyle Gough, founder of LG Digital (https://lg-digital.ca), a Canadian-built non-custodial Android trading desk and ASIC mining tracker serving Canada and North America.

Inside our Vault tab, every trader and miner can export a clean 1-tap CSV trade and P&L ledger (zero storage permissions required). Right beside our CSV Export button—and on our web workflow guide at https://lg-digital.ca/how-it-works—we feature Koinly as a recommended CRA & IRS tax reporting workflow.

We'd love to activate an official Koinly affiliate link (and, if available, a community promo code like LGDIGITAL) across:
- Our Android Vault CSV Export screen
- lg-digital.ca and lg-digital.ca/links
- Our upcoming short-form video tutorials on crypto trade tracking and tax prep

Partner overview: https://lg-digital.ca/partners

I'll also submit through your affiliate portal—please let me know if you need any extra details or screenshots to approve our account!

Best regards,
Lyle Gough
Founder, LG Digital
lyle.gough@lg-digital.ca | https://lg-digital.ca/partners`,
  },
  {
    id: "ledger_coinkite",
    partner: "5. Ledger / Coinkite Coldcard",
    category: "Hardware Cold Storage · Security Stack",
    to: "support@coinkite.com",
    portalUrl: "https://affiliate.ledger.com/",
    subject: "Self-Custody Affiliate & Co-Marketing — LG Digital Cold-Wallet Vault",
    body: `Hi Partnerships Team,

I'm Lyle Gough, founder of LG Digital (https://lg-digital.ca) — a Canadian non-custodial Android crypto portfolio desk and Watch-Only Cold Wallet tracker.

Security and self-custody are core to our app: users trade strictly with Withdrawals-OFF exchange API keys, monitor long-term holdings via watch-only cold wallet addresses in our Vault tab, and follow our 7-Point Paper-to-Live Security Checklist recommending hardware cold storage for profits.

We already have a dedicated Hardware Cold-Storage placement wired inside our Android Vault and at https://lg-digital.ca/partners, and we'd love to partner with you via:
- An approved affiliate link for our Android app, website, and short-form security guides, and
- Optional community discount code (e.g., LGDIGITAL) or co-branded self-custody setup guide.

Partner & placement overview: https://lg-digital.ca/partners

Let me know the best way to get approved and set up!

Best regards,
Lyle Gough
Founder, LG Digital
lyle.gough@lg-digital.ca | https://lg-digital.ca/partners`,
  },
  {
    id: "viabtc",
    partner: "6. ViaBTC Mining Pool",
    category: "10%–20% Recurring Pool Fee Rebate",
    to: "support@viabtc.com",
    portalUrl: "https://www.viabtc.com/ambassador",
    subject: "ViaBTC Ambassador & Pool Integration Inquiry — LG Digital (Android & Web)",
    body: `Hi ViaBTC Ambassador & Partnerships Team,

I'm Lyle Gough, founder of LG Digital (https://lg-digital.ca), a Canadian non-custodial Android crypto trading desk and ASIC mining hub (https://lg-digital.ca/hashrate-lab).

We already feature ViaBTC prominently inside both our Android app and Hashrate Lab web companion—including live ViaBTC vs NiceHash net profit comparisons, LTC+DOGE merged mining calculators, and 1-tap Stratum endpoint copy guides.

We would love to join the ViaBTC Ambassador / Partner program to route miner signups from LG Digital through an approved referral link.

Live web hub: https://lg-digital.ca/hashrate-lab
Partner sheet: https://lg-digital.ca/partners

Who is the best contact on your ambassador team to get our account activated?

Best regards,
Lyle Gough
Founder, LG Digital
lyle.gough@lg-digital.ca | https://lg-digital.ca/partners`,
  },
  {
    id: "dcentral",
    partner: "7. D-Central Technologies (Canada)",
    category: "Canadian ASIC Vendor, Bitaxe & Repairs",
    to: "info@d-central.tech",
    portalUrl: "https://d-central.tech/",
    subject: "Canadian Mining Partner & ASIC Store Collaboration — LG Digital",
    body: `Hi D-Central Team,

I'm Lyle Gough, founder of LG Digital (https://lg-digital.ca) — a Canadian-built non-custodial Android trading desk, live CAD/USD kWh ASIC profitability calculator, and ASIC hardware storefront.

We'd love to partner with D-Central Technologies for Canadian home miners and ASIC buyers via:
- An approved affiliate/referral link inside our Android Miner Hub and https://lg-digital.ca/hashrate-lab
- A custom LGDIGITAL promo code or wholesale/reseller collaboration for Canadian hardware orders, Bitaxe units, and repairs
- Cross-promotion in our 1-on-1 ASIC Rig & Pool Blueprint onboarding sessions

Full platform & placement overview: https://lg-digital.ca/partners

Who is the best person on your partnerships team to connect with?

Best regards,
Lyle Gough
Founder, LG Digital
lyle.gough@lg-digital.ca | https://lg-digital.ca/partners`,
  },
];

const OUTREACH_SENDER_STORAGE_KEY = "lg_owner_outreach_sender_v1";
const DEFAULT_APP_EMAIL = "lyle.gough@lg-digital.ca";
const ZOHO_COMPOSE_URL = "https://mail.zohocloud.ca/zm/#compose";

function loadSenderEmail() {
  try {
    const saved = (localStorage.getItem(OUTREACH_SENDER_STORAGE_KEY) || "").trim();
    return saved || DEFAULT_APP_EMAIL;
  } catch {
    return DEFAULT_APP_EMAIL;
  }
}

function saveSenderEmail(email) {
  try {
    localStorage.setItem(OUTREACH_SENDER_STORAGE_KEY, email.trim() || DEFAULT_APP_EMAIL);
  } catch {
    // Ignore storage limits
  }
}

function getActiveSenderEmail() {
  const input = document.getElementById("outreach-sender-email");
  const val = input ? input.value.trim() : "";
  return val || loadSenderEmail();
}

function formatBodyForSender(body, senderEmail) {
  return body.replaceAll(DEFAULT_APP_EMAIL, senderEmail || DEFAULT_APP_EMAIL);
}

function loadSentMap() {
  try {
    return JSON.parse(localStorage.getItem(OUTREACH_STORAGE_KEY) || "{}") || {};
  } catch {
    return {};
  }
}

function saveSentMap(map) {
  try {
    localStorage.setItem(OUTREACH_STORAGE_KEY, JSON.stringify(map));
  } catch {
    // Ignore storage limits
  }
}

function buildMailtoHref(item, senderEmail) {
  const params = [];
  if (item.cc) params.push(`cc=${encodeURIComponent(item.cc)}`);
  params.push(`subject=${encodeURIComponent(item.subject)}`);
  params.push(`body=${encodeURIComponent(formatBodyForSender(item.body, senderEmail))}`);
  return `mailto:${item.to}?${params.join("&")}`;
}

async function copyWithFeedback(button, text, originalLabel) {
  try {
    await navigator.clipboard.writeText(text);
    button.textContent = "Copied ✓";
    setTimeout(() => { button.textContent = originalLabel; }, 1800);
  } catch {
    button.textContent = "Select & Copy";
    setTimeout(() => { button.textContent = originalLabel; }, 1800);
  }
}

function renderOutreachLaunchpad() {
  const grid = document.getElementById("owner-outreach-grid");
  const progressPill = document.getElementById("outreach-progress-pill");
  const senderInput = document.getElementById("outreach-sender-email");
  if (!grid) return;

  if (senderInput && !senderInput.dataset.bound) {
    senderInput.value = loadSenderEmail();
    senderInput.dataset.bound = "1";
    senderInput.addEventListener("input", () => {
      saveSenderEmail(senderInput.value);
      renderOutreachLaunchpad();
    });
  }

  const senderEmail = getActiveSenderEmail();
  const sentMap = loadSentMap();
  const updateProgress = () => {
    const sentCount = AFFILIATE_OUTREACH_CAMPAIGNS.filter(c => sentMap[c.id]).length;
    if (progressPill) {
      progressPill.textContent = `${sentCount} / ${AFFILIATE_OUTREACH_CAMPAIGNS.length} SENT`;
    }
  };

  grid.replaceChildren();
  AFFILIATE_OUTREACH_CAMPAIGNS.forEach(item => {
    const card = el("div", "glossary-item");
    card.style.display = "flex";
    card.style.flexDirection = "column";
    card.style.gap = "10px";

    const topRow = el("div", "");
    topRow.style.display = "flex";
    topRow.style.justifyContent = "space-between";
    topRow.style.alignItems = "flex-start";
    topRow.style.gap = "8px";

    const headCopy = el("div", "");
    headCopy.append(
      el("strong", "", item.partner),
      el("p", "", `${item.category} · To: ${item.to}${item.cc ? ` (CC: ${item.cc})` : ""}`),
    );

    const checkLabel = el("label", "");
    checkLabel.style.display = "inline-flex";
    checkLabel.style.alignItems = "center";
    checkLabel.style.gap = "6px";
    checkLabel.style.cursor = "pointer";
    checkLabel.style.fontSize = "12px";
    checkLabel.style.whiteSpace = "nowrap";

    const checkbox = document.createElement("input");
    checkbox.type = "checkbox";
    checkbox.checked = Boolean(sentMap[item.id]);
    checkbox.addEventListener("change", () => {
      sentMap[item.id] = checkbox.checked;
      saveSentMap(sentMap);
      updateProgress();
    });
    checkLabel.append(checkbox, document.createTextNode("Sent"));
    topRow.append(headCopy, checkLabel);

    const subjectPreview = el("p", "", `Subject: ${item.subject}`);
    subjectPreview.style.fontSize = "12.5px";
    subjectPreview.style.opacity = "0.9";

    const copyRow = el("div", "legal-actions");
    copyRow.style.marginTop = "auto";

    const copyToBtn = el("button", "btn btn-teal btn-sm", item.cc ? "Copy To + CC" : "Copy To");
    copyToBtn.type = "button";
    copyToBtn.addEventListener("click", () => {
      const target = item.cc ? `${item.to}, ${item.cc}` : item.to;
      copyWithFeedback(copyToBtn, target, item.cc ? "Copy To + CC" : "Copy To");
    });

    const copySubjBtn = el("button", "btn btn-teal btn-sm", "Copy Subject");
    copySubjBtn.type = "button";
    copySubjBtn.addEventListener("click", () => {
      copyWithFeedback(copySubjBtn, item.subject, "Copy Subject");
    });

    const copyBodyBtn = el("button", "btn btn-gold btn-sm", "Copy Body");
    copyBodyBtn.type = "button";
    copyBodyBtn.addEventListener("click", () => {
      copyWithFeedback(copyBodyBtn, formatBodyForSender(item.body, senderEmail), "Copy Body");
    });

    copyRow.append(copyToBtn, copySubjBtn, copyBodyBtn);

    const launchRow = el("div", "legal-actions");

    const zohoBtn = el("a", "btn btn-outline btn-sm", "Open Zoho Mail ↗");
    zohoBtn.href = ZOHO_COMPOSE_URL;
    zohoBtn.target = "_blank";
    zohoBtn.rel = "noopener noreferrer";
    zohoBtn.addEventListener("click", () => {
      sentMap[item.id] = true;
      checkbox.checked = true;
      saveSentMap(sentMap);
      updateProgress();
    });

    const mailBtn = el("a", "btn btn-ghost btn-sm", "Mail App ↗");
    mailBtn.href = buildMailtoHref(item, senderEmail);
    mailBtn.addEventListener("click", () => {
      sentMap[item.id] = true;
      checkbox.checked = true;
      saveSentMap(sentMap);
      updateProgress();
    });

    const portalBtn = el("a", "btn btn-outline btn-sm", "Affiliate Portal ↗");
    portalBtn.href = item.portalUrl;
    portalBtn.target = "_blank";
    portalBtn.rel = "noopener noreferrer";

    launchRow.append(zohoBtn, mailBtn, portalBtn);
    card.append(topRow, subjectPreview, copyRow, launchRow);
    grid.appendChild(card);
  });

  updateProgress();
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", () => {
    renderOutreachLaunchpad();
    bindEvents();
    initAuthGate();
  });
} else {
  renderOutreachLaunchpad();
  bindEvents();
  initAuthGate();
}
