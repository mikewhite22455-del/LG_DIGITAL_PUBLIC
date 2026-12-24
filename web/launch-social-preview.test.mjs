import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync,statSync} from 'node:fs';
const read=p=>readFileSync(new URL(p,import.meta.url),'utf8');
test('launch link previews use approved mining and market research campaign assets',()=>{
 for(const [page,file] of [['index.html','og-know-your-numbers-20261224.jpg'],['share.html','og-know-your-numbers-20261224.jpg'],['features.html','og-know-your-numbers-20261224.jpg'],['links.html','og-know-your-numbers-20261224.jpg'],['hashrate-lab.html','og-free-hashlab-20261224.jpg']]){
  const h=read(page);assert.ok(h.includes('https://lg-digital.ca/assets/'+file),page);
  assert.ok(statSync(new URL('assets/'+file,import.meta.url)).size>10000);
  assert.match(h,/og:image:width" content="1254"/);
  assert.match(h,/og:image:height" content="1254"/);
  assert.doesNotMatch(h,/og:image" content="https:\/\/lg-digital\.ca\/assets\/og-share-card\.png/);
 }
 assert.match(read('arcade-v2.html'),/og:image" content="https:\/\/lg-digital\.ca\/assets\/arcade-v2\/solo-radar\.jpg"/);
});
