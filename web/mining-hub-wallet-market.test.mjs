import test from "node:test";
import assert from "node:assert/strict";
import {
  fetchTwoMinersWallet, fetchTwoMinersMarketQuote, twoMinersMarketQuoteUsable,
  twoMinersWalletMarketValue, withTwoMinersWalletQuote, TWOMINERS_COINS,
} from "./mining-hub-live.mjs";
const now = Date.UTC(2026, 0, 1);
const fixtureAddress = "fixture-wallet-01"; // Synthetic only; never queried on the network.
const pool = {
  stats: { balance: 12345678, paid: 4000000 }, "24hreward": 4500000,
  config: { minPayout: 10000000 }, currentHashrate: 900000, hashrate: 800000,
  workersOnline: 1, workersOffline: 1, workers: {
    "fixture-worker": { hr: 900000, hr2: 800000, offline: false },
    "fixture-offline": { hr: 0, hr2: 300000, offline: true },
  },
};
const reply = payload => ({ ok: true, json: async () => payload });
const quote = { source: "CoinGecko", marketId: "zcash", cad: 400, usd: 300, lastUpdatedAt: now };
test("wallet ledger uses timestamped direct market quotes for both fiat currencies without FX", async () => {
  const calls = [];
  const wallet = await fetchTwoMinersWallet("zec", fixtureAddress, {
    now: () => now, usdToCad: 999, fetchImpl: async (url, opts) => {
      calls.push({url, opts});
      return reply(url.includes("2miners.com") ? pool : { zcash: { usd: 300, cad: 400, last_updated_at: now/1000 } });
    },
  });
  assert.equal(wallet.unpaidCoin, 0.12345678);
  assert.equal(wallet.paidCoin, 0.04);
  assert.equal(wallet.reward24hCoin, 0.045);
  assert.equal(wallet.unpaidCad, 49.38);
  assert.equal(wallet.unpaidUsd, 37.04);
  assert.equal(wallet.reward24hCad, 18);
  assert.equal(wallet.reward24hUsd, 13.5);
  assert.equal(wallet.workersOnline, 1);
  assert.equal(wallet.workersOffline, 1);
  assert.equal(wallet.workers[0].name, "fixture-worker");
  assert.equal(wallet.workers[0].hrText, "900.00 kSol/s");
  assert.equal(wallet.marketQuote.source, "CoinGecko");
  const market = calls.find(x => x.url.includes("coingecko"));
  assert.ok(market && !market.url.includes(fixtureAddress));
  assert.equal(market.opts.method, "GET");
  assert.equal(market.opts.credentials, "omit");
  assert.equal(market.opts.redirect, "error");
  assert.equal(calls.length, 2);
});
test("all seven pool coins map to explicit CoinGecko ids", async () => {
  const ids = { zec:"zcash", kas:"kaspa", etc:"ethereum-classic", rvn:"ravencoin", erg:"ergo", flux:"flux", ckb:"nervos-network" };
  assert.deepEqual(TWOMINERS_COINS.map(x=>x.id).sort(), Object.keys(ids).sort());
  for (const [coin, marketId] of Object.entries(ids)) {
    let called = false;
    const q = await fetchTwoMinersMarketQuote(coin, {now:()=>now,fetchImpl:async url=>{
      called = true;
      const u = new URL(url);
      assert.equal(u.origin, "https://api.coingecko.com");
      assert.equal(u.searchParams.get("ids"),marketId);
      assert.equal(u.searchParams.get("vs_currencies"),"cad,usd");
      assert.equal(u.searchParams.get("include_last_updated_at"),"true");
      return reply({[marketId]:{cad:2,usd:1,last_updated_at:now/1000}});
    }});
    assert.ok(called);
    assert.equal(q.marketId, marketId);
  }
  for (const coin of ["__proto__","constructor","unknown"]) assert.equal(await fetchTwoMinersMarketQuote(coin,{fetchImpl:()=>{throw Error("Unexpected request")}}),null);
});
test("stale, future, malformed, or mismatched quotes fail closed", async () => {
  for(const q of [
    {...quote,lastUpdatedAt:now-900001}, {...quote,lastUpdatedAt:now+120001},
    {...quote,cad:0}, {...quote,usd:NaN}, {...quote,usd:"300"},
    {...quote,source:"reference"}, {...quote,marketId:"bitcoin"},
    {...quote,lastUpdatedAt:null}, null,
  ]) assert.equal(twoMinersMarketQuoteUsable(q,"zec",now),false);
  assert.equal(twoMinersMarketQuoteUsable({...quote,lastUpdatedAt:now-900000},"zec",now),true);
  assert.equal(twoMinersMarketQuoteUsable({...quote,lastUpdatedAt:now+120000},"zec",now),true);
  assert.equal(await fetchTwoMinersMarketQuote("zec",{now:()=>now,fetchImpl:async()=>reply({zcash:{cad:1,usd:1,last_updated_at:(now-901000)/1000}})}),null);
  assert.equal(await fetchTwoMinersMarketQuote("zec",{now:()=>now,fetchImpl:async()=>reply({zcash:{cad:1,usd:1,last_updated_at:"1767225600"}})}),null);
});
test("quote provider failure preserves raw amounts and worker data without showing fake fiat", async () => {
  const wallet=await fetchTwoMinersWallet("zec",fixtureAddress,{now:()=>now,fetchImpl:async url=>{
    if(url.includes("coingecko")) throw Error("Fixture provider unavailable");
    return reply(pool);
  }});
  assert.equal(wallet.unpaidCoin,0.12345678);
  assert.equal(wallet.reward24hCoin,0.045);
  assert.equal(wallet.workers.length,2);
  assert.equal(wallet.marketQuote,null);
  for(const k of ["unpaidUsd","unpaidCad","reward24hUsd","reward24hCad"]) assert.equal(wallet[k],null);
});
test("legacy backend fiat is overwritten; display rejects expired valuation", () => {
  const legacy={coin:"zec",unpaidCoin:0.12345678,reward24hCoin:0.045,unpaidCad:4.42,unpaidUsd:3.12,reward24hCad:2,reward24hUsd:1,workers:[{name:"fixture-worker"}]};
  const stale=withTwoMinersWalletQuote(legacy,null,now);
  assert.equal(stale.unpaidCad,null);
  assert.equal(stale.reward24hUsd,null);
  assert.deepEqual(stale.workers,legacy.workers);
  const fresh=withTwoMinersWalletQuote(legacy,quote,now);
  assert.equal(fresh.unpaidCad,49.38);
  assert.equal(fresh.unpaidUsd,37.04);
  assert.equal(twoMinersWalletMarketValue(fresh,"unpaidCoin","CAD",now),49.382712);
  assert.equal(twoMinersWalletMarketValue(fresh,"unpaidCoin","CAD",now+900001),null);
  assert.equal(twoMinersWalletMarketValue(fresh,"unpaidCoin","usd",now),null);
});
test("missing or invalid raw wallet balances are unknown, not fake zero", async()=>{
  const wallet=await fetchTwoMinersWallet("zec",fixtureAddress,{now:()=>now,fetchImpl:async url=>reply(url.includes("coingecko")?{zcash:{cad:400,usd:300,last_updated_at:now/1000}}:{stats:{paid:"",balance:null},"24hreward":-1})});
  assert.equal(wallet.unpaidCoin,null); assert.equal(wallet.reward24hCoin,null); assert.equal(wallet.paidCoin,null);
  assert.equal(wallet.unpaidCad,null); assert.equal(wallet.reward24hCad,null); assert.equal(wallet.payoutProgressPct,null);
});
test("unsupported coin and malformed wallet are rejected without calls",async()=>{
  let called=false;const fetchImpl=()=>{called=true;throw Error("Unexpected");};
  await assert.rejects(()=>fetchTwoMinersWallet("unsupported",fixtureAddress,{fetchImpl}),{statusCode:400});
  await assert.rejects(()=>fetchTwoMinersWallet("zec","../invalid",{fetchImpl}),{statusCode:400});
  assert.equal(called,false);
});
