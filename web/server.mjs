import http from "node:http";
import { readFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import {
  executeLiveExchangeOrder,
  fetchLiveExchangeAccount,
  getLiveExchangeStatus,
} from "./live-exchange.mjs";

const root = fileURLToPath(new URL(".", import.meta.url));
const files = {
  "/": ["index.html", "text/html; charset=utf-8"],
  "/index.html": ["index.html", "text/html; charset=utf-8"],
  "/privacy": ["privacy.html", "text/html; charset=utf-8"],
  "/privacy.html": ["privacy.html", "text/html; charset=utf-8"],
  "/terms": ["terms.html", "text/html; charset=utf-8"],
  "/terms.html": ["terms.html", "text/html; charset=utf-8"],
  "/delete-account": ["delete-account.html", "text/html; charset=utf-8"],
  "/delete-account.html": ["delete-account.html", "text/html; charset=utf-8"],
  "/how-it-works": ["how-it-works.html", "text/html; charset=utf-8"],
  "/how-it-works.html": ["how-it-works.html", "text/html; charset=utf-8"],
  "/app.js": ["app.js", "text/javascript; charset=utf-8"],
  "/legal.js": ["legal.js", "text/javascript; charset=utf-8"],
  "/walkthrough-player.js": ["walkthrough-player.js", "text/javascript; charset=utf-8"],
  "/affiliates.js": ["affiliates.js", "text/javascript; charset=utf-8"],
  "/portfolio-chart.bundle.js": ["portfolio-chart.bundle.js", "text/javascript; charset=utf-8"],
  "/store.mjs": ["store.mjs", "text/javascript; charset=utf-8"],
  "/trading.mjs": ["trading.mjs", "text/javascript; charset=utf-8"],
  "/replay.mjs": ["replay.mjs", "text/javascript; charset=utf-8"],
  "/qr.mjs": ["qr.mjs", "text/javascript; charset=utf-8"],
  "/styles.css": ["styles.css", "text/css; charset=utf-8"],
  "/favicon.svg": ["favicon.svg", "image/svg+xml; charset=utf-8"],
  "/robots.txt": ["robots.txt", "text/plain; charset=utf-8"],
  "/sitemap.xml": ["sitemap.xml", "application/xml; charset=utf-8"],
};
const marketUrl = "https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd&ids=bitcoin,ethereum,solana,kaspa,litecoin,dogecoin,cardano,xrp&order=market_cap_desc&per_page=8&page=1&sparkline=true";
const kucoinAllTickersUrl = "https://api.kucoin.com/api/v1/market/allTickers";
const coinbaseStatsUrl = pair => `https://api.exchange.coinbase.com/products/${pair}/stats`;

const EXCHANGE_CATALOG = [
  { id: "bitcoin", name: "Bitcoin", symbol: "BTC", kucoinPair: "BTC-USDT", coinbasePair: "BTC-USD" },
  { id: "ethereum", name: "Ethereum", symbol: "ETH", kucoinPair: "ETH-USDT", coinbasePair: "ETH-USD" },
  { id: "solana", name: "Solana", symbol: "SOL", kucoinPair: "SOL-USDT", coinbasePair: "SOL-USD" },
  { id: "kaspa", name: "Kaspa", symbol: "KAS", kucoinPair: "KAS-USDT", coinbasePair: null },
  { id: "litecoin", name: "Litecoin", symbol: "LTC", kucoinPair: "LTC-USDT", coinbasePair: "LTC-USD" },
  { id: "dogecoin", name: "Dogecoin", symbol: "DOGE", kucoinPair: "DOGE-USDT", coinbasePair: "DOGE-USD" },
  { id: "cardano", name: "Cardano", symbol: "ADA", kucoinPair: "ADA-USDT", coinbasePair: "ADA-USD" },
  { id: "ripple", name: "XRP", symbol: "XRP", kucoinPair: "XRP-USDT", coinbasePair: "XRP-USD" },
];

const AFFILIATE_CATALOG = [
  { id: "kraken", name: "Kraken Pro", envKey: "KRAKEN_AFFILIATE_URL", officialUrl: "https://www.kraken.com/sign-up" },
  { id: "coinbase", name: "Coinbase Advanced", envKey: "COINBASE_AFFILIATE_URL", officialUrl: "https://www.coinbase.com/signup" },
  { id: "kucoin", name: "KuCoin Spot", envKey: "KUCOIN_AFFILIATE_URL", officialUrl: "https://www.kucoin.com/ucenter/signup" },
  { id: "bitstamp", name: "Bitstamp", envKey: "BITSTAMP_AFFILIATE_URL", officialUrl: "https://www.bitstamp.net/onboarding/register/account-type" },
  { id: "binance", name: "Binance Spot", envKey: "BINANCE_AFFILIATE_URL", officialUrl: "https://accounts.binance.com/register" },
  { id: "gemini", name: "Gemini", envKey: "GEMINI_AFFILIATE_URL", officialUrl: "https://exchange.gemini.com/register" },
];

function getAffiliatePartners(env = {}) {
  return AFFILIATE_CATALOG.map(item => {
    const raw = String(env[item.envKey] || "").trim();
    const validAffiliate = /^https:\/\//i.test(raw) && !/placeholder/i.test(raw);
    return {
      id: item.id,
      name: item.name,
      url: validAffiliate ? raw : item.officialUrl,
      affiliateActive: validAffiliate,
    };
  });
}

function extractSparkline(rawPrices, currentPrice) {
  const valid = Array.isArray(rawPrices)
    ? rawPrices.filter(v => Number.isFinite(v) && v > 0)
    : [];
  if (!valid.length) return [];
  const tail = valid.slice(-24);
  if (Number.isFinite(currentPrice) && currentPrice > 0 && tail[tail.length - 1] !== currentPrice) {
    tail.push(currentPrice);
  }
  return tail.slice(-24);
}

async function fetchKuCoinVenue(fetchFn) {
  const response = await fetchFn(kucoinAllTickersUrl, {
    headers: { accept: "application/json", "user-agent": "LGDigital-Web/1.0" },
    signal: AbortSignal.timeout(8_000),
  });
  if (!response.ok) throw new Error(`KuCoin API returned HTTP ${response.status}`);
  const payload = await response.json();
  const tickers = payload?.data?.ticker;
  if (!Array.isArray(tickers)) throw new Error("KuCoin API returned invalid ticker payload");

  const byPair = new Map();
  for (const t of tickers) {
    if (t && typeof t.symbol === "string") byPair.set(t.symbol, t);
  }

  const quotes = {};
  for (const asset of EXCHANGE_CATALOG) {
    const t = byPair.get(asset.kucoinPair);
    if (!t) continue;
    const price = Number(t.last);
    if (!Number.isFinite(price) || price <= 0) continue;
    const changeRate = Number(t.changeRate);
    const volValue = Number(t.volValue);
    const high = Number(t.high);
    const low = Number(t.low);
    const bid = Number(t.buy);
    const ask = Number(t.sell);
    quotes[asset.id] = {
      id: asset.id,
      name: asset.name,
      symbol: asset.symbol,
      pair: asset.kucoinPair,
      price,
      change: Number.isFinite(changeRate) ? Math.round(changeRate * 10_000) / 100 : null,
      volume24h: Number.isFinite(volValue) && volValue > 0 ? Math.round(volValue) : null,
      high24h: Number.isFinite(high) && high > 0 ? high : null,
      low24h: Number.isFinite(low) && low > 0 ? low : null,
      bid: Number.isFinite(bid) && bid > 0 ? bid : null,
      ask: Number.isFinite(ask) && ask > 0 ? ask : null,
    };
  }
  if (!Object.keys(quotes).length) throw new Error("KuCoin API returned no matching quotes");
  return quotes;
}

async function fetchCoinbaseVenue(fetchFn) {
  const supported = EXCHANGE_CATALOG.filter(asset => Boolean(asset.coinbasePair));
  const settled = await Promise.allSettled(
    supported.map(async asset => {
      const response = await fetchFn(coinbaseStatsUrl(asset.coinbasePair), {
        headers: { accept: "application/json", "user-agent": "LGDigital-Web/1.0" },
        signal: AbortSignal.timeout(8_000),
      });
      if (!response.ok) throw new Error(`Coinbase ${asset.coinbasePair} HTTP ${response.status}`);
      const stats = await response.json();
      const price = Number(stats?.last);
      if (!Number.isFinite(price) || price <= 0) throw new Error(`Invalid Coinbase price for ${asset.coinbasePair}`);
      const open = Number(stats?.open);
      const baseVol = Number(stats?.volume);
      const high = Number(stats?.high);
      const low = Number(stats?.low);
      const change = Number.isFinite(open) && open > 0
        ? Math.round(((price - open) / open) * 10_000) / 100
        : null;
      const volume24h = Number.isFinite(baseVol) && baseVol > 0 ? Math.round(baseVol * price) : null;
      return [asset.id, {
        id: asset.id,
        name: asset.name,
        symbol: asset.symbol,
        pair: asset.coinbasePair,
        price,
        change,
        volume24h,
        high24h: Number.isFinite(high) && high > 0 ? high : null,
        low24h: Number.isFinite(low) && low > 0 ? low : null,
      }];
    })
  );

  const quotes = {};
  for (const res of settled) {
    if (res.status === "fulfilled" && res.value) {
      const [id, quote] = res.value;
      quotes[id] = quote;
    }
  }
  if (!Object.keys(quotes).length) throw new Error("Coinbase Exchange API returned no valid quotes");
  return quotes;
}

async function readJsonBody(req, maxBytes = 16_384) {
  const chunks = [];
  let total = 0;
  for await (const chunk of req) {
    total += chunk.length;
    if (total > maxBytes) {
      const err = new Error("Request body too large.");
      err.statusCode = 413;
      throw err;
    }
    chunks.push(chunk);
  }
  const raw = Buffer.concat(chunks).toString("utf8").trim();
  if (!raw) return {};
  try {
    return JSON.parse(raw);
  } catch {
    const err = new Error("Invalid JSON request body.");
    err.statusCode = 400;
    throw err;
  }
}

export function createApp({
  fetchMarket = fetch,
  fetchKuCoin = fetch,
  fetchCoinbase = fetch,
  fetchLive = fetch,
  env = process.env,
  now = Date.now,
} = {}) {
  let cached;
  let pending;
  let cachedExchanges;
  let pendingExchanges;

  async function markets() {
    if (cached && now() - cached.fetchedAt < 30_000) return cached;
    if (!pending) {
      pending = (async () => {
        const response = await fetchMarket(marketUrl, {
          headers: { accept: "application/json" },
          signal: AbortSignal.timeout(10_000),
        });
        if (!response.ok) throw new Error(`Market provider returned HTTP ${response.status}`);
        const data = await response.json();
        if (!Array.isArray(data)) throw new Error("Market provider returned invalid data");
        const coins = data.filter(coin =>
          typeof coin.id === "string" && typeof coin.name === "string" &&
          typeof coin.symbol === "string" && Number.isFinite(coin.current_price) &&
          coin.current_price > 0
        ).map(coin => ({
          id: coin.id,
          name: coin.name,
          symbol: coin.symbol.toUpperCase(),
          price: coin.current_price,
          change: Number.isFinite(coin.price_change_percentage_24h) ? coin.price_change_percentage_24h : null,
          sparkline: extractSparkline(coin.sparkline_in_7d?.price, coin.current_price),
          ...(Number.isFinite(coin.total_volume) && coin.total_volume > 0 ? { volume24h: Math.round(coin.total_volume) } : {}),
          ...(Number.isFinite(coin.high_24h) && coin.high_24h > 0 ? { high24h: coin.high_24h } : {}),
          ...(Number.isFinite(coin.low_24h) && coin.low_24h > 0 ? { low24h: coin.low_24h } : {}),
        }));
        if (!coins.length) throw new Error("Market provider returned no valid prices");
        cached = { coins, fetchedAt: now() };
        return cached;
      })().finally(() => { pending = undefined; });
    }
    return pending;
  }

  async function exchanges() {
    if (cachedExchanges && now() - cachedExchanges.fetchedAt < 30_000) return cachedExchanges;
    if (!pendingExchanges) {
      pendingExchanges = (async () => {
        const [kucoinRes, coinbaseRes] = await Promise.allSettled([
          fetchKuCoinVenue(fetchKuCoin),
          fetchCoinbaseVenue(fetchCoinbase),
        ]);

        const venues = {
          kucoin: kucoinRes.status === "fulfilled"
            ? { status: "live", error: null, quotes: kucoinRes.value }
            : { status: "error", error: kucoinRes.reason?.message || "KuCoin API unavailable", quotes: {} },
          coinbase: coinbaseRes.status === "fulfilled"
            ? { status: "live", error: null, quotes: coinbaseRes.value }
            : { status: "error", error: coinbaseRes.reason?.message || "Coinbase API unavailable", quotes: {} },
        };

        if (venues.kucoin.status !== "live" && venues.coinbase.status !== "live") {
          throw new Error("KuCoin and Coinbase APIs are currently unavailable.");
        }

        cachedExchanges = { fetchedAt: now(), venues };
        return cachedExchanges;
      })().finally(() => { pendingExchanges = undefined; });
    }
    return pendingExchanges;
  }

  return http.createServer(async (req, res) => {
    res.setHeader("X-Content-Type-Options", "nosniff");
    res.setHeader("X-Frame-Options", "DENY");
    res.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
    res.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
    res.setHeader(
      "Content-Security-Policy",
      "default-src 'self'; connect-src 'self' https://api.coingecko.com https://api.kraken.com https://api.kucoin.com https://api.exchange.coinbase.com https://api.coinbase.com https://api.binance.com https://api.gemini.com https://firestore.googleapis.com https://identitytoolkit.googleapis.com https://securetoken.googleapis.com; style-src 'self' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; script-src 'self'; img-src 'self' data:; frame-src https://www.youtube.com https://www.youtube-nocookie.com https://player.vimeo.com; media-src 'self' https:; base-uri 'none'; frame-ancestors 'none'"
    );
    if (req.method !== "GET" && req.method !== "POST") {
      res.writeHead(405, { Allow: "GET, POST" }).end();
      return;
    }
    const urlObj = new URL(req.url, "http://localhost");
    const path = urlObj.pathname;

    if (req.method === "POST") {
      if (path !== "/api/live/order") {
        res.writeHead(405, { Allow: "GET" }).end();
        return;
      }
      try {
        const body = await readJsonBody(req);
        const receipt = await executeLiveExchangeOrder(body, { env, fetchFn: fetchLive });
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(receipt));
      } catch (error) {
        const code = Number.isInteger(error.statusCode) ? error.statusCode : 500;
        res.writeHead(code, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: error.message || "Live order execution failed." }));
      }
      return;
    }

    if (path === "/healthz") {
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify({ status: "ok", version: "2.4.5", domain: "lg-digital.ca" }));
      return;
    }
    if (path === "/api/affiliates") {
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify({ partners: getAffiliatePartners(env) }));
      return;
    }
    if (path === "/api/live/status") {
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify({ venues: getLiveExchangeStatus(env) }));
      return;
    }
    if (path === "/api/live/account") {
      try {
        const venue = urlObj.searchParams.get("venue") || "coinbase";
        const account = await fetchLiveExchangeAccount(venue, { env, fetchFn: fetchLive });
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(account));
      } catch (error) {
        const code = Number.isInteger(error.statusCode) ? error.statusCode : 502;
        res.writeHead(code, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: error.message || "Could not sync live exchange account." }));
      }
      return;
    }
    if (path === "/api/markets") {
      try {
        const result = await markets();
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(result));
      } catch (error) {
        console.error("Market data request failed:", error.message);
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "Live prices are unavailable. Try again shortly." }));
      }
      return;
    }
    if (path === "/api/exchanges") {
      try {
        const result = await exchanges();
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(result));
      } catch (error) {
        console.error("Exchange API request failed:", error.message);
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "KuCoin and Coinbase APIs are currently unavailable." }));
      }
      return;
    }
    const file = files[path];
    if (!file) {
      res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" }).end("Not found");
      return;
    }
    try {
      const contents = await readFile(new URL(file[0], `file://${root}`));
      res.writeHead(200, { "Content-Type": file[1], "Cache-Control": "no-cache" }).end(contents);
    } catch (error) {
      console.error("Static file read failed:", error.message);
      res.writeHead(500).end("Server error");
    }
  });
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  const port = Number(process.env.PORT || 3000);
  createApp().listen(port, "0.0.0.0", () => console.log(`LG Digital web listening on ${port}`));
}
