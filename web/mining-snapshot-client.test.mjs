import test from "node:test";
import assert from "node:assert/strict";
import { createSnapshotClient, MAX_SNAPSHOT_AGE_MS, withMiningSnapshots } from "./mining-snapshot-client.mjs";
import { NICEHASH_PUBLIC } from "./nicehash-public.mjs";
import { browserPublicGet } from "./mining-feed-client.mjs";
import { scanPoolProfitCompare, VIABTC_POOL_STATE_URL } from "./pool-profit-compare.mjs";

const now = Date.now();
const document = {
  version: 1,
  generatedAt: now,
  feeds: {
    "nh-simple": { observedAt: now - 2000, value: { miningAlgorithms: [{ algorithm: "EQUIHASH", paying: 6500000 }] } },
    "viabtc-pools": { observedAt: now - 4000, value: { data: [{
      coin: "ZEC", hash_unit: "KSol/s", pricing_currency: "USD", unit_output_currency: 0.0304,
    }] } },
  },
};

test("one public snapshot read can provide both known feeds, but never an unrelated endpoint", async () => {
  let hits = 0;
  const client = createSnapshotClient({ now: () => now, fetchImpl: async (url, options) => {
    hits++;
    assert.match(url, /^https:\/\/raw\.githubusercontent\.com\/mikewhite22455-del\/LG_DIGITAL_PUBLIC\/mining-feed-data-v1\//);
    assert.equal(options.credentials, "omit");
    return Response.json(document);
  } });
  const [nice, via, unknown] = await Promise.all([
    client.lookup(NICEHASH_PUBLIC.simpleMultiAlgo),
    client.lookup(VIABTC_POOL_STATE_URL),
    client.lookup("https://example.test/api"),
  ]);
  assert.equal(hits, 1);
  assert.equal(nice.observedAt, now - 2000);
  assert.equal(via.value.data[0].coin, "ZEC");
  assert.equal(unknown, null);
});

test("stale, future, and missing snapshots never supply usable quotes", async () => {
  for (const age of [MAX_SNAPSHOT_AGE_MS + 1, -61_000]) {
    const payload = structuredClone(document);
    payload.feeds["viabtc-pools"].observedAt = now - age;
    const client = createSnapshotClient({ now: () => now, fetchImpl: async () => Response.json(payload) });
    assert.equal(await client.lookup(VIABTC_POOL_STATE_URL), null);
  }
  const invalid = createSnapshotClient({ now: () => now, fetchImpl: async () => Response.json({ invalid: true }) });
  assert.equal(await invalid.lookup(VIABTC_POOL_STATE_URL), null);
});

test("a static browser with blocked providers compares both verified snapshots and retains their age", async t => {
  t.mock.method(globalThis, "fetch", async () => Response.json(document));
  const source = withMiningSnapshots(async () => { throw new TypeError("blocked cross-origin"); });
  const result = await scanPoolProfitCompare({
    profileId: "antminer-z15-pro", btcUsd: 47000, usdToCad: 1.42, fetchImpl: source.fetch,
  });
  assert.ok(result.niceHash?.grossBtcPerDay > 0);
  assert.ok(result.viaBtc?.grossBtcPerDay > 0);
  assert.equal(source.observedAt, now - 4000);
});

test("relay outages fall back to dated snapshots without retrying providers directly", async t => {
  const requests = [];
  t.mock.method(globalThis, "fetch", async url => {
    requests.push(String(url));
    assert.match(String(url), /^\/api\/mining-public\/v1\//);
    return Response.json({ error: "Feed unavailable" }, {
      status: 502, headers: { "X-LG-Mining-Relay": "1" },
    });
  });
  const client = createSnapshotClient({ now: () => now, fetchImpl: async () => Response.json(document) });
  const source = withMiningSnapshots(browserPublicGet, client);
  const result = await scanPoolProfitCompare({
    profileId: "antminer-z15-pro", btcUsd: 47000, usdToCad: 1.42, fetchImpl: source.fetch,
  });
  assert.ok(result.niceHash?.grossBtcPerDay > 0);
  assert.ok(result.viaBtc?.grossBtcPerDay > 0);
  assert.equal(source.observedAt, now - 4000);
  assert.deepEqual(requests.sort(), ["/api/mining-public/v1/nh-simple", "/api/mining-public/v1/viabtc-pools"]);
});

test("one stale provider does not erase a fresh quote or produce a winner", async () => {
  const payload = structuredClone(document);
  payload.feeds["viabtc-pools"].observedAt = now - MAX_SNAPSHOT_AGE_MS - 1;
  const client = createSnapshotClient({ now: () => now, fetchImpl: async () => Response.json(payload) });
  const source = withMiningSnapshots(async () => { throw new TypeError("blocked cross-origin"); }, client);
  const result = await scanPoolProfitCompare({
    profileId: "antminer-z15-pro", btcUsd: 47000, usdToCad: 1.42, fetchImpl: source.fetch,
  });
  assert.ok(result.niceHash?.grossBtcPerDay > 0);
  assert.equal(result.viaBtc, null);
  assert.equal(result.betterVenue, null);
  assert.equal(source.observedAt, now - 2000);
});
