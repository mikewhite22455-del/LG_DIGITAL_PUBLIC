import { NICEHASH_PUBLIC } from "./nicehash-public.mjs";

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

const PUBLIC_RELAY = new Map([
  [NICEHASH_PUBLIC.simpleMultiAlgo, "nh-simple"],
  [NICEHASH_PUBLIC.miningAlgorithms, "nh-algorithms"],
  [NICEHASH_PUBLIC.buyInfo, "nh-buy-info"],
  [NICEHASH_PUBLIC.statsCurrent, "nh-global-current"],
  [NICEHASH_PUBLIC.stats24h, "nh-global-24h"],
  ["https://api2.nicehash.com/main/api/v2/public/solo/package", "nh-solo"],
  ["https://api2.nicehash.com/main/api/v2/public/solo/shared/order", "nh-shared"],
  ["https://www.viabtc.com/res/pool/state/new", "viabtc-pools"],
]);

export async function browserPublicGet(url, { signal } = {}) {
  const options = {
    method: "GET", credentials: "omit", headers: JSON_HEADERS,
  };
  const id = PUBLIC_RELAY.get(String(url));
  if (id) {
    // The function scales to zero, then allows the upstream 5s. Direct
    // callers abort at 6.5s, so that signal cannot also bound this read.
    const response = await fetch(`/api/mining-public/v1/${id}`, {
      ...options,
      signal: AbortSignal.timeout(15000),
    });
    // On ordinary Node/local deployments the relay rewrite may not exist.
    // Never retry the provider directly after a relay/provider outage.
    if (response.status !== 404 || response.headers.has("X-LG-Mining-Relay")) return response;
    await response.body?.cancel();
  }
  const limit = AbortSignal.timeout(8500);
  return fetch(url, { ...options, signal: signal ? AbortSignal.any([signal, limit]) : limit });
}

export const BTC_USD_URL = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin&vs_currencies=usd&include_last_updated_at=true";
export const BOC_USD_CAD_URL = "https://www.bankofcanada.ca/valet/observations/FXUSDCAD/json?recent=1";

export async function fetchMiningFx(fetchImpl, now = Date.now) {
  const get = async url => {
    const response = await fetchImpl(url, { headers: JSON_HEADERS, signal: AbortSignal.timeout(6500) });
    if (!response.ok) throw new Error("Mining exchange rate provider unavailable");
    return response.json();
  };
  const [crypto, fiat] = await Promise.all([get(BTC_USD_URL), get(BOC_USD_CAD_URL)]);
  const latest = fiat?.observations?.at(-1);
  const quote = {
    btcUsd: Number(crypto?.bitcoin?.usd),
    btcObservedAt: Number(crypto?.bitcoin?.last_updated_at) * 1000,
    usdToCad: Number(latest?.FXUSDCAD?.v),
    cadDate: latest?.d,
    observedAt: now(),
    btcSource: "CoinGecko",
    cadSource: "Bank of Canada",
  };
  if (!validMiningFx(quote)) throw new Error("Invalid mining exchange rate quote");
  return quote;
}

function validMiningFx(quote) {
  return quote?.btcSource === "CoinGecko" && quote.cadSource === "Bank of Canada"
    && [quote.btcUsd, quote.usdToCad, quote.btcObservedAt, quote.observedAt]
      .every(value => Number.isFinite(value) && value > 0)
    && /^\d{4}-\d{2}-\d{2}$/.test(quote.cadDate)
    && Number.isFinite(Date.parse(quote.cadDate));
}

export async function readMiningFx({ fetchImpl = fetch, publicFetch = browserPublicGet, now = Date.now } = {}) {
  try {
    return await readMiningFeed("/api/mining/fx", {
      fetchImpl, valid: validMiningFx, fallback: () => fetchMiningFx(publicFetch, now),
    });
  } catch {
    return null;
  }
}

export function miningFxUsable(quote, currency, now = Date.now()) {
  if (!validMiningFx(quote)) return false;
  const btcAge = now - quote.btcObservedAt;
  const cadAge = now - Date.parse(quote.cadDate);
  return btcAge >= -60_000 && btcAge <= 5 * 60_000
    && (currency !== "CAD" || (cadAge >= -24 * 60 * 60_000 && cadAge <= 7 * 24 * 60 * 60_000));
}
