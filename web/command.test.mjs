import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { createApp } from "./server.mjs";
import { once } from "node:events";

test("Home is the only Command Center on desktop and mobile", async () => {
  const hosting = JSON.parse(await readFile(new URL("../firebase.json", import.meta.url))).hosting;
  assert.ok(hosting.ignore.includes("**/hashcade*"));
  const app = createApp({env:{},growthPersist:false}).listen(0, "127.0.0.1");
  await once(app, "listening");
  try {
    const base = "http://127.0.0.1:" + app.address().port;
    const html = await (await fetch(base)).text();
    assert.match(html, /LG Digital Command Center/);
    assert.match(html, /class="mining-primary" href="https:\/\/app\.lg-digital\.ca\/studio-v5\.html#miner"/);
    assert.doesNotMatch(html, /id="mining"|src="\/home-mining\.js/);
    assert.doesNotMatch(html, /Mobile Command|href="\/command"/);
    for (const source of ["/command", "/command.html", "/mobile", "/start"]) {
      assert.ok(hosting.redirects.some(r => r.source === source && r.type === 301 && r.destination === "/"));
      assert.ok(!hosting.rewrites.some(r => r.source === source));
      for (const method of ["GET", "HEAD"]) {
        const res = await fetch(base + source + "?ref=old", {method, redirect:"manual"});
        assert.equal(res.status, 301);
        assert.equal(res.headers.get("location"), "/?ref=old");
      }
      assert.equal(await (await fetch(base + source)).text(), html);
    }
    for (const asset of ["/home-center.css", "/home-center.js", "/home-mining.js"]) {
      assert.equal((await fetch(base + asset)).status, 200);
    }
    assert.doesNotMatch(await (await fetch(base + "/sitemap.xml")).text(), /ca\/command</);
    assert.match(await (await fetch(base + "/owner")).text(), /noindex/);
  } finally { app.close(); }
});
