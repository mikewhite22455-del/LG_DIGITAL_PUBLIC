/* ============================================================================
 * LG Digital — Stripe -> Firestore Web & Desktop Entitlement Bridge
 * Server-only Cloud Functions logic (Admin SDK is the sole Firestore writer).
 * Zero third-party Stripe SDK required: uses Node built-in crypto + fetch.
 * ============================================================================ */

import crypto from "node:crypto";

export const STRIPE_API_BASE = "https://api.stripe.com/v1";
export const ACTIVE_STRIPE_STATUSES = new Set(["active", "trialing"]);
export const KNOWN_STRIPE_STATUSES = new Set([
  "active",
  "trialing",
  "past_due",
  "canceled",
  "unpaid",
  "incomplete",
  "incomplete_expired",
  "paused",
]);
export const VALID_TIERS = new Set(["pro", "elite"]);
const SAFE_UID_RE = /^[A-Za-z0-9_-]{3,128}$/;
const SAFE_STRIPE_ID_RE = /^[A-Za-z0-9_]{6,128}$/;
const DEFAULT_TOLERANCE_SEC = 300;
const MAX_WEBHOOK_BYTES = 256 * 1024;
const MAX_JSON_BYTES = 16 * 1024;

export function parsePriceMap(env = process.env) {
  const pro = String(env.STRIPE_PRICE_PRO || "").trim();
  const elite = String(env.STRIPE_PRICE_ELITE || "").trim();
  const tierToPrice = new Map();
  const priceToTier = new Map();
  if (pro && !pro.includes("PLACEHOLDER")) {
    tierToPrice.set("pro", pro);
    priceToTier.set(pro, "pro");
  }
  if (elite && !elite.includes("PLACEHOLDER")) {
    tierToPrice.set("elite", elite);
    priceToTier.set(elite, "elite");
  }
  return { tierToPrice, priceToTier };
}

export function parseAllowedOrigins(raw) {
  const defaults = ["https://lg-digital.ca", "https://www.lg-digital.ca"];
  const items = String(raw || "")
    .split(",")
    .map(s => s.trim())
    .filter(Boolean);
  const valid = new Set();
  for (const candidate of items.length ? items : defaults) {
    try {
      const u = new URL(candidate);
      if (u.protocol === "https:" || (u.protocol === "http:" && u.hostname === "127.0.0.1")) {
        valid.add(u.origin);
      }
    } catch {
      // Ignore malformed origins
    }
  }
  return valid;
}

export function validateReturnUrl(rawUrl, allowedOrigins, fallbackUrl) {
  if (!rawUrl) return fallbackUrl;
  if (typeof rawUrl !== "string" || rawUrl.length > 512) return null;
  try {
    const parsed = new URL(rawUrl);
    if (!allowedOrigins.has(parsed.origin)) return null;
    if (parsed.protocol !== "https:" && !(parsed.protocol === "http:" && parsed.hostname === "127.0.0.1")) {
      return null;
    }
    return parsed.toString();
  } catch {
    return null;
  }
}

export function applyCorsHeaders(req, res, allowedOrigins) {
  const origin = req.get?.("Origin") || req.headers?.origin || "";
  res.setHeader("Vary", "Origin");
  if (origin && allowedOrigins.has(origin)) {
    res.setHeader("Access-Control-Allow-Origin", origin);
    res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
    res.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
    res.setHeader("Access-Control-Max-Age", "600");
    return true;
  }
  return false;
}

/**
 * Verifies Stripe's `Stripe-Signature` header (`t=...,v1=...`) using constant-time HMAC-SHA256.
 */
