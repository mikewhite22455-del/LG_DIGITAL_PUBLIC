import assert from 'node:assert/strict';
import test from 'node:test';
import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
const context={URL};runInNewContext(readFileSync(new URL('./home-market-catalog.js',import.meta.url),'utf8'),context);
const {FALLBACK,RANK_URL,normalizeRanked}=context.LGMarketCatalog;
const record=(id,rank=1,image='https://coin-images.coingecko.com/coins/images/1/coin.png')=>({id,symbol:id,name:id,market_cap_rank:rank,image});
test('fallback includes 50 distinct real-logo market choices, explicitly not a rank',()=>{
 assert.equal(FALLBACK.length,50);assert.equal(new Set(FALLBACK.map(x=>x.id)).size,50);assert.ok(FALLBACK.every(x=>x.image.startsWith('data:image/svg+xml;base64,')&&!('rank' in x)));
 const u=new URL(RANK_URL);assert.equal(u.hostname,'api.coingecko.com');assert.equal(u.searchParams.get('per_page'),'50');assert.equal(u.searchParams.get('order'),'market_cap_desc');
});
test('rank validation rejects unsafe identifiers and image URLs, sorts and deduplicates',()=>{
 const rows=normalizeRanked([record('bitcoin',2),record('ethereum',1),record('ethereum',5),record('evil<script>',3),record('notgood',2,'https://evil.test/a.png'),record('fake',null)]);
 assert.deepEqual(Array.from(rows,x=>x.id),['ethereum','bitcoin','notgood']);assert.equal(rows[2].image,'');assert.equal(rows[0].rank,1);
});
test('catalog caps at 50, takes only provider-labelled whole ranks, never fabricates market prices',()=>{
 const all=normalizeRanked(Array.from({length:60},(_,i)=>record('coin-'+(i+1),i+1)));
 assert.equal(all.length,50);assert.equal(all[49].rank,50);assert.ok(all.every(x=>!('price' in x)));
});
