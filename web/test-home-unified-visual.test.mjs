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
 for(const link of ['/hashrate-lab#hashlab-payouts','https://app.lg-digital.ca/studio-v5.html#analytics','https://app.lg-digital.ca/studio-v5.html#advisor','/how-it-works#beginner-roadmap','/tools','/store/']) assert.ok(hero.includes('href="'+link+'"'),link);
 assert.equal(hero.match(/<nav class="lg-launch-quick"[\s\S]*?<\/nav>/)[0].match(/<a\b/g).length,5);
 assert.match(h,/id="mining" hidden/); assert.match(h,/class="mining-market-details"/); assert.match(h,/class="mining-provider-strip"/);
});