export function verifyStripeSignature(
  rawBody,
  signatureHeader,
  webhookSecret,
  { nowSec = Math.floor(Date.now() / 1000), toleranceSec = DEFAULT_TOLERANCE_SEC } = {}
) {
  if (!webhookSecret || typeof webhookSecret !== "string" || webhookSecret.includes("PLACEHOLDER")) {
    return { ok: false, reason: "webhook_secret_unconfigured" };
  }
  if (!signatureHeader || typeof signatureHeader !== "string" || signatureHeader.length > 1024) {
    return { ok: false, reason: "missing_signature" };
  }
  const bodyBuf = Buffer.isBuffer(rawBody)
    ? rawBody
    : typeof rawBody === "string"
      ? Buffer.from(rawBody, "utf8")
      : null;
  if (!bodyBuf || bodyBuf.length === 0 || bodyBuf.length > MAX_WEBHOOK_BYTES) {
    return { ok: false, reason: "invalid_raw_body" };
  }

  let timestamp = null;
  const v1Sigs = [];
  for (const part of signatureHeader.split(",")) {
    const eq = part.indexOf("=");
    if (eq <= 0) continue;
    const key = part.slice(0, eq).trim();
    const val = part.slice(eq + 1).trim();
    if (key === "t" && /^\d{9,12}$/.test(val)) {
      timestamp = Number(val);
    } else if (key === "v1" && /^[0-9a-f]{64}$/i.test(val)) {
      v1Sigs.push(val.toLowerCase());
    }
  }
  if (timestamp === null || v1Sigs.length === 0) {
    return { ok: false, reason: "malformed_signature" };
  }
  if (Math.abs(nowSec - timestamp) > toleranceSec) {
    return { ok: false, reason: "timestamp_out_of_tolerance" };
  }

  const signedPayload = Buffer.concat([Buffer.from(`${timestamp}.`, "utf8"), bodyBuf]);
  const expectedHex = crypto.createHmac("sha256", webhookSecret).update(signedPayload).digest("hex");
  const expectedBuf = Buffer.from(expectedHex, "hex");

  const matched = v1Sigs.some(sig => {
    const cand = Buffer.from(sig, "hex");
    return cand.length === expectedBuf.length && crypto.timingSafeEqual(cand, expectedBuf);
  });

  return matched ? { ok: true, timestamp } : { ok: false, reason: "signature_mismatch" };
}

export function extractTierFromSubscription(subscription, priceToTier) {
  const items = subscription?.items?.data;
  if (Array.isArray(items)) {
    for (const item of items) {
      const priceId = item?.price?.id || item?.plan?.id;
      if (priceId && priceToTier.has(priceId)) {
        return priceToTier.get(priceId);
      }
    }
  }
  const metaTier = String(subscription?.metadata?.tier || "").toLowerCase();
  if (VALID_TIERS.has(metaTier)) return metaTier;
  return null;
}

export function mapStripeSubscriptionToEntitlement({ uid, subscription, priceToTier, eventCreated }) {
  if (!SAFE_UID_RE.test(String(uid || ""))) return null;
  const rawStatus = String(subscription?.status || "").toLowerCase();
  const status = KNOWN_STRIPE_STATUSES.has(rawStatus) ? rawStatus : "canceled";
  const tier = extractTierFromSubscription(subscription, priceToTier);
  const periodEndSec = Number(subscription?.current_period_end || 0);
  const currentPeriodEndMs = Number.isFinite(periodEndSec) && periodEndSec > 0 ? periodEndSec * 1000 : 0;

  return {
    uid,
    tier: tier || "pro",
    hasMappedTier: Boolean(tier),
    status,
    active: ACTIVE_STRIPE_STATUSES.has(status) && Boolean(tier) && currentPeriodEndMs > 0,
    currentPeriodEndMs,
    cancelAtPeriodEnd: Boolean(subscription?.cancel_at_period_end),
    customerId: SAFE_STRIPE_ID_RE.test(String(subscription?.customer || "")) ? String(subscription.customer) : "",
    subscriptionId: SAFE_STRIPE_ID_RE.test(String(subscription?.id || "")) ? String(subscription.id) : "",
    lastEventCreated: Number.isFinite(Number(eventCreated)) ? Number(eventCreated) : 0,
    source: "stripe",
  };
}

async function stripeRequest({ method = "POST", path, apiKey, formParams, fetchImpl = fetch }) {
  const headers = {
    Authorization: `Bearer ${apiKey}`,
    Accept: "application/json",
  };
  let body;
  if (method === "POST" && formParams) {
    headers["Content-Type"] = "application/x-www-form-urlencoded";
    body = new URLSearchParams(formParams).toString();
  }
  const response = await fetchImpl(`${STRIPE_API_BASE}${path}`, { method, headers, body });
  const text = await response.text();
  let json = null;
  try {
    json = JSON.parse(text);
  } catch {
    json = null;
  }
  if (!response.ok) {
    const err = new Error(json?.error?.message || `Stripe HTTP ${response.status}`);
    err.status = response.status;
    throw err;
  }
  return json;
}

