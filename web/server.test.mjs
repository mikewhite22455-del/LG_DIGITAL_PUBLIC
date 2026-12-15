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

const LIVE_TOKEN = "test-live-api-token";
const liveAuth = { Authorization: `Bearer ${LIVE_TOKEN}` };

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

test("NiceHash profit optimizer scans public APIs and returns top-10 boards", async () => {
  let calls = 0;
  let clock = 10_000;
  const app = createApp({
    now: () => clock,
    fetchNiceHash: async (url) => {
      calls += 1;
      const u = String(url);
      if (u.includes("simplemultialgo")) {
        return {
          ok: true,
          json: async () => ({
            miningAlgorithms: [
              { algorithm: "SCRYPT", title: "Scrypt", paying: 0.0001, speed: 500 },
              { algorithm: "KAWPOW", title: "KawPow", paying: 0.00025, speed: 40 },
            ],
          }),
        };
      }
      if (u.includes("buy/info")) {
        return {
          ok: true,
          json: async () => ({
            miningAlgorithms: [
              {
                name: "Scrypt",
                min_price: 0.001,
                max_price: 1,
                min_amount: 0.005,
                min_limit: 0.01,
                max_limit: 100,
                speed_text: "TH",
              },
            ],
          }),
        };
      }
      if (u.includes("mining/algorithms")) {
        return {
          ok: true,
          json: async () => ({
            miningAlgorithms: [
              { algorithm: "SCRYPT", title: "Scrypt", order: 0 },
              { algorithm: "KAWPOW", title: "KawPow", order: 1 },
            ],
          }),
        };
      }
      if (u.includes("stats/global/current")) {
        return {
          ok: true,
          json: async () => ({ algos: [{ a: 0, p: 0.0001, s: 500, r: 9, o: 2 }] }),
        };
      }
      return { ok: false, status: 404 };
    },
  });

  await usingServer(app, async (base) => {
    const first = await fetch(`${base}/api/nicehash/optimizer`);
    assert.equal(first.status, 200);
    const body = await first.json();
    assert.equal(body.source, "nicehash-public");
    assert.ok(body.sellerTop10.length >= 1);
    assert.equal(body.sellerTop10[0].rank, 1);
    assert.ok(body.buyerTop10.length >= 1);
    const callsAfterFirst = calls;
    await fetch(`${base}/api/nicehash/optimizer`);
    assert.equal(calls, callsAfterFirst, "optimizer responses should cache briefly");
    clock += 61_000;
    await fetch(`${base}/api/nicehash/optimizer`);
    assert.ok(calls > callsAfterFirst);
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

    const accResUnauth = await fetch(`${base}/api/live/account?venue=coinbase`);
    assert.equal(accResUnauth.status, 503);
    assert.match((await accResUnauth.json()).error, /disabled|authentication/i);

    const orderUnauth = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ venue: "coinbase", side: "BUY", coinId: "bitcoin", amountUsd: 10, price: 1, maxOrderUsd: 100, confirmed: true }),
    });
    assert.equal(orderUnauth.status, 503);
  });

  const appConfigured = createApp({
    env: {
      LG_LIVE_API_TOKEN: LIVE_TOKEN,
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

    const cbAcc = await (await fetch(`${base}/api/live/account?venue=coinbase`, { headers: liveAuth })).json();
    assert.equal(cbAcc.cash, 2500.5);
    assert.equal(cbAcc.holdings.bitcoin, 25_000_000);

    const kcAcc = await (await fetch(`${base}/api/live/account?venue=kucoin`, { headers: liveAuth })).json();
    assert.equal(kcAcc.cash, 1200);
    assert.equal(kcAcc.holdings.kaspa, 500_000_000_000);

    // Reject unconfirmed order
    const unconfirmed = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...liveAuth },
      body: JSON.stringify({ venue: "coinbase", side: "BUY", coinId: "bitcoin", amountUsd: 50, price: 95000, maxOrderUsd: 100, confirmed: false }),
    });
    assert.equal(unconfirmed.status, 400);

    // Reject order over safety cap
    const overCap = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...liveAuth },
      body: JSON.stringify({ venue: "coinbase", side: "BUY", coinId: "bitcoin", amountUsd: 250, price: 95000, maxOrderUsd: 100, confirmed: true }),
    });
    assert.equal(overCap.status, 400);
    assert.match((await overCap.json()).error, /Safety Cap/);

    // Execute confirmed Coinbase order
    const cbOrd = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...liveAuth },
      body: JSON.stringify({ venue: "coinbase", side: "BUY", coinId: "bitcoin", amountUsd: 75, price: 95000, maxOrderUsd: 100, confirmed: true }),
    });
    assert.equal(cbOrd.status, 200);
    const cbReceipt = await cbOrd.json();
    assert.equal(cbReceipt.orderId, "cb-ord-777");
    assert.equal(cbReceipt.pair, "BTC-USD");

    // Execute confirmed KuCoin order (including KAS)
    const kcOrd = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...liveAuth },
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
      LG_LIVE_API_TOKEN: LIVE_TOKEN,
      KRAKEN_API_KEY: "krk-test-key",
      KRAKEN_API_SECRET: krakenSecretBase64,
      KRAKEN_AFFILIATE_URL: "https://kraken.pxf.io/lg-digital-test",
      BINANCE_AFFILIATE_URL: "javascript:alert(1)",
      KOINLY_AFFILIATE_URL: "https://koinly.io/?via=lgdigital",
      LEDGER_AFFILIATE_URL: "https://shop.ledger.com/?r=lgdigital",
      TREZOR_AFFILIATE_URL: "http://insecure.example.com/trezor",
      F2POOL_AFFILIATE_URL: "https://www.f2pool.com/user/signup?ref=lgdigital",
      BRAIINS_AFFILIATE_URL: "BRAIINS_AFFILIATE_URL_PLACEHOLDER",
      LUXOR_AFFILIATE_URL: "https://luxor.tech/?ref=lgdigital",
      NICEHASH_AFFILIATE_URL: "https://www.nicehash.com/?refby=lgdigital",
      COMPASS_MINING_AFFILIATE_URL: "https://compassmining.io/?ref=lgdigital",
      DCENTRAL_AFFILIATE_URL: "https://d-central.tech/?ref=lgdigital",
      NDAX_AFFILIATE_URL: "https://refer.ndax.io/lgdigital",
      COLDCARD_AFFILIATE_URL: "https://store.coinkite.com/promo/LGDIGITAL",
      YUBIKEY_AFFILIATE_URL: "javascript:alert(1)",
      TRADINGVIEW_AFFILIATE_URL: "https://www.tradingview.com/?aff_id=lgdigital",
      CONCIERGE_PRO_SETUP_URL: "https://cal.com/lg-digital/pro-setup",
      CONCIERGE_ASIC_URL: "javascript:void(0)",
      FOUNDER_STRIPE_URL: "https://buy.stripe.com/lg-digital-founder-lifetime",
      PLAY_STORE_URL: "https://play.google.com/store/apps/details?id=com.aistudio.lgdigital.kxrmqp",
      VIDEO_BEGINNER_GUIDE_URL: "https://youtube.com/shorts/beginner5step",
      VIDEO_PAPER_URL: "https://youtube.com/shorts/abc123xyz",
      SOCIAL_YOUTUBE_URL: "https://www.youtube.com/@lgdigitalca",
      ENTERPRISE_CALL_URL: "https://cal.com/lg-digital/enterprise-discovery",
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
    assert.equal(healthBody.version, "2.5.20");

    for (const route of ["/privacy", "/terms", "/delete-account", "/how-it-works", "/how-it-works.html", "/links", "/links.html", "/links.js", "/share", "/share.html", "/share.js", "/enterprise", "/enterprise.html", "/enterprise.js", "/partners", "/partners.html", "/partners.js", "/tools", "/tools.html", "/tools.js", "/screen-recorder.js", "/screen-recorder.mjs", "/hashrate-lab", "/hashrate-lab.html", "/hashrate-lab.js", "/hashrate-lab.mjs", "/mining-hub-live.mjs", "/nicehash-public.mjs", "/assets/nicehash-logo.svg", "/assets/mining-circuit-circle.jpg", "/assets/lg-turquoise-circuit-background-v1.webp", "/assets/lg-coin.png", "/assets/android/lg_digital_emblem.png", "/assets/android/orbitron.ttf", "/assets/brand-art/command-portrait.webp", "/assets/brand-art/mining-racks.webp", "/assets/og-share-card.png", "/assets/lg-digital-share-hero.webp", "/assets/lg-digital-share-square.png", "/assets/screenshots/01_live_telemetry_scanner.webp", "/assets/screenshots/08_adaptive_miner_nicehash.webp", "/owner", "/owner.html", "/owner.js", "/lead-funnel.js", "/analytics.js", "/walkthrough-player.js", "/affiliates.js", "/legal.js", "/firebase-app-check.js", "/firebase-ai-chat.js", "/api/firebase-web-config", "/robots.txt", "/sitemap.xml"]) {
      const res = await fetch(`${base}${route}`);
      assert.equal(res.status, 200, `Expected 200 for ${route}`);
    }

    const affRes = await fetch(`${base}/api/affiliates`);
    assert.equal(affRes.status, 200);
    const affBody = await affRes.json();
    assert.equal(affBody.partners.length, 8);
    const krkAff = affBody.partners.find(p => p.id === "kraken");
    assert.equal(krkAff.url, "https://kraken.pxf.io/lg-digital-test");
    assert.equal(krkAff.affiliateActive, true);
    const bnbAff = affBody.partners.find(p => p.id === "binance");
    assert.equal(bnbAff.url, "https://accounts.binance.com/register");
    assert.equal(bnbAff.affiliateActive, false);
    const ndaxExAff = affBody.partners.find(p => p.id === "ndax");
    assert.equal(ndaxExAff.url, "https://refer.ndax.io/lgdigital");
    assert.equal(ndaxExAff.affiliateActive, true);
    const dydxAff = affBody.partners.find(p => p.id === "dydx");
    assert.equal(dydxAff.url, "https://dydx.trade/");
    assert.equal(dydxAff.affiliateActive, false);

    assert.equal(affBody.taxPartners.length, 3);
    const koinlyAff = affBody.taxPartners.find(p => p.id === "koinly");
    assert.equal(koinlyAff.url, "https://koinly.io/?via=lgdigital");
    assert.equal(koinlyAff.affiliateActive, true);
    const cointrackerAff = affBody.taxPartners.find(p => p.id === "cointracker");
    assert.equal(cointrackerAff.affiliateActive, false);

    assert.equal(affBody.walletPartners.length, 2);
    const ledgerAff = affBody.walletPartners.find(p => p.id === "ledger");
    assert.equal(ledgerAff.url, "https://shop.ledger.com/?r=lgdigital");
    assert.equal(ledgerAff.affiliateActive, true);
    const trezorAff = affBody.walletPartners.find(p => p.id === "trezor");
    assert.equal(trezorAff.url, "https://trezor.io/");
    assert.equal(trezorAff.affiliateActive, false);

    assert.equal(affBody.miningPoolPartners.length, 6);
    const via = affBody.miningPoolPartners.find(p => p.id === "viabtc");
    assert.equal(via.url, "https://www.viabtc.com/signup?refer=2383321");
    assert.equal(via.affiliateActive, true);
    const f2poolAff = affBody.miningPoolPartners.find(p => p.id === "f2pool");
    assert.equal(f2poolAff.url, "https://www.f2pool.com/user/signup?ref=lgdigital");
    assert.equal(f2poolAff.affiliateActive, true);
    const braiinsAff = affBody.miningPoolPartners.find(p => p.id === "braiins");
    assert.equal(braiinsAff.url, "https://braiins.com/pool");
    assert.equal(braiinsAff.affiliateActive, false);
    const luxorAff = affBody.miningPoolPartners.find(p => p.id === "luxor");
    assert.equal(luxorAff.url, "https://luxor.tech/?ref=lgdigital");
    assert.equal(luxorAff.affiliateActive, true);
    const nicehashAff = affBody.miningPoolPartners.find(p => p.id === "nicehash");
    assert.equal(nicehashAff.url, "https://www.nicehash.com/?refby=lgdigital");
    assert.equal(nicehashAff.affiliateActive, true);

    assert.equal(affBody.asicHostingPartners.length, 3);
    const compassAff = affBody.asicHostingPartners.find(p => p.id === "compass_mining");
    assert.equal(compassAff.url, "https://compassmining.io/?ref=lgdigital");
    assert.equal(compassAff.affiliateActive, true);
    const simpleAff = affBody.asicHostingPartners.find(p => p.id === "simple_mining");
    assert.equal(simpleAff.url, "https://simplemining.io/");
    assert.equal(simpleAff.affiliateActive, false);
    const dcentralAff = affBody.asicHostingPartners.find(p => p.id === "dcentral");
    assert.equal(dcentralAff.url, "https://d-central.tech/?ref=lgdigital");
    assert.equal(dcentralAff.affiliateActive, true);

    assert.equal(affBody.canadianOnRamps.length, 3);
    const ndaxAff = affBody.canadianOnRamps.find(p => p.id === "ndax");
    assert.equal(ndaxAff.url, "https://refer.ndax.io/lgdigital");
    assert.equal(ndaxAff.affiliateActive, true);
    const bullAff = affBody.canadianOnRamps.find(p => p.id === "bull_bitcoin");
    assert.equal(bullAff.url, "https://www.bullbitcoin.com/");
    assert.equal(bullAff.affiliateActive, false);

    assert.equal(affBody.opsecPartners.length, 4);
    const coldcardAff = affBody.opsecPartners.find(p => p.id === "coldcard");
    assert.equal(coldcardAff.url, "https://store.coinkite.com/promo/LGDIGITAL");
    assert.equal(coldcardAff.affiliateActive, true);
    const yubikeyAff = affBody.opsecPartners.find(p => p.id === "yubikey");
    assert.equal(yubikeyAff.url, "https://www.yubico.com/");
    assert.equal(yubikeyAff.affiliateActive, false);

    assert.equal(affBody.chartingPartners.length, 1);
    assert.equal(affBody.chartingPartners[0].url, "https://www.tradingview.com/?aff_id=lgdigital");
    assert.equal(affBody.chartingPartners[0].affiliateActive, true);

    assert.equal(affBody.conciergeSessions.length, 3);
    const proCall = affBody.conciergeSessions.find(s => s.id === "concierge_pro_setup");
    assert.equal(proCall.url, "https://cal.com/lg-digital/pro-setup");
    assert.equal(proCall.affiliateActive, true);
    const asicCall = affBody.conciergeSessions.find(s => s.id === "concierge_asic_blueprint");
    assert.equal(asicCall.url, "");
    assert.equal(asicCall.affiliateActive, false);
    assert.equal(affBody.founderPassUrl, "https://buy.stripe.com/lg-digital-founder-lifetime");
    assert.equal(affBody.playStoreUrl, "https://play.google.com/store/apps/details?id=com.aistudio.lgdigital.kxrmqp");
    assert.equal(affBody.androidApkUrl, "https://github.com/mikewhite22455-del/LG_DIGITAL_PUBLIC/releases/download/v2.5.20/LG-Digital-2.5.20.apk");
    assert.equal(affBody.appVersion, "2.5.20");
    const homepage = await (await fetch(base)).text();
    assert.ok(!homepage.includes(affBody.androidApkUrl));
    assert.match(homepage, /INSTALLER PENDING/);
    assert.match(homepage, /data-sim-mode="live" aria-pressed="true"/);
    assert.doesNotMatch(homepage, /data-sim-mode="live_exchange"/);
    assert.ok(homepage.includes(`Android Command · v${affBody.appVersion}`));
    const sharePage = await (await fetch(`${base}/share`)).text();
    assert.ok(sharePage.includes('property="og:image" content="https://lg-digital.ca/assets/og-share-card.png"'));
    assert.ok(sharePage.includes('/assets/lg-digital-share-hero.webp'));
    assert.ok(!sharePage.includes(affBody.androidApkUrl));
    assert.match(sharePage, /href="\/#download"/);
    assert.equal(affBody.walkthroughVideos.length, 9);
    const beginnerVid = affBody.walkthroughVideos.find(v => v.id === "beginner-5-step");
    assert.equal(beginnerVid.url, "https://youtube.com/shorts/beginner5step");
    assert.equal(beginnerVid.affiliateActive, true);
    assert.ok(affBody.walkthroughVideos.some(v => v.id === "nicehash-virtual-studio"));
    assert.ok(affBody.walkthroughVideos.some(v => v.id === "viabtc-top-pools"));
    const paperVid = affBody.walkthroughVideos.find(v => v.id === "paper-start");
    assert.equal(paperVid.url, "https://youtube.com/shorts/abc123xyz");
    assert.equal(paperVid.affiliateActive, true);
    assert.equal(affBody.socialLinks.length, 5);
    const ytLink = affBody.socialLinks.find(s => s.id === "youtube");
    assert.equal(ytLink.url, "https://www.youtube.com/@lgdigitalca");
    assert.equal(ytLink.affiliateActive, true);
    assert.equal(affBody.enterpriseCallUrl, "https://cal.com/lg-digital/enterprise-discovery");

    const st = await (await fetch(`${base}/api/live/status`)).json();
    assert.equal(st.venues.kraken.configured, true);

    const krkAcc = await (await fetch(`${base}/api/live/account?venue=kraken`, { headers: liveAuth })).json();
    assert.equal(krkAcc.cash, 3450.25);
    assert.equal(krkAcc.holdings.bitcoin, 50_000_000);
    assert.equal(krkAcc.holdings.kaspa, 250_000_000_000);

    const krkOrd = await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...liveAuth },
      body: JSON.stringify({ venue: "kraken", side: "BUY", coinId: "kaspa", amountUsd: 60, price: 0.12, maxOrderUsd: 100, confirmed: true }),
    });
    assert.equal(krkOrd.status, 200);
    const receipt = await krkOrd.json();
    assert.equal(receipt.orderId, "O-KRK-999");
    assert.equal(receipt.pair, "KASUSD");
    assert.ok(krakenRequests.some(r => r.headers["API-Key"] === "krk-test-key" && r.headers["API-Sign"]));
  });
});

