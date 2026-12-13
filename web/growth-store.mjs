import crypto from "node:crypto";
import { mkdir, readFile, writeFile } from "node:fs/promises";
import path from "node:path";

const EMAIL_RE = /^[a-z0-9._%+-]{1,64}@[a-z0-9.-]{1,190}\.[a-z]{2,24}$/i;
const ALLOWED_FOCUS = new Set([
  "paper_trading",
  "live_api",
  "asic_mining",
  "enterprise",
  "partnership",
  "general",
]);
const ALLOWED_EVENT_TYPES = new Set([
  "page_view",
  "affiliate_click",
  "cta_click",
  "lead_submit",
  "checklist_download",
  "checkout_open",
  "video_play",
  "referral_visit",
]);

function cleanSlug(value, maxLen = 64) {
  return String(value || "")
    .trim()
    .slice(0, maxLen)
    .replace(/[^a-zA-Z0-9._:/ -]/g, "")
    .replace(/\s+/g, " ");
}

function cleanShortText(value, maxLen = 80) {
  return String(value || "")
    .replace(/[\r\n\t\x00-\x1f\x7f]/g, " ")
    .trim()
    .slice(0, maxLen);
}

function isPlaceholderOrEmpty(value) {
  const s = String(value || "").trim();
  return !s || /placeholder/i.test(s);
}

function isPrivateOrBlockedHost(hostname) {
  const host = String(hostname || "").toLowerCase().replace(/^\[|\]$/g, "");
  if (!host) return true;
  if (
    host === "localhost" ||
    host.endsWith(".localhost") ||
    host.endsWith(".local") ||
    host === "0.0.0.0" ||
    host === "::1" ||
    host === "::"
  ) {
    return true;
  }
  if (/^127\./.test(host)) return true;
  if (/^10\./.test(host)) return true;
  if (/^192\.168\./.test(host)) return true;
  if (/^169\.254\./.test(host)) return true;
  if (/^172\.(1[6-9]|2\d|3[01])\./.test(host)) return true;
  if (/^(fc|fd|fe8|fe9|fea|feb)/i.test(host)) return true;
  return false;
}

export function validateSafeWebhookUrl(rawUrl) {
  if (isPlaceholderOrEmpty(rawUrl)) return "";
  try {
    const parsed = new URL(String(rawUrl).trim());
    if (parsed.protocol !== "https:") return "";
    if (isPrivateOrBlockedHost(parsed.hostname)) return "";
    return parsed.toString();
  } catch {
    return "";
  }
}

function safeCsvCell(value) {
  const raw = String(value ?? "");
  const neutralized = /^[=+\-@\t\r]/.test(raw) ? `'${raw}` : raw;
  return `"${neutralized.replace(/"/g, '""')}"`;
}

function todayKey(ts) {
  return new Date(ts).toISOString().slice(0, 10);
}

function createEmptyState() {
  return {
    ownerAuth: null,
    leads: [],
    analytics: {
      totalsByType: {},
      byTarget: {},
      byPage: {},
      byUtmSource: {},
      byUtmCampaign: {},
      byDay: {},
      recent: [],
    },
  };
}

