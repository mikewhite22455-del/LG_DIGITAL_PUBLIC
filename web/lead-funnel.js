/**
 * LG Digital — Email Lead-Capture Funnel & Instant Paper-to-Live 7-Point Risk Checklist
 * Hydrates any [data-lead-funnel] container across lg-digital.ca and /links.
 */

const CHECKLIST_ITEMS = [
  {
    step: "01",
    title: "Run 7+ Days in Paper Mode First",
    detail: "Verify your position sizing, RSI entries, and daily volatility comfort on live quotes before connecting a single API key.",
  },
  {
    step: "02",
    title: "Create Trade-Only API Keys (Withdrawals OFF)",
    detail: "On Kraken, Coinbase, KuCoin, Bitstamp, Binance Spot, or Gemini, enable View + Spot Trade ONLY and leave Withdrawals / Transfers disabled.",
  },
  {
    step: "03",
    title: "Enforce Hardware AES-256 Vault + Biometric Lock",
    detail: "Store exchange keys inside LG Digital's AndroidKeyStore AES-256-GCM vault and enable fingerprint/face unlock on your device.",
  },
  {
    step: "04",
    title: "Set a Strict Per-Order Safety Cap ($25–$100 Starter)",
    detail: "Start with conservative order caps so a misclick or sudden volatility spike can never oversize a single spot fill.",
  },
  {
    step: "05",
    title: "Arm Exit-Only Drawdown Lock & Live Spread Guard",
    detail: "Let LG Digital block fresh buys automatically during sharp drawdowns or wide order-book spreads while keeping exits open.",
  },
  {
    step: "06",
    title: "Export Monthly CSV Ledgers for Clean Taxes",
    detail: "Use 1-tap CSV export in LG Digital Vault and import straight into Koinly, CoinTracker, or Awaken Tax for CRA/IRS reporting.",
  },
  {
    step: "07",
    title: "Sweep Long-Term Profits to Cold Storage",
    detail: "Keep only active trading collateral on exchanges — move long-term holdings to a Ledger or Trezor and track via Watch-Only Vault.",
  },
];

