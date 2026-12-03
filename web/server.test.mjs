import test from "node:test";
import assert from "node:assert/strict";
import { createApp } from "./server.mjs";

async function usingServer(app, run) {
  await new Promise(resolve => app.listen(0, "127.0.0.1", resolve));
  try {
    await run(`http://127.0.0.1:${app.address().port}`);
  } finally {
    await new Promise(resolve => app.close(resolve));
  }
}

test("market data is filtered, cached, and served alongside the site", async () => {
  let calls = 0;
  let clock = 1_000;
  const app = createApp({
    now: () => clock,
    fetchMarket: async () => {
      calls++;
      return { ok: true, json: async () => [
        {
          id: "bitcoin",
          name: "Bitcoin",
          symbol: "btc",
          current_price: 50_000,
          price_change_percentage_24h: 2,
          sparkline_in_7d: { price: [48_500, 49_200, 49_800, 50_000] },
        },
        { id: "bad", name: "Bad", symbol: "bad", current_price: null },
      ] };
    },
  });
  await usingServer(app, async base => {
    assert.equal((await fetch(base)).status, 200);
    assert.equal((await fetch(`${base}/portfolio-chart.bundle.js`)).status, 200);
    assert.equal((await fetch(`${base}/replay.mjs`)).status, 200);
    const first = await (await fetch(`${base}/api/markets`)).json();
    assert.deepEqual(first.coins, [{
      id: "bitcoin",
      name: "Bitcoin",
      symbol: "BTC",
      price: 50_000,
      change: 2,
      sparkline: [48_500, 49_200, 49_800, 50_000],
    }]);
    await fetch(`${base}/api/markets`);
    assert.equal(calls, 1);
    clock += 31_000;
    await fetch(`${base}/api/markets`);
    assert.equal(calls, 2);
    assert.equal((await fetch(`${base}/missing`)).status, 404);
  });
});

test("market provider failures are reported rather than returning fake prices", async () => {
  const app = createApp({ fetchMarket: async () => ({ ok: false, status: 429 }) });
  await usingServer(app, async base => {
    const response = await fetch(`${base}/api/markets`);
    assert.equal(response.status, 502);
    assert.match((await response.json()).error, /unavailable/);
  });
});

test("exchanges endpoint aggregates live KuCoin and Coinbase API quotes with caching and partial outage resilience", async () => {
  let kcCalls = 0;
  let cbCalls = 0;
  let clock = 5_000;
  const app = createApp({
    now: () => clock,
    fetchKuCoin: async () => {
      kcCalls++;
      return {
        ok: true,
        json: async () => ({
          data: {
            ticker: [
              { symbol: "BTC-USDT", last: "95120.5", changeRate: "0.025", volValue: "1450000000", high: "96000", low: "92500", buy: "95119", sell: "95121" },
              { symbol: "KAS-USDT", last: "0.158", changeRate: "-0.012", volValue: "42000000", high: "0.165", low: "0.151" },
            ],
          },
        }),
      };
    },
    fetchCoinbase: async url => {
      cbCalls++;
      if (String(url).includes("BTC-USD")) {
        return {
          ok: true,
          json: async () => ({
            open: "93000",
            high: "96200",
            low: "92400",
            volume: "12000",
            last: "95250",
          }),
        };
      }
      return { ok: false, status: 404 };
    },
  });

  await usingServer(app, async base => {
    const res = await fetch(`${base}/api/exchanges`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.venues.kucoin.status, "live");
    assert.equal(body.venues.coinbase.status, "live");
    assert.equal(body.venues.kucoin.quotes.bitcoin.price, 95120.5);
    assert.equal(body.venues.kucoin.quotes.bitcoin.volume24h, 1_450_000_000);
    assert.equal(body.venues.kucoin.quotes.kaspa.price, 0.158);
    assert.equal(body.venues.coinbase.quotes.bitcoin.price, 95250);
    assert.equal(body.venues.coinbase.quotes.bitcoin.volume24h, 1_143_000_000);
    assert.equal(body.venues.coinbase.quotes.bitcoin.change, 2.42);

    // Cached within 30 seconds
    const kcBefore = kcCalls;
    const cbBefore = cbCalls;
    await fetch(`${base}/api/exchanges`);
    assert.equal(kcCalls, kcBefore);
    assert.equal(cbCalls, cbBefore);
  });
});

