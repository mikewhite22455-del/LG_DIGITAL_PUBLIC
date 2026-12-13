import test from "node:test";
import assert from "node:assert/strict";
import { BOC_USD_CAD_URL, BTC_USD_URL, miningFxUsable, readMiningFeed, readMiningFx } from "./mining-feed-client.mjs";
import { fetchViaBtcOverview, rankAsicCatalog } from "./mining-hub-live.mjs";

const path = "/api/mining/viabtc";
const valid = data => Array.isArray(data?.coins);

test("the Node host remains the preferred source when its response is valid JSON", async () => {
  const expected = { coins: [{ coin: "ZEC", status: "live" }], isLive: true };
  const data = await readMiningFeed(path, {
    fetchImpl: async url => { assert.equal(url, path); return Response.json(expected); },
    valid,
    fallback: () => assert.fail("fallback should not run"),
  });
  assert.deepEqual(data, expected);
});

test("static hosting uses the provider fallback after an HTML or missing API route", async () => {
  for (const response of [
    () => new Response("<html>static error</html>", { headers: { "Content-Type": "text/html" } }),
    () => new Response("not found", { status: 404 }),
    () => Response.json({ unrelated: true }),
  ]) {
    const data = await readMiningFeed(path, {
      fetchImpl: async () => response(),
      fallback: () => fetchViaBtcOverview({ fetchImpl: async () => Response.json({
        data: [{ coin: "ZEC", unit_output_currency: 0.008, hash_unit: "KSol/s" }],
      }) }),
      valid,
    });
    assert.equal(data.coins.find(x => x.coin === "ZEC").status, "live");
  }
});

test("unavailable providers yield marked benchmarks and do not empty the offline ASIC catalog", async () => {
  const deny = async () => { throw new TypeError("Provider unavailable"); };
  const data = await readMiningFeed(path, {
    fetchImpl: deny, fallback: () => fetchViaBtcOverview({ fetchImpl: deny }), valid,
  });
  assert.equal(data.isLive, false);
  assert.equal(data.liveCount, 0);
  assert.ok(data.coins.length > 0);
  const catalog = await readMiningFeed("/api/mining/asics", {
    fetchImpl: deny, fallback: () => ({ items: rankAsicCatalog() }),
    valid: data => Array.isArray(data?.items),
  });
  assert.ok(catalog.items.some(x => /Z15 Pro/i.test(x.model)));
  await assert.rejects(readMiningFeed(path, { fetchImpl: deny, fallback: async () => ({}), valid }));
});

test("static hosting does not treat live pool data as verified FX", async () => {
  const fetchImpl = async url => url === "/api/mining/fx"
    ? new Response("not found", { status: 404 })
    : Response.json({ items: [{ live: true }] });
  const pool = await readMiningFeed("/api/mining/movers", { fetchImpl });
  const quote = await readMiningFx({ fetchImpl, publicFetch: async () => Response.error() });
  assert.equal(pool.items[0].live, true);
  assert.equal(quote, null);
  assert.equal(miningFxUsable(quote, "CAD"), false);
});

test("a late valid FX fetch replaces an unavailable rate using distinct source timestamps", async () => {
  const now = Date.parse("2026-12-07T18:00:00Z");
  const publicFetch = async url => {
    if (url === BTC_USD_URL) return Response.json({ bitcoin: { usd: 95000, last_updated_at: (now - 60_000) / 1000 } });
    assert.equal(url, BOC_USD_CAD_URL);
    return Response.json({ observations: [{ d: "2026-12-04", FXUSDCAD: { v: "1.4213" } }] });
  };
  const fetchImpl = async () => Response.json({ btcUsd: 100000, usdToCad: 1.38, source: "CoinGecko" });
  const quote = await readMiningFx({ fetchImpl, publicFetch, now: () => now });
  assert.equal(quote.usdToCad, 1.4213);
  assert.equal(quote.cadDate, "2026-12-04");
  assert.equal(miningFxUsable(quote, "CAD", now), true);
  assert.equal(miningFxUsable(quote, "CAD", now + 6 * 60_000), false);
  assert.equal(miningFxUsable({ ...quote, cadDate: "2026-11-27" }, "CAD", now), false);
});

