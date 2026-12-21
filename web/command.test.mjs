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

test("Mobile Command Center routes (/command, /start, /mobile) and assets serve HTTP 200", async () => {
  const app = createApp({ growthPersist: false });
  await usingServer(app, async base => {
    for (const route of ["/command", "/start", "/mobile"]) {
      const res = await fetch(`${base}${route}`);
      assert.equal(res.status, 200, `Expected 200 for ${route}`);
      const html = await res.text();
      assert.match(html, /LG DIGITAL \| Mobile-First Command Center/);
      assert.match(html, /id="view-markets"/);
      assert.match(html, /id="view-miner"/);
      assert.match(html, /id="view-store"/);
      assert.match(html, /id="view-ecosystem"/);
    }

    const cssRes = await fetch(`${base}/command.css`);
    assert.equal(cssRes.status, 200);
    assert.match(cssRes.headers.get("content-type") || "", /text\/css/);

    const jsRes = await fetch(`${base}/command.js`);
    assert.equal(jsRes.status, 200);
    assert.match(jsRes.headers.get("content-type") || "", /text\/javascript/);
  });
});

test("command.html is strict-CSP compliant (no CDN scripts, no inline onclick handlers) and Play-safe", async () => {
  const html = await read("command.html");
  assert.doesNotMatch(html, /cdn\.tailwindcss\.com/i);
  assert.doesNotMatch(html, /\sonclick=/i);
  assert.doesNotMatch(html, /\soninput=/i);
  assert.doesNotMatch(html, /\sonsubmit=/i);
  assert.doesNotMatch(html, /<script(?![^>]*\bsrc=)/i, "Should not contain inline <script> blocks");
  assert.doesNotMatch(html, /kucoin|bitstamp|binance|dydx|8 Compatible Exchanges|hashcade/i);

  // Bridges into existing lg-digital.ca workspaces
  for (const href of ["/", "/trading-desk", "/hashrate-lab", "/miner-store", "/tools", "/videos", "/concierge", "/enterprise", "/partners", "/download"]) {
    assert.ok(html.includes(`href="${href}"`), `Expected deep-link bridge to ${href}`);
  }
});

test("firebase.json exposes /command, /start, and /mobile live while keeping hashcade hidden", async () => {
  const fb = JSON.parse(await read("../firebase.json"));
  const liveRewrites = fb.hosting?.rewrites || [];
  for (const src of ["/command", "/start", "/mobile"]) {
    assert.ok(
      liveRewrites.some(r => r.source === src && r.destination === "/command.html"),
      `Live firebase.json should route ${src} -> /command.html`
    );
  }
  const ignores = fb.hosting?.ignore || [];
  assert.ok(ignores.includes("**/hashcade*"), "Expected **/hashcade* to stay ignored");
  assert.ok(ignores.includes("**/hashcade/**"), "Expected **/hashcade/** to stay ignored");
  assert.ok(!ignores.includes("**/command*"), "Expected **/command* to be unhidden on live site");

  const commandHtml = await read("command.html");
  assert.match(commandHtml, /play\.google\.com\/store\/apps\/details\?id=com\.aistudio\.lgdigital\.kxrmqp/);
  assert.doesNotMatch(commandHtml, /v2\.5\.24 RC/);

  const indexHtml = await read("index.html");
  assert.match(indexHtml, /href="\/command"/, "Live index.html should link to /command");

  const linksHtml = await read("links.html");
  assert.match(linksHtml, /href="\/command"/, "Live links.html should link to /command");

  const shareHtml = await read("share.html");
  assert.match(shareHtml, /href="\/command"/, "Live share.html should link to /command");

  const previewFb = JSON.parse(await read("../firebase.hashcade-preview.json"));
  const previewRewrites = previewFb.hosting?.rewrites || [];
  for (const src of ["/command", "/start", "/mobile"]) {
    assert.ok(
      previewRewrites.some(r => r.source === src && r.destination === "/command.html"),
      `Preview config should expose ${src} -> /command.html`
    );
  }
});
