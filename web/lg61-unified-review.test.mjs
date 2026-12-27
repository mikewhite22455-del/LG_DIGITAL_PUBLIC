import assert from 'node:assert/strict';
import test from 'node:test';
import {readFileSync} from 'node:fs';
const src=readFileSync(new URL('./lg61-current-nav.js',import.meta.url),'utf8');
const paths=['/','/hashrate-lab','/hashrate-lab.html','/hashcade','/tools','/store/','/trading-desk','/memberships','/privacy'];
for(const p of paths) test('Unified five-tab navigation '+p,()=>{
 const nodes=new Map;let markup='';const node=name=>{if(nodes.has(name))return nodes.get(name);let n={dataset:{},classList:{add(){},toggle(){}},style:{},hidden:false,addEventListener(){},querySelectorAll(){return []},querySelector(x){return node(x)},setAttribute(){},insertAdjacentElement(){},focus(){}};nodes.set(name,n);return n;};
 const nav=node('nav');Object.defineProperty(nav,'innerHTML',{set(v){markup=v}});
 const d={getElementById(id){if(id==='lg61-site')return null;return node(id)},createElement(){return nav},querySelector(){return null},body:node('body')};d.body.insertBefore=()=>{};
 const w={matchMedia(){return {matches:true,addEventListener(){}}},addEventListener(){}};
 Function('document','window','location','history',src)(d,w,{pathname:p,hash:''},{replaceState(){}});
 const bottom=markup.match(/<nav class="lg61-site-bottom".*?<\/nav>/)[0],sub=markup.match(/<nav class="lg61-site-subtrack".*?<\/nav>/)?.[0]||"";
 if(p==="/"||p==="/command")assert.equal(sub,"","Home has no redundant Welcome row");
 assert.deepEqual([...bottom.matchAll(/<small>(.*?)<\/small>/g)].map(x=>x[1]),['Start','Trade','Miner','Portfolio','AI']);
 assert.ok(bottom.includes('href="/hashrate-lab"')&&bottom.includes('studio-v5.html#analytics')&&bottom.includes('studio-v5.html#advisor'));
 if(p.includes('hashrate-lab'))assert.ok(sub.includes('href="#hashlab-payouts"'));
 if(p==='/hashcade')assert.ok(!sub.includes('data-site-panel')&&sub.includes('href="/tools#position-size"'));
 if(p==='/tools')assert.ok(sub.includes('data-site-panel="position-size"'));
});
test('Actual section IDs and public pool payout mount remain present',()=>{
const hl=readFileSync(new URL('./hashrate-lab.html',import.meta.url),'utf8'),tools=readFileSync(new URL('./tools.html',import.meta.url),'utf8');
assert.ok(hl.includes('hashlab-payouts/mount-public.mjs'));
for(const id of ['hashlab-payouts','hl-strategy-lab','hl-virtual-studio','hl-movers','hl-asics'])assert.ok(hl.includes('id="'+id+'"'));
for(const id of ['position-size','canadian-tax','exchange-fees','screen-recorder'])assert.ok(tools.includes('id="'+id+'"'));
});
