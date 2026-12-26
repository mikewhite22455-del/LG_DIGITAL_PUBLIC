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

test('same display currency defaults on Home, Store and Adaptive Miner without changing calculations',async()=>{
 const {runInNewContext}=await import('node:vm');
 const parent=read('./site-ticker.js');
 const body=parent.slice(parent.indexOf('  const validCurrency='),parent.indexOf('  let currency=')).concat('\ncurrencyFromPage()');
 const initial=(pathname,search='',saved=null)=>runInNewContext(body,{location:{pathname,search},URLSearchParams,isolated:false,sessionStorage:{getItem:()=>saved}});
 for(const path of ['/','/store/','/miner-store','/hashrate-lab']){
  assert.equal(initial(path),'usd',path);
  assert.equal(initial(path,'','cad'),'cad',path);
  assert.equal(initial(path,'?displayCurrency=USD','cad'),'usd',path);
  assert.equal(initial(path,'?displayCurrency=bad','bad'),'usd',path);
  assert.equal(runInNewContext(body,{location:{pathname:path,search:''},URLSearchParams,isolated:true,sessionStorage:{getItem:()=>{throw new Error('isolated ticker must not read storage')}}}),'usd',path);
 }
 assert.match(parent,/sessionStorage\.setItem\(preferenceKey,v\)/);
 assert.doesNotMatch(parent,/new MutationObserver/);
 assert.match(read('./hashrate-lab.html'),/data-hl-currency="CAD" aria-pressed="true"/);
 for(const path of ['./store/index.html','./hashrate-lab.html'])assert.equal((read(path).match(/<section class="ticker-bar"/g)||[]).length,1,path);
});

test('single dark ticker paints validated public quotes locally; obsolete widget is never visible or deployed',()=>{
 const parent=read('./site-ticker.js'),css=read('./site-ticker.css'),cfg=JSON.parse(read('../firebase.json')).hosting;
 assert.match(parent,/frame\.hidden=true/);
 assert.match(parent,/frame\.setAttribute\('aria-hidden','true'\)/);
 assert.match(parent,/const safe=coins>0\?sanitizeSnapshot\(snapshot\):null/);
 assert.match(parent,/render\(safe,stale\)/);
 assert.match(parent,/img\.src='\/assets\/coins\/'\+icons\[c\.symbol\]/);
 assert.match(css,/\.lg-ticker-frame\{display:none!important/);
 assert.match(css,/\.lg-ticker-viewport\{[^}]*background:#01090e/);
 assert.match(css,/\.lg-ticker-note\{[^}]*background:#01090e/);
 assert.match(read('./site-ticker-widget.html'),/color-scheme:dark;margin:0;background:#01090e/);
 for(const f of ['hashlab-ticker.js','hashlab-ticker-widget.js','hashlab-ticker-widget.html'])assert.ok(cfg.ignore.includes('**/'+f),f);
});


test('Official Links mounts the shared ticker before its shared toolbar, including a non-price loading state',()=>{
 const html=read('./links.html');
 assert.match(html,/<body class="legal-page links-page">\s*<section class="ticker-bar"[\s\S]*?Loading CoinGecko market snapshots[\s\S]*?<\/section>\s*<header class="topbar">/);
 assert.equal((html.match(/class="ticker-bar"/g)||[]).length,1);
 assert.equal((html.match(/src="\/site-ticker\.js\?v=/g)||[]).length,1);
});
