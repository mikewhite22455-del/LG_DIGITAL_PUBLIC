import test from "node:test";
import assert from "node:assert/strict";
import { rankEasyMining, rankRentals, scanVirtualPackages } from "./virtual-package-scanner.mjs";

test("rental rank uses live price with unit-converted pool hint", () => {
  const ranked = rankRentals(
    {
      miningAlgorithms: [
        { name: "SHA256", min_price: 0.0004, max_limit: 10, speed_text: "PH" },
        { name: "Scrypt", min_price: 0.003, max_limit: 5, speed_text: "TH" },
      ],
    },
    {
      miningAlgorithms: [
        {
          title: "SHA256",
          algorithm: "SHA256",
          marketFactor: 1e15,
          displayMarketFactor: "PH",
        },
        {
          title: "Scrypt",
          algorithm: "SCRYPT",
          marketFactor: 1e12,
          displayMarketFactor: "TH",
        },
      ],
    },
    {
      miningAlgorithms: [
        { algorithm: "SHA256", paying: 4e-10 },
        // live = 1e-8 * 1e12 / 1e8 = 0.1 BTC/TH/day; hint 0.002 GH → 2.0 TH → huge edge
        { algorithm: "SCRYPT", paying: 1e-8 },
      ],
    },
    5,
  );
  assert.ok(ranked.length >= 1);
  assert.equal(ranked[0].algorithm, "SCRYPT");
  assert.equal(ranked[0].worthIt, true);
  assert.ok(ranked[0].expectedEdgePct > 3);
});

test("easymining EV uses 1-in-N odds", () => {
  const ranked = rankEasyMining(
    [
      {
        name: "Team Gold",
        price: 0.05,
        probability: 10,
        duration: 14400,
        available: true,
        status: "A",
        currencyAlgo: {
          currency: "BTC",
          miningAlgorithm: "SHA256ASICBOOST",
          blockReward: 3.125,
          blockRewardWithNhFee: 3.125,
        },
      },
    ],
    { list: [] },
    5,
  );
  assert.equal(ranked.length, 1);
  assert.ok(ranked[0].expectedRevenueBtc > ranked[0].costBtc);
  assert.equal(ranked[0].worthIt, true);
});

test("live public scan returns offers for both modes", async () => {
  const rentals = await scanVirtualPackages("rentals");
  assert.equal(rentals.mode, "rentals");
  assert.ok(Array.isArray(rentals.offers));
  assert.ok(rentals.offers.length > 0);

  const easy = await scanVirtualPackages("easymining");
  assert.equal(easy.mode, "easymining");
  assert.ok(Array.isArray(easy.offers));
  assert.ok(easy.offers.length > 0);
});
