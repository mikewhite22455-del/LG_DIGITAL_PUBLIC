import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const code=readFileSync(new URL('site-ticker-widget.js',import.meta.url),'utf8');
const ids=['bitcoin','ethereum','solana','kaspa','litecoin','dogecoin','cardano','ripple'];
const symbols=['BTC','ETH','SOL','KAS','LTC','DOGE','ADA','XRP'];
class Element{
 constructor(tag){this.tagName=tag;this.children=[];this.dataset={};this.style={setProperty(){},removeProperty(){}};this.classList={toggle:(c,v)=>this[c]=v};this.scrollWidth=1600;this.offsetWidth=100;this.hidden=false;}
 append(...c){this.children.push(...c)}
 replaceChildren(...c){this.children=[...c]}
 setAttribute(){}
 addEventListener(){}
}
const flush=()=>new Promise(r=>setImmediate(r));
function fixture(){
 let now=Date.now(),next=0;const timers=new Map(),messages=[],events={},dom={track:new Element('div'),note:new Element('div'),age:new Element('span')};
 const requests=[],parent={postMessage(msg){messages.push(msg);}};
 class FakeDate extends Date{static now(){return now}}
 const document={hidden:false,body:new Element('body'),getElementById:id=>dom[id],createElement:t=>new Element(t),addEventListener(){}};
 const ctx=vm.createContext({Date:FakeDate,URL,URLSearchParams,AbortController,document,parent,location:{search:'?currency=usd'},matchMedia:()=>({matches:false}),window:{addEventListener(name,fn){events[name]=fn}},setTimeout(fn,ms){timers.set(++next,{fn,ms});return next},clearTimeout(k){timers.delete(k)},fetch(url,opts){return new Promise((resolve,reject)=>requests.push({url,opts,resolve,reject}))}});
 vm.runInContext(code,ctx);
 const send=(currency,paused=false,snapshot=null,source=parent)=>events.message({source,data:{type:'lg-shared-ticker-settings',currency,paused,snapshot}});
 const rows=()=>ids.map((id,i)=>({id,symbol:symbols[i].toLowerCase(),current_price:100+i,last_updated:new Date(now).toISOString(),price_change_percentage_24h:i===2?null:1.2,image:'https://coin-images.coingecko.com/coins/images/1/icon.png'}));
 const answer=async(idx,data=rows())=>{requests[idx].resolve({ok:true,json:async()=>data});await flush();};
 const fail=async(idx)=>{requests[idx].reject(new Error('rate limit'));await flush()};
 const fire=(ms)=>{const t=[...timers].find(([,t])=>t.ms===ms);assert.ok(t,'timer '+ms);timers.delete(t[0]);t[1].fn();};
 const last=()=>messages.filter(x=>x.type==='lg-shared-ticker-status').at(-1);
 return {dom,requests,send,rows,answer,fail,fire,last,advance:ms=>now+=ms,now:()=>now};
}
test('fresh public cache skips duplicate network fetch; labels and pause mirror page',async()=>{
 const f=fixture(),snapshot={at:f.now(),coins:symbols.map((symbol,i)=>({symbol,price:100+i,change:1.2,image:'https://coin-images.coingecko.com/coins/images/1/icon.png',ts:f.now()}))};
 f.send('usd',false,snapshot);await flush();
 assert.equal(f.requests.length,0);
 assert.equal(f.last().coins,8);
 assert.equal(f.last().currency,'usd');
 assert.equal(f.dom.track.children.length,2);
 assert.equal(f.dom.track.children[0].children.length,8);
 f.send('usd',true,snapshot);assert.equal(f.requests.length,0);
 f.fire(300000);await flush();assert.equal(f.requests.length,1);
 assert.equal(f.requests[0].opts.credentials,'omit');
 await f.answer(0);assert.equal(f.last().stale,false);
});
test('prior successful data stays visible on a failed refresh and is marked stale',async()=>{
 const f=fixture();f.send('usd');await f.answer(0);assert.equal(f.last().coins,8);
 f.fire(300000);await f.fail(1);
 assert.equal(f.last().coins,8);assert.equal(f.last().stale,true);
 assert.equal(f.dom.age.hidden,false);assert.equal(f.dom.track.children.length,2);
 f.fire(60000);await f.answer(2);
 assert.equal(f.last().stale,false);assert.equal(f.dom.age.hidden,true);
});
test('switching currency cancels writes from older requests and never displays wrong currency',async()=>{
 const f=fixture();f.send('usd');f.send('cad');
 assert.equal(f.requests.length,2);assert.ok(f.requests[0].opts.signal.aborted);
 assert.match(f.requests[1].url,/vs_currency=cad/);
 await f.answer(0);assert.equal(f.last(),undefined);
 await f.answer(1);assert.equal(f.last().currency,'cad');assert.equal(f.last().coins,8);
 f.send('usd');assert.equal(f.dom.track.children.length,0);
 await f.fail(2);assert.equal(f.last().coins,0);assert.equal(f.last().currency,'usd');assert.equal(f.dom.note.hidden,false);
});
test('empty or expired snapshots are not presented as quotes; retry stays explicit',async()=>{
 const f=fixture();f.send('usd',false,{at:f.now()-1900000,coins:[{symbol:'BTC',price:1,ts:f.now()-1900000}]});
 await f.answer(0,[]);assert.equal(f.last().coins,0);assert.equal(f.last().stale,false);assert.match(f.dom.note.textContent,/unavailable/);
});
