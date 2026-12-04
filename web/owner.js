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
    setError("Could not reach the LG Digital server. Please reload.");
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

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", () => {
    bindEvents();
    initAuthGate();
  });
} else {
  bindEvents();
  initAuthGate();
}
