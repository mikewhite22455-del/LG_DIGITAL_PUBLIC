import { test } from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read=name=>readFileSync(new URL(name,import.meta.url));
test('Features Adaptive Miner keeps IceRiver and pairs it with distinct GPU artwork and official NiceHash mark',()=>{
 const html=read('./features.html').toString();
 const section=html.split('id="nicehash-toolkit-preview"')[1].split('</section>')[0];
 const banner=section.split('class="nh-preview-banner"')[1].split('class="nh-preview-grid"')[0];
 assert.equal((banner.match(/img_user_miner_ae2\.jpg/g)||[]).length,1);
 assert.equal((banner.match(/gpu-pc-mining-concept\.webp/g)||[]).length,1);
 assert.doesNotMatch(banner,/miner-concept\.webp/);
 assert.match(section,/src="\/assets\/mining-partners\/nicehash\.svg"[^>]*width="180" height="30"/);
 assert.equal((section.match(/nicehash-favicon\.png/g)||[]).length,2);
 const gpu=read('./assets/brand-art/gpu-pc-mining-concept.webp');
 assert.equal(gpu.subarray(0,4).toString(),'RIFF');assert.equal(gpu.subarray(8,12).toString(),'WEBP');
 assert.ok(gpu.length>100000 && gpu.length<500000);
});