test("live exchange routes enforce server secrets, explicit confirmation, safety cap, and sign Coinbase/KuCoin calls", async () => {
  const seenRequests = [];
  const appUnconfigured = createApp({ env: {} });
  await usingServer(appUnconfigured, async base => {
    assert.equal((await fetch(`${base}/qr.mjs`)).status, 200);
    const statusBody = await (await fetch(`${base}/api/live/status`)).json();
    assert.equal(statusBody.venues.coinbase.configured, false);
    assert.equal(statusBody.venues.kucoin.configured, false);

    const accRes = await fetch(`${base}/api/live/account?venue=coinbase`);
    assert.equal(accRes.status, 400);
    assert.match((await accRes.json()).error, /not configured/);
  });

  const appConfigured = createApp({
    env: {
      COINBASE_API_KEY: "cb-test-key",
      COINBASE_API_SECRET: "cb-test-secret",
      KUCOIN_API_KEY: "kc-test-key",
      KUCOIN_API_SECRET: "kc-test-secret",
      KUCOIN_API_PASSPHRASE: "kc-test-pass",
    },
    fetchLive: async (url, init) => {
      seenRequests.push({ url: String(url), method: init.method, headers: init.headers, body: init.body });
      if (String(url).includes("api.coinbase.com/api/v3/brokerage/accounts")) {
        return {
          ok: true,
          json: async () => ({
            accounts: [
              { currency: "USD", available_balance: { value: "2500.50" } },
              { currency: "BTC", available_balance: { value: "0.25" } },
            ],
          }),
        };
      }
      if (String(url).includes("api.kucoin.com/api/v1/accounts")) {
        return {
          ok: true,
          json: async () => ({
            code: "200000",
            data: [
              { currency: "USDT", available: "1200.00" },
              { currency: "KAS", available: "5000" },
            ],
          }),
        };
      }
      if (String(url).includes("api.coinbase.com/api/v3/brokerage/orders")) {
        return {
          ok: true,
          json: async () => ({ success: true, success_response: { order_id: "cb-ord-777" } }),
        };
      }
      if (String(url).includes("api.kucoin.com/api/v1/orders")) {
        return {
          ok: true,
          json: async () => ({ code: "200000", data: { orderId: "kc-ord-888" } }),
        };
      }
      return { ok: false, status: 404 };
    },
  });

  await usingServer(appConfigured, async base => {
    const st = await (await fetch(`${base}/api/live/status`)).json();
    assert.equal(st.venues.coinbase.configured, true);
    assert.equal(st.venues.kucoin.configured, true);

    const cbAcc = await (await fetch(`${base}/api/live/account?venue=coinbase`)).json();
    assert.equal(cbAcc.cash, 2500.5);
    assert.equal(cbAcc.holdings.bitcoin, 25_000_000);

    const kcAcc = await (await fetch(`${base}/api/live/account?venue=kucoin`)).json();
    assert.equal(kcAcc.cash, 1200);
    assert.equal(kcAcc.holdings.kaspa, 500_000_000_000);

    // Reject unconfirmed order
    const unconfirmed = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ venue: "coinbase", side: "BUY", coinId: "bitcoin", amountUsd: 50, price: 95000, maxOrderUsd: 100, confirmed: false }),
    });
    assert.equal(unconfirmed.status, 400);

    // Reject order over safety cap
    const overCap = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ venue: "coinbase", side: "BUY", coinId: "bitcoin", amountUsd: 250, price: 95000, maxOrderUsd: 100, confirmed: true }),
    });
    assert.equal(overCap.status, 400);
    assert.match((await overCap.json()).error, /Safety Cap/);

    // Execute confirmed Coinbase order
    const cbOrd = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ venue: "coinbase", side: "BUY", coinId: "bitcoin", amountUsd: 75, price: 95000, maxOrderUsd: 100, confirmed: true }),
    });
    assert.equal(cbOrd.status, 200);
    const cbReceipt = await cbOrd.json();
    assert.equal(cbReceipt.orderId, "cb-ord-777");
    assert.equal(cbReceipt.pair, "BTC-USD");

    // Execute confirmed KuCoin order (including KAS)
    const kcOrd = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ venue: "kucoin", side: "BUY", coinId: "kaspa", amountUsd: 50, price: 0.15, maxOrderUsd: 100, confirmed: true }),
    });
    assert.equal(kcOrd.status, 200);
    const kcReceipt = await kcOrd.json();
    assert.equal(kcReceipt.orderId, "kc-ord-888");
    assert.equal(kcReceipt.pair, "KAS-USDT");

    // Verify signed headers were sent
    assert.ok(seenRequests.some(r => r.headers["CB-ACCESS-SIGN"]));
    assert.ok(seenRequests.some(r => r.headers["KC-API-SIGN"] && r.headers["KC-API-PASSPHRASE"]));
  });
});

