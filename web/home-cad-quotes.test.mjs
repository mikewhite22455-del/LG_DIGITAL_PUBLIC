import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
const src=readFileSync(new URL('./home-center.js',import.meta.url),'utf8').split('// Read-only public CAD quotes.')[1].split('(() => {\n const bar=')[0];
const ticker='/api/v3/coins/markets', simple='/api/v3/simple/price';
async function scenario(payload, embedded=false){
 const now=Date.now(), prices={}, requests=[];
 const nodes={};let visibility,auto, click;
 function node(key){return nodes[key]??=( {textContent:'',disabled:false,href:'',setAttribute:(a,v)=>{prices[key]=v;},addEventListener:(k,fn)=>{if(k==='click')click=fn;}} );}
 const vm={
  document:{hidden:false,getElementById:node,addEventListener:(event,fn)=>{visibility=fn;},querySelector:s=>{
   if(s==='[data-gecko-market-widgets]')return embedded?{}:null;
   const id=s.split('"')[1];return {querySelector:n=>node(id+n)};
  }},
  fetch:async url=>{requests.push(url);let body=payload(new URL(url),now);return {ok:body!==null,json:async()=>body};},
  setInterval:fn=>{auto=fn;},AbortSignal
 };
 runInNewContext('// Read-only public CAD quotes.'+src,vm);
 await new Promise(r=>setImmediate(r));
 return {nodes,requests,prices,visibility,auto,click};
}
test('Home CAD cards use fresh rich market data without fallback calls',async()=>{
 const a=await scenario((u,now)=>u.pathname===ticker?['bitcoin','ethereum','zcash'].map((id,i)=>({id,current_price:100+i,last_updated:new Date(now).toISOString(),price_change_percentage_24h:1,sparkline_in_7d:{price:[1,2]}})):null);
 assert.equal(a.requests.length,1);assert.match(a.nodes['zcash.price'].textContent,/102\.00/);assert.match(a.prices['bitcoin svg path']??a.prices['bitcoinsvg path'],/L/);
 assert.equal(a.nodes['market-source'].textContent,'CoinGecko');assert.equal(typeof a.auto,'function');
});
test('CAD cards recover from an unavailable rich feed and reject stale data or wrong currencies',async()=>{
 const a=await scenario((u,now)=>{
  if(u.pathname===ticker)return null;
  if(u.pathname===simple)return {bitcoin:{cad:123,last_updated_at:Math.floor(now/1000)},ethereum:{cad:999,last_updated_at:Math.floor(now/1000)-900}};
  if(u.pathname.includes('ETH-CAD'))return {data:{base:'ETH',currency:'CAD',amount:'2100.20'}};
  if(u.pathname.includes('ZEC-CAD'))return {data:{base:'ZEC',currency:'USD',amount:'902'}};
  return null;
 });
 assert.match(a.nodes['bitcoin.price'].textContent,/123\.00/);
 assert.match(a.nodes['ethereum.price'].textContent,/2,100\.20/);
 assert.equal(a.nodes['zcash.price'].textContent,'—');
 assert.match(a.nodes['market-status'].textContent,/Some prices unavailable/);
 assert.match(a.nodes['market-source'].textContent,/CoinGecko \/ Coinbase/);
});
test('all failed quote feeds leave no synthetic prices',async()=>{
 const a=await scenario(()=>null);
 assert.equal(a.nodes['bitcoin.price'].textContent,'—');
 assert.equal(a.nodes['zcash.price'].textContent,'—');
 assert.match(a.nodes['market-status'].textContent,/unavailable/);
});

test('Official widget panel suppresses the legacy direct CAD quote fetch and timers',async()=>{
 const a=await scenario(()=>{throw new Error('duplicate direct provider call');},true);
 assert.equal(a.requests.length,0);assert.equal(a.auto,undefined);assert.equal(a.click,undefined);
});
