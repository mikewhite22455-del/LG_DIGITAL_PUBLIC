import {test} from 'node:test';
import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
const read=name=>readFileSync(new URL(name,import.meta.url),'utf8');
test('Hashrate Lab has one isolated CAD/USD-aware ticker, preserving shared look',()=>{
 const page=read('./hashrate-lab.html'),parent=read('./hashlab-ticker.js'),widget=read('./hashlab-ticker-widget.html');
 assert.match(page,/site-ticker\.css/);assert.match(page,/src="\/hashlab-ticker\.js\?v=/);assert.doesNotMatch(page,/src="\/site-ticker\.js/);
 assert.match(parent,/data-hl-currency/);assert.match(parent,/dataset\.hlCurrency==='USD'\?'usd':'cad'/);
 assert.match(parent,/setAttribute\('sandbox','allow-scripts'\)/);
 assert.match(parent,/e\.origin!=='null'/);assert.match(parent,/e\.source!==frame\.contentWindow/);
 assert.match(widget,/connect-src https:\/\/api\.coingecko\.com;/);assert.doesNotMatch(widget,/widgets\.coingecko\.com/);
});
test('public ticker feed uses fixed markets, no credentials, cancellation, stale/safe snapshots',()=>{
 const widget=read('./hashlab-ticker-widget.js');
 for(const symbol of ['BTC','ETH','SOL','KAS','LTC','DOGE','ADA','XRP'])assert.ok(widget.includes("'"+symbol+"'"));
 assert.match(widget,/credentials:'omit'/);assert.match(widget,/request!==seq\|\|current!==currency/);
 assert.match(widget,/displayCache\(true\)/);assert.match(widget,/change===null\?'N\/A'/);
 assert.match(widget,/e\.source!==parent/);assert.match(widget,/delay=60000/);
 assert.doesNotMatch(widget,/localStorage|sessionStorage|innerHTML|eval\(/);
});
