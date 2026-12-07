import { readFile, writeFile } from "node:fs/promises";
import { pathToFileURL } from "node:url";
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

export function retainFreshFeeds(current, previous, maxAgeMs = 25 * 60_000) {
  if (previous?.version !== 1) return current;
  const feeds = { ...current.feeds };
  for (const key of Object.keys(SOURCES)) {
    const old = previous.feeds?.[key];
    const age = current.generatedAt - old?.observedAt;
    if (!feeds[key] && old?.value && age >= 0 && age <= maxAgeMs) feeds[key] = old;
  }
  return { ...current, feeds };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href && process.argv[2]) {
  const current = await collect();
  const previous = process.argv[3] ? JSON.parse(await readFile(process.argv[3], "utf8")) : null;
  const snapshot = retainFreshFeeds(current, previous);
  await writeFile(process.argv[2], JSON.stringify(snapshot) + "\n", { flag: "w" });
  if (!current.feeds["nh-simple"] || !current.feeds["viabtc-pools"]) process.exitCode = 2;
}
