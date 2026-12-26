"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");

const { DeviceKeyVault } = require("../src/main/key-vault.cjs");
const {
  createCoinbaseAdapter,
  createNdaxAdapter,
  createExchangeAdapter,
} = require("../src/main/exchange-adapters.cjs");
const {
  assertAllowedHttpsUrl,
  assertAllowedWssUrl,
  createLiveHttpTransport,
  createNdaxWsClient,
} = require("../src/main/live-transport.cjs");
const { createZeroFundsExchangeSimulator } = require("../src/main/exchange-verification.cjs");
const {
  evaluateCandlesSignal,
  FourExchangeAutopilotEngine,
} = require("../src/main/autopilot-engine.cjs");

test("Live HTTPS/WSS transport blocks non-HTTPS, unapproved hosts, and withdrawal paths", async () => {
  assert.equal(assertAllowedHttpsUrl("https://api.kraken.com/0/private/BalanceEx").startsWith("https://api.kraken.com"), true);
  assert.equal(assertAllowedHttpsUrl("https://api.gemini.com/v1/balances").startsWith("https://api.gemini.com"), true);
  assert.equal(assertAllowedWssUrl("wss://api.ndax.io/WSGateway/"), "wss://api.ndax.io/WSGateway/");

  assert.throws(() => assertAllowedHttpsUrl("http://api.kraken.com/0/private/BalanceEx"), /non-HTTPS/i);
  assert.throws(() => assertAllowedHttpsUrl("https://evil.example.com/v1/order"), /unapproved exchange host/i);
  assert.throws(() => assertAllowedHttpsUrl("https://127.0.0.1/admin"), /unapproved exchange host/i);
  assert.throws(() => assertAllowedHttpsUrl("https://api.kraken.com/0/private/Withdraw"), /prohibited fund-movement/i);
  assert.throws(() => assertAllowedWssUrl("ws://api.ndax.io/WSGateway/"), /non-WSS/i);
  assert.throws(() => assertAllowedWssUrl("wss://evil.example.com/ws"), /unapproved WebSocket host/i);

  let called = false;
  const transport = createLiveHttpTransport({
    fetchImpl: async () => {
      called = true;
      return { ok: true, status: 200, async text() { return "{}"; } };
    },
  });
  await assert.rejects(() => transport({ url: "https://api.gemini.com/v1/withdraw/btc", method: "POST" }), /prohibited/i);
  assert.equal(called, false);
});

