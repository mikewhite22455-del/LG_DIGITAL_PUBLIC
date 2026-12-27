import assert from 'node:assert/strict';
import test from 'node:test';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
const read=p=>readFileSync(new URL(p,import.meta.url),'utf8');
const src=read('./lg61-current-nav.js');
const expected=['/','/features','/partners','/links','/share','/enterprise','/hashrate-lab','/tools','/trading-desk','/hashcade','/store/','/miner-store','/memberships','/download','/how-it-works','/videos','/concierge','/faq','/privacy','/terms','/delete-account'];
const paths=['/','/hashrate-lab','/hashrate-lab.html','/hashcade','/tools','/store/','/trading-desk','/memberships','/privacy'];
function render(pathname){
 const nodes=new Map;let markup='',inserted=false;
 const node=name=>{if(nodes.has(name))return nodes.get(name);const n={dataset:{},classList:{add(){}},style:{},hidden:false,addEventListener(){},querySelectorAll(){return []},querySelector(x){return node(x)},setAttribute(){},insertAdjacentElement(pos,el){assert.equal(pos,'afterend');assert.equal(el,nav);inserted=true},focus(){},prepend(){assert.fail('Expected header after existing ticker')}};nodes.set(name,n);return n};
 const nav=node('nav');Object.defineProperty(nav,'innerHTML',{set(v){markup=v}});
 const d={getElementById(id){if(id==='lg61-site')return null;return node(id)},createElement(){return nav},querySelector(s){return s==='.ticker-bar'?node('ticker'):null},querySelectorAll(){return []},addEventListener(){},body:node('body')};
 const w={addEventListener(){}};
 Function('document','window','location',src)(d,w,{pathname,search:''});
 assert.equal(inserted,true);return markup;
}
for(const p of paths) test('Public website two-row navigation '+p,()=>{
 const markup=render(p);
 assert.equal((markup.match(/class="public-site-row"/g)||[]).length,1);
 assert.match(markup,/public-title[\s\S]*lg_digital_emblem\.png[\s\S]*<strong>LG DIGITAL<\/strong>/);
 assert.match(markup,/public-play" href="https:\/\/play\.google\.com\/store\/apps\/details\?id=com\.aistudio\.lgdigital\.kxrmqp"/);
 assert.match(markup,/public-store" href="\/store\/"/);
 assert.match(markup,/data-public-currency="CAD"/);assert.match(markup,/data-public-currency="USD"/);
 assert.match(markup,/public-login" href="https:\/\/app\.lg-digital\.ca\/studio-v5\.html"/);
 assert.match(markup,/public-menu-trigger"[\s\S]*aria-expanded="false"/);assert.match(markup,/id="public-menu-query"/);
 const menu=markup.match(/<section class="public-menu-panel"[\s\S]*?<\/section>/)[0];
 assert.equal((menu.match(/<details class="public-menu-group"/g)||[]).length,5);
 assert.doesNotMatch(menu,/<details[^>]+\bopen\b/);
 assert.deepEqual([...menu.matchAll(/<a href="([^"]+)"/g)].map(x=>x[1]),expected);
 assert.doesNotMatch(menu,/app\.lg-digital\.ca|#analytics|#advisor|data-site-panel|Member App/);
 assert.doesNotMatch(markup,/lg61-site-bottom|lg61-site-subtrack/);
});
test('All public standard pages load the exact content-versioned navigation; isolated game and owner do not',()=>{
 const pages=['index','concierge','delete-account','download','enterprise','faq','features','hashrate-lab','how-it-works','links','memberships','miner-store','partners','privacy','share','terms','tools','trading-desk','videos','store/index'];
 const files=['lg61-current-nav.css','lg61-current-nav.js'];
 for(const page of pages)for(const f of files){
  const version=createHash('sha256').update(read('./'+f)).digest('hex').slice(0,16);
  assert.ok(read('./'+page+'.html').includes('/'+f+'?v='+version+'"'),page+' '+f);
 }
 for(const page of ['hashcade','hashcade-privacy','hashcade-terms','owner'])assert.doesNotMatch(read('./'+page+'.html'),/lg61-current-nav\.(css|js)/);
});
test('Actual section IDs and public pool payout mount remain present',()=>{
 const hl=read('./hashrate-lab.html'),tools=read('./tools.html');
 assert.ok(hl.includes('hashlab-payouts/mount-public.mjs'));
 for(const id of ['hashlab-payouts','hl-strategy-lab','hl-virtual-studio','hl-movers','hl-asics'])assert.ok(hl.includes('id="'+id+'"'));
 for(const id of ['position-size','canadian-tax','exchange-fees','screen-recorder'])assert.ok(tools.includes('id="'+id+'"'));
});