function readBearerToken(req) {
  const header = req.get?.("Authorization") || req.headers?.authorization || "";
  if (typeof header !== "string") return "";
  const match = /^Bearer\s+([A-Za-z0-9._-]{20,4096})$/.exec(header.trim());
  return match ? match[1] : "";
}

/**
 * Creates the Stripe webhook HTTP handler.
 * Verifies Stripe HMAC-SHA256 signatures, enforces event idempotency + monotonic ordering,
 * and updates Firestore `stripeMemberships/{uid}` + server-only `stripeCustomers/{uid}`.
 */
export function createStripeWebhookHandler({
  webhookSecret,
  stripeSecretKey,
  priceToTier,
  store,
  fetchImpl = fetch,
  nowSec = () => Math.floor(Date.now() / 1000),
}) {
  return async (req, res) => {
    res.setHeader("Cache-Control", "no-store");
    if (req.method !== "POST") return res.status(405).end();

    const sigHeader = req.get?.("Stripe-Signature") || req.headers?.["stripe-signature"] || "";
    const rawBody = req.rawBody ?? (typeof req.body === "string" ? Buffer.from(req.body, "utf8") : null);
    const sigCheck = verifyStripeSignature(rawBody, sigHeader, webhookSecret, { nowSec: nowSec() });
    if (!sigCheck.ok) {
      const code = sigCheck.reason === "webhook_secret_unconfigured" ? 503 : 400;
      return res.status(code).json({ error: sigCheck.reason });
    }

    let event;
    try {
      event = JSON.parse(Buffer.isBuffer(rawBody) ? rawBody.toString("utf8") : String(rawBody));
    } catch {
      return res.status(400).json({ error: "invalid_json" });
    }

    const eventId = String(event?.id || "");
    const eventType = String(event?.type || "");
    const eventCreated = Number(event?.created || 0);
    const obj = event?.data?.object;
    if (!SAFE_STRIPE_ID_RE.test(eventId) || !eventType || !obj || typeof obj !== "object") {
      return res.status(400).json({ error: "invalid_event" });
    }

    try {
      if (eventType === "checkout.session.completed") {
        const uid = String(obj.client_reference_id || obj.metadata?.firebaseUid || "");
        const customerId = String(obj.customer || "");
        const subscriptionId = String(obj.subscription || "");
        if (!SAFE_UID_RE.test(uid)) {
          return res.status(200).json({ received: true, ignored: "missing_firebase_uid" });
        }

        let subscription = null;
        if (SAFE_STRIPE_ID_RE.test(subscriptionId) && stripeSecretKey && !stripeSecretKey.includes("PLACEHOLDER")) {
          subscription = await stripeRequest({
            method: "GET",
            path: `/subscriptions/${encodeURIComponent(subscriptionId)}`,
            apiKey: stripeSecretKey,
            fetchImpl,
          });
        }

        const entitlement = subscription
          ? mapStripeSubscriptionToEntitlement({ uid, subscription, priceToTier, eventCreated })
          : null;

        const outcome = await store.recordCheckoutAndEntitlement({
          eventId,
          eventCreated,
          uid,
          customerId: SAFE_STRIPE_ID_RE.test(customerId) ? customerId : "",
          subscriptionId: SAFE_STRIPE_ID_RE.test(subscriptionId) ? subscriptionId : "",
          entitlement,
        });
        return res.status(200).json({ received: true, outcome });
      }

      if (
        eventType === "customer.subscription.created" ||
        eventType === "customer.subscription.updated" ||
        eventType === "customer.subscription.deleted"
      ) {
        const customerId = String(obj.customer || "");
        let uid = String(obj.metadata?.firebaseUid || "");
        if (!SAFE_UID_RE.test(uid) && SAFE_STRIPE_ID_RE.test(customerId)) {
          uid = (await store.findUidByCustomerId(customerId)) || "";
        }
        if (!SAFE_UID_RE.test(uid)) {
          return res.status(200).json({ received: true, ignored: "unmapped_customer" });
        }

        const normalizedSub =
          eventType === "customer.subscription.deleted"
            ? { ...obj, status: "canceled" }
            : obj;
        const entitlement = mapStripeSubscriptionToEntitlement({
          uid,
          subscription: normalizedSub,
          priceToTier,
          eventCreated,
        });
        if (!entitlement) {
          return res.status(200).json({ received: true, ignored: "invalid_entitlement" });
        }
        const outcome = await store.applySubscriptionEntitlement({
          eventId,
          eventCreated,
          entitlement,
        });
        return res.status(200).json({ received: true, outcome });
      }

      if (eventType === "invoice.payment_failed") {
        const customerId = String(obj.customer || "");
        const subscriptionId = String(obj.subscription || "");
        const uid = SAFE_STRIPE_ID_RE.test(customerId)
          ? (await store.findUidByCustomerId(customerId)) || ""
          : "";
        if (!SAFE_UID_RE.test(uid)) {
          return res.status(200).json({ received: true, ignored: "unmapped_customer" });
        }
        const outcome = await store.markPastDue({
          eventId,
          eventCreated,
          uid,
          customerId,
          subscriptionId: SAFE_STRIPE_ID_RE.test(subscriptionId) ? subscriptionId : "",
        });
        return res.status(200).json({ received: true, outcome });
      }

      return res.status(200).json({ received: true, ignored: "unhandled_event_type" });
    } catch {
      return res.status(500).json({ error: "webhook_processing_failed" });
    }
  };
}

