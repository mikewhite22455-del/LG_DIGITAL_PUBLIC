import test from "node:test";
import assert from "node:assert/strict";
import {
  buildBuyerLeaderboard,
  buildSellerLeaderboard,
  convertRate,
  liveMarketPriceBtc,
  rankTopOpportunities,
  scanNiceHashProfitOptimizer,
  scoreBuyerOpportunity,
  scoreSellerOpportunity,
} from "./nicehash-public.mjs";

test("seller scoring prefers higher paying with meaningful speed", () => {
  const a = scoreSellerOpportunity({
    algorithm: "A",
    title: "A",
    paying: 0.0001,
    speed: 1000,
  });
  const b = scoreSellerOpportunity({
    algorithm: "B",
    title: "B",
    paying: 0.00001,
    speed: 1000,
  });
  assert.ok(a.profitScore > b.profitScore);
});

test("buyer scoring uses live market price and unit conversion", () => {
  // pool 0.002 BTC/GH/day → 2.0 BTC/TH/day; live 1.0 BTC/TH/day → +100%
  const row = scoreBuyerOpportunity(
    {
      name: "Scrypt",
      min_price: 0.0001, // floor must not drive edge
      max_price: 1,
      min_amount: 0.005,
      min_limit: 0.01,
      max_limit: 100,
      speed_text: "TH",
    },
    { algorithm: "SCRYPT", marketPrice: 1.0, marketUnit: "TH" },
  );
  assert.equal(row.side, "buyer");
  assert.equal(row.marketPrice, 1.0);
  assert.equal(row.minPrice, 0.0001);
  assert.equal(row.poolRevenue, 2.0);
  assert.equal(row.edgePct, 100);
  assert.equal(row.buyerRevenueBasis, "normalized-sample");
  assert.equal(row.worthIt, false);
});

test("buyer without live price skips edge", () => {
  const row = scoreBuyerOpportunity(
    {
      name: "Scrypt",
      min_price: 0.001,
      max_price: 1,
      max_limit: 100,
      speed_text: "TH",
    },
    { algorithm: "SCRYPT" },
  );
  assert.equal(row.edgePct, null);
  assert.equal(row.marketPrice, null);
  assert.equal(row.worthIt, false);
});

test("convertRate and liveMarketPriceBtc helpers", () => {
  assert.equal(convertRate(0.002, "GH", "TH"), 2.0);
  assert.equal(convertRate(2.0, "TH", "GH"), 0.002);
  assert.equal(convertRate(1.0, "Sol", "TH"), null);
  assert.equal(liveMarketPriceBtc(1e-8, 1e12), 0.0001);
  assert.equal(liveMarketPriceBtc(0, 1e8), null);
});

test("leaderboards return at most 10 ranked rows", () => {
  const simple = {
    miningAlgorithms: Array.from({ length: 15 }, (_, i) => ({
      algorithm: `ALG${i}`,
      title: `Alg ${i}`,
      paying: 0.00001 * (i + 1),
      speed: 100 * (i + 1),
    })),
  };
  const top = buildSellerLeaderboard(simple, 10);
  assert.equal(top.length, 10);
  assert.equal(top[0].rank, 1);
  assert.ok(top[0].profitScore >= top[9].profitScore);

  const buy = {
    miningAlgorithms: [
      {
        name: "Scrypt",
        min_price: 0.001,
        max_price: 10,
        min_amount: 0.005,
        min_limit: 0.01,
        max_limit: 50,
        speed_text: "TH",
      },
    ],
  };
  const algorithms = {
    miningAlgorithms: [
      {
        title: "Scrypt",
        algorithm: "SCRYPT",
        marketFactor: 1e12,
        displayMarketFactor: "TH",
      },
    ],
  };
  const simpleBuy = {
    miningAlgorithms: [{ algorithm: "SCRYPT", paying: 1e-8, speed: 1 }],
  };
  const buyer = buildBuyerLeaderboard(buy, algorithms, simpleBuy, 10);
  assert.ok(buyer.length <= 10);
  assert.equal(buyer[0].rank, 1);
  assert.ok(buyer[0].marketPrice != null);
});

test("rankTopOpportunities excludes invalid scores", () => {
  const ranked = rankTopOpportunities(
    [
      { id: "x", profitScore: 3 },
      { id: "y", profitScore: 9 },
      { id: "z", profitScore: 1 },
      { id: "bad_none", profitScore: null },
      { id: "bad_nan", profitScore: Number.NaN },
      { id: "bad_inf", profitScore: Number.POSITIVE_INFINITY },
      { id: "bad_str", profitScore: "nope" },
    ],
    2,
  );
  assert.deepEqual(
    ranked.map((r) => r.id),
    ["y", "x"],
  );
  assert.equal(ranked[0].rank, 1);
  assert.equal(ranked[0].profitScore, 9);
});

test("scanNiceHashProfitOptimizer aggregates mocked public endpoints", async () => {
  const fetchFn = async (url) => {
    const u = String(url);
    if (u.includes("simplemultialgo")) {
      return {
        ok: true,
        json: async () => ({
          miningAlgorithms: [
            { algorithm: "SCRYPT", title: "Scrypt", paying: 1e-8, speed: 500 },
            { algorithm: "KAWPOW", title: "KawPow", paying: 0.0002, speed: 80 },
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
              algo: 0,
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
            {
              algorithm: "SCRYPT",
              title: "Scrypt",
              order: 0,
              enabled: true,
              marketFactor: 1e12,
              displayMarketFactor: "TH",
            },
            { algorithm: "KAWPOW", title: "KawPow", order: 1, enabled: true },
          ],
        }),
      };
    }
    if (u.includes("stats/global/current")) {
      return {
        ok: true,
        json: async () => ({
          algos: [{ a: 0, p: 0.0001, s: 500, r: 12, o: 3 }],
        }),
      };
    }
    return { ok: false, status: 404 };
  };

  const result = await scanNiceHashProfitOptimizer(fetchFn, { limit: 10 });
  assert.equal(result.source, "nicehash-public");
  assert.equal(result.sellerTop10[0].rank, 1);
  assert.ok(result.sellerTop10.length >= 1);
  assert.ok(result.buyerTop10.length >= 1);
  assert.ok(result.buyerTop10[0].marketPrice != null);
  assert.equal(result.marketsScanned.sellerAlgorithms, 2);
});
