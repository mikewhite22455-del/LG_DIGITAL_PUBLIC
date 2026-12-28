import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import {createHash} from "node:crypto";
const read=f=>fs.readFileSync(new URL(f,import.meta.url),"utf8");
const cfg=JSON.parse(read("../firebase.json")).hosting;
test("old paper trading workspace routes are redirected to V5 and the old HTML is not deployed",()=>{
 assert.ok(cfg.ignore.includes("**/trading-desk.html"));
 for(const source of ["/trading-desk","/trading-desk.html","/live-desk","/live-desk.html","/desk","/desk.html"])assert.deepEqual(cfg.redirects.find(r=>r.source===source),{source,destination:"https://app.lg-digital.ca/studio-v5.html#trade",type:302});
 assert.ok(!cfg.rewrites.some(r=>r.destination==="/trading-desk.html"));
 assert.match(read("lg61-current-nav.js"), /studio='https:\/\/app\.lg-digital\.ca\/studio-v5\.html'/);
 assert.match(read("download.html"),/href="https:\/\/app\.lg-digital\.ca\/studio-v5\.html"[^>]*>Open [Bb]rowser [Aa]pp/);
 for(const page of ["index.html","download.html"]) { const s=read(page);assert.doesNotMatch(s,/href="https:\/\/app\.lg-digital\.ca\/"|>Open Paper Trading Desk<|>Arbitrage<|>Owner Analytics</); }
});
test("12-link shared menu retains essential public navigation, removes Arbitrage and duplicates",()=>{
 const menu=read("site-menu.js");const nav=menu.match(/<nav aria-label="Main pages">([\s\S]*?)<\/nav>/)[1];const hrefs=[...nav.matchAll(/href="([^"]+)"/g)].map(m=>m[1]);
 assert.equal(hrefs.length,12);assert.equal(new Set(hrefs).size,12);assert.doesNotMatch(nav,/Arbitrage|\/owner|href="\/trading-desk"/);
 for(const f of ["/","https://app.lg-digital.ca/studio-v5.html","/hashrate-lab","/hashcade","/download","/memberships","/partners","/faq"])assert.ok(hrefs.includes(f),f);
 for(const page of ["index.html","download.html","features.html"])for(const f of ["/privacy","/terms","/delete-account"])assert.ok(read(page).includes('href="'+f+'"'),page+f);
});
test("Hashcade is an isolated no-cash paper demo; raw playable archives remain excluded",()=>{
 assert.ok(cfg.ignore.includes("**/hashcade*")&&cfg.ignore.includes("**/hashcade/**"));
 assert.deepEqual(cfg.rewrites.find(r=>r.source==="/hashcade"),{source:"/hashcade",destination:"/arcade-v2.html"});
 const h=cfg.headers.find(h=>h.regex?.includes("arcade-preview")),policy=h.headers.find(h=>h.key==="Content-Security-Policy").value;
 assert.match(policy,/default-src 'none'/);assert.match(policy,/frame-ancestors 'none'/);assert.match(policy,/sandbox allow-scripts$/);assert.doesNotMatch(policy,/allow-same-origin|unsafe-eval/);assert.match(policy,/connect-src 'none'/);
 const markup=read("arcade-preview.html");assert.match(markup,/\$0 CASH VALUE/);assert.match(markup,/Recorded interface preview/);assert.doesNotMatch(markup,/<(?:form|input|iframe)\b|https?:\/\//i);
 const scripts=[...markup.matchAll(/<script id="arcade-script">([\s\S]*?)<\/script>/g)];assert.equal(scripts.length,1);assert.ok(policy.includes("script-src 'sha256-"+createHash("sha256").update(scripts[0][1]).digest("base64")+"'"));
 assert.ok(read("hashrate-lab.html").includes('href="/hashcade"'));
 assert.ok(read("index.html").includes('href="/hashcade"'));
 for(const f of ["assets/arcade-preview/interface-demo.mp4","assets/arcade-preview/interface-preview.webp"])assert.ok(fs.statSync(new URL(f,import.meta.url)).size>0);
});
