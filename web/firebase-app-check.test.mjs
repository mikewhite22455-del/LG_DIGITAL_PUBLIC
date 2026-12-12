import assert from "node:assert/strict";
import {
  APP_CHECK_ALLOWED_HOSTS,
  hostAllowed,
  isAppCheckConfigured,
  getAppCheckStatus,
  appCheckHeaders,
  __resetAppCheckStateForTests
} from "./firebase-app-check.js";

assert.ok(APP_CHECK_ALLOWED_HOSTS.includes("lg-digital.ca"));
assert.ok(APP_CHECK_ALLOWED_HOSTS.includes("www.lg-digital.ca"));
assert.equal(hostAllowed("lg-digital.ca"), true);
assert.equal(hostAllowed("www.lg-digital.ca"), true);
assert.equal(hostAllowed("evil.example"), false);
assert.equal(hostAllowed("localhost"), true);

__resetAppCheckStateForTests();
assert.equal(isAppCheckConfigured(), false);
assert.equal(getAppCheckStatus().configured, false);
assert.equal(getAppCheckStatus().rateLimitedUntilMs, 0);

__resetAppCheckStateForTests();
const scripts = [];
globalThis.location = { hostname: "lg-digital.ca" };
globalThis.window = {
  __LG_FIREBASE_APPCHECK__: {
    apiKey: "test-key",
    appId: "1:108:web:abc",
    recaptchaSiteKey: "site-key"
  }
};
globalThis.document = {
  createElement() {
    return {
      async: false,
      src: "",
      onload: null,
      onerror: null,
      remove() {}
    };
  },
  head: {
    appendChild(script) {
      scripts.push(script);
      queueMicrotask(() => {
        globalThis.window.grecaptcha = {
          enterprise: {
            ready(cb) { cb(); },
            execute() { return Promise.resolve("raw-recaptcha"); }
          }
        };
        script.onload();
      });
    }
  }
};
globalThis.fetch = async () => ({
  ok: true,
  status: 200,
  json: async () => ({ token: "app-check-jwt", ttl: "3600s" })
});

const headers = await appCheckHeaders(false);
assert.equal(headers["X-Firebase-AppCheck"], "app-check-jwt");
assert.equal(scripts.length, 1);
assert.match(
  scripts[0].src,
  /^https:\/\/www\.google\.com\/recaptcha\/enterprise\.js\?render=site-key$/
);

console.log("firebase-app-check.test.mjs OK");
