import test from "node:test";
import assert from "node:assert/strict";
import crypto from "node:crypto";
import {
  createStripeCheckoutHandler,
  createStripePortalHandler,
  createStripeWebhookHandler,
  parseAllowedOrigins,
  parsePriceMap,
  verifyStripeSignature,
} from "./stripe-entitlements.mjs";

const WEBHOOK_SECRET = "whsec_unit_test_secret_value_123456";
const STRIPE_KEY = "sk_test_unit_key_123456";
const NOW_SEC = 1_766_300_000;

function signBody(bodyStr, secret = WEBHOOK_SECRET, timestamp = NOW_SEC) {
  const sig = crypto
    .createHmac("sha256", secret)
    .update(`${timestamp}.${bodyStr}`)
    .digest("hex");
  return `t=${timestamp},v1=${sig}`;
}

function makeRes() {
  return {
    statusCode: 200,
    headers: {},
    body: null,
    setHeader(k, v) { this.headers[k.toLowerCase()] = v; },
    status(code) { this.statusCode = code; return this; },
    json(payload) { this.body = payload; return this; },
    end() { return this; },
  };
}

function makeReq({ method = "POST", headers = {}, body = null, rawBody = null } = {}) {
  const lower = Object.fromEntries(Object.entries(headers).map(([k, v]) => [k.toLowerCase(), v]));
  return {
    method,
    headers: lower,
    body,
    rawBody,
    get(name) { return lower[name.toLowerCase()]; },
  };
}

function makeMemoryStore() {
  const events = new Set();
  const customers = new Map();
  const memberships = new Map();
  return {
    events,
    customers,
    memberships,
    async findUidByCustomerId(customerId) {
      for (const [uid, cid] of customers.entries()) {
        if (cid === customerId) return uid;
      }
      return null;
    },
    async getCustomerIdForUid(uid) {
      return customers.get(uid) || null;
    },
    async recordCheckoutAndEntitlement({ eventId, eventCreated, uid, customerId, entitlement }) {
      if (events.has(eventId)) return "duplicate";
      events.add(eventId);
      if (customerId) customers.set(uid, customerId);
      const prev = memberships.get(uid);
      if (entitlement && (!prev || eventCreated >= prev.lastEventCreated)) {
        memberships.set(uid, { ...entitlement, lastEventCreated: eventCreated });
      }
      return "processed";
    },
    async applySubscriptionEntitlement({ eventId, eventCreated, entitlement }) {
      if (events.has(eventId)) return "duplicate";
      events.add(eventId);
      const prev = memberships.get(entitlement.uid);
      if (prev && eventCreated < prev.lastEventCreated) return "stale_ignored";
      if (entitlement.customerId) customers.set(entitlement.uid, entitlement.customerId);
      memberships.set(entitlement.uid, { ...entitlement, lastEventCreated: eventCreated });
      return entitlement.active ? "granted" : "revoked";
    },
    async markPastDue({ eventId, eventCreated, uid }) {
      if (events.has(eventId)) return "duplicate";
      events.add(eventId);
      const prev = memberships.get(uid);
      if (prev && eventCreated < prev.lastEventCreated) return "stale_ignored";
      if (prev) memberships.set(uid, { ...prev, status: "past_due", active: false, lastEventCreated: eventCreated });
      return "marked_past_due";
    },
  };
}

test("verifyStripeSignature accepts valid HMAC-SHA256 and rejects tampered or expired payloads", () => {
  const payload = JSON.stringify({ id: "evt_123456", type: "customer.subscription.updated" });
  const header = signBody(payload);

  assert.equal(verifyStripeSignature(payload, header, WEBHOOK_SECRET, { nowSec: NOW_SEC }).ok, true);
  assert.equal(
    verifyStripeSignature(payload + " ", header, WEBHOOK_SECRET, { nowSec: NOW_SEC }).reason,
    "signature_mismatch"
  );
  assert.equal(
    verifyStripeSignature(payload, header, WEBHOOK_SECRET, { nowSec: NOW_SEC + 600 }).reason,
    "timestamp_out_of_tolerance"
  );
  assert.equal(
    verifyStripeSignature(payload, "", WEBHOOK_SECRET, { nowSec: NOW_SEC }).reason,
    "missing_signature"
  );
});