function buildChecklistTxt() {
  const lines = [
    "LG DIGITAL — PAPER-TO-LIVE 7-POINT CRYPTO RISK & API CHECKLIST",
    "Official Desk: https://lg-digital.ca | Links: https://lg-digital.ca/links",
    "Non-custodial software only — not financial, tax, or investment advice.",
    "=".repeat(68),
    "",
  ];
  CHECKLIST_ITEMS.forEach(item => {
    lines.push(`[ ] ${item.step}. ${item.title}`);
    lines.push(`    ${item.detail}`);
    lines.push("");
  });
  lines.push("=".repeat(68));
  lines.push("Need hands-on help? Book a 1-on-1 Setup Call ($49+) at https://lg-digital.ca/#concierge");
  lines.push("Lock in Lifetime Founder Access ($299 one-time) at https://lg-digital.ca/#memberships");
  return lines.join("\n");
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function readUtms() {
  if (typeof window.lgReadUtm === "function") {
    return window.lgReadUtm();
  }
  const params = new URLSearchParams(window.location.search);
  return {
    utmSource: (params.get("utm_source") || "").trim().slice(0, 48),
    utmMedium: (params.get("utm_medium") || "").trim().slice(0, 48),
    utmCampaign: (params.get("utm_campaign") || "").trim().slice(0, 64),
  };
}

function triggerChecklistDownload() {
  const text = buildChecklistTxt();
  const blob = new Blob([text], { type: "text/plain;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "LG-Digital-Paper-to-Live-Risk-Checklist.txt";
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
  if (typeof window.lgTrackEvent === "function") {
    window.lgTrackEvent({
      type: "checklist_download",
      category: "lead_magnet",
      target: "paper_to_live_checklist",
    });
  }
}

function renderChecklistUnlock(unlockBox, duplicate) {
  unlockBox.replaceChildren();
  unlockBox.hidden = false;

  const badge = el(
    "span",
    "lead-unlock-badge",
    duplicate ? "WELCOME BACK · CHECKLIST UNLOCKED" : "CHECKLIST UNLOCKED · READY TO DOWNLOAD"
  );
  const heading = el("h3", "", "LG Digital Paper-to-Live 7-Point Risk Checklist");
  const list = el("ol", "lead-checklist-ol");

  CHECKLIST_ITEMS.forEach(item => {
    const li = el("li", "lead-checklist-item");
    const stepPill = el("span", "lead-step-num", item.step);
    const body = el("div", "lead-step-body");
    body.append(el("strong", "", item.title), el("small", "", item.detail));
    li.append(stepPill, body);
    list.appendChild(li);
  });

  const actions = el("div", "lead-unlock-actions");
  const dlBtn = el("button", "btn btn-teal btn-sm", "Download Checklist (.txt)");
  dlBtn.type = "button";
  dlBtn.addEventListener("click", triggerChecklistDownload);

  const conciergeLink = el("a", "btn btn-gold btn-sm", "Book 1-on-1 Setup ($49) →");
  conciergeLink.href = "/#concierge";
  conciergeLink.setAttribute("data-track-cta", "post_lead_concierge");
  conciergeLink.setAttribute("data-track-cat", "lead_upsell");

  const founderLink = el("a", "btn btn-outline btn-sm", "$299 Lifetime Founder Pass");
  founderLink.href = "/#memberships";
  founderLink.setAttribute("data-track-cta", "post_lead_founder");
  founderLink.setAttribute("data-track-cat", "lead_upsell");

  actions.append(dlBtn, conciergeLink, founderLink);
  unlockBox.append(badge, heading, list, actions);
}

function mountFunnel(container) {
  const mode = container.getAttribute("data-lead-funnel") || "full";
  const compact = mode === "compact";
  container.replaceChildren();

  const card = el("div", compact ? "lead-funnel-card compact" : "lead-funnel-card");

  const copyCol = el("div", "lead-funnel-copy");
  copyCol.append(
    el("p", "eyebrow", "FREE OPERATOR PLAYBOOK · ZERO SPAM"),
    el(
      compact ? "h3" : "h2",
      "",
      compact
        ? "Get the Free Paper-to-Live Risk Checklist"
        : "Not ready to go live yet? Grab the Free Paper-to-Live Risk Checklist."
    ),
    el(
      "p",
      "lead-funnel-sub",
      "Enter your email to unlock our 7-point exchange API security, per-order cap, Exit-Only Drawdown, CSV tax, and cold-storage checklist — plus early access to Founder Pass drops and ASIC restocks."
    )
  );

  if (!compact) {
    const perks = el("ul", "lead-perks");
    [
      "Exact trade-only API scopes for Kraken, Coinbase, KuCoin, Bitstamp, Binance & Gemini",
      "Starter position-sizing & Exit-Only Drawdown safety thresholds",
      "Instant .txt download right on this page — unsubscribe anytime",
    ].forEach(txt => perks.appendChild(el("li", "", txt)));
    copyCol.appendChild(perks);
  }

  const formCol = el("div", "lead-funnel-form-wrap");
  const form = el("form", "lead-funnel-form");
  form.noValidate = true;

  const emailId = `lead-email-${Math.random().toString(36).slice(2, 7)}`;
  const focusId = `lead-focus-${Math.random().toString(36).slice(2, 7)}`;

  const emailLabel = el("label", "", "Your Email Address");
  emailLabel.htmlFor = emailId;
  const emailInput = el("input");
  emailInput.type = "email";
  emailInput.id = emailId;
  emailInput.name = "email";
  emailInput.required = true;
  emailInput.placeholder = "you@domain.com";
  emailInput.autocomplete = "email";

  // Hidden anti-bot honeypot field
  const honey = el("input", "lead-hp-field");
  honey.type = "text";
  honey.name = "companyWebsite";
  honey.tabIndex = -1;
  honey.autocomplete = "off";
  honey.setAttribute("aria-hidden", "true");

  const focusLabel = el("label", "", "Primary Interest");
  focusLabel.htmlFor = focusId;
  const focusSelect = el("select");
  focusSelect.id = focusId;
  focusSelect.name = "focus";
  [
    ["paper_trading", "Paper Trading & Risk Guards"],
    ["live_api", "6-Exchange Live API Automation"],
    ["asic_mining", "ASIC Miners, Pools & Hosting"],
    ["enterprise", "White-Label / Team Licensing"],
  ].forEach(([val, label]) => {
    const opt = el("option", "", label);
    opt.value = val;
    focusSelect.appendChild(opt);
  });

  const submitBtn = el("button", "btn btn-gold btn-block lead-submit-btn", "Unlock Free Checklist →");
  submitBtn.type = "submit";

  const statusMsg = el("p", "lead-status-msg");
  statusMsg.setAttribute("role", "status");
  statusMsg.setAttribute("aria-live", "polite");

  const privacyNote = el(
    "small",
    "lead-privacy-note",
    "We never sell your email or ask for exchange keys. Non-custodial educational checklist only."
  );

  form.append(emailLabel, emailInput, honey, focusLabel, focusSelect, submitBtn, statusMsg, privacyNote);
  formCol.appendChild(form);

  const unlockBox = el("div", "lead-unlock-box");
  unlockBox.hidden = true;

  form.addEventListener("submit", async event => {
    event.preventDefault();
    const email = emailInput.value.trim();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(email)) {
      statusMsg.className = "lead-status-msg is-error";
      statusMsg.textContent = "Please enter a valid email address to unlock the checklist.";
      emailInput.focus();
      return;
    }

    submitBtn.disabled = true;
    submitBtn.textContent = "Unlocking Checklist…";
    statusMsg.className = "lead-status-msg";
    statusMsg.textContent = "";

    const utm = readUtms();
    try {
      const res = await fetch("/api/leads", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          email,
          focus: focusSelect.value,
          source: compact ? "links_bio_funnel" : "homepage_checklist",
          page: window.location.pathname || "/",
          companyWebsite: honey.value,
          ...utm,
        }),
      });
      const contentType = res.headers.get("content-type") || "";
      const isJson = contentType.includes("application/json");
      const data = isJson ? await res.json().catch(() => ({})) : {};
      const isStaticHostMissingApi = res.status === 404 || res.status === 405 || (!res.ok && !isJson);
      if (!res.ok && !isStaticHostMissingApi) {
        throw new Error(data.error || "Could not unlock checklist right now.");
      }

      if (isStaticHostMissingApi) {
        try {
          localStorage.setItem("lg_digital_checklist_email_v1", email);
        } catch {
          // Ignore private browsing storage limits
        }
      }

      form.hidden = true;
      renderChecklistUnlock(unlockBox, Boolean(data.duplicate));
    } catch (err) {
      statusMsg.className = "lead-status-msg is-error";
      statusMsg.textContent = err.message || "Network error. Please try again.";
      submitBtn.disabled = false;
      submitBtn.textContent = "Unlock Free Checklist →";
    }
  });

  const grid = el("div", "lead-funnel-grid");
  grid.append(copyCol, formCol);
  card.append(grid, unlockBox);
  container.appendChild(card);
}

function initLeadFunnels() {
  document.querySelectorAll("[data-lead-funnel]").forEach(mountFunnel);
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", initLeadFunnels);
} else {
  initLeadFunnels();
}
