"use strict";

const {
  createKrakenAdapter,
  createCoinbaseAdapter,
  createNdaxAdapter,
  createGeminiAdapter,
} = require("./exchange-adapters.cjs");

/**
 * Deterministic zero-real-funds simulated exchange broker.
 * Validates signed request headers (including Coinbase CDP Bearer JWT or HMAC,
 * Kraken HMAC-SHA512, NDAX HMAC-SHA256, Gemini HMAC-SHA384), tracks orders by
 * idempotent clientOrderId, simulates USD & CAD orders, partial -> full fills,
 * cancellations, and mid-flight network drops so all 4 exchanges are certified
 * without risking real funds.
 */
function createZeroFundsExchangeSimulator(exchangeId) {
  const ordersById = new Map();
  const orderIdByClientTag = new Map();
  let seq = 1000;
  let dropNextPlaceResponse = false;

  function parseBody(req) {
    if (exchangeId === "gemini" && req.headers["X-GEMINI-PAYLOAD"]) {
      return JSON.parse(Buffer.from(req.headers["X-GEMINI-PAYLOAD"], "base64").toString("utf8"));
    }
    if (!req.body) return {};
    if (req.headers["Content-Type"] === "application/x-www-form-urlencoded") {
      return Object.fromEntries(new URLSearchParams(req.body).entries());
    }
    return JSON.parse(req.body);
  }

  function assertSignedHeaders(req) {
    if (exchangeId === "kraken") {
      if (!req.headers["API-Key"] || !req.headers["API-Sign"]) throw new Error("Missing Kraken signature headers.");
    } else if (exchangeId === "coinbase") {
      const hasJwt = typeof req.headers.Authorization === "string" && req.headers.Authorization.startsWith("Bearer ");
      const hasHmac = Boolean(req.headers["CB-ACCESS-KEY"] && req.headers["CB-ACCESS-SIGN"] && req.headers["CB-ACCESS-TIMESTAMP"]);
      if (!hasJwt && !hasHmac) {
        throw new Error("Missing Coinbase CDP JWT or HMAC signature headers.");
      }
    } else if (exchangeId === "ndax") {
      if (!req.headers["X-NDAX-API-KEY"] || !req.headers["X-NDAX-USER-ID"] || !req.headers["X-NDAX-SIGNATURE"]) {
        throw new Error("Missing NDAX signature headers.");
      }
    } else if (exchangeId === "gemini") {
      if (!req.headers["X-GEMINI-APIKEY"] || !req.headers["X-GEMINI-PAYLOAD"] || !req.headers["X-GEMINI-SIGNATURE"]) {
        throw new Error("Missing Gemini HMAC-SHA384 signature headers.");
      }
    }
  }

  function extractClientTag(body) {
    return String(body.cl_ord_id || body.client_order_id || body.ClientOrderTag || "");
  }

  function extractQuantity(body) {
    if (body.volume) return Number(body.volume);
    if (body.Quantity) return Number(body.Quantity);
    if (body.amount) return Number(body.amount);
    if (body.order_configuration?.limit_limit_gtc?.base_size) return Number(body.order_configuration.limit_limit_gtc.base_size);
    if (body.order_configuration?.market_market_ioc?.base_size) return Number(body.order_configuration.market_market_ioc.base_size);
    return 0;
  }

  function extractLimitPrice(body) {
    if (body.price) return Number(body.price);
    if (body.LimitPrice) return Number(body.LimitPrice);
    if (body.order_configuration?.limit_limit_gtc?.limit_price) return Number(body.order_configuration.limit_limit_gtc.limit_price);
    return 132500;
  }

  function isBalanceFetch(url) {
    return (
      url.endsWith("/BalanceEx") ||
      url.endsWith("/Balance") ||
      url.includes("/brokerage/accounts") ||
      url.endsWith("/GetAccountPositions") ||
      url.endsWith("/v1/balances")
    );
  }

  function isOrderCreate(url) {
    return (
      url.endsWith("/AddOrder") ||
      url.endsWith("/brokerage/orders") ||
      url.endsWith("/SendOrder") ||
      url.endsWith("/v1/order/new")
    );
  }

  function isOrderCancel(url) {
    return url.endsWith("/CancelOrder") || url.endsWith("/batch_cancel") || url.endsWith("/v1/order/cancel");
  }

  function isOrderQuery(url) {
    return (
      url.endsWith("/QueryOrders") ||
      url.includes("/orders/historical/") ||
      url.endsWith("/GetOrderStatus") ||
      url.endsWith("/v1/order/status")
    );
  }

  function isOpenOrders(url) {
    return (
      url.endsWith("/OpenOrders") ||
      url.includes("order_status=OPEN") ||
      url.endsWith("/GetOpenOrders") ||
      url.endsWith("/v1/orders")
    );
  }

  async function transport(req) {
    assertSignedHeaders(req);
    const body = parseBody(req);

    if (isBalanceFetch(req.url)) {
      return {
        ok: true,
        assets: { USD: 500, CAD: 700, BTC: 0.01 },
      };
    }

    if (isOrderCreate(req.url)) {
      const clientOrderId = extractClientTag(body);
      if (orderIdByClientTag.has(clientOrderId)) {
        const existing = ordersById.get(orderIdByClientTag.get(clientOrderId));
        return { ok: true, idempotentHit: true, order: { ...existing } };
      }

      const id = `${exchangeId.toUpperCase()}-${++seq}`;
      const qty = extractQuantity(body);
      const px = extractLimitPrice(body);
      const order = {
        orderId: id,
        clientOrderId,
        exchangeId,
        symbolSent: body.pair || body.product_id || body.symbol || String(body.InstrumentId || ""),
        status: "OPEN",
        quantity: qty,
        filledQty: 0,
        avgFillPrice: 0,
        limitPrice: px,
        feeRate: exchangeId === "ndax" ? 0.002 : 0.0025,
        feePaid: 0,
      };
      ordersById.set(id, order);
      orderIdByClientTag.set(clientOrderId, id);

      if (dropNextPlaceResponse) {
        dropNextPlaceResponse = false;
        const err = new Error("SIMULATED_NETWORK_TIMEOUT_AFTER_EXCHANGE_ACCEPT");
        err.code = "ETIMEDOUT";
        throw err;
      }

      return { ok: true, order: { ...order } };
    }

    if (isOrderCancel(req.url)) {
      const targetId = body.txid || body.order_id || (Array.isArray(body.order_ids) ? body.order_ids[0] : body.OrderId);
      const order = ordersById.get(targetId);
      if (!order) return { ok: false, error: "ORDER_NOT_FOUND" };
      if (order.status === "FILLED") return { ok: false, error: "ALREADY_FILLED", order: { ...order } };
      if (order.status === "CANCELED") return { ok: true, idempotentCancel: true, order: { ...order } };
      order.status = "CANCELED";
      return { ok: true, order: { ...order } };
    }

    if (isOpenOrders(req.url)) {
      const open = [...ordersById.values()].filter((o) => o.status === "OPEN" || o.status === "PARTIALLY_FILLED").map((o) => ({ ...o }));
      return { ok: true, openOrders: open };
    }

    if (isOrderQuery(req.url)) {
      const urlLookup = req.url.includes("/orders/historical/") ? decodeURIComponent(req.url.split("/orders/historical/")[1]) : "";
      const targetId = body.txid || body.order_id || body.OrderId || urlLookup;
      const clientTag = extractClientTag(body) || urlLookup;
      const order = ordersById.get(targetId) || (orderIdByClientTag.has(clientTag) ? ordersById.get(orderIdByClientTag.get(clientTag)) : null);
      if (!order) return { ok: false, error: "ORDER_NOT_FOUND" };
      return { ok: true, order: { ...order } };
    }

    throw new Error(`Unexpected simulated endpoint: ${req.url}`);
  }

  return {
    transport,
    simulateFill(orderId, fillQty, fillPrice) {
      const order = ordersById.get(orderId);
      if (!order) throw new Error(`Unknown simulated order ${orderId}`);
      const nextFilled = Math.min(order.quantity, Number((order.filledQty + fillQty).toFixed(8)));
      const notionalPrev = order.filledQty * order.avgFillPrice;
      const notionalNew = (nextFilled - order.filledQty) * fillPrice;
      order.avgFillPrice = Number(((notionalPrev + notionalNew) / nextFilled).toFixed(2));
      order.filledQty = nextFilled;
      order.feePaid = Number((order.filledQty * order.avgFillPrice * order.feeRate).toFixed(4));
      order.status = order.filledQty >= order.quantity ? "FILLED" : "PARTIALLY_FILLED";
      return { ...order };
    },
    armNextPlaceNetworkDrop() {
      dropNextPlaceResponse = true;
    },
    getOrderCount() {
      return ordersById.size;
    },
  };
}

