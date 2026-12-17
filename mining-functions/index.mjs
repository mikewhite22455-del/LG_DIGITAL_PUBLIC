import { onRequest } from "firebase-functions/v2/https";
import { getApps, initializeApp } from "firebase-admin/app";
import { getAppCheck } from "firebase-admin/app-check";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { createAiReportReceiver } from "./ai-reports.mjs";
import { createMiningRelay } from "./relay.mjs";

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
  serviceAccount: "lg-ai-reports-runtime@gen-lang-client-0651956804.iam.gserviceaccount.com",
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
