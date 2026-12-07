import { test } from "node:test";
import assert from "node:assert/strict";
import { createMiningRelay } from "./relay.mjs";
import { PREFIX, SOURCES } from "./routes.mjs";
import { browserPublicGet } from "../web/mining-feed-client.mjs";
import { scanPoolProfitCompare } from "../web/pool-profit-compare.mjs";
import { fetchViaBtcOverview } from "../web/mining-hub-live.mjs";

test("Firebase relay feeds existing NiceHash and ViaBTC comparison adapters", async t => {
  const urls = [];
  const handler = createMiningRelay({ fetchImpl: async (url, opts) => {
    urls.push(url);
    assert.equal(opts.redirect, "error");
    assert.deepEqual(opts.headers, { Accept: "application/json" });
    if (url === SOURCES["nh-simple"]) return Response.json({
      miningAlgorithms: [{ algorithm: "EQUIHASH", paying: 6500000 }],
    });
    if (url === SOURCES["viabtc-pools"]) return Response.json({
      data: [{ coin: "ZEC", unit_output_currency: 0.08, hash_unit: "kSol/s" }],
    });
    assert.fail(url);
  }});
  t.mock.method(globalThis, "fetch", async (url, opts) => {
    assert.match(url, /^\/api\/mining-public\/v1\//);
    assert.equal(opts.credentials, "omit");
    return handler(opts.method, url);
  });
  const result = await scanPoolProfitCompare({ profileId: "antminer-z15-pro",
    btcUsd: 95_000, usdToCad: 1.42, fetchImpl: browserPublicGet });
  assert.equal(result.niceHash.venue, "NiceHash");
  assert.equal(result.viaBtc.venue, "ViaBTC");
  assert.deepEqual(urls.sort(), [SOURCES["nh-simple"], SOURCES["viabtc-pools"]].sort());
});

test("relay rejects arbitrary targets, query parameters, mutations, and protected action paths", async () => {
  const handler = createMiningRelay({ fetchImpl: () => assert.fail("blocked requests must not fetch") });
  for (const path of [
    `${PREFIX}nh-simple?url=https://example.test`, `${PREFIX}__proto__`,
    "/api/mining/quote", "/api/mining/2miners?wallet=test",
    `${PREFIX}https://example.test`, `${PREFIX}nh-simple/extra`,
  ]) assert.equal((await handler("GET", path)).status, 404);
  assert.equal((await handler("POST", `${PREFIX}nh-simple`)).status, 405);
});

test("relay deduplicates fetches, expires cache, and never serves stale success as live", async () => {
  let hits = 0, time = 1000;
  const handler = createMiningRelay({ now: () => time, fetchImpl: async () =>
    ++hits === 1 ? Response.json({ data: [] }) : new Response("<html>server unavailable</html>") });
  const get = () => handler("GET", `${PREFIX}viabtc-pools`);
  const [a, b] = await Promise.all([get(), get()]);
  assert.equal(a.status, 200);
  assert.equal(b.status, 200);
  assert.equal(hits, 1);
  time += 30001;
  assert.equal((await get()).status, 502);
  assert.equal((await get()).status, 502);
  assert.equal(hits, 2);
});

test("response body is bounded and a ViaBTC metadata row alone is a benchmark", async () => {
  const handler = createMiningRelay({ fetchImpl: async () => Response.json({ oversized: "x".repeat(800_000) }) });
  assert.equal((await handler("GET", `${PREFIX}viabtc-pools`)).status, 502);
  const overview = await fetchViaBtcOverview({ fetchImpl: async () =>
    Response.json({ data: [{ coin: "ZEC", active_workers: 12, unit_output_currency: null, hash_unit: "Sol/s" }] }) });
  assert.equal(overview.isLive, false);
  const zec = overview.coins.find(c => c.coin === "ZEC");
  assert.notEqual(zec.status, "live");
  assert.equal(zec.hashUnit, "kSol/s");
  assert.equal(zec.unitUsd, 0.0142);
});

test("a direct-provider abort does not cancel the public relay read", async t => {
  let relaySignal;
  t.mock.method(globalThis, "fetch", async (url, opts) => {
    relaySignal = opts.signal;
    assert.match(String(url), /\/api\/mining-public\/v1\/viabtc-pools$/);
    return Response.json({ data: [] }, { headers: { "X-LG-Mining-Relay": "v1" } });
  });
  const caller = new AbortController();
  const response = await browserPublicGet("https://www.viabtc.com/res/pool/state/new", { signal: caller.signal });
  caller.abort();
  assert.equal(response.status, 200);
  assert.equal(relaySignal.aborted, false);
});