test("lead capture funnel, click/UTM analytics, SSRF webhook guard, CSV formula safety, and owner auth work end-to-end", async () => {
  const webhookCalls = [];
  const app = createApp({
    growthPersist: false,
    env: {
      LEAD_WEBHOOK_URL: "https://hooks.example.com/lg-leads",
    },
    fetchWebhook: async (url, init) => {
      webhookCalls.push({ url: String(url), body: JSON.parse(init.body) });
      return { ok: true, status: 200 };
    },
  });

  await usingServer(app, async base => {
    // 1. Unauthenticated owner routes must return 401
    assert.equal((await fetch(`${base}/api/owner/summary`)).status, 401);
    assert.equal((await fetch(`${base}/api/owner/leads.csv`)).status, 401);

    // 2. First-run auth status starts in setup mode when OWNER_ADMIN_KEY is unset
    const status0 = await (await fetch(`${base}/api/owner/auth/status`)).json();
    assert.equal(status0.mode, "setup");
    assert.equal(status0.configured, false);

    // 3. Reject invalid lead email & invalid analytics event
    const badLead = await fetch(`${base}/api/leads`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "not-an-email" }),
    });
    assert.equal(badLead.status, 400);

    const badEvent = await fetch(`${base}/api/analytics/event`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ type: "arbitrary_evil_type" }),
    });
    assert.equal(badEvent.status, 400);

    // 4. Record click/UTM analytics and capture valid lead (including CSV formula attempt in name)
    const ev1 = await fetch(`${base}/api/analytics/event`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        type: "page_view",
        target: "/links",
        page: "/links",
        utmSource: "youtube",
        utmCampaign: "paper_short",
      }),
    });
    assert.equal(ev1.status, 200);

    const ev2 = await fetch(`${base}/api/analytics/event`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        type: "affiliate_click",
        category: "exchange",
        target: "kraken",
        page: "/links",
        utmSource: "youtube",
        utmCampaign: "paper_short",
      }),
    });
    assert.equal(ev2.status, 200);

    const evRef = await fetch(`${base}/api/analytics/event`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        type: "referral_visit",
        category: "invite",
        target: "LGD-TEST99",
        page: "/tools",
        utmSource: "trader_invite",
        utmCampaign: "LGD-TEST99",
      }),
    });
    assert.equal(evRef.status, 200);

    const leadRes = await fetch(`${base}/api/leads`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: "Trader@Example.com",
        name: "=CMD|' /C calc'!A0",
        focus: "live_api",
        source: "homepage_checklist",
        utmSource: "youtube",
        utmCampaign: "paper_short",
      }),
    });
    assert.equal(leadRes.status, 200);
    const leadBody = await leadRes.json();
    assert.equal(leadBody.ok, true);
    assert.equal(leadBody.duplicate, false);
    assert.equal(leadBody.webhookDelivered, true);
    assert.equal(webhookCalls.length, 1);
    assert.equal(webhookCalls[0].body.lead.email, "trader@example.com");

    // Duplicate email does not re-fire webhook
    const dupRes = await fetch(`${base}/api/leads`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "trader@example.com", focus: "asic_mining" }),
    });
    assert.equal((await dupRes.json()).duplicate, true);
    assert.equal(webhookCalls.length, 1);

    // 5. Claim owner passcode once; second claim must fail with 409
    const claimRes = await fetch(`${base}/api/owner/auth/setup`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ passcode: "SuperSecureOwnerPass2026!" }),
    });
    assert.equal(claimRes.status, 200);
    const { token } = await claimRes.json();
    assert.ok(token && token.length >= 32);

    const secondClaim = await fetch(`${base}/api/owner/auth/setup`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ passcode: "AnotherPasscode2026!" }),
    });
    assert.equal(secondClaim.status, 409);

    // 6. Access summary and formula-safe CSV with Bearer token
    const summaryRes = await fetch(`${base}/api/owner/summary`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(summaryRes.status, 200);
    const summary = await summaryRes.json();
    assert.equal(summary.kpis.totalLeads, 1);
    assert.equal(summary.kpis.affiliateClicks, 1);
    assert.equal(summary.kpis.pageViews, 1);
    assert.equal(summary.webhookConfigured, true);

    const csvRes = await fetch(`${base}/api/owner/leads.csv`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(csvRes.status, 200);
    const csvText = await csvRes.text();
    assert.match(csvText, /trader@example\.com/);
    assert.match(csvText, /'=CMD/);

    // 7. Logout revokes Bearer token
    await fetch(`${base}/api/owner/auth/logout`, {
      method: "POST",
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(
      (await fetch(`${base}/api/owner/summary`, { headers: { Authorization: `Bearer ${token}` } })).status,
      401
    );
  });

  // 8. Verify private/loopback webhook URL is blocked (SSRF protection)
  let blockedWebhookCalled = false;
  const ssrfApp = createApp({
    growthPersist: false,
    env: {
      OWNER_ADMIN_KEY: "EnvManagedSecretKey2026!",
      LEAD_WEBHOOK_URL: "https://127.0.0.1:9999/internal",
    },
    fetchWebhook: async () => {
      blockedWebhookCalled = true;
      return { ok: true };
    },
  });
  await usingServer(ssrfApp, async base => {
    const res = await fetch(`${base}/api/leads`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "safe@example.com" }),
    });
    assert.equal(res.status, 200);
    assert.equal(blockedWebhookCalled, false);
    const envStatus = await (await fetch(`${base}/api/owner/auth/status`)).json();
    assert.equal(envStatus.mode, "env");
  });
});

