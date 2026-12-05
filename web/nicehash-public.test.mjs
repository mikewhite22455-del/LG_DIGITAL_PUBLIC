import test from "node:test";
import assert from "node:assert/strict";
import {
  buildBuyerLeaderboard,
  buildSellerLeaderboard,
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

test("buyer scoring marks positive edge as worthIt", () => {
  const row = scoreBuyerOpportunity(
    {
      name: "Scrypt",
      min_price: 0.001,
      max_price: 1,
      min_amount: 0.005,
      min_limit: 0.01,
      max_limit: 100,
      speed_text: "TH",
    },
    { algorithm: "SCRYPT" },
  );
  assert.equal(row.side, "buyer");
  assert.ok(row.edgePct != null);
  assert.equal(row.worthIt, row.edgePct > 3);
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
      {
        name: "UnknownAlgo",
        min_price: 0.5,
        max_price: 10,
        min_amount: 0.005,
        min_limit: 0.01,
        max_limit: 5,
        speed_text: "MH",
      },
    ],
  };
  const buyer = buildBuyerLeaderboard(buy, { miningAlgorithms: [] }, 10);
  assert.ok(buyer.length <= 10);
  assert.equal(buyer[0].rank, 1);
});

test("rankTopOpportunities sorts descending by profitScore", () => {
  const ranked = rankTopOpportunities(
    [
      { id: "x", profitScore: 3 },
      { id: "y", profitScore: 9 },
      { id: "z", profitScore: 1 },
    ],
    2,
  );
  assert.deepEqual(
    ranked.map((r) => r.id),
    ["y", "x"],
  );
});

test("scanNiceHashProfitOptimizer aggregates mocked public endpoints", async () => {
  const fetchFn = async (url) => {
    const u = String(url);
    if (u.includes("simplemultialgo")) {
      return {
        ok: true,
        json: async () => ({
          miningAlgorithms: [
            { algorithm: "SCRYPT", title: "Scrypt", paying: 0.0001, speed: 500 },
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
            { algorithm: "SCRYPT", title: "Scrypt", order: 0, enabled: true },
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
  assert.equal(result.marketsScanned.sellerAlgorithms, 2);
});
