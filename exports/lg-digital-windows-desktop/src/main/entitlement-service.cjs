"use strict";

const LG_FIREBASE_PROJECT_ID = process.env.LG_FIREBASE_PROJECT_ID || "gen-lang-client-0651956804";
const LG_FIRESTORE_DATABASE_ID =
  process.env.LG_FIRESTORE_DATABASE_ID || "ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df";
const LG_FUNCTIONS_BASE_URL =
  process.env.LG_FUNCTIONS_BASE_URL || `https://us-central1-${LG_FIREBASE_PROJECT_ID}.cloudfunctions.net`;
const LG_WEBSITE_ORIGIN = process.env.LG_WEBSITE_ORIGIN || "https://lg-digital.ca";

const TIER_RANK = Object.freeze({ free: 0, pro: 1, elite: 2 });
const ALLOWED_STRIPE_HOSTS = new Set(["checkout.stripe.com", "billing.stripe.com"]);

function decodeFirestoreValue(field) {
  if (!field || typeof field !== "object") return null;
  if ("stringValue" in field) return field.stringValue;
  if ("booleanValue" in field) return Boolean(field.booleanValue);
  if ("integerValue" in field) return Number(field.integerValue);
  if ("doubleValue" in field) return Number(field.doubleValue);
  if ("timestampValue" in field) {
    const ms = Date.parse(field.timestampValue);
    return Number.isFinite(ms) ? ms : 0;
  }
  return null;
}

function decodeFirestoreDocument(payload) {
  if (!payload || !payload.fields || typeof payload.fields !== "object") return null;
  const out = {};
  for (const [key, val] of Object.entries(payload.fields)) {
    out[key] = decodeFirestoreValue(val);
  }
  return out;
}

function assertSafeStripeUrl(rawUrl) {
  const parsed = new URL(String(rawUrl || ""));
  if (parsed.protocol !== "https:" || !ALLOWED_STRIPE_HOSTS.has(parsed.hostname)) {
    throw new Error("Blocked non-Stripe redirect URL returned by billing endpoint.");
  }
  return parsed.toString();
}

function failClosedEntitlement(reason = "unverified") {
  return {
    tier: "free",
    active: false,
    source: null,
    expiresAtMs: 0,
    cancelAtPeriodEnd: false,
    verifiedServerSide: false,
    reason,
    checkedAt: new Date().toISOString(),
  };
}

/**
 * Verifies Stripe & complimentary memberships strictly server-side against
 * the named LG Digital Firestore database (`stripeMemberships/{uid}` and
 * `complimentaryMemberships/{uid}`) using the user's verified Firebase ID token.
 * Always fails closed to `free` on any missing/expired/unverified state.
 */