test("exchange broker tags attach Kraken userref, KuCoin KC-API-PARTNER headers, and Coinbase client_order_id prefix while rejecting placeholders", async () => {
  const seen = [];
  const krakenSecretBase64 = Buffer.from("kraken-broker-test-secret-bytes").toString("base64");
  const app = createApp({
    env: {
      LG_LIVE_API_TOKEN: LIVE_TOKEN,
      KRAKEN_API_KEY: "krk-key",
      KRAKEN_API_SECRET: krakenSecretBase64,
      KRAKEN_BROKER_ID: "777001",
      COINBASE_API_KEY: "cb-key",
      COINBASE_API_SECRET: "cb-secret",
      COINBASE_BROKER_ID: "LGDIGITAL",
      KUCOIN_API_KEY: "kc-key",
      KUCOIN_API_SECRET: "kc-secret",
      KUCOIN_API_PASSPHRASE: "kc-pass",
      KUCOIN_BROKER_PARTNER: "LGDIGITAL_BROKER",
      KUCOIN_BROKER_KEY: "kc-partner-secret-xyz",
    },
    fetchLive: async (url, init) => {
      seen.push({ url: String(url), headers: init.headers, body: init.body });
      if (String(url).includes("api.kraken.com")) {
        return { ok: true, json: async () => ({ error: [], result: { txid: ["O-KRK-BRK"] } }) };
      }
      if (String(url).includes("api.kucoin.com")) {
        return { ok: true, json: async () => ({ code: "200000", data: { orderId: "kc-ord-brk" } }) };
      }
      if (String(url).includes("api.coinbase.com")) {
        return { ok: true, json: async () => ({ success: true, success_response: { order_id: "cb-ord-brk" } }) };
      }
      return { ok: false, status: 404 };
    },
  });

  await usingServer(app, async base => {
    const status = await (await fetch(`${base}/api/live/status`)).json();
    assert.equal(status.venues.kraken.brokerTagActive, true);
    assert.equal(status.venues.coinbase.brokerTagActive, true);
    assert.equal(status.venues.kucoin.brokerTagActive, true);

    const krkRes = await (await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...liveAuth },
      body: JSON.stringify({ venue: "kraken", side: "BUY", coinId: "bitcoin", amountUsd: 50, price: 95000, maxOrderUsd: 100, confirmed: true }),
    })).json();
    assert.equal(krkRes.brokerTagApplied, true);
    const krkReq = seen.find(r => r.url.includes("api.kraken.com"));
    assert.match(krkReq.body, /(?:^|&)userref=777001(?:&|$)/);
    assert.match(krkReq.headers["User-Agent"], /Broker\/777001/);

    const kcRes = await (await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...liveAuth },
      body: JSON.stringify({ venue: "kucoin", side: "BUY", coinId: "kaspa", amountUsd: 40, price: 0.15, maxOrderUsd: 100, confirmed: true }),
    })).json();
    assert.equal(kcRes.brokerTagApplied, true);
    const kcReq = seen.find(r => r.url.includes("api.kucoin.com"));
    assert.equal(kcReq.headers["KC-API-PARTNER"], "LGDIGITAL_BROKER");
    assert.equal(kcReq.headers["KC-API-PARTNER-VERIFY"], "true");
    assert.ok(kcReq.headers["KC-API-PARTNER-SIGN"] && kcReq.headers["KC-API-PARTNER-SIGN"].length > 20);
    assert.match(JSON.parse(kcReq.body).clientOid, /^LGDIGITAL_BROKER-/);

    const cbRes = await (await fetch(`${base}/api/live/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...liveAuth },
      body: JSON.stringify({ venue: "coinbase", side: "BUY", coinId: "ethereum", amountUsd: 60, price: 3200, maxOrderUsd: 100, confirmed: true }),
    })).json();
    assert.equal(cbRes.brokerTagApplied, true);
    const cbReq = seen.find(r => r.url.includes("api.coinbase.com"));
    assert.match(JSON.parse(cbReq.body).client_order_id, /^LGDIGITAL-/);
    assert.match(cbReq.headers["User-Agent"], /Broker\/LGDIGITAL/);
  });

  // Invalid / placeholder broker tags must remain inactive
  const appInvalid = createApp({
    env: {
      KRAKEN_BROKER_ID: "KRAKEN_BROKER_ID_PLACEHOLDER",
      COINBASE_BROKER_ID: "bad\r\ninjection",
      KUCOIN_BROKER_PARTNER: "x",
    },
  });
  await usingServer(appInvalid, async base => {
    const status = await (await fetch(`${base}/api/live/status`)).json();
    assert.equal(status.venues.kraken.brokerTagActive, false);
    assert.equal(status.venues.coinbase.brokerTagActive, false);
    assert.equal(status.venues.kucoin.brokerTagActive, false);
  });
});

test("mining hub APIs serve ViaBTC + biggest pools first, 47 ASICs, and 2Miners wallet validation", async () => {
  const mockFetch = async (url) => {
    const u = String(url);
    if (u.includes("viabtc.com/res/pool/state/new")) {
      return {
        ok: true,
        status: 200,
        json: async () => ({
          code: 0,
          data: [
            { coin: "BTC", hash_unit: "TH/s", unit_output_currency: 0.061, pool_hashrate: 1.05e20, active_workers: 410000, profit_change_24h: 2.8 },
            { coin: "LTC", hash_unit: "GH/s", unit_output_currency: 1.62, pool_hashrate: 4.6e14, active_workers: 150000, profit_change_24h: 4.1 },
          ],
        }),
      };
    }
    if (u.includes("2miners.com/api/stats")) {
      return {
        ok: true,
        status: 200,
        json: async () => ({
          hashrate: 2500000000,
          minersTotal: 4200,
          maturedTotal: 144,
          luck: { "64": { luck: 0.94 } },
          nodes: [{ height: 2900000, difficulty: 90000000 }],
          stats: { lastBlockFound: 1730000000 },
        }),
      };
    }
    return { ok: false, status: 404, json: async () => ({}) };
  };

  const app = createApp({ fetchNiceHash: mockFetch });
  await usingServer(app, async base => {
    // 1. /api/mining/viabtc returns biggest pools ranked #1 Foundry USA -> #3 ViaBTC -> #9 2Miners + live ViaBTC coins
    const viaRes = await fetch(`${base}/api/mining/viabtc`);
    assert.equal(viaRes.status, 200);
    const viaBody = await viaRes.json();
    assert.equal(viaBody.isLive, true);
    assert.equal(viaBody.biggestPools[0].name, "Foundry USA");
    assert.equal(viaBody.biggestPools[1].name, "AntPool");
    assert.equal(viaBody.biggestPools[2].name, "ViaBTC");
    assert.ok(viaBody.biggestPools.some(p => p.name === "2Miners"));
    assert.equal(viaBody.coins.length, 8);
    assert.equal(viaBody.coins[0].coin, "BTC");
    assert.equal(viaBody.coins[0].status, "live");

    // 2. /api/mining/movers ranks biggest Tier-1 pools first with ViaBTC & 2Miners included
    const movRes = await fetch(`${base}/api/mining/movers?btcUsd=100000`);
    assert.equal(movRes.status, 200);
    const movBody = await movRes.json();
    assert.ok(movBody.items.length >= 10);
    assert.equal(movBody.items[0].pool, "Foundry USA");
    assert.ok(movBody.items.some(i => i.pool === "ViaBTC"));
    assert.ok(movBody.items.some(i => i.pool === "2Miners"));

    // 3. /api/mining/asics returns all 47 flagship machines with payback ROI & break-even $/kWh
    const asicRes = await fetch(`${base}/api/mining/asics?kwh=0.08`);
    assert.equal(asicRes.status, 200);
    const asicBody = await asicRes.json();
    assert.equal(asicBody.count, 47);
    assert.equal(asicBody.items.length, 47);
    assert.ok(typeof asicBody.items[0].breakEvenKwhUsd === "number");

    // 4. /api/mining/2miners serves overview and rejects invalid wallet characters
    const tmRes = await fetch(`${base}/api/mining/2miners`);
    assert.equal(tmRes.status, 200);
    const tmBody = await tmRes.json();
    assert.equal(tmBody.pools.length, 7);

    const badWallet = await fetch(`${base}/api/mining/2miners?coin=zec&wallet=${encodeURIComponent("../etc/passwd")}`);
    assert.equal(badWallet.status, 400);
  });
});


test("Adaptive Miner serves cached FX data and declines duplicate mining order attempts", async () => {
  const requests = [];
  const observedAt = Date.parse("2026-12-07T18:00:00Z");
  const app = createApp({
    fetchMarket: async url => {
      requests.push(new URL(url).hostname);
      return url.includes("bankofcanada.ca")
        ? Response.json({ observations: [{ d: "2026-12-04", FXUSDCAD: { v: "1.4213" } }] })
        : Response.json({ bitcoin: { usd: 95_000, last_updated_at: observedAt / 1000 } });
    },
    fetchNiceHash: async url => {
      if (url.includes("simplemultialgo")) {
        return Response.json({ miningAlgorithms: [{ algorithm: "EQUIHASH", paying: 6500000 }] });
      }
      if (url.includes("viabtc.com/res/pool/state/new")) {
        return Response.json({ data: [{ coin: "ZEC", unit_output_currency: 0.08, hash_unit: "KSol/s" }] });
      }
      assert.fail("Unexpected provider request");
    },
    now: () => observedAt,
    growthPersist: false,
  });
  await usingServer(app, async base => {
    assert.equal((await fetch(`${base}/adaptive-miner.mjs`)).status, 200);
    const responses = await Promise.all([
      fetch(`${base}/api/mining/fx`), fetch(`${base}/api/mining/fx`),
    ]);
    for (const response of responses) {
      assert.equal(response.status, 200);
      assert.deepEqual(await response.json(), {
        btcUsd: 95_000, usdToCad: 1.4213, observedAt, btcObservedAt: observedAt,
        cadDate: "2026-12-04", btcSource: "CoinGecko", cadSource: "Bank of Canada",
      });
    }
    assert.deepEqual(requests.sort(), ["api.coingecko.com", "www.bankofcanada.ca"]);
    const compareRes = await fetch(`${base}/api/mining/pool-compare?profile=antminer-z15-pro`);
    assert.equal(compareRes.status, 200);
    const compare = await compareRes.json();
    assert.equal(compare.btcUsd, 95_000);
    assert.equal(compare.viaBtc.netCadPerDay, compare.viaBtc.netUsdPerDay * 1.4213);
    assert.deepEqual(compare.fxProvenance, {
      btcUsd: "CoinGecko", usdToCad: "Bank of Canada", cadDate: "2026-12-04",
    });
    const attempt = () => fetch(`${base}/api/mining/orders`, {
      method: "POST",
      headers: { "Idempotency-Key": "test-duplicate", "Content-Type": "application/json" },
      body: JSON.stringify({ simulated: false }),
    });
    assert.deepEqual((await Promise.all([attempt(), attempt()])).map(response => response.status), [405, 405]);
    const createRes = await fetch(`${base}/api/mining/quote`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        accountId: "test",
        algorithm: "SHA256",
        packageOrMarketId: "marketplace",
        spendUsd: 25,
        idempotencyKey: "server-test-quote-1",
      }),
    });
    assert.equal(createRes.status, 403);
    assert.deepEqual(await createRes.json(), { status: "EXECUTE_DISABLED", livePurchasesEnabled: false });
    const execRes = await fetch(`${base}/api/mining/quote?quoteId=previous-quote&accountId=test`);
    assert.equal(execRes.status, 403);
    assert.deepEqual(await execRes.json(), { status: "EXECUTE_DISABLED", livePurchasesEnabled: false });
  });
});
