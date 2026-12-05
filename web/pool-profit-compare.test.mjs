import test from "node:test";
import assert from "node:assert/strict";
import {
  HARDWARE_PROFILES,
  compareProfile,
  hashrateToNativeUnits,
  powerCostUsdPerDay,
} from "./pool-profit-compare.mjs";
import { MINER_PRODUCTS } from "./store.mjs";

test("Z15 Pro is in web store and compare profiles", () => {
  assert.ok(MINER_PRODUCTS.some((p) => p.id === "antminer-z15-pro"));
  assert.ok(HARDWARE_PROFILES.some((p) => p.id === "antminer-z15-pro"));
});

test("hashrate native units match Android engine", () => {
  assert.equal(hashrateToNativeUnits(840, "kSol/s"), 840_000);
  assert.equal(hashrateToNativeUnits(234, "TH/s"), 234e12);
});

test("S21 compare produces gross/net/fees/power in USD and CAD", () => {
  const profile = HARDWARE_PROFILES.find((p) => p.id === "antminer-s21-pro");
  const result = compareProfile({
    profile,
    niceHashPaying: 4.75e-11,
    viaBtcQuote: {
      coin: "BTC",
      hash_unit: "TH/s",
      unit_output_currency: 0.0201,
    },
    btcUsd: 44700,
    kwhRateUsd: 0.1,
    usdToCad: 1.38,
  });
  assert.ok(result.niceHash.grossBtcPerDay > 0);
  assert.ok(result.viaBtc);
  assert.equal(result.niceHash.powerCostUsdPerDay, powerCostUsdPerDay(3510, 0.1));
  assert.ok(Number.isFinite(result.niceHash.netCadPerDay));
  assert.ok(["NiceHash", "ViaBTC", null].includes(result.betterVenue));
});

test("GPU profile is NiceHash-only when ViaBTC coin missing", () => {
  const profile = HARDWARE_PROFILES.find((p) => p.id === "gpu-rtx-4090");
  const result = compareProfile({
    profile,
    niceHashPaying: 1e-8,
    viaBtcQuote: null,
    btcUsd: 90000,
  });
  assert.equal(result.viaBtc, null);
  assert.equal(result.betterVenue, "NiceHash");
});

test("missing a compatible provider quote does not produce a winner or a zero estimate", () => {
  const profile = HARDWARE_PROFILES.find((p) => p.id === "antminer-s21-pro");
  const result = compareProfile({
    profile, niceHashPaying: null,
    viaBtcQuote: { coin: "BTC", hash_unit: "TH/s", unit_output_currency: 0.0201 },
    btcUsd: 90_000,
  });
  assert.equal(result.niceHash, null);
  assert.notEqual(result.viaBtc, null);
  assert.equal(result.betterVenue, null);
});