async function verifyMembershipServerSide({
  uid,
  emailVerified,
  idToken,
  nowMs = Date.now(),
  fetchImpl = globalThis.fetch,
  projectId = LG_FIREBASE_PROJECT_ID,
  databaseId = LG_FIRESTORE_DATABASE_ID,
}) {
  if (!uid || typeof uid !== "string" || emailVerified !== true || !idToken || typeof idToken !== "string") {
    return failClosedEntitlement("Sign in with a verified LG Digital account to verify Stripe membership.");
  }
  if (typeof fetchImpl !== "function") {
    return failClosedEntitlement("Network fetch unavailable for server-side verification.");
  }

  const baseDocUrl = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/${encodeURIComponent(databaseId)}/documents`;
  const headers = {
    Authorization: `Bearer ${idToken}`,
    Accept: "application/json",
  };

  const candidates = [];

  // 1. Server-written Stripe membership document (`mining-functions/stripe-entitlements.mjs`)
  try {
    const res = await fetchImpl(`${baseDocUrl}/stripeMemberships/${encodeURIComponent(uid)}`, { headers });
    if (res.ok) {
      const doc = decodeFirestoreDocument(await res.json());
      if (
        doc &&
        doc.uid === uid &&
        (doc.tier === "pro" || doc.tier === "elite") &&
        (doc.status === "active" || doc.status === "trialing") &&
        typeof doc.currentPeriodEnd === "number" &&
        doc.currentPeriodEnd > nowMs
      ) {
        candidates.push({
          tier: doc.tier,
          active: true,
          source: "stripe",
          expiresAtMs: doc.currentPeriodEnd,
          cancelAtPeriodEnd: Boolean(doc.cancelAtPeriodEnd),
          verifiedServerSide: true,
          reason: "Verified via server-written Stripe Firestore entitlement.",
          checkedAt: new Date(nowMs).toISOString(),
        });
      }
    }
  } catch {
    // Fail closed below if no valid entitlement document is returned
  }

  // 2. Server-written complimentary owner/tester membership document
  try {
    const res = await fetchImpl(`${baseDocUrl}/complimentaryMemberships/${encodeURIComponent(uid)}`, { headers });
    if (res.ok) {
      const doc = decodeFirestoreDocument(await res.json());
      if (
        doc &&
        doc.uid === uid &&
        (doc.tier === "pro" || doc.tier === "elite") &&
        typeof doc.expiresAt === "number" &&
        doc.expiresAt > nowMs
      ) {
        candidates.push({
          tier: doc.tier,
          active: true,
          source: "complimentary",
          expiresAtMs: doc.expiresAt,
          cancelAtPeriodEnd: false,
          verifiedServerSide: true,
          reason: "Verified via server-written complimentary entitlement.",
          checkedAt: new Date(nowMs).toISOString(),
        });
      }
    }
  } catch {
    // Fail closed below
  }

  if (!candidates.length) {
    return failClosedEntitlement("No active Pro or Elite membership verified on server.");
  }

  candidates.sort((a, b) => TIER_RANK[b.tier] - TIER_RANK[a.tier] || b.expiresAtMs - a.expiresAtMs);
  return candidates[0];
}

async function requestStripeCheckoutUrl({
  idToken,
  tier,
  successUrl = `${LG_WEBSITE_ORIGIN}/?desktop_checkout=success`,
  cancelUrl = `${LG_WEBSITE_ORIGIN}/?desktop_checkout=canceled`,
  functionsBaseUrl = LG_FUNCTIONS_BASE_URL,
  fetchImpl = globalThis.fetch,
}) {
  if (!idToken) throw new Error("Verified Firebase ID token is required to start Stripe Checkout.");
  if (tier !== "pro" && tier !== "elite") throw new Error("Stripe tier must be 'pro' or 'elite'.");

  const res = await fetchImpl(`${functionsBaseUrl}/stripeCheckout`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${idToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ tier, successUrl, cancelUrl }),
  });
  const body = await res.json().catch(() => ({}));
  if (!res.ok || !body.url) {
    throw new Error(body.error || `Stripe checkout endpoint unavailable (HTTP ${res.status}).`);
  }
  return {
    url: assertSafeStripeUrl(body.url),
    sessionId: String(body.sessionId || ""),
    tier: body.tier || tier,
  };
}

async function requestStripePortalUrl({
  idToken,
  returnUrl = `${LG_WEBSITE_ORIGIN}/?desktop_portal=return`,
  functionsBaseUrl = LG_FUNCTIONS_BASE_URL,
  fetchImpl = globalThis.fetch,
}) {
  if (!idToken) throw new Error("Verified Firebase ID token is required to open Billing Portal.");

  const res = await fetchImpl(`${functionsBaseUrl}/stripePortal`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${idToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ returnUrl }),
  });
  const body = await res.json().catch(() => ({}));
  if (!res.ok || !body.url) {
    throw new Error(body.error || `Stripe billing portal unavailable (HTTP ${res.status}).`);
  }
  return {
    url: assertSafeStripeUrl(body.url),
  };
}

module.exports = {
  LG_FIREBASE_PROJECT_ID,
  LG_FIRESTORE_DATABASE_ID,
  LG_FUNCTIONS_BASE_URL,
  LG_WEBSITE_ORIGIN,
  verifyMembershipServerSide,
  requestStripeCheckoutUrl,
  requestStripePortalUrl,
  assertSafeStripeUrl,
  failClosedEntitlement,
};
