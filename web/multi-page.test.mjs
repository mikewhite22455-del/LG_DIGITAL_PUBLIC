import test from "node:test";
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFile } from "node:fs/promises";
import { createApp } from "./server.mjs";

const read = file => readFile(new URL(file, import.meta.url), "utf8");

async function usingServer(app, run) {
  await new Promise(resolve => app.listen(0, "127.0.0.1", resolve));
  try {
    await run(`http://127.0.0.1:${app.address().port}`);
  } finally {
    await new Promise(resolve => app.close(resolve));
  }
}

test("every primary navigation link opens its own separate page with active state", async () => {
  const indexHtml = await read("index.html");
  const navMatch = indexHtml.match(/<nav class="main-nav"[\s\S]*?<\/nav>/);
  assert.ok(navMatch, "Expected primary navigation in index.html");
  const navHrefs = [...navMatch[0].matchAll(/href="([^"]+)"/g)].map(m => m[1]);
  assert.ok(navHrefs.length >= 10, "Expected all primary nav items");
  for (const href of navHrefs) {
    assert.ok(href.startsWith("/"), `Primary nav link should be a separate page route, got: ${href}`);
    assert.ok(!href.includes("#"), `Primary nav link should not be an in-page hash, got: ${href}`);
  }

  const app = createApp({ growthPersist: false });
  await usingServer(app, async base => {
    for (const href of [...navHrefs, "/download", "/live-desk", "/desk"]) {
      const res = await fetch(`${base}${href}`);
      assert.equal(res.status, 200, `Expected HTTP 200 for ${href}`);
      const html = await res.text();
      assert.match(html, /<title>[^<]*LG DIGITAL[^<]*<\/title>/i);
    }
  });
});

test("each dedicated page isolates its own section and highlights its active nav link", async () => {
  const pages = [
    { file: "index.html", href: "/", mustContain: /id="home-directory-heading"/, mustExclude: [/id="live-desk"/, /id="miner-store"/, /id="concierge"/, /id="faq"/] },
    { file: "download.html", href: "/download", mustContain: /id="download"/, mustExclude: [/id="live-desk"/, /id="miner-store"/] },
    { file: "features.html", href: "/features", mustContain: /id="features"/, mustExclude: [/id="live-desk"/, /id="miner-store"/] },
    { file: "videos.html", href: "/videos", mustContain: /id="videos"/, mustExclude: [/id="live-desk"/, /id="miner-store"/] },
    { file: "trading-desk.html", href: "/trading-desk", mustContain: /id="live-desk"/, mustExclude: [/id="miner-store"/, /id="memberships"/] },
    { file: "memberships.html", href: "/memberships", mustContain: /id="memberships"/, mustExclude: [/id="live-desk"/, /id="miner-store"/] },
    { file: "concierge.html", href: "/concierge", mustContain: /id="concierge"/, mustExclude: [/id="live-desk"/, /id="miner-store"/] },
    { file: "miner-store.html", href: "/miner-store", mustContain: /id="miner-store"/, mustExclude: [/id="live-desk"/, /id="memberships"/] },
    { file: "faq.html", href: "/faq", mustContain: /id="faq"/, mustExclude: [/id="live-desk"/, /id="miner-store"/] },
  ];

  for (const page of pages) {
    const html = await read(page.file);
    assert.match(html, page.mustContain, `${page.file} should include its own section`);
    for (const pattern of page.mustExclude) {
      assert.doesNotMatch(html, pattern, `${page.file} should not inline unrelated sections`);
    }
    const activePattern = new RegExp(`href="${page.href.replace("/", "\\/")}"[^>]*aria-current="page"`);
    assert.match(html, activePattern, `${page.file} should mark ${page.href} with aria-current="page"`);
  }
});

test("app.js preserves legacy home hash redirects for older bookmarks", async () => {
  const appJs = await read("app.js");
  assert.match(appJs, /function redirectLegacyHomeHash\(\)/);
  assert.match(appJs, /"#download": "\/download"/);
  assert.match(appJs, /"#live-desk": "\/trading-desk"/);
  assert.match(appJs, /"#miner-store": "\/miner-store"/);
});

