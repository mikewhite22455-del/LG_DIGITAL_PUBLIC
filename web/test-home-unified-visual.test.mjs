import assert from 'node:assert/strict';
import test from 'node:test';
import {readFileSync} from 'node:fs';
const read=p=>readFileSync(new URL(p,import.meta.url),'utf8');
test('unified Home mission cards use the real production routes and explicit Paper boundary',()=>{
 const h=read('./index.html'),hero=h.match(/<section class="mining-first"[\s\S]*?<section class="mining-workspace"/)[0];
 assert.match(hero,/lg-launch-banner[\s\S]*Start here/);
 assert.equal((hero.match(/class="lg-mission-card /g)||[]).length,2);
 assert.match(hero,/lg-mission-miner[\s\S]*?href="\/hashrate-lab"/);
 assert.match(hero,/lg-mission-trader[\s\S]*?href="https:\/\/app\.lg-digital\.ca\/studio-v5\.html#trader"/);
 assert.match(hero,/Trading uses Paper Mode, not real orders/);
 assert.doesNotMatch(hero,/lg-mission-detail/);
 const nav=read('./lg61-current-nav.js'); for(const link of ['#analytics','#advisor','/how-it-works','/tools','/store/','#hashlab-payouts','/trading-desk']) assert.ok(nav.includes(link),link);
 assert.doesNotMatch(hero,/lg-launch-quick/);
 const tiles=[...h.matchAll(/<a class="mining-tool" href="([^"]+)"[^>]*><b class="mining-tool-index">(\d{2})<\/b><strong>([^<]+)<\/strong>(?:<img[^>]*>)?<\/a>/g)]; assert.equal(tiles.length,4); assert.match(h,/class="tool-nicehash-logo" src="\/assets\/mining-partners\/nicehash.svg"/); assert.deepEqual(tiles.map(x=>x[2]),['01','02','03','04']);
 assert.match(h,/id="mining" hidden/); assert.match(h,/<section class="mining-market-details home-agent-compact"/); assert.doesNotMatch(h,/<details class="mining-market-details home-agent-compact"/); assert.match(h,/Live Market Overview/); assert.match(h,/Adaptive Agent Sandbox/); assert.match(h,/class="mining-provider-strip"/);
});
