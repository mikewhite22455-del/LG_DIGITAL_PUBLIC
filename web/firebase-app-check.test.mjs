import assert from "node:assert/strict";
import {
  APP_CHECK_ALLOWED_HOSTS,
  hostAllowed,
  isAppCheckConfigured,
  getAppCheckStatus,
  __resetAppCheckStateForTests
} from "./firebase-app-check.js";
import { isWebAiConfigured, getWebAiStatus } from "./firebase-ai-chat.js";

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
assert.equal(getAppCheckStatus().sdk, "firebase-js-official");
assert.equal(isWebAiConfigured(), false);
assert.equal(getWebAiStatus().configured, false);

console.log("firebase-app-check.test.mjs OK");

import { test } from "node:test";
import { cacheDeadline } from "./firebase-app-check.js";

test("cache expires a minute before actual JWT expiry, including aged tokens", () => {
  const jwt = exp => "header." + Buffer.from(JSON.stringify({ exp })).toString("base64url") + ".sig";
  assert.equal(cacheDeadline(jwt(1234)), 1174000);
  assert.equal(cacheDeadline(jwt("malformed")), 0);
  assert.equal(cacheDeadline("opaque"), 0);
});