test("Home serves the reviewed coin framing and read-only ticker without altering other route policies", async () => {
  const app = createApp({ growthPersist: false });
  await usingServer(app, async base => {
    const response = await fetch(base);
    const home = await response.text();
    assert.match(home, /class="lg-mobile-coin-frame"><svg class="mobile-hero-picture" viewBox="0 48 500\.8 248"/);
    assert.match(home, /class="ticker-bar" aria-label="Live spot prices in US dollars"/);
    assert.match(home, /href="\/trading-desk"/);
    assert.match(response.headers.get("content-security-policy"), /wss:\/\/ws-feed\.exchange\.coinbase\.com/);
    const desk = await fetch(base + "/trading-desk");
    assert.doesNotMatch(desk.headers.get("content-security-policy"), /wss:\/\/ws-feed\.exchange\.coinbase\.com/);
    const cssRef = home.match(/href="(\/home-center\.css[^"]*)"/)[1];
    const css = await (await fetch(base + cssRef)).text();
    assert.match(css, /border:3px solid #edc56a;border-radius:12px/);
    assert.match(css, /mask-composite:intersect/);
  });
});

test("clean Home HTML revalidates and loads content-versioned artwork resources", async () => {
  const firebase = JSON.parse(await read("../firebase.json"));
  const rootRule = firebase.hosting.headers.find(rule => rule.source === "/");
  assert.equal(rootRule.headers.find(header => header.key === "Cache-Control").value,
    "no-cache, max-age=0, must-revalidate");
  // Keep existing static-asset caching: the HTML rule is deliberately narrow.
  assert.ok(firebase.hosting.headers.some(rule =>
    rule.headers.some(header => header.key === "Cache-Control" && header.value === "public,max-age=3600")));
  const home = await read("index.html");
  for (const path of ["home-center.css", "home-center.js"]) {
    const version = createHash("sha256").update(await readFile(new URL(path, import.meta.url))).digest("hex").slice(0, 16);
    assert.ok(home.includes(`/${path}?v=gold-${version}"`), `Home version mismatched for ${path}`);
    assert.ok(!home.includes(`/${path}"`));
  }
  assert.match(await read("features.html"), /href="\/" class="brand" aria-label="LG Digital home"/);
});

test("Home uses the compact seven-link desktop row without replacing mobile or the coin hero", async () => {
  const home = await read("index.html");
  const desktop = home.match(/<nav class="home-desktop-links" aria-label="Desktop primary navigation">([\s\S]*?)<\/nav>/)[1];
  assert.deepEqual([...desktop.matchAll(/<a href="([^"]+)"[^>]*>([^<]+)<\/a>/g)]
    .map(([, href, label]) => [label, href]), [
    ["Home", "/"], ["Trading Desk", "/trading-desk"], ["Mining Lab", "#mining"],
    ["Arbitrage", "/trading-desk"], ["Tools", "/tools"], ["Guides", "/how-it-works"], ["Support", "/faq"]
  ]);
  assert.match(desktop, /href="\/" aria-current="page"/);
  assert.doesNotMatch(home, /\/assets\/home\/header\.webp/);
  assert.match(home, /class="mobile-head"/);
  assert.match(home, /aria-label="LG Digital hero banner"/);
  assert.match(home, /class="ticker-bar"/);
});

test("desktop Home uses the same LG Digital Android Command emblem and typography as other pages", async () => {
  const home = await read("index.html");
  assert.match(home, /class="home-desktop-emblem"[\s\S]*?src="\/assets\/android\/lg_digital_emblem\.png"[^>]*width="44" height="44"/);
  assert.match(home, /class="home-desktop-brand-text"><strong>LG DIGITAL<\/strong><small>ANDROID COMMAND<\/small>/);
  const css = await read("home-center.css");
  assert.match(css, /\.home-desktop-brand-text strong\{font-family:"Orbitron"/);
  assert.match(css, /\.home-desktop-brand-text small\{font-family:"DM Mono"/);
});

test("desktop Home links have seven equal grid tracks and site turquoise borders", async () => {
  const css = await read("home-center.css");
  assert.match(css, /\.home-desktop-links\{display:grid;grid-template-columns:repeat\(7,minmax\(0,1fr\)\)/);
  assert.match(css, /\.home-desktop-links a\{[^}]*height:36px;[^}]*border:1px solid #42d9d5/);
});

test("desktop Home footer matches the Trading Desk footer without including its trading controls", async () => {
  const extract = text => text.match(/<footer class="site-footer[^"]*">[\s\S]*?<\/footer>/)[0];
  const home = extract(await read("index.html")).replace('class="site-footer home-desktop-footer"', 'class="site-footer"');
  assert.equal(home.replace(/\s+/g, " "), extract(await read("trading-desk.html")).replace(/\s+/g, " "));
  const css = await read("home-center.css");
  assert.match(css, /\.home-desktop-footer\{display:none\}\s*@media\(min-width:801px\)/);
});
