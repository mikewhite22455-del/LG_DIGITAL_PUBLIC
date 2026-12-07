import { writeFile } from "node:fs/promises";
import { SOURCES } from "./routes.mjs";

export const SOURCE_MAX_BYTES = 512 * 1024;

export async function collect({ fetchImpl = fetch, now = Date.now } = {}) {
  const entries = await Promise.all(Object.entries(SOURCES).map(async ([key, url]) => {
    try {
      const res = await fetchImpl(url, {
        headers: { Accept: "application/json" }, redirect: "error",
        signal: AbortSignal.timeout(8000),
      });
      if (!res.ok || !res.headers.get("content-type")?.includes("application/json") ||
          Number(res.headers.get("content-length")) > SOURCE_MAX_BYTES || !res.body) {
        await res.body?.cancel();
        throw new Error(`HTTP ${res.status} or invalid content`);
      }
      const reader = res.body.getReader();
      let size = 0, body = "";
      const decoder = new TextDecoder();
      try {
        for (;;) {
          const part = await reader.read();
          if (part.done) break;
          size += part.value.byteLength;
          if (size > SOURCE_MAX_BYTES) throw new Error("response too large");
          body += decoder.decode(part.value, { stream: true });
        }
      } finally {
        await reader.cancel();
      }
      const value = JSON.parse(body + decoder.decode());
      if (!value || typeof value !== "object") throw new Error("missing structured data");
      if (key === "nh-simple" && !value.miningAlgorithms?.some(x =>
        String(x.algorithm).toUpperCase() === "EQUIHASH" && Number(x.paying) > 0)) {
        throw new Error("no usable Equihash quote");
      }
      if (key === "viabtc-pools" && !value.data?.some(x =>
        x.coin === "ZEC" && String(x.pricing_currency).toUpperCase() === "USD" &&
        /ksol\/s/i.test(x.hash_unit) && Number(x.unit_output_currency) > 0)) {
        throw new Error("no usable USD Zcash quote");
      }
      console.log(`${key}: usable`);
      return [key, { observedAt: now(), value }];
    } catch (err) {
      console.warn(`${key}: unavailable (${err.message})`);
      return [key, null];
    }
  }));
  return { version: 1, generatedAt: now(), feeds: Object.fromEntries(entries) };
}

if (process.argv[2]) {
  const snapshot = await collect();
  await writeFile(process.argv[2], JSON.stringify(snapshot) + "\n", { flag: "w" });
  if (!snapshot.feeds["nh-simple"] || !snapshot.feeds["viabtc-pools"]) process.exitCode = 2;
}
