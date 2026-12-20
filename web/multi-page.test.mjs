import test from "node:test";
import assert from "node:assert/strict";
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
