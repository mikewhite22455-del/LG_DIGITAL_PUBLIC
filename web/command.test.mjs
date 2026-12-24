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

test("Command Center routes (/command, /start, /mobile) and assets serve HTTP 200", async () => {
  const app = createApp({ growthPersist: false });
  await usingServer(app, async base => {
    for (const route of ["/command", "/start", "/mobile"]) {
      const res = await fetch(`${base}${route}`);
      assert.equal(res.status, 200, `Expected 200 for ${route}`);
      const html = await res.text();
      assert.match(html, /LG DIGITAL \| Command Center/);
      assert.match(html, /Adaptive Agent Sandbox/);
      assert.match(html, /Live Market Overview/);
      assert.match(html, /id="sandboxCanvas"/);
      assert.match(html, /id="rsiCanvas"/);
      assert.match(html, /id="spark-BTC"/);
      assert.match(html, /id="spark-ETH"/);
      assert.match(html, /id="spark-ZEC"/);
    }

    for (const asset of [
      "/command.css",
      "/command.js",
      "/assets/app/img_user_lg_coin.png",
      "/assets/coins/coin_btc.png",
      "/assets/coins/coin_eth.png",
      "/assets/coins/coin_zec.png",
    ]) {
      const res = await fetch(`${base}${asset}`);
      assert.equal(res.status, 200, `Expected 200 for ${asset}`);
    }
  });
});

test("command.html is strict-CSP compliant (no CDN scripts, no inline handlers) and matches Command Center layout", async () => {
  const html = await read("command.html");
  assert.doesNotMatch(html, /cdn\.tailwindcss\.com/i);
  assert.doesNotMatch(html, /\sonclick=/i);
  assert.doesNotMatch(html, /\soninput=/i);
  assert.doesNotMatch(html, /\sonsubmit=/i);
  assert.doesNotMatch(html, /<script(?![^>]*\bsrc=)/i, "Should not contain inline <script> blocks");
  assert.doesNotMatch(html, /kucoin|bitstamp|binance|dydx|hashcade/i);

  // Google Play live link & 3 supported exchanges
  assert.match(html, /play\.google\.com\/store\/apps\/details\?id=com\.aistudio\.lgdigital\.kxrmqp/);
  assert.match(html, /data-partner-id="kraken"/);
  assert.match(html, /data-partner-id="coinbase"/);
  assert.match(html, /data-partner-id="ndax"/);

  // Bridges into existing lg-digital.ca workspaces
  for (const href of ["/", "/trading-desk", "/hashrate-lab", "/features", "/tools", "/videos", "/concierge", "/miner-store", "/memberships", "/download"]) {
    assert.ok(html.includes(`href="${href}"`), `Expected deep-link bridge to ${href}`);
  }
});

test("firebase.json routes /command, /start, and /mobile and exposes /hashcade live", async () => {
  const fb = JSON.parse(await read("../firebase.json"));
  const liveRewrites = fb.hosting?.rewrites || [];
  const liveRedirects = fb.hosting?.redirects || [];
  for (const src of ["/command", "/start", "/mobile"]) {
    assert.ok(
      liveRewrites.some(r => r.source === src && r.destination === "/command.html") ||
      liveRedirects.some(r => r.source === src && r.destination === "/"),
      `Live firebase.json should route ${src}`
    );
  }
  const ignores = fb.hosting?.ignore || [];
  assert.ok(!ignores.includes("**/hashcade*"), "Expected **/hashcade* to be unhidden on live site");
  assert.ok(!ignores.includes("**/hashcade/**"), "Expected **/hashcade/** to be unhidden on live site");
  for (const [src, dest] of [["/hashcade", "/hashcade.html"], ["/hashcade-terms", "/hashcade-terms.html"], ["/hashcade-privacy", "/hashcade-privacy.html"]]) {
    assert.ok(
      liveRewrites.some(r => r.source === src && r.destination === dest),
      `Live firebase.json should route ${src} -> ${dest}`
    );
  }
  assert.ok(!ignores.includes("**/command*"), "Expected **/command* to be unhidden on live site");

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
