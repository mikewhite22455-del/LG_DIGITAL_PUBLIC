import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync,statSync} from 'node:fs';
const read=p=>readFileSync(new URL(p,import.meta.url),'utf8');
test('launch link previews use approved mining and market research campaign assets',()=>{
 for(const [page,file] of [['index.html','og-know-your-numbers-20261224.jpg'],['share.html','og-know-your-numbers-wide-20261224.jpg'],['features.html','og-know-your-numbers-20261224.jpg'],['links.html','og-know-your-numbers-20261224.jpg'],['hashrate-lab.html','og-free-hashlab-20261224.jpg']]){
  const h=read(page);assert.ok(h.includes('https://lg-digital.ca/assets/'+file),page);
  assert.ok(statSync(new URL('assets/'+file,import.meta.url)).size>10000);
  const [width,height]=file.includes("-wide-")?[1732,908]:[1254,1254];
  assert.ok(h.includes('og:image:width" content="'+width+'"'), page);
  assert.ok(h.includes('og:image:height" content="'+height+'"'), page);
  assert.doesNotMatch(h,/og:image" content="https:\/\/lg-digital\.ca\/assets\/og-share-card\.png/);
 }
 assert.match(read('arcade-v2.html'),/og:image" content="https:\/\/lg-digital\.ca\/assets\/arcade-v2\/solo-radar\.jpg"/);
});
