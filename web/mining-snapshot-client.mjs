const INDEX = "https://raw.githubusercontent.com/mikewhite22455-del/LG_DIGITAL_PUBLIC/mining-feed-data-v1/feeds.json";
const TTL = 10 * 60_000;
export const MAX_SNAPSHOT_AGE_MS = 25 * 60_000;
const PROVIDER_KEYS = new Map([
  ["https://api2.nicehash.com/main/api/v2/public/simplemultialgo/info/", "nh-simple"],
  ["https://api2.nicehash.com/main/api/v2/mining/algorithms", "nh-algorithms"],
  ["https://api2.nicehash.com/main/api/v2/public/buy/info/", "nh-buy-info"],
  ["https://api2.nicehash.com/main/api/v2/public/stats/global/current/", "nh-global-current"],
  ["https://api2.nicehash.com/main/api/v2/public/stats/global/24h/", "nh-global-24h"],
  ["https://api2.nicehash.com/main/api/v2/public/solo/package", "nh-solo"],
  ["https://api2.nicehash.com/main/api/v2/public/solo/shared/order", "nh-shared"],
  ["https://www.viabtc.com/res/pool/state/new", "viabtc-pools"],
]);

export function createSnapshotClient({ fetchImpl = (...args) => fetch(...args), now = Date.now } = {}) {
  let cached, pending;
  async function readSnapshot() {
    if (cached && cached.expires > now()) return cached.data;
    if (!pending) {
      pending = (async () => {
        try {
          const res = await fetchImpl(INDEX, { credentials: "omit", signal: AbortSignal.timeout(4000) });
          if (!res.ok) throw new Error("snapshot unavailable");
          const data = await res.json();
          if (data?.version !== 1 || !data.feeds || typeof data.feeds !== "object") {
            throw new Error("invalid snapshot");
          }
          cached = { data, expires: now() + 45_000 };
          return data;
        } catch {
          cached = { data: null, expires: now() + 15_000 };
          return null;
        }
      })().finally(() => { pending = null; });
    }
    return pending;
  }

  return {
    async lookup(url) {
      const key = PROVIDER_KEYS.get(String(url));
      if (!key) return null;
      const data = await readSnapshot();
      const feed = data?.feeds?.[key];
      const age = now() - feed?.observedAt;
      if (!feed?.value || !Number.isFinite(age) || age > MAX_SNAPSHOT_AGE_MS || age < -60_000) return null;
      return { observedAt: feed.observedAt, value: feed.value, delayed: age > TTL };
    },
  };
}
const shared = createSnapshotClient();
export function withMiningSnapshots(directGet, snapshotClient = shared) {
  let oldest = Infinity;
  return {
    get observedAt() { return Number.isFinite(oldest) ? oldest : null; },
    async fetch(url, options) {
      // Prefer current browser-readable data. A denied/unavailable browser
      // request may fall back only to a previously captured public quote.
      try {
        const direct = await directGet(url, options);
        if (direct.ok && direct.headers.get("content-type")?.includes("application/json")) return direct;
      } catch { /* Check cached public snapshot if there is one. */ }
      const snapshot = await snapshotClient.lookup(url);
      if (!snapshot) return Response.json({ error: "Feed unavailable" }, { status: 502 });
      oldest = Math.min(oldest, snapshot.observedAt);
      return Response.json(snapshot.value);
    },
  };
}
