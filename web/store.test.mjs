import test from "node:test";
import assert from "node:assert/strict";
import {
  MEMBERSHIP_TIERS,
  MINER_PRODUCTS,
  addToCart,
  computeCartTotals,
  computeCryptoPaymentQuote,
  estimateMinerDaily,
  generateOrderReference,
  updateCartQuantity,
} from "./store.mjs";

test("memberships match Android app tiers with 20% annual savings", () => {
  assert.equal(MEMBERSHIP_TIERS.length, 3);
  const pro = MEMBERSHIP_TIERS.find(t => t.id === "pro");
  const elite = MEMBERSHIP_TIERS.find(t => t.id === "elite");
  assert.equal(pro.monthlyUsd, 29.99);
  assert.equal(pro.annualUsd, 287.90);
  assert.equal(elite.monthlyUsd, 79.99);
  assert.equal(elite.annualUsd, 767.90);
});

test("miner profitability calculator computes daily gross, power cost, and net", () => {
  const s21 = MINER_PRODUCTS.find(p => p.id === "antminer-s21-pro");
  const est = estimateMinerDaily(s21, { bitcoin: 100_000 }, 0.10);
  assert.equal(est.isMiningHardware, true);
  assert.equal(est.usedLivePrice, true);
  assert.ok(Math.abs(est.grossUsd - 14.2) < 0.001);
  assert.ok(Math.abs(est.powerCostUsd - 8.424) < 0.001);
  assert.ok(Math.abs(est.netDailyUsd - (14.2 - 8.424)) < 0.001);
});

test("cart enforces single membership, hardware quantities, and free shipping threshold", () => {
  let cart = [];
  cart = addToCart(cart, { sku: "membership-pro-monthly", name: "Pro", type: "membership", unitPriceUsd: 29.99 });
  cart = addToCart(cart, { sku: "membership-elite-annual", name: "Elite", type: "membership", unitPriceUsd: 767.90 });
  assert.equal(cart.length, 1);
  assert.equal(cart[0].sku, "membership-elite-annual");

  cart = addToCart(cart, { sku: "miner-bitaxe-gamma-601", name: "Bitaxe", type: "hardware", unitPriceUsd: 189 });
  let totals = computeCartTotals(cart, "canada");
  assert.equal(totals.shippingUsd, 39);
  assert.equal(totals.freeShippingUnlocked, false);

  cart = addToCart(cart, { sku: "miner-antminer-s21-pro", name: "S21 Pro", type: "hardware", unitPriceUsd: 4290 });
  totals = computeCartTotals(cart, "canada");
  assert.equal(totals.shippingUsd, 0);
  assert.equal(totals.freeShippingUnlocked, true);

  cart = updateCartQuantity(cart, "miner-bitaxe-gamma-601", -1);
  assert.equal(cart.some(i => i.sku === "miner-bitaxe-gamma-601"), false);
  assert.match(generateOrderReference(1_700_000_000_000), /^LGD-\d{6}-\d{4}$/);
});

test("computeCryptoPaymentQuote calculates real-time BTC and USDC hardware payment URIs", () => {
  const btcQuote = computeCryptoPaymentQuote(4290, "BTC", { bitcoin: 100_000 }, "LGD-261129-1001");
  assert.equal(btcQuote.asset, "BTC");
  assert.equal(btcQuote.usedLivePrice, true);
  assert.equal(btcQuote.cryptoAmountFormatted, "0.04290000");
  assert.ok(btcQuote.paymentUri.startsWith("bitcoin:bc1"));
  assert.ok(btcQuote.paymentUri.includes("amount=0.04290000"));
  assert.ok(btcQuote.paymentUri.includes("LGD-261129-1001"));

  const fallbackBtc = computeCryptoPaymentQuote(920, "BTC", {});
  assert.equal(fallbackBtc.usedLivePrice, false);
  assert.equal(fallbackBtc.cryptoAmountFormatted, "0.01000000");

  const usdcQuote = computeCryptoPaymentQuote(4290.5, "USDC", {});
  assert.equal(usdcQuote.asset, "USDC");
  assert.equal(usdcQuote.cryptoAmountFormatted, "4290.50");
  assert.ok(usdcQuote.paymentUri.startsWith("ethereum:0xA0b86991c6218b36c1d19D4a2e9Eb0cE3606eB48/transfer?"));
  assert.ok(usdcQuote.paymentUri.includes("uint256=4290500000"));
});
