import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizeMiningTicker,loadMiniMiningTicker,tickerFreshness } from './home-mining-ticker.mjs';
import { NICEHASH_PUBLIC } from './nicehash-public.mjs';
import { MAX_SNAPSHOT_AGE_MS } from './mining-snapshot-client.mjs';
const now = 1800000000000;
const meta={miningAlgorithms:[{algorithm:'SHA256',enabled:true,order:1},{algorithm:'SCRYPT',enabled:true,order:0},{algorithm:'EQUIHASH',enabled:true,order:10}]};
const stats={algos:[{a:10,r:200,o:0},{a:0,r:3000,o:100},{a:1,r:10,o:2}]};
const client=(age=0,metaAge=age)=>({lookup:async url=>url===NICEHASH_PUBLIC.miningAlgorithms?{observedAt:now-metaAge,value:meta}:{observedAt:now-age,value:stats}});
test('only fixed enabled provider algorithms matched by order; zero orders is valid',()=>assert.deepEqual(normalizeMiningTicker(meta,stats),[{name:'SHA256',rigs:10,orders:2},{name:'SCRYPT',rigs:3000,orders:100},{name:'EQUIHASH',rigs:200,orders:0}]));
test('missing, nonsensical, duplicate, inactive rows cannot fabricate values',()=>{
const bad={miningAlgorithms:[{algorithm:'SHA256',enabled:true,order:1},{algorithm:'SCRYPT',enabled:true,order:1},{algorithm:'EQUIHASH',enabled:false,order:10}]};assert.deepEqual(normalizeMiningTicker(bad,stats),[]);
assert.deepEqual(normalizeMiningTicker(meta,{algos:[{a:1,r:'12',o:-1},{a:1,r:12,o:1}]}),[]);
assert.deepEqual(normalizeMiningTicker(meta,{algos:[{a:1,r:null,o:0}]}),[{name:'SHA256',rigs:null,orders:0}]);
});
test('provider snapshot freshness, delay and expiry',async()=>{
const recent=await loadMiniMiningTicker({client:client(60000),now:()=>now});
assert.equal(tickerFreshness(recent,now),'Recent snapshot');
const delayed=await loadMiniMiningTicker({client:client(11*60000),now:()=>now});assert.equal(tickerFreshness(delayed,now),'Delayed snapshot');
assert.equal(tickerFreshness(delayed,now+MAX_SNAPSHOT_AGE_MS),'Unavailable');
});
test('too old, future, mismatched captures, unavailable reject',async()=>{
for(const c of [client(MAX_SNAPSHOT_AGE_MS+1),client(-1),client(1,11*60000),{lookup:async()=>null},{lookup:async()=>{throw Error()}}])assert.equal(await loadMiniMiningTicker({client:c,now:()=>now}),null);
});

test('direct provider response uses only two fixed public GETs, no credentials',async()=>{
 const {loadDirectMiniMiningTicker}=await import('./home-mining-ticker.mjs');
 const requests=[];
 const sample=await loadDirectMiniMiningTicker({now:()=>now,fetchImpl:async(url,opts)=>{requests.push({url,opts});return Response.json(url===NICEHASH_PUBLIC.miningAlgorithms?meta:stats);}});
 assert.equal(sample.source,'provider');assert.equal(sample.at,now);assert.equal(sample.rows.length,3);
 assert.deepEqual(requests.map(x=>x.url).sort(),[NICEHASH_PUBLIC.miningAlgorithms,NICEHASH_PUBLIC.statsCurrent].sort());
 assert.ok(requests.every(x=>x.opts.method==='GET'&&x.opts.credentials==='omit'&&x.opts.redirect==='error'));
});
test('direct provider failure or untrusted response cannot become a fresh snapshot',async()=>{
 const {loadDirectMiniMiningTicker}=await import('./home-mining-ticker.mjs');
 for(const fetchImpl of [async()=>new Response('Denied',{status:403}),async()=>new Response('<html>Denied</html>',{status:200,headers:{'content-type':'text/html'}}),async()=>Response.json({bad:true})]){
  assert.equal(await loadDirectMiniMiningTicker({now:()=>now,fetchImpl}),null);
 }
});
