/**
 * LG Digital — Web Firebase App Check via the official Firebase JS SDK
 * (initializeAppCheck + ReCaptchaEnterpriseProvider).
 *
 * Domains that must be allowlisted on the Web reCAPTCHA Enterprise key:
 *   - lg-digital.ca
 *   - www.lg-digital.ca
 *   - localhost (local desk only — never on the production key)
 *
 * Provide runtime config before calls (public client config):
 *   window.__LG_FIREBASE_APPCHECK__ = {
 *     apiKey, authDomain, projectId, appId, recaptchaSiteKey, storageBucket, messagingSenderId
 *   }
 *
 * Use a Web-type score-based reCAPTCHA Enterprise key (not the Android key).
 */
export const APP_CHECK_PROJECT_ID = "gen-lang-client-0651956804";
export const APP_CHECK_ALLOWED_HOSTS = Object.freeze([
  "lg-digital.ca",
  "www.lg-digital.ca",
  "localhost",
  "127.0.0.1"
]);

const FIREBASE_JS_VERSION = "12.6.0";
const RATE_LIMIT_COOLDOWN_MS = 120_000;

const allowedHostSet = new Set(APP_CHECK_ALLOWED_HOSTS);

const state = {
  ready: false,
  token: null,
  expireAtMs: 0,
  error: null,
  inFlight: null,
  rateLimitedUntilMs: 0,
  appCheck: null,
  firebaseApp: null,
  sdkPromise: null
};

function readConfig() {
  const cfg = (typeof window !== "undefined" && window.__LG_FIREBASE_APPCHECK__) || {};
  return {
    apiKey: String(cfg.apiKey || "").trim(),
    authDomain: String(cfg.authDomain || `${APP_CHECK_PROJECT_ID}.firebaseapp.com`).trim(),
    projectId: String(cfg.projectId || APP_CHECK_PROJECT_ID).trim(),
    appId: String(cfg.appId || "").trim(),
    storageBucket: String(cfg.storageBucket || `${APP_CHECK_PROJECT_ID}.firebasestorage.app`).trim(),
    messagingSenderId: String(cfg.messagingSenderId || "1087142581413").trim(),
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
    /quota|throttl|resource_exhausted|\b429\b/.test(text)
  );
}

// The SDK may return an already-aged token. Decode expiry only for cache
// scheduling. Firebase still validates the signature and attestation.
export function cacheDeadline(token) {
  try {
    const payload = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    const { exp } = JSON.parse(atob(payload));
    return Number.isSafeInteger(exp) ? Math.max(0, exp * 1000 - 60000) : 0;
  } catch {
    return 0;
  }
}

async function loadOfficialSdk() {
  if (state.sdkPromise) return state.sdkPromise;
  state.sdkPromise = (async () => {
    const appMod = await import(
      `https://www.gstatic.com/firebasejs/${FIREBASE_JS_VERSION}/firebase-app.js`
    );
    const appCheckMod = await import(
      `https://www.gstatic.com/firebasejs/${FIREBASE_JS_VERSION}/firebase-app-check.js`
    );
    return { appMod, appCheckMod };
  })();
  return state.sdkPromise;
}

/**
 * Initializes the official Firebase App Check SDK once.
 * Returns the AppCheck instance, or null when config/host is incomplete.
 */
export async function ensureAppCheckInitialized() {
  if (state.appCheck) return state.appCheck;
  if (!isAppCheckConfigured()) return null;

  const cfg = readConfig();
  const { appMod, appCheckMod } = await loadOfficialSdk();
  if (state.appCheck) return state.appCheck;
  const { initializeApp, getApps } = appMod;
  const { initializeAppCheck, ReCaptchaEnterpriseProvider } = appCheckMod;

  const existing = typeof getApps === "function" ? getApps() : [];
  const firebaseApp = existing.find(app => app.options.appId === cfg.appId && app.options.projectId === cfg.projectId)
    ?? initializeApp({
        apiKey: cfg.apiKey,
        authDomain: cfg.authDomain,
        projectId: cfg.projectId,
        storageBucket: cfg.storageBucket,
        messagingSenderId: cfg.messagingSenderId,
        appId: cfg.appId
      }, "lg-web");

  state.firebaseApp = firebaseApp;
  state.appCheck = initializeAppCheck(firebaseApp, {
    provider: new ReCaptchaEnterpriseProvider(cfg.recaptchaSiteKey),
    isTokenAutoRefreshEnabled: true
  });
  return state.appCheck;
}

/** Expose the initialized Firebase app for Firebase AI / Firestore SDK callers. */
export function getFirebaseAppOrNull() {
  return state.firebaseApp;
}

/**
 * Cache-first App Check token via the official SDK getToken().
 * During rate-limit cooldown, never requests a new token — returns the last
 * good token when still fresh, otherwise throws a cooldown error.
 */
export async function getAppCheckToken(forceRefresh = false) {
  if (!isAppCheckConfigured()) return null;

  const now = Date.now();
  if (state.rateLimitedUntilMs > now) {
    if (!forceRefresh && state.token && state.expireAtMs > now) {
      return state.token;
    }
    const waitSec = Math.ceil((state.rateLimitedUntilMs - now) / 1000);
    throw new Error(`App Check temporarily rate-limited. Retry in ${waitSec}s.`);
  }

  if (!forceRefresh && state.token && state.expireAtMs > now) {
    return state.token;
  }
  if (state.inFlight) return state.inFlight;

  state.inFlight = (async () => {
    try {
      const appCheck = await ensureAppCheckInitialized();
      if (!appCheck) return null;
      const { appCheckMod } = await loadOfficialSdk();
      const { getToken } = appCheckMod;
      const result = await getToken(appCheck, Boolean(forceRefresh));
      const token = result?.token || null;
      if (!token) throw new Error("App Check SDK returned an empty token");
      // Official SDK refreshes near half-TTL; keep a local view for UI/status.
      state.token = token;
      state.expireAtMs = cacheDeadline(token);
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
        if (state.token && state.expireAtMs > Date.now()) {
          return state.token;
        }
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
    hasToken: Boolean(state.token && state.expireAtMs > Date.now()),
    expireAtMs: state.expireAtMs,
    error: state.error,
    hostAllowed: hostAllowed(),
    configured: isAppCheckConfigured(),
    rateLimitedUntilMs: state.rateLimitedUntilMs,
    sdk: "firebase-js-official"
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
  state.appCheck = null;
  state.firebaseApp = null;
  state.sdkPromise = null;
}