const SYNTHETIC_TEST_CREDS = Object.freeze({
  kraken: { apiKey: "TEST_KRAKEN_KEY_0001", apiSecret: Buffer.from("TEST_KRAKEN_SECRET_BYTES_32CHARS").toString("base64") },
  coinbase: { apiKey: "TEST_COINBASE_KEY_0001", apiSecret: "TEST_COINBASE_SECRET_HEX_0001" },
  ndax: { userId: "900123", apiKey: "TEST_NDAX_KEY_0001", apiSecret: "TEST_NDAX_SECRET_HEX_0001" },
  gemini: { apiKey: "TEST_GEMINI_KEY_0001", apiSecret: "TEST_GEMINI_SECRET_HEX_0001" },
});

async function verifySingleExchange(exchangeId) {
  const sim = createZeroFundsExchangeSimulator(exchangeId);
  const adapter =
    exchangeId === "kraken"
      ? createKrakenAdapter({ transport: sim.transport })
      : exchangeId === "coinbase"
      ? createCoinbaseAdapter({ transport: sim.transport })
      : exchangeId === "ndax"
      ? createNdaxAdapter({ transport: sim.transport })
      : createGeminiAdapter({ transport: sim.transport });
  const creds = SYNTHETIC_TEST_CREDS[exchangeId];

  const checks = {
    order: { passed: false, detail: "" },
    fill: { passed: false, detail: "" },
    cancel: { passed: false, detail: "" },
    recovery: { passed: false, detail: "" },
    withdrawalBlock: { passed: false, detail: "" },
  };

  // Gate 0: Withdrawal endpoint must throw before touching transport
  try {
    await adapter.attemptForbiddenWithdrawal(creds);
    checks.withdrawalBlock = { passed: false, detail: "Withdrawal call was not blocked." };
  } catch (err) {
    checks.withdrawalBlock = {
      passed: /prohibited|disabled/i.test(err.message),
      detail: "Withdrawal endpoint hard-blocked in adapter.",
    };
  }

  // Gate 1: Signed USD + CAD order placement & USD/CAD balance check (zero real funds)
  const bal = await adapter.fetchBalances(creds);
  const orderCadRes = await adapter.placeOrder(
    {
      pair: "BTC/CAD",
      side: "BUY",
      type: "LIMIT",
      quantity: 0.01,
      price: 132000,
      clientOrderId: `lg_${exchangeId}_cad_0001`,
    },
    creds
  );
  const orderUsdRes = await adapter.placeOrder(
    {
      pair: "BTC/USD",
      side: "BUY",
      type: "LIMIT",
      quantity: 0.01,
      price: 95000,
      clientOrderId: `lg_${exchangeId}_usd_0001`,
    },
    creds
  );
  if (
    bal.ok &&
    bal.usdAvailable > 0 &&
    bal.cadAvailable > 0 &&
    orderCadRes.ok &&
    orderCadRes.order?.status === "OPEN" &&
    orderUsdRes.ok &&
    orderUsdRes.order?.status === "OPEN" &&
    orderCadRes.order.symbolSent !== orderUsdRes.order.symbolSent
  ) {
    checks.order = {
      passed: true,
      detail: `Signed CAD (${orderCadRes.order.symbolSent}) & USD (${orderUsdRes.order.symbolSent}) orders + balances accepted.`,
    };
  }

  // Gate 2: Fill reconciliation (partial fill -> full fill + fee & avg price math)
  const partial = sim.simulateFill(orderCadRes.order.orderId, 0.004, 131900);
  const full = sim.simulateFill(orderCadRes.order.orderId, 0.006, 132100);
  const queried = await adapter.queryOrder(
    { orderId: orderCadRes.order.orderId, clientOrderId: orderCadRes.order.clientOrderId },
    creds
  );
  const expectedAvg = Number(((0.004 * 131900 + 0.006 * 132100) / 0.01).toFixed(2));
  if (
    partial.status === "PARTIALLY_FILLED" &&
    full.status === "FILLED" &&
    queried.ok &&
    queried.order.status === "FILLED" &&
    queried.order.avgFillPrice === expectedAvg &&
    queried.order.feePaid > 0
  ) {
    checks.fill = { passed: true, detail: `Partial→Full fill reconciled at avg ${expectedAvg} (fee ${queried.order.feePaid}).` };
  }
  await adapter.cancelOrder({ orderId: orderUsdRes.order.orderId }, creds);

  // Gate 3: Cancellation (open cancel + idempotent second cancel)
  const order2Res = await adapter.placeOrder(
    {
      pair: "ETH/USD",
      side: "SELL",
      type: "LIMIT",
      quantity: 0.25,
      price: 3600,
      clientOrderId: `lg_${exchangeId}_cnl_0002`,
    },
    creds
  );
  const cancelFirst = await adapter.cancelOrder({ orderId: order2Res.order.orderId }, creds);
  const cancelSecond = await adapter.cancelOrder({ orderId: order2Res.order.orderId }, creds);
  if (
    cancelFirst.ok &&
    cancelFirst.order.status === "CANCELED" &&
    cancelSecond.ok &&
    cancelSecond.idempotentCancel === true
  ) {
    checks.cancel = { passed: true, detail: `Open order canceled cleanly (${order2Res.order.orderId}) with idempotent retry.` };
  }

  // Gate 4: Disconnect / crash recovery (mid-flight timeout -> query by clientOrderId -> zero duplicate submission)
  const recoveryTag = `lg_${exchangeId}_rcv_0003`;
  const countBefore = sim.getOrderCount();
  sim.armNextPlaceNetworkDrop();
  let timedOut = false;
  try {
    await adapter.placeOrder(
      {
        pair: "SOL/CAD",
        side: "BUY",
        type: "LIMIT",
        quantity: 2,
        price: 265,
        clientOrderId: recoveryTag,
      },
      creds
    );
  } catch (err) {
    timedOut = err.code === "ETIMEDOUT";
  }

  const openAfterDrop = await adapter.fetchOpenOrders(creds);
  const recovered = openAfterDrop.openOrders.find((o) => o.clientOrderId === recoveryTag);
  const replay = await adapter.placeOrder(
    {
      pair: "SOL/CAD",
      side: "BUY",
      type: "LIMIT",
      quantity: 2,
      price: 265,
      clientOrderId: recoveryTag,
    },
    creds
  );
  await adapter.cancelOrder({ orderId: recovered.orderId }, creds);

  if (
    timedOut &&
    recovered &&
    recovered.status === "OPEN" &&
    replay.idempotentHit === true &&
    sim.getOrderCount() === countBefore + 1
  ) {
    checks.recovery = {
      passed: true,
      detail: `Recovered ${recovered.orderId} after simulated timeout with zero duplicate orders.`,
    };
  }

  const passed = Object.values(checks).every((c) => c.passed);
  return {
    exchangeId,
    displayName: adapter.displayName,
    quotes: adapter.quotes,
    passed,
    checks,
  };
}

async function runAllExchangeVerifications() {
  const results = [];
  for (const id of ["kraken", "coinbase", "ndax", "gemini"]) {
    results.push(await verifySingleExchange(id));
  }
  return {
    mode: "ZERO_REAL_FUNDS_SIMULATION",
    verifiedAt: new Date().toISOString(),
    allPassed: results.every((r) => r.passed),
    exchanges: results,
  };
}

module.exports = {
  createZeroFundsExchangeSimulator,
  verifySingleExchange,
  runAllExchangeVerifications,
};
