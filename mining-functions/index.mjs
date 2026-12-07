import { onRequest } from "firebase-functions/v2/https";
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
