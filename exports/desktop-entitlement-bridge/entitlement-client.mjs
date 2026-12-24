/* ============================================================================
 * LG Digital — Desktop & Web Entitlement Client Helper (Drop-in ESM)
 * Connects Electron / Tauri / Web apps to your Firebase Auth + Firestore
 * named database and Stripe Checkout / Billing Portal Cloud Functions.
 * ============================================================================ */

export const LG_FIREBASE_PROJECT_ID = "gen-lang-client-0651956804";
export const LG_FIRESTORE_DATABASE_ID = "ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df";
export const DEFAULT_FUNCTIONS_BASE = `https://us-central1-${LG_FIREBASE_PROJECT_ID}.cloudfunctions.net`;

const TIER_RANK = { free: 0, pro: 1, elite: 2 };

function toMillis(ts) {
  if (!ts) return 0;
  if (typeof ts.toMillis === "function") return ts.toMillis();
  if (ts instanceof Date) return ts.getTime();
  if (typeof ts.seconds === "number") return ts.seconds * 1000;
  return 0;
}

/**
 * Reads the signed-in, email-verified user's active entitlement from Firestore
 * (`stripeMemberships/{uid}` + `complimentaryMemberships/{uid}`).
 * Always fails closed to `free` on unverified accounts, expiry, or network errors.
 *
 * Pass `getDoc` and `doc` from `firebase/firestore` along with a `db` initialized for
 * `LG_FIRESTORE_DATABASE_ID` (NEVER the `(default)` database).
 */
export async function fetchVerifiedEntitlement({ db, doc, getDoc, user, nowMs = Date.now() }) {
  const empty = { tier: "free", active: false, source: null, expiresAtMs: 0, cancelAtPeriodEnd: false };
  if (!user?.uid || user.emailVerified !== true) return empty;

  const candidates = [];

  try {
    const stripeSnap = await getDoc(doc(db, "stripeMemberships", user.uid));
    if (stripeSnap.exists()) {
      const d = stripeSnap.data();
      const endMs = toMillis(d.currentPeriodEnd);
      if (
        d.uid === user.uid &&
        (d.tier === "pro" || d.tier === "elite") &&
        (d.status === "active" || d.status === "trialing") &&
        endMs > nowMs
      ) {
        candidates.push({
          tier: d.tier,
          active: true,
          source: "stripe",
          expiresAtMs: endMs,
          cancelAtPeriodEnd: Boolean(d.cancelAtPeriodEnd),
        });
      }
    }
  } catch {
    // Permission denied on expired/canceled/missing Stripe entitlement -> treat as inactive
  }

  try {
    const compSnap = await getDoc(doc(db, "complimentaryMemberships", user.uid));
    if (compSnap.exists()) {
      const d = compSnap.data();
      const expMs = toMillis(d.expiresAt);
      if (d.uid === user.uid && (d.tier === "pro" || d.tier === "elite") && expMs > nowMs) {
        candidates.push({
          tier: d.tier,
          active: true,
          source: "complimentary",
          expiresAtMs: expMs,
          cancelAtPeriodEnd: false,
        });
      }
    }
  } catch {
    // Permission denied on expired/missing complimentary grant -> treat as inactive
  }

  if (!candidates.length) return empty;
  candidates.sort((a, b) => TIER_RANK[b.tier] - TIER_RANK[a.tier] || b.expiresAtMs - a.expiresAtMs);
  return candidates[0];
}

/**
 * Calls the `stripeCheckout` Cloud Function with the user's fresh Firebase ID token
 * and returns `{ url, sessionId, tier }`. Open `url` in the system browser (`shell.openExternal`).
 */
export async function startStripeCheckout({
  user,
  tier,
  successUrl,
  cancelUrl,
  functionsBase = DEFAULT_FUNCTIONS_BASE,
  fetchImpl = fetch,
}) {
  if (!user || typeof user.getIdToken !== "function") {
    throw new Error("Sign in with a verified LG Digital account first.");
  }
  if (tier !== "pro" && tier !== "elite") {
    throw new Error("Tier must be 'pro' or 'elite'.");
  }
  const idToken = await user.getIdToken(true);
  const res = await fetchImpl(`${functionsBase}/stripeCheckout`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${idToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ tier, successUrl, cancelUrl }),
  });
  const payload = await res.json().catch(() => ({}));
  if (!res.ok || !payload.url) {
    throw new Error(payload.error || `Checkout failed (HTTP ${res.status})`);
  }
  return payload;
}

/**
 * Calls the `stripePortal` Cloud Function so a paying member can manage or cancel
 * their desktop/web subscription inside Stripe's hosted Billing Portal.
 */
export async function openStripePortal({
  user,
  returnUrl,
  functionsBase = DEFAULT_FUNCTIONS_BASE,
  fetchImpl = fetch,
}) {
  if (!user || typeof user.getIdToken !== "function") {
    throw new Error("Sign in with a verified LG Digital account first.");
  }
  const idToken = await user.getIdToken(true);
  const res = await fetchImpl(`${functionsBase}/stripePortal`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${idToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ returnUrl }),
  });
  const payload = await res.json().catch(() => ({}));
  if (!res.ok || !payload.url) {
    throw new Error(payload.error || `Billing portal failed (HTTP ${res.status})`);
  }
  return payload;
}