test("compliance pages, SEO files, healthz, security headers, and Kraken Pro live signing work", async () => {
  const krakenRequests = [];
  const krakenSecretBase64 = Buffer.from("super-secret-kraken-test-key-bytes").toString("base64");
  const app = createApp({
    env: {
      KRAKEN_API_KEY: "krk-test-key",
      KRAKEN_API_SECRET: krakenSecretBase64,
      KRAKEN_AFFILIATE_URL: "https://kraken.pxf.io/lg-digital-test",
      BINANCE_AFFILIATE_URL: "javascript:alert(1)",
    },
    fetchLive: async (url, init) => {
      krakenRequests.push({ url: String(url), method: init.method, headers: init.headers, body: init.body });
      if (String(url).includes("api.kraken.com/0/private/Balance")) {
        return {
          ok: true,
          json: async () => ({
            error: [],
            result: { ZUSD: "3450.25", XXBT: "0.5", KAS: "2500" },
          }),
        };
      }
      if (String(url).includes("api.kraken.com/0/private/AddOrder")) {
        return {
          ok: true,
          json: async () => ({
            error: [],
            result: { txid: ["O-KRK-999"] },
          }),
        };
      }
      return { ok: false, status: 404 };
    },
  });

  await usingServer(app, async base => {
    const health = await fetch(`${base}/healthz`);
    assert.equal(health.status, 200);
    assert.equal(health.headers.get("x-frame-options"), "DENY");
    assert.equal(health.headers.get("referrer-policy"), "strict-origin-when-cross-origin");
    const healthBody = await health.json();
    assert.equal(healthBody.status, "ok");
    assert.equal(healthBody.version, "2.4.5");

    for (const route of ["/privacy", "/terms", "/delete-account", "/how-it-works", "/how-it-works.html", "/walkthrough-player.js", "/affiliates.js", "/legal.js", "/robots.txt", "/sitemap.xml"]) {
      const res = await fetch(`${base}${route}`);
      assert.equal(res.status, 200, `Expected 200 for ${route}`);
    }

    const affRes = await fetch(`${base}/api/affiliates`);
    assert.equal(affRes.status, 200);
    const affBody = await affRes.json();
    assert.equal(affBody.partners.length, 6);
    const krkAff = affBody.partners.find(p => p.id === "kraken");
    assert.equal(krkAff.url, "https://kraken.pxf.io/lg-digital-test");
    assert.equal(krkAff.affiliateActive, true);
    const bnbAff = affBody.partners.find(p => p.id === "binance");
    assert.equal(bnbAff.url, "https://accounts.binance.com/register");
    assert.equal(bnbAff.affiliateActive, false);

    const st = await (await fetch(`${base}/api/live/status`)).json();
    assert.equal(st.venues.kraken.configured, true);

    const krkAcc = await (await fetch(`${base}/api/live/account?venue=kraken`)).json();
    assert.equal(krkAcc.cash, 3450.25);
    assert.equal(krkAcc.holdings.bitcoin, 50_000_000);
    assert.equal(krkAcc.holdings.kaspa, 250_000_000_000);

    const krkOrd = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ venue: "kraken", side: "BUY", coinId: "kaspa", amountUsd: 60, price: 0.12, maxOrderUsd: 100, confirmed: true }),
    });
    assert.equal(krkOrd.status, 200);
    const receipt = await krkOrd.json();
    assert.equal(receipt.orderId, "O-KRK-999");
    assert.equal(receipt.pair, "KASUSD");
    assert.ok(krakenRequests.some(r => r.headers["API-Key"] === "krk-test-key" && r.headers["API-Sign"]));
  });
});