/**
 * Authenticated endpoint: creates a Stripe Checkout Session for a verified Firebase user.
 */
export function createStripeCheckoutHandler({
  stripeSecretKey,
  tierToPrice,
  allowedOrigins,
  verifyIdToken,
  getCustomerId,
  fetchImpl = fetch,
}) {
  return async (req, res) => {
    res.setHeader("Cache-Control", "no-store");
    applyCorsHeaders(req, res, allowedOrigins);
    if (req.method === "OPTIONS") return res.status(204).end();
    if (req.method !== "POST") return res.status(405).end();
    if (!stripeSecretKey || stripeSecretKey.includes("PLACEHOLDER")) {
      return res.status(503).json({ error: "stripe_unconfigured" });
    }
    if ((req.rawBody?.length ?? 0) > MAX_JSON_BYTES) return res.status(413).end();

    const idToken = readBearerToken(req);
    if (!idToken) return res.status(401).json({ error: "auth_required" });

    let decoded;
    try {
      decoded = await verifyIdToken(idToken);
    } catch {
      return res.status(401).json({ error: "invalid_token" });
    }
    if (!SAFE_UID_RE.test(String(decoded?.uid || "")) || decoded?.email_verified !== true) {
      return res.status(403).json({ error: "verified_email_required" });
    }

    const body = req.body;
    if (!body || typeof body !== "object" || Array.isArray(body)) {
      return res.status(400).json({ error: "invalid_body" });
    }
    const tier = String(body.tier || "").toLowerCase();
    if (!VALID_TIERS.has(tier) || !tierToPrice.has(tier)) {
      return res.status(400).json({ error: "invalid_tier" });
    }

    const defaultOrigin = [...allowedOrigins][0] || "https://lg-digital.ca";
    const successUrl = validateReturnUrl(
      body.successUrl,
      allowedOrigins,
      `${defaultOrigin}/memberships?checkout=success`
    );
    const cancelUrl = validateReturnUrl(
      body.cancelUrl,
      allowedOrigins,
      `${defaultOrigin}/memberships?checkout=canceled`
    );
    if (!successUrl || !cancelUrl) {
      return res.status(400).json({ error: "invalid_return_url" });
    }

    try {
      const existingCustomerId = await getCustomerId(decoded.uid);
      const params = {
        mode: "subscription",
        "line_items[0][price]": tierToPrice.get(tier),
        "line_items[0][quantity]": "1",
        success_url: successUrl,
        cancel_url: cancelUrl,
        client_reference_id: decoded.uid,
        "metadata[firebaseUid]": decoded.uid,
        "metadata[tier]": tier,
        "subscription_data[metadata][firebaseUid]": decoded.uid,
        "subscription_data[metadata][tier]": tier,
        allow_promotion_codes: "true",
      };
      if (SAFE_STRIPE_ID_RE.test(String(existingCustomerId || ""))) {
        params.customer = existingCustomerId;
      } else if (typeof decoded.email === "string" && decoded.email.length <= 254) {
        params.customer_email = decoded.email;
      }

      const session = await stripeRequest({
        method: "POST",
        path: "/checkout/sessions",
        apiKey: stripeSecretKey,
        formParams: params,
        fetchImpl,
      });

      return res.status(200).json({
        sessionId: session.id,
        url: session.url,
        tier,
      });
    } catch {
      return res.status(502).json({ error: "checkout_creation_failed" });
    }
  };
}