test("stripeWebhook grants, deduplicates, ignores stale events, and revokes on cancellation", async () => {
  const store = makeMemoryStore();
  const { priceToTier } = parsePriceMap({
    STRIPE_PRICE_PRO: "price_pro_live",
    STRIPE_PRICE_ELITE: "price_elite_live",
  });
  const handler = createStripeWebhookHandler({
    webhookSecret: WEBHOOK_SECRET,
    stripeSecretKey: STRIPE_KEY,
    priceToTier,
    store,
    nowSec: () => NOW_SEC,
  });

  // 1. Grant Elite subscription
  const subActive = JSON.stringify({
    id: "evt_sub_active_001",
    type: "customer.subscription.updated",
    created: NOW_SEC,
    data: {
      object: {
        id: "sub_abc123",
        customer: "cus_abc123",
        status: "active",
        current_period_end: NOW_SEC + 86400 * 30,
        cancel_at_period_end: false,
        metadata: { firebaseUid: "user_alice_123" },
        items: { data: [{ price: { id: "price_elite_live" } }] },
      },
    },
  });
  const res1 = makeRes();
  await handler(
    makeReq({ rawBody: Buffer.from(subActive), headers: { "stripe-signature": signBody(subActive) } }),
    res1
  );
  assert.equal(res1.statusCode, 200);
  assert.equal(res1.body.outcome, "granted");
  assert.equal(store.memberships.get("user_alice_123").tier, "elite");
  assert.equal(store.memberships.get("user_alice_123").active, true);

  // 2. Duplicate replay is ignored idempotently
  const resDup = makeRes();
  await handler(
    makeReq({ rawBody: Buffer.from(subActive), headers: { "stripe-signature": signBody(subActive) } }),
    resDup
  );
  assert.equal(resDup.statusCode, 200);
  assert.equal(resDup.body.outcome, "duplicate");

  // 3. Cancellation revokes entitlement via customer lookup
  const subCanceled = JSON.stringify({
    id: "evt_sub_cancel_002",
    type: "customer.subscription.deleted",
    created: NOW_SEC + 60,
    data: {
      object: {
        id: "sub_abc123",
        customer: "cus_abc123",
        status: "canceled",
        current_period_end: NOW_SEC + 60,
        items: { data: [{ price: { id: "price_elite_live" } }] },
      },
    },
  });
  const res2 = makeRes();
  await handler(
    makeReq({ rawBody: Buffer.from(subCanceled), headers: { "stripe-signature": signBody(subCanceled) } }),
    res2
  );
  assert.equal(res2.statusCode, 200);
  assert.equal(res2.body.outcome, "revoked");
  assert.equal(store.memberships.get("user_alice_123").active, false);

  // 4. Stale older active event cannot re-grant after newer cancellation
  const staleActive = JSON.stringify({
    id: "evt_sub_stale_003",
    type: "customer.subscription.updated",
    created: NOW_SEC - 10,
    data: {
      object: {
        id: "sub_abc123",
        customer: "cus_abc123",
        status: "active",
        current_period_end: NOW_SEC + 86400 * 30,
        items: { data: [{ price: { id: "price_elite_live" } }] },
      },
    },
  });
  const res3 = makeRes();
  await handler(
    makeReq({ rawBody: Buffer.from(staleActive), headers: { "stripe-signature": signBody(staleActive) } }),
    res3
  );
  assert.equal(res3.statusCode, 200);
  assert.equal(res3.body.outcome, "stale_ignored");
  assert.equal(store.memberships.get("user_alice_123").active, false);
});

