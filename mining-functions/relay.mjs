import { PREFIX, SOURCES } from "./routes.mjs";

const MAX_BYTES = 768 * 1024;
const CACHE_MS = 30_000;
const FAILURE_CACHE_MS = 15_000;

async function boundedJson(response) {
  if (!response.ok || !response.headers.get("content-type")?.toLowerCase().includes("application/json")
      || Number(response.headers.get("content-length")) > MAX_BYTES || !response.body) {
    await response.body?.cancel();
    throw new Error("Source did not return usable JSON");
  }
  const reader = response.body.getReader();
  const decoder = new TextDecoder("utf-8", { fatal: true });
  let payload = "", length = 0;
  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      length += value.byteLength;
      if (length > MAX_BYTES) throw new Error("Source response too large");
      payload += decoder.decode(value, { stream: true });
    }
    const value = JSON.parse(payload + decoder.decode());
    if (!value || typeof value !== "object") throw new Error("Invalid source response");
    return value;
  } finally {
    await reader.cancel();
  }
}

export function createMiningRelay({ fetchImpl = fetch, now = Date.now } = {}) {
  const results = new Map();
  const pending = new Map();
  const response = (status, value, cache = "no-store") => Response.json(value, {
    status,
    headers: { "Cache-Control": cache, "X-Content-Type-Options": "nosniff", "X-LG-Mining-Relay": "v1" },
  });

  return async (method, path) => {
    if (method !== "GET") return new Response(null, { status: 405, headers: { Allow: "GET", "Cache-Control": "no-store" } });
    const id = path.startsWith(PREFIX) ? path.slice(PREFIX.length) : "";
    if (!Object.hasOwn(SOURCES, id)) return response(404, { error: "Unknown public mining feed" });
    let entry = results.get(id);
    if (!entry || entry.validUntil <= now()) {
      if (!pending.has(id)) {
        pending.set(id, (async () => {
          let result;
          try {
            const upstream = await fetchImpl(SOURCES[id], {
              method: "GET", headers: { Accept: "application/json" }, redirect: "error",
              signal: AbortSignal.timeout(5000),
              credentials: "omit",
            });
            result = { data: await boundedJson(upstream), validUntil: now() + CACHE_MS };
          } catch {
            result = { data: null, validUntil: now() + FAILURE_CACHE_MS };
          }
          results.set(id, result);
          return result;
        })().finally(() => pending.delete(id)));
      }
      entry = await pending.get(id);
    }
    const ageSeconds = Math.max(0, Math.floor((entry.validUntil - now()) / 1000));
    return entry.data
      ? response(200, entry.data, `public, max-age=${ageSeconds}, s-maxage=${ageSeconds}`)
      : response(502, { error: "Public mining feed unavailable" });
  };
}
