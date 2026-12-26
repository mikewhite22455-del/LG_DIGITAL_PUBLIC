import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { createHash } from "node:crypto";
const read = path => readFile(new URL(path, import.meta.url), "utf8");
test("public visual-only Adaptive Miner palette is texture-free and content-versioned", async () => {
  const css=await read("site-palette.css");
  assert.ok(css.includes("background-color: #020A0D"));
  assert.ok(!css.includes("url(") && !css.includes("circuit-background"));
  assert.ok(css.includes("background: #01090E"));
  assert.ok(css.includes("#home .home-desktop-topbar::after { display: none"));
  assert.ok(css.includes("width: 80%; height: 80%; max-width: 80%; max-height: 80%; object-fit: contain"));
  const version=createHash("sha256").update(css).digest("hex").slice(0,16);
  for (const p of ["index.html","concierge.html","delete-account.html","download.html","enterprise.html","faq.html","features.html","hashrate-lab.html","how-it-works.html","links.html","memberships.html","miner-store.html","partners.html","privacy.html","share.html","terms.html","tools.html","trading-desk.html","videos.html","store/index.html"]) {
    const html=await read(p);
    assert.ok(html.includes('/site-palette.css?v='+version+'"'),p);
    assert.ok(html.includes("site-ticker.js"),p);
    assert.ok(html.includes("data-site-menu") || (p==="store/index.html" && html.includes("class=\"menu-toggle\"")),p);
  }
});
