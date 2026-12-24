import {test} from 'node:test';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import assert from 'node:assert/strict';
const read=name=>readFileSync(new URL(name,import.meta.url),'utf8');
const version=name=>createHash('sha256').update(read(name)).digest('hex').slice(0,16);
test('all twenty public routes use the same homepage ticker script, style, and isolated frame',()=>{
 const pages=['index','concierge','delete-account','download','enterprise','faq','features','hashrate-lab','how-it-works','links','memberships','miner-store','partners','privacy','share','terms','tools','trading-desk','videos','store/index'];
 for(const page of pages){
  const html=read('./'+page+'.html');
  assert.equal((html.match(/\/site-ticker\.js\?v=/g)||[]).length,1,page);
  assert.ok(html.includes('/site-ticker.js?v='+version('./site-ticker.js')),page);
  assert.ok(html.includes('/site-ticker.css?v='+version('./site-ticker.css')),page);
  assert.doesNotMatch(html,/src="\/hashlab-ticker\.js/,page);
 }
 for(const page of ['owner','hashcade','hashcade-terms','hashcade-privacy'])assert.doesNotMatch(read('./'+page+'.html'),/src="\/site-ticker\.js/);
 const parent=read('./site-ticker.js'),widget=read('./site-ticker-widget.html');
 assert.match(parent,/data-hl-currency/);assert.match(parent,/data-home-currency/);assert.match(parent,/curr-btn/);
 assert.match(parent,/setAttribute\('sandbox','allow-scripts'\)/);
 assert.match(parent,/e\.origin!=='null'/);assert.match(parent,/e\.source!==frame\.contentWindow/);
 assert.match(widget,/connect-src https:\/\/api\.coingecko\.com;/);assert.doesNotMatch(widget,/widgets\.coingecko\.com/);
});
test('unified ticker uses fixed public markets, safe isolated snapshots, no credentials, and retry',()=>{
 const parent=read('./site-ticker.js'),widget=read('./site-ticker-widget.js');
 for(const symbol of ['BTC','ETH','SOL','KAS','LTC','DOGE','ADA','XRP'])assert.ok(widget.includes("'"+symbol+"'"));
 assert.match(widget,/credentials:'omit'/);assert.match(widget,/request!==seq\|\|current!==currency/);
 assert.match(widget,/displayCache\(true\)/);assert.match(widget,/c\.change===null\?'N\/A'/);
 assert.match(widget,/e\.source!==parent/);assert.match(widget,/delay=60000/);
 assert.doesNotMatch(widget,/localStorage|sessionStorage|innerHTML|eval\(/);
 assert.match(parent,/lg-public-market-ticker-v2:/);assert.match(parent,/sanitizeSnapshot\(s\)/);
 assert.doesNotMatch(parent,/localStorage|innerHTML|eval\(/);
});
