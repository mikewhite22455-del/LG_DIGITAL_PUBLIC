/**
 * LG Digital — Web Firebase App Check (reCAPTCHA Enterprise)
 *
 * Domains that must be allowlisted on the Web reCAPTCHA Enterprise key:
 *   - lg-digital.ca
 *   - www.lg-digital.ca
 *   - localhost (local desk only — never on the production key)
 *
 * Provide runtime config before calls:
 *   window.__LG_FIREBASE_APPCHECK__ = {
 *     apiKey, authDomain, projectId, appId, recaptchaSiteKey
 *   }
 *
 * Use a Web-type score-based reCAPTCHA Enterprise key (not the Android key).
 * enterprise.js is injected on the first mint — no page loads it up front.
 */
export const APP_CHECK_PROJECT_ID = "gen-lang-client-0651956804";
export const APP_CHECK_ALLOWED_HOSTS = Object.freeze([
  "lg-digital.ca",
  "www.lg-digital.ca",
  "localhost",
  "127.0.0.1"
]);

const RATE_LIMIT_COOLDOWN_MS = 120_000;
const TOKEN_SKEW_MS = 60_000;

const allowedHostSet = new Set(APP_CHECK_ALLOWED_HOSTS);

const state = {
  ready: false,
  token: null,
  expireAtMs: 0,
  error: null,
  inFlight: null,
  rateLimitedUntilMs: 0
};

let recaptchaScriptPromise = null;

function readConfig() {
  const cfg = (typeof window !== "undefined" && window.__LG_FIREBASE_APPCHECK__) || {};
  return {
    apiKey: String(cfg.apiKey || "").trim(),
    authDomain: String(cfg.authDomain || `${APP_CHECK_PROJECT_ID}.firebaseapp.com`).trim(),
    projectId: String(cfg.projectId || APP_CHECK_PROJECT_ID).trim(),
    appId: String(cfg.appId || "").trim(),
    recaptchaSiteKey: String(cfg.recaptchaSiteKey || cfg.siteKey || "").trim()
  };
}

export function hostAllowed(hostname = typeof location !== "undefined" ? location.hostname : "") {
  return allowedHostSet.has(String(hostname || "").toLowerCase());
}

export function isAppCheckConfigured() {
  const cfg = readConfig();
  return Boolean(cfg.apiKey && cfg.appId && cfg.recaptchaSiteKey && hostAllowed());
}

function isRateLimitMessage(message) {
  const text = String(message || "").toLowerCase();
  return (
    text.includes("too many attempts") ||
    text.includes("too many requests") ||
    text.includes("rate limit") ||
    text.includes("resource exhausted") ||
    text.includes("quota")
  );
}

async function exchangeRecaptchaToken(cfg, recaptchaToken) {
  const url =
    `https://firebaseappcheck.googleapis.com/v1/projects/${encodeURIComponent(cfg.projectId)}` +
    `/apps/${encodeURIComponent(cfg.appId)}:exchangeRecaptchaEnterpriseToken?key=${encodeURIComponent(cfg.apiKey)}`;
  const response = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ recaptchaEnterpriseToken: recaptchaToken })
  });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    const message = body.error?.message || `App Check exchange HTTP ${response.status}`;
    throw new Error(message);
  }
  const token = body.token || body.appCheckToken || null;
  let ttlSec = 3600;
  if (typeof body.ttl === "string" && body.ttl.endsWith("s")) {
    ttlSec = Number(body.ttl.slice(0, -1)) || 3600;
  } else if (typeof body.ttl === "number") {
    ttlSec = body.ttl;
  }
  if (!token) throw new Error("App Check exchange returned an empty token");
  return {
    token,
    expireAtMs: Date.now() + Math.max(60, ttlSec) * 1000 - TOKEN_SKEW_MS
  };
}

function recaptchaApiCanMint(api) {
  return Boolean(api?.enterprise?.execute || api?.execute || api?.enterprise?.ready || api?.ready);
}