/**
 * Authenticated endpoint: creates a Stripe Billing Portal session for managing/canceling subscriptions.
 */
export function createStripePortalHandler({
  stripeSecretKey,
  allowedOrigins,
  verifyIdToken,
  getCustomerId,
  fetchImpl = fetch,
}) {
  return async (req, res) => {
    res.setHeader("Cache-Control", "no-store");
    applyCorsHeaders(req, res, allowedOrigins);
    if (req.method === "OPTIONS") return res.status(204).end();
    if (req.method !== "POST") return res.status(405).end();
    if (!stripeSecretKey || stripeSecretKey.includes("PLACEHOLDER")) {
      return res.status(503).json({ error: "stripe_unconfigured" });
    }

    const idToken = readBearerToken(req);
    if (!idToken) return res.status(401).json({ error: "auth_required" });

    let decoded;
    try {
      decoded = await verifyIdToken(idToken);
    } catch {
      return res.status(401).json({ error: "invalid_token" });
    }
    if (!SAFE_UID_RE.test(String(decoded?.uid || "")) || decoded?.email_verified !== true) {
      return res.status(403).json({ error: "verified_email_required" });
    }

    const defaultOrigin = [...allowedOrigins][0] || "https://lg-digital.ca";
    const returnUrl = validateReturnUrl(
      req.body?.returnUrl,
      allowedOrigins,
      `${defaultOrigin}/memberships`
    );
    if (!returnUrl) {
      return res.status(400).json({ error: "invalid_return_url" });
    }

    try {
      const customerId = await getCustomerId(decoded.uid);
      if (!SAFE_STRIPE_ID_RE.test(String(customerId || ""))) {
        return res.status(404).json({ error: "no_stripe_customer" });
      }
      const portal = await stripeRequest({
        method: "POST",
        path: "/billing_portal/sessions",
        apiKey: stripeSecretKey,
        formParams: {
          customer: customerId,
          return_url: returnUrl,
        },
        fetchImpl,
      });
      return res.status(200).json({ url: portal.url });
    } catch {
      return res.status(502).json({ error: "portal_creation_failed" });
    }
  };
}

/**
 * Firestore Admin SDK repository backing the Stripe entitlement bridge.
 * Writes ONLY minimal client-safe entitlement fields to `stripeMemberships/{uid}`,
 * keeping Stripe customer/subscription IDs and event audit logs in server-only collections.
 */
