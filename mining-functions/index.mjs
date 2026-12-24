import { onRequest } from "firebase-functions/v2/https";
import { getApps, initializeApp } from "firebase-admin/app";
import { getAppCheck } from "firebase-admin/app-check";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, Timestamp, getFirestore } from "firebase-admin/firestore";
import { createAiReportReceiver } from "./ai-reports.mjs";
import { createMiningRelay } from "./relay.mjs";
import {
  createFirestoreEntitlementStore,
  createStripeCheckoutHandler,
  createStripePortalHandler,
  createStripeWebhookHandler,
  parseAllowedOrigins,
  parsePriceMap,
} from "./stripe-entitlements.mjs";

const relay = createMiningRelay();
export const miningPublicFeeds = onRequest({
  region: "us-central1", invoker: "public", cors: false, timeoutSeconds: 10,
  minInstances: 0, maxInstances: 2, concurrency: 20, memory: "256MiB",
}, async (req, res) => {
  // Bare path only. Do not permit cache-busting or caller parameters.
  const output = await relay(req.method, req.originalUrl ?? req.url);
  for (const [key, value] of output.headers) res.setHeader(key, value);
  res.status(output.status).send(await output.text());
});

// Append-only moderation inbox. Existing client Firestore rules deny direct client access.
const adminApp = getApps()[0] ?? initializeApp();
const reportDb = getFirestore(adminApp, "ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df");
export const aiContentReports = onRequest({
  region: "us-central1", invoker: "public", cors: false, timeoutSeconds: 10,
  minInstances: 0, maxInstances: 2, concurrency: 10, memory: "256MiB",
}, createAiReportReceiver({
  verify: token => getAppCheck(adminApp).verifyToken(token),
  store: async ({ reportId, surface, excerpt }) => {
    const now = Date.now();
    const report = reportDb.collection("aiContentReports").doc(reportId);
    // Bound accepted guest reports even if a client repeatedly sends valid app attestation.
    const bucket = new Date(now).toISOString().slice(0, 13);
    const quota = reportDb.collection("aiContentReportQuotas").doc(bucket);
    return reportDb.runTransaction(async tx => {
      if ((await tx.get(report)).exists) return "duplicate";
      const count = (await tx.get(quota)).get("count") ?? 0;
      if (count >= 120) return "limited";
      tx.set(quota, { count: count + 1, expiresAt: new Date(now + 48 * 60 * 60 * 1000) });
      tx.create(report, {
        surface, excerpt, createdAt: FieldValue.serverTimestamp(),
        expiresAt: new Date(now + 30 * 24 * 60 * 60 * 1000),
      });
      return "accepted";
    });
  },
}));

// Server-only Stripe -> Firestore membership entitlement bridge (Web & Desktop).
// Stripe secrets live exclusively in Cloud Functions environment / Secret Manager.
const entitlementStore = createFirestoreEntitlementStore(reportDb, { FieldValue, Timestamp });
const verifyFirebaseUser = token => getAuth(adminApp).verifyIdToken(token, true);

export const stripeWebhook = onRequest({
  region: "us-central1", invoker: "public", cors: false, timeoutSeconds: 15,
  minInstances: 0, maxInstances: 4, concurrency: 10, memory: "256MiB",
}, async (req, res) => {
  const { priceToTier } = parsePriceMap(process.env);
  const handler = createStripeWebhookHandler({
    webhookSecret: process.env.STRIPE_WEBHOOK_SECRET || "",
    stripeSecretKey: process.env.STRIPE_SECRET_KEY || "",
    priceToTier,
    store: entitlementStore,
  });
  return handler(req, res);
});

export const stripeCheckout = onRequest({
  region: "us-central1", invoker: "public", cors: false, timeoutSeconds: 15,
  minInstances: 0, maxInstances: 4, concurrency: 10, memory: "256MiB",
}, async (req, res) => {
  const { tierToPrice } = parsePriceMap(process.env);
  const handler = createStripeCheckoutHandler({
    stripeSecretKey: process.env.STRIPE_SECRET_KEY || "",
    tierToPrice,
    allowedOrigins: parseAllowedOrigins(process.env.STRIPE_ALLOWED_ORIGINS),
    verifyIdToken: verifyFirebaseUser,
    getCustomerId: uid => entitlementStore.getCustomerIdForUid(uid),
  });
  return handler(req, res);
});

export const stripePortal = onRequest({
  region: "us-central1", invoker: "public", cors: false, timeoutSeconds: 15,
  minInstances: 0, maxInstances: 4, concurrency: 10, memory: "256MiB",
}, async (req, res) => {
  const handler = createStripePortalHandler({
    stripeSecretKey: process.env.STRIPE_SECRET_KEY || "",
    allowedOrigins: parseAllowedOrigins(process.env.STRIPE_ALLOWED_ORIGINS),
    verifyIdToken: verifyFirebaseUser,
    getCustomerId: uid => entitlementStore.getCustomerIdForUid(uid),
  });
  return handler(req, res);
});