test("Hashrate Lab shows pool data without FX, then recomputes comparison after a valid refresh", async t => {
  class Element extends EventTarget {
    textContent = "";
    innerHTML = "";
  }
  const ids = ["hl-optimizer-list", "hl-optimizer-status", "hl-scan-all",
    "hl-vm-status", "hl-vm-list", "hl-vm-refresh", "hl-movers-body", "hl-movers-refresh", "hl-pc-profile", "hl-pc-run",
    "hl-pc-nh", "hl-pc-via", "hl-pc-winner", "hl-pc-delta", "hl-btc-fiat-ref",
    "hl-left-coin", "hl-right-coin", "hl-order-coin", "hl-chart-coin", "hl-units",
    "hl-price-mul", "hl-limit", "hl-amount", "hl-profit-spent", "hl-profit-payout",
    "hl-profit-poolfee", "hl-profit-other", "hl-profit-btc-usd"];
  const elements = new Map(ids.map(id => [id, new Element()]));
  elements.get("hl-pc-profile").value = "antminer-z15-pro";
  const document = Object.assign(new EventTarget(), {
    readyState: "complete",
    getElementById: id => elements.get(id) ?? null,
    querySelectorAll: () => [],
  });
  t.mock.method(globalThis, "fetch", async raw => {
    const url = String(raw);
    if (url === "/api/nicehash/optimizer") return Response.json({
      basis:"quotes-only",scannedAt:new Date(observed).toISOString(),
      sellerTop10:[{algorithm:"EQUIHASH",paying:0.002,speed:7000,profitScore:999}],buyerTop10:[],
    });
    if (url.startsWith("/api/mining/virtual-packages")) return Response.json({
      basis:"quotes-and-solo-ev",mode:"rentals",scannedAtMs:observed,
      offers:[{mode:"rentals",algorithm:"SHA256",title:"Sample listing",detail:"Minimum bid"}],
    });
    if (url.startsWith("/api/")) return new Response("<html>Static hosting</html>", { status: 404 });
    if (url === BTC_USD_URL) return hasFx
      ? Response.json({ bitcoin: { usd: 95000, last_updated_at: Math.floor(Date.now() / 1000) } })
      : Response.error();
    if (url === BOC_USD_CAD_URL) return hasFx
      ? Response.json({ observations: [{ d: new Date().toISOString().slice(0, 10), FXUSDCAD: { v: "1.4213" } }] })
      : Response.error();
    if (url.includes("viabtc.com/res/pool/state/new")) return Response.json({
      data: [{ coin: "ZEC", unit_output_currency: 0.08, hash_unit: "KSol/s" }],
    });
    if (url.includes("simplemultialgo")) return Response.json({
      miningAlgorithms: [{ algorithm: "EQUIHASH", paying: 6500000 }],
    });
    return new Response("", { status: 404 });
  });
  t.after(() => { delete globalThis.document; delete globalThis.window; });
  globalThis.document = document;
  let observed = Date.now();
  const timers = [];
  globalThis.window = { setInterval: () => 0, setTimeout: fn => timers.push(fn) };
  let hasFx = false;
  const element = id => elements.get(id);
  const text = id => element(id).textContent;
  const settle = () => new Promise(resolve => setImmediate(resolve));
  await import("./hashrate-lab.js");
  await settle();
  assert.match(element("hl-optimizer-list").innerHTML, /Quote only/);
  assert.doesNotMatch(element("hl-optimizer-list").innerHTML, /999|profit score/i);
  assert.match(element("hl-vm-list").innerHTML, /Net unavailable/);
  for (const fn of timers) fn();
  assert.equal(element("hl-optimizer-list").innerHTML,"");
  assert.doesNotMatch(element("hl-vm-list").innerHTML,/Sample listing/);
  observed -= 121000;
  element("hl-scan-all").dispatchEvent(new Event("click"));
  element("hl-vm-refresh").dispatchEvent(new Event("click"));
  await settle();
  assert.equal(element("hl-optimizer-list").innerHTML,"");
  assert.doesNotMatch(element("hl-vm-list").innerHTML,/Sample listing/);
  assert.match(element("hl-movers-body").innerHTML, /POOL FEED/);
  assert.match(element("hl-movers-body").innerHTML, /exchange rate unavailable/);
  assert.match(text("hl-pc-delta"), /exchange rate unavailable/);
  assert.equal(text("hl-pc-winner"), "—");
  const before = text("hl-pc-via");
  assert.match(before, /CAD\/d/);

  hasFx = true;
  element("hl-movers-refresh").dispatchEvent(new Event("click"));
  element("hl-pc-run").dispatchEvent(new Event("click"));
  await settle();
  assert.match(text("hl-pc-delta"), /Bank of Canada/);
  assert.match(element("hl-movers-body").innerHTML, /Bank of Canada/);
  assert.notEqual(text("hl-pc-via"), before);
  assert.match(text("hl-pc-winner"), /^(ViaBTC|NiceHash)$/);
});

test("Spark sends public feed requests straight to both providers", async (t) => {
  const { browserPublicGet } = await import("./mining-feed-client.mjs");
  const sources = [
    "https://api2.nicehash.com/main/api/v2/public/simplemultialgo/info/",
    "https://www.viabtc.com/res/pool/state/new",
  ];
  const fetchMock = t.mock.method(globalThis, "fetch", async () => Response.json({ ok: true }));
  await Promise.all(sources.map(browserPublicGet));
  assert.deepEqual(fetchMock.mock.calls.map(call => call.arguments[0]), sources);
  assert.ok(fetchMock.mock.calls.every(call => call.arguments[1].credentials === "omit"));
});