export function createFirestoreEntitlementStore(db, { FieldValue, Timestamp }) {
  const memberships = db.collection("stripeMemberships");
  const customers = db.collection("stripeCustomers");
  const events = db.collection("stripeEvents");

  return {
    async findUidByCustomerId(customerId) {
      if (!SAFE_STRIPE_ID_RE.test(String(customerId || ""))) return null;
      const snap = await customers.where("stripeCustomerId", "==", customerId).limit(1).get();
      if (snap.empty) return null;
      return snap.docs[0].id;
    },

    async getCustomerIdForUid(uid) {
      if (!SAFE_UID_RE.test(String(uid || ""))) return null;
      const doc = await customers.doc(uid).get();
      return doc.exists ? doc.get("stripeCustomerId") || null : null;
    },

    async recordCheckoutAndEntitlement({ eventId, eventCreated, uid, customerId, subscriptionId, entitlement }) {
      const eventRef = events.doc(eventId);
      const custRef = customers.doc(uid);
      const memRef = memberships.doc(uid);

      return db.runTransaction(async tx => {
        if ((await tx.get(eventRef)).exists) return "duplicate";
        const existingMem = await tx.get(memRef);
        const prevEventCreated = existingMem.exists ? Number(existingMem.get("lastEventCreated") || 0) : 0;

        tx.create(eventRef, {
          uid,
          eventCreated,
          processedAt: FieldValue.serverTimestamp(),
        });

        if (customerId) {
          tx.set(
            custRef,
            {
              uid,
              stripeCustomerId: customerId,
              ...(subscriptionId ? { stripeSubscriptionId: subscriptionId } : {}),
              updatedAt: FieldValue.serverTimestamp(),
            },
            { merge: true }
          );
        }

        if (entitlement && eventCreated >= prevEventCreated) {
          if (entitlement.active) {
            tx.set(memRef, {
              uid: entitlement.uid,
              tier: entitlement.tier,
              status: entitlement.status,
              currentPeriodEnd: Timestamp.fromMillis(entitlement.currentPeriodEndMs),
              cancelAtPeriodEnd: entitlement.cancelAtPeriodEnd,
              source: "stripe",
              lastEventCreated: eventCreated,
              updatedAt: FieldValue.serverTimestamp(),
            });
          } else if (existingMem.exists) {
            tx.set(
              memRef,
              {
                uid: entitlement.uid,
                tier: entitlement.tier,
                status: entitlement.status,
                currentPeriodEnd: Timestamp.fromMillis(entitlement.currentPeriodEndMs || Date.now()),
                cancelAtPeriodEnd: entitlement.cancelAtPeriodEnd,
                source: "stripe",
                lastEventCreated: eventCreated,
                updatedAt: FieldValue.serverTimestamp(),
              },
              { merge: true }
            );
          }
        }
        return "processed";
      });
    },

    async applySubscriptionEntitlement({ eventId, eventCreated, entitlement }) {
      const eventRef = events.doc(eventId);
      const custRef = customers.doc(entitlement.uid);
      const memRef = memberships.doc(entitlement.uid);

      return db.runTransaction(async tx => {
        if ((await tx.get(eventRef)).exists) return "duplicate";
        const existingMem = await tx.get(memRef);
        const prevEventCreated = existingMem.exists ? Number(existingMem.get("lastEventCreated") || 0) : 0;

        tx.create(eventRef, {
          uid: entitlement.uid,
          eventCreated,
          processedAt: FieldValue.serverTimestamp(),
        });

        if (eventCreated < prevEventCreated) return "stale_ignored";

        if (entitlement.customerId) {
          tx.set(
            custRef,
            {
              uid: entitlement.uid,
              stripeCustomerId: entitlement.customerId,
              ...(entitlement.subscriptionId ? { stripeSubscriptionId: entitlement.subscriptionId } : {}),
              updatedAt: FieldValue.serverTimestamp(),
            },
            { merge: true }
          );
        }

        if (entitlement.active) {
          tx.set(memRef, {
            uid: entitlement.uid,
            tier: entitlement.tier,
            status: entitlement.status,
            currentPeriodEnd: Timestamp.fromMillis(entitlement.currentPeriodEndMs),
            cancelAtPeriodEnd: entitlement.cancelAtPeriodEnd,
            source: "stripe",
            lastEventCreated: eventCreated,
            updatedAt: FieldValue.serverTimestamp(),
          });
          return "granted";
        }

        // Revoked / canceled / unpaid / past_due: update status so Firestore rules immediately deny client read
        tx.set(
          memRef,
          {
            uid: entitlement.uid,
            tier: entitlement.tier,
            status: entitlement.status,
            currentPeriodEnd: Timestamp.fromMillis(entitlement.currentPeriodEndMs || Date.now()),
            cancelAtPeriodEnd: entitlement.cancelAtPeriodEnd,
            source: "stripe",
            lastEventCreated: eventCreated,
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
        return "revoked";
      });
    },

    async markPastDue({ eventId, eventCreated, uid, customerId, subscriptionId }) {
      const eventRef = events.doc(eventId);
      const memRef = memberships.doc(uid);

      return db.runTransaction(async tx => {
        if ((await tx.get(eventRef)).exists) return "duplicate";
        const existingMem = await tx.get(memRef);
        const prevEventCreated = existingMem.exists ? Number(existingMem.get("lastEventCreated") || 0) : 0;

        tx.create(eventRef, {
          uid,
          eventCreated,
          customerId,
          subscriptionId,
          processedAt: FieldValue.serverTimestamp(),
        });

        if (eventCreated < prevEventCreated) return "stale_ignored";
        if (existingMem.exists) {
          tx.update(memRef, {
            status: "past_due",
            lastEventCreated: eventCreated,
            updatedAt: FieldValue.serverTimestamp(),
          });
        }
        return "marked_past_due";
      });
    },
  };
}
