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
  const menu = await read("site-menu.js");
  const navMatch = menu.match(/<nav aria-label="Main pages"[\s\S]*?<\/nav>/);
  assert.ok(navMatch, "Expected the shared Full Site Menu navigation");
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

test("Home serves the live LG Digital directory, HASHCADE launch card, and clean HTML cache headers", async () => {
  const app = createApp({ growthPersist: false });
  await usingServer(app, async base => {
    const response = await fetch(base);
    assert.equal(response.status, 200);
    const home = await response.text();
    assert.match(home, /id="home-directory-heading"/);
    assert.match(home, /href="\/hashrate-lab"/);
    assert.match(home, /href="\/trading-desk"/);
    assert.match(home, /href="\/hashcade"/);
    assert.match(home, /class="ticker-bar"/);
    const hashcadeRes = await fetch(base + "/hashcade");
    assert.equal(hashcadeRes.status, 200);
    const hashcadeHtml = await hashcadeRes.text();
    assert.match(hashcadeHtml, /id="hc-slot-spin-btn"/);
    assert.match(hashcadeHtml, /href="https:\/\/www\.viabtc\.com\/signup\?refer=2383321"/);
  });

  const firebase = JSON.parse(await read("../firebase.json"));
  const rootRule = firebase.hosting.headers.find(rule => rule.source === "/");
  assert.equal(rootRule.headers.find(header => header.key === "Cache-Control").value,
    "no-cache, max-age=0, must-revalidate");
  assert.ok(firebase.hosting.headers.some(rule =>
    rule.headers.some(header => header.key === "Cache-Control" && header.value === "public,max-age=3600")));
  assert.match(await read("features.html"), /href="\/" class="brand" aria-label="LG Digital home"/);
});


test("Full Site Menu has one link list and is included across public pages", async () => {
  const css = await read("site-menu.css");
  assert.match(css, /\.drawer-links > nav\{display:grid;grid-template-columns:minmax\(0,1fr\);gap:7px/);
  const menu = await read("site-menu.js");
  assert.match(menu, /aria-label="Main pages">/);
  assert.match(menu, /aria-label="Shortcuts">/);
  assert.match(menu, /href="\/#mining">Mining Lab/);
  assert.match(menu, /href="\/hashcade">HASHCADE Arcade/);
  assert.equal([...menu.matchAll(/<a href="/g)].length, 25);
  const cssVersion = createHash("sha256").update(css).digest("hex").slice(0,16);
  const jsVersion = createHash("sha256").update(menu).digest("hex").slice(0,16);
  const files = ["index", "concierge", "delete-account", "download", "enterprise", "faq", "features",
    "hashcade", "hashcade-privacy", "hashcade-terms", "hashrate-lab", "how-it-works", "links",
    "memberships", "miner-store", "partners", "privacy", "share", "terms", "tools", "trading-desk", "videos"];
  for (const page of files) {
    const html = await read(page + ".html");
    assert.ok(html.includes(`/site-menu.css?v=${cssVersion}"`), page);
    assert.ok(html.includes(`/site-menu.js?v=${jsVersion}"`), page);
    assert.match(html, /<button[^>]+data-site-menu[^>]+aria-controls="drawer"/);
    assert.doesNotMatch(html, /id="(?:drawer|mobile-drawer)"/);
  }
  for (const standalone of ["owner"]) {
    assert.doesNotMatch(await read(standalone + ".html"), /site-menu\.js/);
  }
});

test("the Full Site Menu keeps the desktop ticker clear at normal and narrow widths", async () => {
  const css = await read("home-center.css");
  assert.match(css, /\.home-desktop-actions \.menu-toggle \{[^}]*position:static/);
  const menu = await read("site-menu.js");
  assert.match(menu, /matchMedia\('\(min-width:801px\), \(hover:hover\) and \(pointer:fine\)'\)/);
  const shared = await read("site-menu.css");
  assert.match(shared, /\.drawer-panel\{[^}]*top:var\(--menu-start\)/);
  assert.match(shared, /\.drawer-shade\{[^}]*transparent var\(--menu-start\)/);
});

test("desktop page rails keep a short relevant link set independent of the full menu", async () => {
  for (const [slug, expected] of Object.entries({
    "features": ["/", "/features", "/trading-desk", "/hashrate-lab", "/videos"],
    "trading-desk": ["/", "/trading-desk", "/tools", "/videos", "/faq"],
    "miner-store": ["/", "/miner-store", "/hashrate-lab", "/tools", "/faq"],
    "download": ["/", "/features", "/videos", "/faq"],
    "privacy": ["/privacy", "/terms", "/delete-account"],
  })) {
    const html = await read(slug + ".html");
    const rail = html.match(/<nav class="main-nav"[^>]*>([\s\S]*?)<\/nav>/)[1];
    assert.deepEqual([...rail.matchAll(/href="([^"]+)"/g)].map(m => m[1]), expected, slug);
  }
  const css = await read("site-menu.css");
  assert.match(css, /\.main-nav\{[^}]*flex-wrap:nowrap/);
});
