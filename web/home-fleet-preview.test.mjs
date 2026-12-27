import test from 'node:test';import assert from 'node:assert/strict';import {readFileSync} from 'node:fs';
test('homepage shows anonymized rounded preview and simulated white line, not live account',()=>{
 const html=readFileSync(new URL('./index.html',import.meta.url),'utf8');
 const section=html.match(/<section class="home-mining-mini home-fleet-preview"[\s\S]*?<\/section>/)?.[0];
 assert.ok(section);assert.match(section,/DEMO · NOT LIVE/);assert.match(section,/Illustrative trend/);assert.match(section,/not recorded history/);assert.match(section,/stroke="#ffffff"/);
 assert.match(section,/href="https:\/\/app\.lg-digital\.ca\/studio-v5\.html#miner"/);
 assert.doesNotMatch(section,/t[13][1-9A-HJ-NP-Za-km-z]{33}/);assert.doesNotMatch(section,/api\/accounts\/|data-home-mining-ticker|workerName/);
 assert.doesNotMatch(html,/src="\/home-mining-ticker.mjs/);
});