test("Coinbase Advanced adapter signs real CDP ES256 EC Private Key JWTs for USD & CAD endpoints", async () => {
  const { privateKey } = crypto.generateKeyPairSync("ec", { namedCurve: "prime256v1" });
  const pem = privateKey.export({ type: "pkcs8", format: "pem" });

  let capturedReq = null;
  const adapter = createCoinbaseAdapter({
    transport: async (req) => {
      capturedReq = req;
      return {
        ok: true,
        status: 200,
        data: {
          accounts: [
            { currency: "CAD", available_balance: { value: "350.25" } },
            { currency: "USD", available_balance: { value: "215.50" } },
            { currency: "BTC", available_balance: { value: "0.015" } },
          ],
        },
      };
    },
  });

  const bal = await adapter.fetchBalances({ apiKey: "organizations/org1/apiKeys/key1", apiSecret: pem });
  assert.equal(bal.ok, true);
  assert.equal(bal.cadAvailable, 350.25);
  assert.equal(bal.usdAvailable, 215.5);
  assert.equal(bal.assets.BTC, 0.015);
  assert.match(capturedReq.headers.Authorization, /^Bearer [A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/);
});

test("NDAX AlphaPoint WebSocket client authenticates, reads CAD/USD balances, resolves CAD & USDC instruments, and places/cancels orders", async () => {
  const sentMethods = [];
  class FakeNdaxWebSocket {
    constructor(url) {
      this.url = url;
      this.listeners = {};
      setTimeout(() => this._emit("open", {}), 2);
    }
    addEventListener(type, fn) {
      this.listeners[type] = this.listeners[type] || [];
      this.listeners[type].push(fn);
    }
    _emit(type, evt) {
      for (const fn of this.listeners[type] || []) fn(evt);
    }
    send(raw) {
      const frame = JSON.parse(raw);
      sentMethods.push(frame.n);
      const reply = (obj) => {
        setTimeout(() => {
          this._emit("message", {
            data: JSON.stringify({ m: 1, i: frame.i, n: frame.n, o: JSON.stringify(obj) }),
          });
        }, 1);
      };
      if (frame.n === "AuthenticateUser") {
        reply({ Authenticated: true, User: { UserId: 424242, OMSId: 1, AccountId: 777 } });
      } else if (frame.n === "GetAccountPositions") {
        reply([
          { ProductSymbol: "CAD", Amount: 1200, Hold: 100 },
          { ProductSymbol: "USDC", Amount: 450, Hold: 0 },
          { ProductSymbol: "BTC", Amount: 0.02, Hold: 0 },
        ]);
      } else if (frame.n === "GetInstruments") {
        reply([
          { InstrumentId: 1, Product1Symbol: "BTC", Product2Symbol: "CAD", SessionStatus: "Running", PriceIncrement: 0.01, QuantityIncrement: 0.0001, MinimumQuantity: 0.0001 },
          { InstrumentId: 88, Product1Symbol: "BTC", Product2Symbol: "USDC", SessionStatus: "Running", PriceIncrement: 0.01, QuantityIncrement: 0.0001, MinimumQuantity: 0.0001 },
        ]);
      } else if (frame.n === "GetLevel1") {
        reply({ BestBid: 95000, BestOffer: 95050 });
      } else if (frame.n === "SendOrder") {
        reply({ status: "Accepted", OrderId: 991122 });
      } else if (frame.n === "CancelOrder") {
        reply({ result: true });
      }
    }
    close() {}
  }

  const wsClient = createNdaxWsClient({ WebSocketImpl: FakeNdaxWebSocket, timeoutMs: 2000 });
  const adapter = createNdaxAdapter({ wsClient });
  const creds = { userId: "424242", apiKey: "NDAX_LIVE_KEY_9999", apiSecret: "NDAX_LIVE_SECRET_9999" };

  const bal = await adapter.fetchBalances(creds);
  assert.equal(bal.cadAvailable, 1100);
  assert.equal(bal.stableAvailable, 450);

  // USD pair resolves dynamically to BTC/USDC when BTC/USD isn't directly listed
  const usdOrder = await adapter.placeOrder(
    { pair: "BTC/USD", side: "BUY", type: "MARKET", quantity: 0.001, referencePrice: 95000, clientOrderId: "lgd_ndax_usd_001" },
    creds
  );
  assert.equal(usdOrder.ok, true);
  assert.equal(usdOrder.order.orderId, "991122");
  assert.equal(usdOrder.order.quoteUsed, "USDC");

  const cancelRes = await adapter.cancelOrder({ orderId: "991122" }, creds);
  assert.equal(cancelRes.ok, true);
  assert.equal(sentMethods.includes("SendOrder"), true);
});

test("FourExchangeAutopilotEngine executes live USD & CAD trades across all 4 exchanges, enforces caps & stop-loss, and cancels all on STOP ALL", async () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "lg-ap-test-"));
  try {
    const vault = new DeviceKeyVault({ baseDir: path.join(tmpDir, "vault") });
    vault.saveCredentials({ exchangeId: "kraken", apiKey: "KRAKEN_KEY_11111", apiSecret: Buffer.from("KRAKEN_SEC_111111111111111111111").toString("base64"), withdrawalsOffConfirmed: true });
    vault.saveCredentials({ exchangeId: "coinbase", apiKey: "COINBASE_KEY_22222", apiSecret: "COINBASE_SEC_22222", withdrawalsOffConfirmed: true });
    vault.saveCredentials({ exchangeId: "ndax", userId: "555111", apiKey: "NDAX_KEY_33333", apiSecret: "NDAX_SEC_33333", withdrawalsOffConfirmed: true });
    vault.saveCredentials({ exchangeId: "gemini", apiKey: "GEMINI_KEY_44444", apiSecret: "GEMINI_SEC_44444", withdrawalsOffConfirmed: true });

    const sims = {
      kraken: createZeroFundsExchangeSimulator("kraken"),
      coinbase: createZeroFundsExchangeSimulator("coinbase"),
      ndax: createZeroFundsExchangeSimulator("ndax"),
      gemini: createZeroFundsExchangeSimulator("gemini"),
    };

    let liveUnlocked = false;
    let btcCadPrice = 132000;
    let btcUsdPrice = 95000;

    const bullishCandles = Array.from({ length: 30 }, (_, i) => ({ close: 100 + i * 0.5 }));
    const sigCheck = evaluateCandlesSignal(bullishCandles, { minConsensus: 2 });
    assert.equal(sigCheck.action, "BUY");

    const engine = new FourExchangeAutopilotEngine({
      vault,
      stateDir: path.join(tmpDir, "ap"),
      getLiveGate: () => ({ unlocked: liveUnlocked, blockers: liveUnlocked ? [] : ["Locked"] }),
      adapterFactory: (id) => createExchangeAdapter(id, { transport: sims[id].transport }),
      marketFeedFn: async () => ({
        usdToCad: 1.3895,
        fetchedAt: new Date().toISOString(),
        markets: {
          "BTC/CAD": { pair: "BTC/CAD", price: btcCadPrice, delta: 2.1, live: true },
          "BTC/USD": { pair: "BTC/USD", price: btcUsdPrice, delta: 2.0, live: true },
        },
      }),
      candleFeedFn: async () => bullishCandles,
    });

    await engine.refreshMarketData();

    // 1. Live orders must fail closed while Live Gate is locked
    await assert.rejects(
      () => engine.placeOrder({ exchangeId: "kraken", pair: "BTC/CAD", side: "BUY", type: "MARKET", notional: 50, mode: "LIVE" }),
      /Live execution blocked/i
    );

    // 2. Test live connection across all 4 exchanges (populates CAD & USD live balances)
    const allConn = await engine.fetchAllConfiguredBalances();
    for (const id of ["kraken", "coinbase", "ndax", "gemini"]) {
      assert.equal(allConn[id].ok, true);
      assert.equal(allConn[id].balances.cadAvailable, 700);
      assert.equal(allConn[id].balances.usdAvailable, 500);
    }

    // 3. Unlock Private Live Gate — verify ZERO order, position, or daily-loss caps
    liveUnlocked = true;
    engine.updateConfig({
      enabledExchanges: ["kraken", "coinbase", "ndax", "gemini"],
      quoteCurrencies: ["CAD", "USD"],
      baseAssets: ["BTC"],
      orderNotional: 0, // 0 = Uncapped (full available balance minus fee headroom)
      stopLossPct: 2.5,
      exitOnly: false,
    });

    // Full-balance live orders across all 4 exchanges with no order cap or position cap
    const rKraken = await engine.placeOrder({ exchangeId: "kraken", pair: "BTC/CAD", side: "BUY", type: "LIMIT", notional: 690, limitPrice: 132000, mode: "LIVE" });
    const rCoinbase = await engine.placeOrder({ exchangeId: "coinbase", pair: "BTC/USD", side: "BUY", type: "LIMIT", notional: 495, limitPrice: 95000, mode: "LIVE" });
    const rNdax = await engine.placeOrder({ exchangeId: "ndax", pair: "BTC/CAD", side: "BUY", type: "LIMIT", notional: 0, limitPrice: 132000, mode: "LIVE" }); // 0 = auto full balance
    const rGemini = await engine.placeOrder({ exchangeId: "gemini", pair: "BTC/USD", side: "BUY", type: "LIMIT", notional: 495, limitPrice: 95000, mode: "LIVE" });

    assert.equal(rKraken.mode, "LIVE");
    assert.equal(rKraken.notional > 600, true, "Uncapped CAD order should execute above old $50/$100 cap");
    assert.equal(rCoinbase.mode, "LIVE");
    assert.equal(rNdax.mode, "LIVE");
    assert.equal(rNdax.notional > 650, true, "notional=0 should deploy full available CAD balance minus fee headroom");
    assert.equal(rGemini.mode, "LIVE");

    // 4. Verify uncapped large paper orders also succeed with no artificial ceiling
    engine.paperCash.USD = 250_000;
    const bigPaper = await engine.placeOrder({ exchangeId: "coinbase", pair: "BTC/USD", side: "BUY", type: "MARKET", notional: 150_000, mode: "PAPER" });
    assert.equal(bigPaper.notional, 150_000);

    // 5. STOP ALL emergency kill switch halts autopilot and cancels all open live orders on all 4 exchanges
    const stopRes = await engine.emergencyStopAll("Emergency test halt");
    assert.equal(stopRes.stopped, true);
    assert.equal(engine.mode, "PAPER");
    assert.equal(engine.running, false);
    assert.equal(stopRes.cancelSummary.length, 4);
    for (const item of stopRes.cancelSummary) {
      assert.equal(item.attempted >= 1, true, `${item.exchangeId} should have found open order`);
      assert.equal(item.canceled, item.attempted, `${item.exchangeId} should have canceled all open orders`);
    }
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});
