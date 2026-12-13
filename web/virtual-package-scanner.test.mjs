import test from "node:test";
import assert from "node:assert/strict";
import { rankEasyMining, rankRentals, scanVirtualPackages, EASYMINING_URLS } from "./virtual-package-scanner.mjs";

test("rental listings never use static revenue or call the bid floor a cost", () => {
  const ranked = rankRentals(
    {
      miningAlgorithms: [
        { name: "SHA256", min_price: 0.0004, max_limit: 10, speed_text: "PH" },
        { name: "Scrypt", min_price: 0.003, max_limit: 5, speed_text: "GH" },
      ],
    },
    {
      miningAlgorithms: [
        { title: "SHA256", algorithm: "SHA256", marketFactor: 0 },
        { title: "Scrypt", algorithm: "SCRYPT", marketFactor: 0 },
      ],
    },
    { miningAlgorithms: [] },
    5,
  );
  assert.deepEqual(ranked.map(r=>r.algorithm), ["SCRYPT","SHA256"]);
  assert.ok(ranked.every(r=>r.costBtc === null && r.expectedRevenueBtc === null && r.profitScore === null));
  assert.equal(ranked[0].worthIt, false);
});

test("easymining EV uses 1-in-N odds", () => {
  const ranked = rankEasyMining(
    [
      {
        name: "Solo Gold",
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
  assert.equal(ranked[0].worthIt, false);
});

test("valid public feed responses return offers for both modes", async () => {
  const fetchImpl = async url => {
    if (url === EASYMINING_URLS.solo) return Response.json([{ name: "Test", price: 0.01, probability: 10, duration: 600, status:"A", available:true, currencyAlgo:{currency:"BTC",miningAlgorithm:"SHA256",blockRewardWithNhFee:3.125} }]);
    if (url === EASYMINING_URLS.shared) return Response.json({ list: [] });
    return Response.json({ miningAlgorithms: [{ name: "SHA256", min_price: 0.0004, speed_text:"PH", max_limit: 10 }] });
  };
  const rentals = await scanVirtualPackages("rentals", { fetchImpl });
  assert.equal(rentals.mode, "rentals");
  assert.ok(Array.isArray(rentals.offers));
  assert.ok(rentals.offers.length > 0);

  const easy = await scanVirtualPackages("easymining", { fetchImpl });
  assert.equal(easy.mode, "easymining");
  assert.ok(Array.isArray(easy.offers));
  assert.ok(easy.offers.length > 0);
});

test("rental HTTP and schema errors cannot display as a live empty market", async () => {
  for (const errorResponse of [
    () => Response.json({ error: "Feed unavailable" }, { status: 502 }),
    () => Response.json({ error: "Unexpected schema" }),
  ]) {
    await assert.rejects(scanVirtualPackages("rentals", { fetchImpl: async () => errorResponse() }),
      /Rental feed HTTP|Invalid rental feed/);
  }
});

test("odds, settlement currency, fee-adjusted reward and availability must be explicit", () => {
  const good = {name:"Fixture",price:0.05,probability:10,duration:3600,available:true,status:"A",
    currencyAlgo:{currency:"BTC",miningAlgorithm:"SHA256",blockRewardWithNhFee:3.125}};
  for (const key of ["price","probability","duration","available","status","currencyAlgo"]) {
    assert.deepEqual(rankEasyMining([{...good,[key]:undefined}],{}),[]);
  }
  for (const probability of [0,0.1,-2,NaN,Infinity,true]) {
    assert.deepEqual(rankEasyMining([{...good,probability}],{}),[]);
  }
  for (const change of [{currency:"DOGE"},{currency:null},{blockRewardWithNhFee:null,blockReward:99}]) {
    assert.deepEqual(rankEasyMining([{...good,currencyAlgo:{...good.currencyAlgo,...change}}],{}),[]);
  }
  assert.deepEqual(rankEasyMining([],{list:[{currencyAlgoTicket:good}]}),[]);
  assert.throws(()=>rankEasyMining({error:"invalid"},{}));
  assert.equal(rankEasyMining([good],{})[0].expectedRevenueBtc,0.3125);
});
