import {test} from 'node:test';
import {readFileSync,readdirSync} from 'node:fs';
import assert from 'node:assert/strict';
const root=new URL('../',import.meta.url);
const config=JSON.parse(readFileSync(new URL('firebase.json',root),'utf8')).hosting;
test('Hosting does not expose server-only order and growth implementation modules',()=>{
 assert.ok(config.ignore.includes('**/live-exchange.mjs'));
 assert.ok(config.ignore.includes('**/growth-store.mjs'));
 assert.ok(config.ignore.includes('**/server.mjs'));
 for(const file of readdirSync(new URL('web/',root))){
   if(!/\.(html|js|mjs)$/.test(file)||/\.test\.mjs$/.test(file)||file==='server.mjs')continue;
   assert.doesNotMatch(readFileSync(new URL('web/'+file,root),'utf8'),/from\s+['"].*\/(live-exchange|growth-store)\.mjs['"]/,file);
 }
});
test('Hosting page headers cover clean URLs and preserve reserved auth endpoints',()=>{
 const global=config.headers.find(h=>h.source==='**').headers;
 assert.ok(global.some(h=>h.key==='X-Content-Type-Options'&&h.value==='nosniff'));
 const page=config.headers.find(h=>h.regex?.includes('hashrate-lab'));
 const regex=new RegExp(page.regex);
 const paths=['/hashrate-lab','/hashrate-lab.html','/trading-desk','/memberships','/owner','/site-ticker-widget','/hashlab-ticker-widget','/home-market-widgets'];
 for(const path of paths)assert.ok(regex.test(path),path);
 for(const path of ['/__/auth/iframe','/__/auth/handler','/api/owner/summary','/assets/a.js'])assert.ok(!regex.test(path),path);
 assert.equal(page.headers.find(h=>h.key==='X-Frame-Options').value,'SAMEORIGIN');
 assert.equal(page.headers.find(h=>h.key==='Content-Security-Policy').value,"frame-ancestors 'self'; object-src 'none'; base-uri 'self'");
 assert.equal(page.headers.find(h=>h.key==='Cache-Control').value,'no-cache, max-age=0, must-revalidate');
 const owner=config.headers.find(h=>h.regex?.startsWith("^/owner"));assert.match(owner.regex,/owner/);assert.equal(owner.headers.find(h=>h.key==='Cache-Control').value,'no-store');
});
test('Owner launchpad and deployment documentation stay out of public static Hosting',()=>{
 for(const file of ['**/owner.html','**/owner.js','**/DEPLOY_*.md'])assert.ok(config.ignore.includes(file),file);
 assert.ok(!config.rewrites.some(r=>r.destination==='/owner.html'));
 for(const file of readdirSync(new URL('web/',root))){
   if(!file.endsWith('.html')||file==='owner.html')continue;
   assert.doesNotMatch(readFileSync(new URL('web/'+file,root),'utf8'),/href=["']\/owner(?:[.\/?"'#]|$)/,file);
 }
 assert.equal(config.headers.find(h=>h.regex?.startsWith('^/owner')).headers.find(h=>h.key==='X-Robots-Tag').value,'noindex, nofollow');
});
