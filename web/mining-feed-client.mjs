// Firebase Hosting serves these modules as static assets. The Node host also
// serves /api routes. Use same-origin JSON when present, then public reads.
const JSON_HEADERS = { Accept: "application/json" };

export async function readMiningFeed(path, { fallback, valid = value => value != null, fetchImpl = fetch } = {}) {
  try {
    const res = await fetchImpl(path, {
      headers: JSON_HEADERS,
      signal: AbortSignal.timeout(7000),
    });
    if (!res.ok || !res.headers.get("content-type")?.includes("application/json")) {
      throw new Error("Mining feed endpoint did not return JSON");
    }
    const data = await res.json();
    if (!valid(data)) throw new Error("Unexpected mining feed response");
    return data;
  } catch (error) {
    if (!fallback) throw error;
    const data = await fallback();
    if (!valid(data)) throw new Error("No usable public mining feed data");
    return data;
  }
}

export function browserPublicGet(url, { signal } = {}) {
  return fetch(url, {
    method: "GET",
    credentials: "omit",
    // Don't forward server-only headers (or credentials) from shared adapters.
    headers: JSON_HEADERS,
    signal: signal
      ? AbortSignal.any([signal, AbortSignal.timeout(6500)])
      : AbortSignal.timeout(6500),
  });
}
