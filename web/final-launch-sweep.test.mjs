import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read=f=>readFileSync(new URL(f,import.meta.url),'utf8');
test('old store and cart paths lead to the current quote-only catalog',()=>{
 const h=JSON.parse(read('../firebase.json')).hosting;
 assert.ok(h.ignore.includes('**/miner-store.html'));
 for(const source of ['/miner-store','/miner-store.html'])assert.deepEqual(h.redirects.find(r=>r.source===source),{source,destination:'/store/',type:302});
 assert.ok(!h.rewrites.some(r=>r.destination==='/miner-store.html'));
 for(const file of ['index.html','features.html','download.html','concierge.html','faq.html','videos.html']){const s=read(file);assert.match(s,/href="\/store\/" class="header-store-link"/);assert.doesNotMatch(s,/id="checkout-modal"|id="open-cart-btn"|\/features\?openCart=1|live execution desk/);}
 const app=read('app.js');assert.match(app,/function openCartDrawer\(\)[\s\S]{0,550}location.assign\("\/store\/"\)/);assert.match(app,/function handleCheckoutSubmit\(event\)[\s\S]{0,300}location.assign\("\/store\/"\)/);
 assert.match(read('store/shop.js'),/No payment is taken here/);assert.match(read('store/shop.js'),/oldCategory/);
});
test('free public checklist downloads without requesting personal data or network submission',()=>{const s=read('lead-funnel.js');assert.match(s,/NO SIGNUP/);assert.match(s,/Download Free Checklist/);assert.doesNotMatch(s,/localStorage|fetch\(|type\s*=\s*"email"|Founder Pass|6-Exchange Live API/);});
test('public membership and share links no longer promote legacy or unverified offers',()=>{assert.match(read('links.html'),/Compare LG Digital Memberships/);assert.doesNotMatch(read('links.html'),/Founder Pass|\$299|risk-free/);const store=read('store/index.html');assert.doesNotMatch(store,/href="\/#(?:features|memberships|download)"/);assert.match(read('memberships.html'),/C\$15\.99/);assert.match(read('memberships.html'),/C\$39\.99/);});