function timingSafeStringEqual(a, b) {
  const bufA = Buffer.from(String(a || ""), "utf8");
  const bufB = Buffer.from(String(b || ""), "utf8");
  if (bufA.length !== bufB.length || bufA.length === 0) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function hashPasscode(passcode, saltHex) {
  const salt = saltHex || crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(passcode, salt, 64).toString("hex");
  return { salt, hash: derived };
}

export function createGrowthStore({
  dataFile = null,
  persist = true,
  env = process.env,
  fetchFn = fetch,
  now = Date.now,
} = {}) {
  let state = createEmptyState();
  let loaded = false;
  let saveQueue = Promise.resolve();
  const sessions = new Map(); // token -> { expiresAt }
  const rateWindows = new Map(); // bucketKey -> number[]

  const resolvedFile =
    persist && dataFile
      ? path.resolve(dataFile)
      : persist
        ? path.resolve(
            env.LG_DATA_DIR && !isPlaceholderOrEmpty(env.LG_DATA_DIR)
              ? env.LG_DATA_DIR
              : path.join(path.dirname(new URL(import.meta.url).pathname), ".data"),
            "growth-store.json"
          )
        : null;

  async function ensureLoaded() {
    if (loaded) return;
    loaded = true;
    if (!resolvedFile) return;
    try {
      const raw = await readFile(resolvedFile, "utf8");
      const parsed = JSON.parse(raw);
      if (parsed && typeof parsed === "object") {
        state = {
          ownerAuth: parsed.ownerAuth && parsed.ownerAuth.salt && parsed.ownerAuth.hash ? parsed.ownerAuth : null,
          leads: Array.isArray(parsed.leads) ? parsed.leads : [],
          analytics: {
            totalsByType: parsed.analytics?.totalsByType || {},
            byTarget: parsed.analytics?.byTarget || {},
            byPage: parsed.analytics?.byPage || {},
            byUtmSource: parsed.analytics?.byUtmSource || {},
            byUtmCampaign: parsed.analytics?.byUtmCampaign || {},
            byDay: parsed.analytics?.byDay || {},
            recent: Array.isArray(parsed.analytics?.recent) ? parsed.analytics.recent.slice(-50) : [],
          },
        };
      }
    } catch {
      // Fresh store on first run
    }
  }

  function scheduleSave() {
    if (!resolvedFile) return Promise.resolve();
    const snapshot = JSON.stringify(state, null, 2);
    saveQueue = saveQueue
      .then(async () => {
        await mkdir(path.dirname(resolvedFile), { recursive: true });
        await writeFile(resolvedFile, snapshot, { encoding: "utf8", mode: 0o600 });
      })
      .catch(err => {
        console.error("Growth store persist failed:", err.message);
      });
    return saveQueue;
  }

  function checkRateLimit(bucket, ip, limit, windowMs) {
    const key = `${bucket}:${String(ip || "unknown").slice(0, 64)}`;
    const t = now();
    const list = (rateWindows.get(key) || []).filter(ts => t - ts < windowMs);
    if (list.length >= limit) {
      rateWindows.set(key, list);
      return false;
    }
    list.push(t);
    rateWindows.set(key, list);
    return true;
  }

  function issueSessionToken() {
    const token = crypto.randomBytes(32).toString("hex");
    sessions.set(token, { expiresAt: now() + 8 * 60 * 60 * 1000 });
    return token;
  }

  function pruneSessions() {
    const t = now();
    for (const [token, meta] of sessions.entries()) {
      if (meta.expiresAt <= t) sessions.delete(token);
    }
  }

  function getEnvAdminKey() {
    const raw = String(env.OWNER_ADMIN_KEY || "").trim();
    return isPlaceholderOrEmpty(raw) ? "" : raw;
  }

  async function getAuthStatus() {
    await ensureLoaded();
    const envKey = getEnvAdminKey();
    if (envKey) {
      return { configured: true, mode: "env" };
    }
    if (state.ownerAuth?.hash) {
      return { configured: true, mode: "claimed" };
    }
    return { configured: false, mode: "setup" };
  }

  async function setupOwnerPasscode(passcode) {
    await ensureLoaded();
    if (getEnvAdminKey()) {
      const err = new Error("Owner passcode is managed by OWNER_ADMIN_KEY environment secret.");
      err.statusCode = 409;
      throw err;
    }
    if (state.ownerAuth?.hash) {
      const err = new Error("Owner passcode has already been claimed.");
      err.statusCode = 409;
      throw err;
    }
    const clean = String(passcode || "");
    if (clean.length < 10 || clean.length > 128) {
      const err = new Error("Passcode must be between 10 and 128 characters.");
      err.statusCode = 400;
      throw err;
    }
    state.ownerAuth = {
      ...hashPasscode(clean),
      claimedAt: new Date(now()).toISOString(),
    };
    await scheduleSave();
    return { token: issueSessionToken(), mode: "claimed" };
  }

  async function loginOwner(passcode, ip = "unknown") {
    await ensureLoaded();
    if (!checkRateLimit("owner_login", ip, 12, 15 * 60 * 1000)) {
      const err = new Error("Too many sign-in attempts. Please wait a few minutes.");
      err.statusCode = 429;
      throw err;
    }
    const candidate = String(passcode || "");
    const envKey = getEnvAdminKey();
    if (envKey) {
      if (!timingSafeStringEqual(candidate, envKey)) {
        const err = new Error("Invalid owner passcode.");
        err.statusCode = 401;
        throw err;
      }
      return { token: issueSessionToken(), mode: "env" };
    }
    if (!state.ownerAuth?.hash || !state.ownerAuth?.salt) {
      const err = new Error("Owner passcode has not been claimed yet.");
      err.statusCode = 409;
      throw err;
    }
    const computed = hashPasscode(candidate, state.ownerAuth.salt);
    if (!timingSafeStringEqual(computed.hash, state.ownerAuth.hash)) {
      const err = new Error("Invalid owner passcode.");
      err.statusCode = 401;
      throw err;
    }
    return { token: issueSessionToken(), mode: "claimed" };
  }

  async function verifyBearerHeader(authHeader) {
    await ensureLoaded();
    pruneSessions();
    const raw = String(authHeader || "");
    const match = /^Bearer\s+([A-Za-z0-9._~+/=-]{10,256})$/i.exec(raw.trim());
    if (!match) return false;
    const token = match[1];
    const envKey = getEnvAdminKey();
    if (envKey && timingSafeStringEqual(token, envKey)) {
      return true;
    }
    const session = sessions.get(token);
    if (session && session.expiresAt > now()) {
      return true;
    }
    return false;
  }

  function revokeBearerHeader(authHeader) {
    const raw = String(authHeader || "");
    const match = /^Bearer\s+([A-Za-z0-9._~+/=-]{10,256})$/i.exec(raw.trim());
    if (match) sessions.delete(match[1]);
  }

  function incrementCounter(mapObj, key, by = 1) {
    if (!key) return;
    mapObj[key] = (mapObj[key] || 0) + by;
  }

  async function recordEvent(payload, ip = "unknown") {
    await ensureLoaded();
    if (!checkRateLimit("analytics", ip, 120, 60 * 1000)) {
      const err = new Error("Analytics rate limit exceeded.");
      err.statusCode = 429;
      throw err;
    }
    const type = String(payload?.type || "").trim();
    if (!ALLOWED_EVENT_TYPES.has(type)) {
      const err = new Error("Unsupported analytics event type.");
      err.statusCode = 400;
      throw err;
    }
    const target = cleanSlug(payload?.target || payload?.label || "", 64).toLowerCase();
    const category = cleanSlug(payload?.category || "", 40).toLowerCase();
    const page = cleanSlug(payload?.page || "/", 64) || "/";
    const utmSource = cleanSlug(payload?.utmSource || "", 48).toLowerCase();
    const utmMedium = cleanSlug(payload?.utmMedium || "", 48).toLowerCase();
    const utmCampaign = cleanSlug(payload?.utmCampaign || "", 64).toLowerCase();
    const ts = now();
    const day = todayKey(ts);

    incrementCounter(state.analytics.totalsByType, type);
    if (target) {
      const key = category ? `${category}:${target}` : target;
      incrementCounter(state.analytics.byTarget, key);
    }
    if (type === "page_view") {
      incrementCounter(state.analytics.byPage, page);
    }
    if (utmSource) incrementCounter(state.analytics.byUtmSource, utmSource);
    if (utmCampaign) incrementCounter(state.analytics.byUtmCampaign, utmCampaign);

    if (!state.analytics.byDay[day]) {
      state.analytics.byDay[day] = { views: 0, clicks: 0, leads: 0 };
    }
    if (type === "page_view") state.analytics.byDay[day].views += 1;
    if (type === "affiliate_click" || type === "cta_click" || type === "checkout_open") {
      state.analytics.byDay[day].clicks += 1;
    }
    if (type === "lead_submit") state.analytics.byDay[day].leads += 1;

    // Trim daily buckets to most recent 45 days
    const dayKeys = Object.keys(state.analytics.byDay).sort();
    while (dayKeys.length > 45) {
      const oldest = dayKeys.shift();
      delete state.analytics.byDay[oldest];
    }

    state.analytics.recent.push({
      at: new Date(ts).toISOString(),
      type,
      target: target || page,
      category: category || type,
      page,
      utmSource: utmSource || "direct",
      utmCampaign: utmCampaign || "",
    });
    if (state.analytics.recent.length > 50) {
      state.analytics.recent = state.analytics.recent.slice(-50);
    }

    await scheduleSave();
    return { ok: true };
  }

  async function captureLead(payload, ip = "unknown") {
    await ensureLoaded();
    if (!checkRateLimit("lead", ip, 20, 15 * 60 * 1000)) {
      const err = new Error("Too many checklist requests from this network. Please try again shortly.");
      err.statusCode = 429;
      throw err;
    }
    // Simple honeypot check — silently succeed without storing bot spam
    if (payload?.companyWebsite && String(payload.companyWebsite).trim().length > 0) {
      return { ok: true, duplicate: false, webhookDelivered: false };
    }

    const email = String(payload?.email || "").trim().toLowerCase();
    if (!email || email.length > 160 || !EMAIL_RE.test(email)) {
      const err = new Error("Please enter a valid email address.");
      err.statusCode = 400;
      throw err;
    }

    const name = cleanShortText(payload?.name || "", 80);
    const rawFocus = String(payload?.focus || "paper_trading").trim().toLowerCase();
    const focus = ALLOWED_FOCUS.has(rawFocus) ? rawFocus : "general";
    const source = cleanSlug(payload?.source || "checklist_banner", 60) || "checklist_banner";
    const page = cleanSlug(payload?.page || "/", 64) || "/";
    const utmSource = cleanSlug(payload?.utmSource || "", 48).toLowerCase();
    const utmMedium = cleanSlug(payload?.utmMedium || "", 48).toLowerCase();
    const utmCampaign = cleanSlug(payload?.utmCampaign || "", 64).toLowerCase();
    const ts = now();
    const iso = new Date(ts).toISOString();

    let existing = state.leads.find(l => l.email === email);
    let duplicate = false;
    if (existing) {
      duplicate = true;
      existing.lastSeenAt = iso;
      existing.submissions = (existing.submissions || 1) + 1;
      if (name && !existing.name) existing.name = name;
      existing.focus = focus;
    } else {
      existing = {
        id: `ld_${crypto.randomBytes(6).toString("hex")}`,
        email,
        name,
        focus,
        source,
        page,
        utmSource: utmSource || "direct",
        utmMedium,
        utmCampaign,
        createdAt: iso,
        lastSeenAt: iso,
        submissions: 1,
      };
      state.leads.unshift(existing);
      if (state.leads.length > 5000) {
        state.leads = state.leads.slice(0, 5000);
      }
    }

    // Track lead_submit event internally as well
    const day = todayKey(ts);
    incrementCounter(state.analytics.totalsByType, "lead_submit");
    incrementCounter(state.analytics.byTarget, `lead:${focus}`);
    if (utmSource) incrementCounter(state.analytics.byUtmSource, utmSource);
    if (utmCampaign) incrementCounter(state.analytics.byUtmCampaign, utmCampaign);
    if (!state.analytics.byDay[day]) {
      state.analytics.byDay[day] = { views: 0, clicks: 0, leads: 0 };
    }
    state.analytics.byDay[day].leads += 1;

    await scheduleSave();

    // Optional server-side webhook forward (Zapier / Make / Beehiiv / ConvertKit / Slack)
    let webhookDelivered = false;
    const webhookUrl = validateSafeWebhookUrl(env.LEAD_WEBHOOK_URL);
    if (webhookUrl && !duplicate) {
      try {
        const res = await fetchFn(webhookUrl, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "User-Agent": "LGDigital-LeadFunnel/2.5.18",
          },
          body: JSON.stringify({
            event: "lg_digital_lead_captured",
            lead: {
              id: existing.id,
              email: existing.email,
              name: existing.name,
              focus: existing.focus,
              source: existing.source,
              page: existing.page,
              utmSource: existing.utmSource,
              utmMedium: existing.utmMedium,
              utmCampaign: existing.utmCampaign,
              createdAt: existing.createdAt,
            },
          }),
          signal: AbortSignal.timeout(5_000),
        });
        webhookDelivered = Boolean(res?.ok);
      } catch (err) {
        console.error("Lead webhook forward failed:", err.message);
      }
    }

    return {
      ok: true,
      duplicate,
      webhookDelivered,
      leadId: existing.id,
    };
  }

  async function getOwnerSummary() {
    await ensureLoaded();
    const totals = state.analytics.totalsByType || {};
    const pageViews = totals.page_view || 0;
    const affiliateClicks = totals.affiliate_click || 0;
    const ctaClicks = totals.cta_click || 0;
    const checklistDownloads = totals.checklist_download || 0;
    const checkoutOpens = totals.checkout_open || 0;
    const totalLeads = state.leads.length;
    const conversionRatePct = pageViews > 0 ? Math.round((totalLeads / pageViews) * 10_000) / 100 : 0;

    const toSortedList = obj =>
      Object.entries(obj || {})
        .map(([key, count]) => ({ key, count }))
        .sort((a, b) => b.count - a.count)
        .slice(0, 20);

    const days = Object.entries(state.analytics.byDay || {})
      .sort(([a], [b]) => a.localeCompare(b))
      .slice(-14)
      .map(([date, stats]) => ({ date, ...stats }));

    return {
      kpis: {
        totalLeads,
        pageViews,
        affiliateClicks,
        ctaClicks,
        checklistDownloads,
        checkoutOpens,
        conversionRatePct,
      },
      topTargets: toSortedList(state.analytics.byTarget),
      topPages: toSortedList(state.analytics.byPage),
      utmSources: toSortedList(state.analytics.byUtmSource),
      utmCampaigns: toSortedList(state.analytics.byUtmCampaign),
      dailyTrend: days,
      recentEvents: (state.analytics.recent || []).slice(-25).reverse(),
      leads: state.leads.slice(0, 200),
      webhookConfigured: Boolean(validateSafeWebhookUrl(env.LEAD_WEBHOOK_URL)),
    };
  }

  async function exportLeadsCsv() {
    await ensureLoaded();
    const headers = [
      "ID",
      "Email",
      "Name",
      "Focus",
      "Source",
      "Page",
      "UTM Source",
      "UTM Medium",
      "UTM Campaign",
      "Created At",
      "Submissions",
    ];
    const rows = state.leads.map(l =>
      [
        l.id,
        l.email,
        l.name,
        l.focus,
        l.source,
        l.page,
        l.utmSource,
        l.utmMedium,
        l.utmCampaign,
        l.createdAt,
        l.submissions,
      ]
        .map(safeCsvCell)
        .join(",")
    );
    return [headers.map(safeCsvCell).join(","), ...rows].join("\n");
  }

  return {
    getAuthStatus,
    setupOwnerPasscode,
    loginOwner,
    verifyBearerHeader,
    revokeBearerHeader,
    recordEvent,
    captureLead,
    getOwnerSummary,
    exportLeadsCsv,
  };
}
