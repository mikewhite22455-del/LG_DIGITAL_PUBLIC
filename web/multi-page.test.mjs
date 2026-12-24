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

test("Home serves the reviewed coin framing and read-only ticker without altering other route policies", async () => {
  const app = createApp({ growthPersist: false });
  await usingServer(app, async base => {
    const response = await fetch(base);
    const home = await response.text();
    assert.match(home, /class="welcome-mobile-art" viewBox="0 43 500\.8 268"/);
    assert.match(home, /class="welcome-desktop-art"><img src="\/assets\/home\/hero\.webp"/);
    assert.match(home, /class="ticker-bar" aria-label="Live spot prices in US dollars"/);
    assert.match(home, /href="\/trading-desk"/);
    assert.match(response.headers.get("content-security-policy"), /wss:\/\/ws-feed\.exchange\.coinbase\.com/);
    const desk = await fetch(base + "/trading-desk");
    assert.doesNotMatch(desk.headers.get("content-security-policy"), /wss:\/\/ws-feed\.exchange\.coinbase\.com/);
    const cssRef = home.match(/href="(\/home-center\.css[^"]*)"/)[1];
    const css = await (await fetch(base + cssRef)).text();
    // The legacy gold frame and mask rules no longer apply to the welcome banner.
    const mobile = home.match(/<svg class="welcome-mobile-art"[^>]*>([\s\S]*?)<\/svg>/)?.[1];
    assert.ok(mobile, "Missing mobile coin artwork");
    assert.match(mobile, /id="lg-banner-art"[^>]*href="\/assets\/home\/hero\.webp"/);
    assert.match(mobile, /transform="translate\(7\.58 51\) scale\(\.71\)"[^>]*clip-path="url\(#lg-mobile-scene\)"/);
    assert.match(mobile, /clip-path="url\(#lg-face\)">\s*<use href="#lg-banner-art" x="-355"/);

    const frame = css.match(/#home \.welcome-desktop-art::after\s*\{([^}]*)\}/)?.[1];
    assert.ok(frame, "Missing desktop coin frame");
    assert.match(frame, /border:\s*2px solid var\(--teal\)/);
    assert.match(frame, /inset:\s*0 0 8px/);
    assert.match(frame, /pointer-events:\s*none/);

    assert.match(css, /\.welcome-mobile-art,\s*\.welcome-venues\s*\{\s*display:\s*none/);
    const mobileRules = [...css.matchAll(/@media\s*\(max-width:\s*800px\)\s*\{((?:[^{}]|\{[^{}]*\})*)\}/g)]
      .map(match => match[1]).find(block => block.includes(".welcome-mobile-art"));
    assert.ok(mobileRules, "Expected the mobile banner at 800px and below");
    assert.match(mobileRules, /\.welcome-desktop-art,\s*\.welcome-venue-overlay\s*\{\s*display:\s*none/);
    assert.match(mobileRules, /\.welcome-mobile-art\s*\{[^}]*display:\s*block[^}]*aspect-ratio:\s*500\.8\/268/);
    assert.match(mobileRules, /\.welcome-venues\s*\{\s*display:\s*grid/);
    assert.match(css, /\.welcome-desktop-art img\{display:block;width:100%;height:auto\}/);
    assert.match(css, /--shared-topbar-width:min\(1240px,100%\); --shared-topbar-pad:24px/);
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
  assert.equal([...desktop.matchAll(/<a\b/g)].length, 7, "Exactly seven desktop navigation links");
  assert.deepEqual([...desktop.matchAll(/<a href="([^"]+)"[^>]*><span>([^<]+)<\/span><\/a>/g)]
    .map(([, href, label]) => [label, href]), [
    ["Home", "/"], ["Trading Desk", "/trading-desk"], ["Mining Lab", "#mining"],
    ["Arbitrage", "/trading-desk"], ["Tools", "/tools"], ["Guides", "/how-it-works"], ["Support", "/faq"]
  ]);
  assert.match(desktop, /href="\/" aria-current="page"/);
  assert.doesNotMatch(home, /\/assets\/home\/header\.webp/);
  const mobileHeader = home.match(/<header class="mobile-head">([\s\S]*?)<\/header>/)?.[1];
  assert.ok(mobileHeader, "Missing mobile header");
  assert.match(mobileHeader, /<button\b[^>]*id="mobile-menu"[^>]*aria-controls="drawer"/);
  assert.match(mobileHeader, /<button\b[^>]*data-home-currency="CAD"/);
  assert.match(home, /class="welcome-hero" href="\/how-it-works#beginner-roadmap"/);
  assert.match(home, /Welcome to LG Digital[\s\S]*?Start the 5-Step Guide/);
  assert.match(await read("how-it-works.html"), /id="beginner-roadmap"/);
  const desktopVenues = home.match(/class="welcome-venue-overlay"[^>]*>([\s\S]*?)<\/div>/)[1];
  const mobileVenues = home.match(/<nav class="welcome-venues"[^>]*>([\s\S]*?)<\/nav>/)[1];
  const getLinks = markup => [...markup.matchAll(/<a[^>]+href="([^"]+)"/g)].map(x => x[1]);
  const expectedVenues = ["https://www.kraken.com/", "https://www.coinbase.com/advanced-trade", "https://ndax.io/"];
  assert.deepEqual(getLinks(desktopVenues), expectedVenues);
  assert.deepEqual(getLinks(mobileVenues), expectedVenues);
  const ordered = ['class="welcome-outer"', 'class="desktop-nav home-desktop-cards"', 'Live Market Overview', 'Adaptive Agent Sandbox'].map(text => home.indexOf(text));
  assert.ok(ordered[0] >= 0 && ordered.every((pos,i) => i === 0 || pos > ordered[i - 1]));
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

test("desktop Home left-aligns seven links with App Features text-link styling", async () => {
  const css = await read("home-center.css");
  assert.match(css, /\.home-desktop-topbar-inner\{display:grid;grid-template-columns:auto auto minmax\(0,1fr\)/);
  assert.match(css, /\.home-desktop-links\{display:flex;align-items:center;gap:16px/);
  assert.match(css, /\.home-desktop-links\{[^}]*font:500 13px\/1\.6 "Chakra Petch","DM Sans"/);
  assert.match(css, /\.home-desktop-links a\[aria-current="page"\] span::after\{[^}]*bottom:-6px;[^}]*linear-gradient/);
  assert.doesNotMatch(css, /\.home-desktop-links a\{[^}]*border:/);
});

test("Home footer matches the Trading Desk footer without including its trading controls", async () => {
  const extract = text => text.match(/<footer class="site-footer[^"]*">[\s\S]*?<\/footer>/)[0];
  const home = extract(await read("index.html")).replace('class="site-footer home-desktop-footer"', 'class="site-footer"');
  assert.equal(home.replace(/\s+/g, " "), extract(await read("trading-desk.html")).replace(/\s+/g, " "));
  const css = await read("home-center.css");
  assert.doesNotMatch(css, /\.home-desktop-footer\{display:none\}/);
  assert.match(css, /@media\(max-width:800px\)\{\s*\.home-desktop-footer\{padding:27px 0 20px\}/);
});

test("desktop Home feature cards are four individually clipped links on the shared page background", async () => {
  const home = await read("index.html");
  const cards = home.match(/<nav class="desktop-nav home-desktop-cards"[^>]*>([\s\S]*?)<\/nav>/)[1];
  assert.deepEqual([...cards.matchAll(/<a href="([^"]+)"/g)].map(m => m[1]),
    ["/trading-desk", "#mining", "/trading-desk#volatility-heatmap-panel", "/tools"]);
  assert.equal([...cards.matchAll(/<svg viewBox=/g)].length, 4);
  assert.doesNotMatch(cards, /<img/);
  const css = await read("home-center.css");
  assert.match(css, /\.home-desktop-cards\{display:grid;[^}]*width:var\(--desktop-home-rail\);[^}]*background:none/);
  assert.match(css, /\.desktop-stage\[aria-label="LG Digital hero banner"\],\.panels,\.notice,#mining\{width:var\(--desktop-home-rail\)/);
});


test("desktop Home uses one row-gap token for its topbar, hero, feature cards and panels", async () => {
  const css = await read("home-center.css");
  assert.match(css, /--desktop-home-row-gap:43px/);
  assert.match(css, /\.home-desktop-topbar \+ \.shell\{padding-top:var\(--desktop-home-row-gap\)/);
  assert.match(css, /\.home-desktop-cards\{display:grid;[^}]*margin:var\(--desktop-home-row-gap\) auto 0/);
  assert.match(css, /\.panels\{margin-block-start:var\(--desktop-home-row-gap\)/);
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
  const index = await read("index.html");
  const ticker = index.match(/<section class="ticker-bar"[\s\S]*?<\/section>/)[0];
  assert.doesNotMatch(ticker, /id="menu-trigger"/);
  assert.match(index, /<div class="home-desktop-actions">[\s\S]*?id="menu-trigger"/);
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
