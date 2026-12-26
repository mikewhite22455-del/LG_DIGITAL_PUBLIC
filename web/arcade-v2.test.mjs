import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
const read=p=>readFileSync(new URL(p,import.meta.url),'utf8');
test('arcade game engine remains isolated; separate solo telemetry is narrowly authorized',()=>{
 const h=read('./arcade-v2.html'),cfg=JSON.parse(read('../firebase.json')).hosting;
 const script=h.match(/<script type="module">([\s\S]*?)<\/script>/)[1];
 const hash=createHash('sha256').update(script).digest('base64');
 const policy=cfg.headers.find(x=>x.regex?.includes('hashcade|arcade-v2')).headers.find(x=>x.key==='Content-Security-Policy').value;
 assert.ok(policy.includes("script-src 'sha256-"+hash+"'"));
 const monitor=h.match(/<script type="module" id="hc-monitor-script">([\s\S]*?)<\/script>/)[1];
 assert.ok(policy.includes("'sha256-"+createHash('sha256').update(monitor).digest('base64')+"'"));
 const allowed=["https://solo-ethw.2miners.com/api/stats","https://solo-etc.2miners.com/api/stats","https://solo-kas.2miners.com/api/stats","https://solo-erg.2miners.com/api/stats","https://solo-nexa.2miners.com/api/stats","https://solo-zec.2miners.com/api/stats","https://solo-rvn.2miners.com/api/stats","https://solo-zeph.2miners.com/api/stats","https://solo-xna.2miners.com/api/stats","https://solo-mwc.2miners.com/api/stats","https://solo-grin.2miners.com/api/stats","https://solo-ae.2miners.com/api/stats","https://solo-ckb.2miners.com/api/stats","https://solo-bch.2miners.com/api/stats","https://solo-beam.2miners.com/api/stats","https://solo-prl.2miners.com/api/stats","https://solo-zec.2miners.com/api/accounts/","https://solo-etc.2miners.com/api/accounts/","https://solo-ethw.2miners.com/api/accounts/","https://api.coingecko.com/api/v3/coins/markets"];
 assert.deepEqual(policy.match(/connect-src ([^;]+)/)[1].split(' '),allowed);
 assert.match(monitor,/credentials:"omit"/);assert.match(monitor,/redirect:"error"/);assert.match(monitor,/method:"GET"/);assert.doesNotMatch(monitor,/localStorage|sessionStorage|apiSecret|postMessage|WebSocket|sendBeacon/);
 assert.match(h,/LIVE SOLO MONITOR/);assert.match(h,/REAL BLOCK HIT/);assert.match(monitor,/lastBlocks!==null&&count>lastBlocks/);assert.doesNotMatch(monitor,/hc-credits-value|creditLedger|awardCredits|spinWheel|placeBet/);assert.match(h,/separate from virtual credits/);
 for(const key of ["form-action 'none'","frame-ancestors 'none'","sandbox allow-scripts"])assert.ok(policy.includes(key));
 assert.doesNotMatch(policy,/allow-same-origin|unsafe-eval/);
 const tickerTag='<script defer src="/site-ticker.js?v='+createHash('sha256').update(read('./site-ticker.js')).digest('hex').slice(0,16)+'"></script>';assert.equal(h.split(tickerTag).length,2);assert.doesNotMatch(h.replace(tickerTag,''),/<form\b|<iframe\b|<script[^>]*src=|<a[^>]*href=["']https?:|signup\?refer=/i);
 assert.doesNotMatch(script,/\b(?:fetch|XMLHttpRequest|WebSocket|sendBeacon)\s*\(/);
 assert.match(h,/PAPER ONLY/);assert.match(h,/\$0 Cash Value/);
 for(const id of ['slots','wheel','plinko','mines','pickem','tracker'])assert.match(h,new RegExp('data-hc-tab="'+id+'"'));
 for(const src of ['mining-partners/nicehash.svg','mining-partners/2miners.svg','mining-partners/ckpool.svg','mining-partners/publicpool.png','mining-partners/mrr.png','assets/android/lg_digital_emblem.png'])assert.ok(h.includes(src));
 assert.doesNotMatch(h,/ecosystem-partners\/(ndax|kraken)\.png/);assert.match(monitor,/Rented from MiningRigRentals/);assert.equal(cfg.rewrites.find(x=>x.source==='/hashcade').destination,'/arcade-v2.html');
 assert.ok(cfg.ignore.includes('**/hashcade*'));
});


test('all arcade provider cards use full unclipped logo plates and matching internal directory links',()=>{
 const h=read('./arcade-v2.html'),directory=read('./solo-monitor.html');
 for(const id of ['nicehash','2miners','ckpool','publicpool','mrr','kryptex']){
  assert.match(h,new RegExp('href="/solo-monitor.html#provider-'+id+'"[^>]*class="hc-provider-mark"><span class="hc-ribbon-logo-plate(?: is-light)?"><img'));
  assert.match(directory,new RegExp('id="provider-'+id+'" href="https://[^"]+" target="_blank" rel="noopener noreferrer"'));
 }
 assert.match(h,/class="hc-provider-mark hc-provider-planned"><span class="hc-ribbon-logo-plate"><img src="\/assets\/android\/lg_digital_emblem.png"/);
 assert.doesNotMatch(h,/href="\/solo-monitor\.html#provider-lgpool"/);
 assert.match(h,/object-fit:contain;object-position:center;aspect-ratio:auto/);
 assert.match(h,/grid-template-columns:repeat\(2,minmax\(0,1fr\)\)/);
});


test('first visit enters the solo setup, then the same arcade keeps the read-only HUD',()=>{
 const h=read('./arcade-v2.html'),d=read('./solo-monitor.html');const monitor=h.match(/<script type="module" id="hc-monitor-script">([\s\S]*?)<\/script>/)[1];
 assert.match(h,/<body class="legal-page hc-site-page" data-hc-step="setup" data-lg-ticker-isolated>/);
 assert.match(h,/<details open><summary>START HERE/);
 assert.match(h,/data-next-stage disabled/);assert.match(h,/data-demo-stage/);
 assert.match(monitor,/async function connectAccount\(\)/);assert.match(monitor,/if\(s.account&&\$\("\[data-address\]"\).value.trim\(\)&&!\(await connectAccount\(\)\)\)return;openArcade\(\)/);
 assert.match(monitor,/document.body.dataset.hcStep="arcade"/);assert.match(monitor,/\$\("details"\).open=false/);
 assert.doesNotMatch(monitor,/localStorage|sessionStorage|history\.pushState|location\.href|postMessage|sendBeacon/);
 assert.match(d,/href="\/hashcade#mining-setup"/);assert.doesNotMatch(d,/data-hc-universal|data-address/);
});

 test('legacy solo monitor directs to combined onboarding while provider anchors remain available',()=>{
 const d=read('./solo-monitor.html'),j=read('./solo-provider-directory.js');assert.match(d,/src="\/solo-provider-directory\.js"/);assert.match(j,/if\(!location.hash\)location.replace\("\/hashcade#mining-setup"\)/);assert.doesNotMatch(j,/fetch|localStorage|sessionStorage|cookie|http:\/\/|https:\/\//);
 });


test('Hashcade uses exactly the shared 42px ticker in isolated mode, with only the fixed public quote endpoint',()=>{
 const h=read('./arcade-v2.html'),cfg=JSON.parse(read('../firebase.json')).hosting,ticker=read('./site-ticker.js');
 const policy=cfg.headers.find(x=>x.regex?.includes('hashcade|arcade-v2')).headers.find(x=>x.key==='Content-Security-Policy').value;
 assert.ok(h.includes('data-lg-ticker-isolated'));assert.ok(h.includes('/site-ticker.css?v=a5a707fb944c5c0d'));assert.equal((h.match(/<script[^>]*src=/g)||[]).length,1);
 assert.ok(policy.includes('https://lg-digital.ca/site-ticker.js https://www.lg-digital.ca/site-ticker.js'));assert.match(policy,/frame-src 'none'/);
 assert.ok(ticker.includes("if(!isolated)inner.append(frame)"));assert.ok(ticker.includes("if(isolated)return;frame.contentWindow?.postMessage"));
 assert.ok(ticker.includes("if(isolated)return sanitizeSnapshot(isolatedCache.get(c))"));
 assert.ok(ticker.includes("fetch('https://api.coingecko.com/api/v3/coins/markets?'+params,{method:'GET',credentials:'omit',cache:'no-store',redirect:'error',referrerPolicy:'no-referrer'"));
 assert.ok(ticker.includes("per_page:'8',sparkline:'false',price_change_percentage:'24h'"));assert.match(h,/grid-template-rows:88px minmax\(14px,auto\)/);
});
