import test from "node:test";
import assert from "node:assert/strict";
import { readMiningFeed } from "./mining-feed-client.mjs";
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
