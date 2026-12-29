import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import {fileURLToPath} from "node:url";
import vm from "node:vm";
const root=path.dirname(fileURLToPath(import.meta.url));
const src=fs.readFileSync(path.join(root,"partners.js"),"utf8");
class Element {
  constructor(tag){this.tagName=tag;this.children=[];this.className="";this.textContent="";this.events={};this.classList={add:c=>this.className+=(this.className?" ":"")+c};}
  appendChild(x){x.parent=this;this.children.push(x)}
  replaceChildren(){this.children=[]}
  addEventListener(name,fn){this.events[name]=fn}
  remove(){this.parent.children=this.parent.children.filter(x=>x!==this)}
}
const ids=["eco-exchanges","eco-tax-wallets","eco-canadian","eco-mining"];
function sandbox(data){
 const containers=Object.fromEntries(ids.map(id=>[id,new Element("div")]));
 const doc={getElementById:id=>containers[id]||null,createElement:name=>new Element(name),addEventListener(){}};
 const ctx=vm.createContext({document:doc,window:{},fetch:async()=>({ok:!!data,json:async()=>data}),console});
 vm.runInContext(src+"\n;globalThis.review={hydrateEcosystem,renderChipBucket};",ctx);
 return {containers,review:ctx.review};
}
test("all 24 fallback placements have local real artwork, accessible labels, no network images",async()=>{
 const {containers,review}=sandbox(); await review.hydrateEcosystem();
 let count=0;
 for(const c of Object.values(containers)){
  for(const chip of c.children){
   const plate=chip.children[0],img=plate.children[0],caption=plate.children[1];
   assert.equal(img.tagName,"img",chip.title);
   assert.ok(fs.statSync(path.join(root,img.src)).size>0,chip.title);
   assert.ok(img.alt===chip.title || (!caption.hidden && caption.textContent===chip.title));
   assert.ok(img.src.startsWith("/assets/"));
   assert.equal(chip.children.length,1); count++;
  }
 }
 assert.equal(count,24);
 assert.deepEqual(containers["eco-exchanges"].children.map(chip=>chip.title),["Kraken Pro","Ndax"]);
});
test("hydration retains official partner flag and exchange filters; missing logo falls back safely",async()=>{
 const {containers,review}=sandbox({partners:[{id:"ndax",name:"NDAX Canada",affiliateActive:true},{id:"coinbase",name:"Coinbase Advanced",affiliateActive:true},{id:"kucoin",name:"KuCoin",affiliateActive:true},{id:"unapproved",name:"Unapproved",affiliateActive:true}],miningPoolPartners:[{id:"viabtc",name:"ViaBTC",affiliateActive:true}]});await review.hydrateEcosystem();
 const exchange=containers["eco-exchanges"].children;
 assert.equal(exchange.length,1); assert.equal(exchange[0].title,"NDAX Canada");
 assert.equal(exchange[0].children[1].textContent,"Partner");
 assert.equal(containers["eco-mining"].children[0].children[1].textContent,"Partner");
 review.renderChipBucket("eco-exchanges",[{id:"new_future_vendor",name:"New vendor"}]);
 const plain=containers["eco-exchanges"].children[0].children[0];
 assert.equal(plain.children[0].textContent,"New vendor");
 review.renderChipBucket("eco-exchanges",["Kraken Pro","Ndax"]);
 const logo=containers["eco-exchanges"].children[1].children[0];
 assert.equal(logo.children[1].hidden,true); logo.children[0].events.error();
 assert.equal(logo.children[0].hidden,false);
});