function ensureRecaptchaEnterpriseScript(siteKey) {
  const readyApi = typeof window !== "undefined" ? window.grecaptcha : null;
  if (recaptchaApiCanMint(readyApi)) return Promise.resolve(readyApi);
  if (typeof document === "undefined") {
    return Promise.reject(new Error("reCAPTCHA Enterprise script not loaded"));
  }
  if (!recaptchaScriptPromise) {
    recaptchaScriptPromise = new Promise((resolve, reject) => {
      const script = document.createElement("script");
      script.src =
        "https://www.google.com/recaptcha/enterprise.js?render=" + encodeURIComponent(siteKey);
      script.async = true;
      script.onload = () => {
        const api = window.grecaptcha;
        if (recaptchaApiCanMint(api)) {
          resolve(api);
          return;
        }
        script.remove();
        recaptchaScriptPromise = null;
        reject(new Error("reCAPTCHA Enterprise script not loaded"));
      };
      script.onerror = () => {
        script.remove();
        recaptchaScriptPromise = null;
        reject(new Error("reCAPTCHA Enterprise script failed to load"));
      };
      (document.head || document.documentElement).appendChild(script);
    });
  }
  return recaptchaScriptPromise;
}

async function mintRecaptchaEnterpriseToken(siteKey) {
  const loaded = await ensureRecaptchaEnterpriseScript(siteKey);
  const grecaptcha = (typeof window !== "undefined" && window.grecaptcha) || loaded;
  await new Promise((resolve, reject) => {
    if (grecaptcha?.enterprise?.ready) {
      grecaptcha.enterprise.ready(resolve);
      return;
    }
    if (grecaptcha?.ready) {
      grecaptcha.ready(resolve);
      return;
    }
    reject(new Error("reCAPTCHA Enterprise script not loaded"));
  });

  const api = (typeof window !== "undefined" && window.grecaptcha) || grecaptcha;
  if (api?.enterprise?.execute) {
    return api.enterprise.execute(siteKey, { action: "lg_digital_web" });
  }
  if (api?.execute) {
    return api.execute(siteKey, { action: "lg_digital_web" });
  }
  throw new Error("reCAPTCHA execute() unavailable");
}

/**
 * Cache-first App Check token with single-flight + rate-limit cooldown.
 * Never stampede reCAPTCHA assessments on concurrent desk sync calls.
 */
export async function getAppCheckToken(forceRefresh = false) {
  const cfg = readConfig();
  if (!isAppCheckConfigured()) return null;

  const now = Date.now();
  if (state.rateLimitedUntilMs > now) {
    const waitSec = Math.ceil((state.rateLimitedUntilMs - now) / 1000);
    throw new Error(`App Check temporarily rate-limited. Retry in ${waitSec}s.`);
  }

  if (!forceRefresh && state.token && state.expireAtMs > now) {
    return state.token;
  }
  if (state.inFlight) return state.inFlight;

  state.inFlight = (async () => {
    try {
      const recaptchaToken = await mintRecaptchaEnterpriseToken(cfg.recaptchaSiteKey);
      const exchanged = await exchangeRecaptchaToken(cfg, recaptchaToken);
      state.token = exchanged.token;
      state.expireAtMs = exchanged.expireAtMs;
      state.error = null;
      state.ready = true;
      state.rateLimitedUntilMs = 0;
      return state.token;
    } catch (err) {
      const message = err && err.message ? err.message : String(err);
      state.error = message;
      state.ready = false;
      if (isRateLimitMessage(message)) {
        state.rateLimitedUntilMs = Date.now() + RATE_LIMIT_COOLDOWN_MS;
      }
      throw err;
    } finally {
      state.inFlight = null;
    }
  })();

  return state.inFlight;
}

/** Returns headers to merge into Firestore REST calls. Never throws. */
export async function appCheckHeaders(forceRefresh = false) {
  try {
    const token = await getAppCheckToken(Boolean(forceRefresh));
    if (!token) return {};
    return { "X-Firebase-AppCheck": token };
  } catch (_) {
    return {};
  }
}

export function getAppCheckStatus() {
  return {
    ready: state.ready,
    hasToken: Boolean(state.token),
    expireAtMs: state.expireAtMs,
    error: state.error,
    hostAllowed: hostAllowed(),
    configured: isAppCheckConfigured(),
    rateLimitedUntilMs: state.rateLimitedUntilMs
  };
}

/** Test helper — reset module state between unit tests. */
export function __resetAppCheckStateForTests() {
  state.ready = false;
  state.token = null;
  state.expireAtMs = 0;
  state.error = null;
  state.inFlight = null;
  state.rateLimitedUntilMs = 0;
  recaptchaScriptPromise = null;
}