test("stripeCheckout enforces verified Firebase auth, strict tier allowlist, and return URL origin allowlist", async () => {
  const { tierToPrice } = parsePriceMap({
    STRIPE_PRICE_PRO: "price_pro_live",
    STRIPE_PRICE_ELITE: "price_elite_live",
  });
  let lastBody = "";
  const handler = createStripeCheckoutHandler({
    stripeSecretKey: STRIPE_KEY,
    tierToPrice,
    allowedOrigins: parseAllowedOrigins("https://lg-digital.ca"),
    verifyIdToken: async token => {
      if (token === "valid_verified_firebase_id_token_123456") {
        return { uid: "uid_alice_001", email: "alice@example.ca", email_verified: true };
      }
      if (token === "unverified_firebase_id_token_123456") {
        return { uid: "uid_bob_002", email: "bob@example.ca", email_verified: false };
      }
      throw new Error("bad token");
    },
    getCustomerId: async () => null,
    fetchImpl: async (_url, opts) => {
      lastBody = opts.body;
      return {
        ok: true,
        status: 200,
        async text() {
          return JSON.stringify({ id: "cs_test_123", url: "https://checkout.stripe.com/c/pay/cs_test_123" });
        },
      };
    },
  });

  // Missing token -> 401
  const rNoAuth = makeRes();
  await handler(makeReq({ body: { tier: "pro" } }), rNoAuth);
  assert.equal(rNoAuth.statusCode, 401);

  // Unverified email -> 403
  const rUnverified = makeRes();
  await handler(
    makeReq({
      headers: { authorization: "Bearer unverified_firebase_id_token_123456" },
      body: { tier: "pro" },
    }),
    rUnverified
  );
  assert.equal(rUnverified.statusCode, 403);

  // Open-redirect return URL -> 400
  const rEvilUrl = makeRes();
  await handler(
    makeReq({
      headers: { authorization: "Bearer valid_verified_firebase_id_token_123456" },
      body: { tier: "pro", successUrl: "https://evil.example/phish" },
    }),
    rEvilUrl
  );
  assert.equal(rEvilUrl.statusCode, 400);

  // Valid verified checkout -> 200 with server-mapped price and Firebase UID binding
  const rOk = makeRes();
  await handler(
    makeReq({
      headers: {
        authorization: "Bearer valid_verified_firebase_id_token_123456",
        origin: "https://lg-digital.ca",
      },
      body: { tier: "elite", successUrl: "https://lg-digital.ca/memberships?ok=1" },
    }),
    rOk
  );
  assert.equal(rOk.statusCode, 200);
  assert.equal(rOk.body.sessionId, "cs_test_123");
  assert.match(lastBody, /line_items%5B0%5D%5Bprice%5D=price_elite_live/);
  assert.match(lastBody, /client_reference_id=uid_alice_001/);
  assert.equal(rOk.headers["access-control-allow-origin"], "https://lg-digital.ca");
});

test("stripePortal looks up customer strictly from server store for verified Firebase UID", async () => {
  const handler = createStripePortalHandler({
    stripeSecretKey: STRIPE_KEY,
    allowedOrigins: parseAllowedOrigins("https://lg-digital.ca"),
    verifyIdToken: async () => ({ uid: "uid_alice_001", email_verified: true }),
    getCustomerId: async uid => (uid === "uid_alice_001" ? "cus_alice_999" : null),
    fetchImpl: async (_url, opts) => {
      assert.match(opts.body, /customer=cus_alice_999/);
      return {
        ok: true,
        status: 200,
        async text() {
          return JSON.stringify({ url: "https://billing.stripe.com/p/session/test_1" });
        },
      };
    },
  });

  const res = makeRes();
  await handler(
    makeReq({
      headers: { authorization: "Bearer valid_verified_firebase_id_token_123456" },
      body: { customer: "cus_attacker_override" },
    }),
    res
  );
  assert.equal(res.statusCode, 200);
  assert.equal(res.body.url, "https://billing.stripe.com/p/session/test_1");
});
