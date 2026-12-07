import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { estimateBuyerFees, buildAlgoCompare } from "../web/hashrate-lab.mjs";
import { scoreBuyerOpportunity } from "../web/nicehash-public.mjs";
const defaults = { marketPrice: 0.001, poolRevenue: 0.00104, orderSpent: 0.001, poolFeeRate: 0.01, otherFees: 0.00001 };
test("a positive gross margin can be a loss after all fees", () => {
  const r = estimateBuyerFees(defaults);
  assert.ok(Math.abs(r.buyerFee - 0.00003) < 1e-12);
  assert.ok(Math.abs(r.poolFee - 0.0000104) < 1e-12);
  assert.ok(Math.abs(r.allInCost - 0.00105) < 1e-12);
  assert.ok(Math.abs(r.profit + 0.0000204) < 1e-12);
  assert.ok(r.netPct < 0);
});
test("missing quotes and negative fees are not taken as zero", () => {
  for (const change of [{ marketPrice: null }, { poolRevenue: NaN }, { orderSpent: 0 }, { otherFees: -1 }, {poolFeeRate: 1.1}]) {
    assert.equal(estimateBuyerFees({ ...defaults, ...change }), null);
  }
});
test("only compatible sample rate pairs are marked for fee estimates, and never recommended", () => {
  const row = { name: "SCRYPT", min_price: 0.001, speed_text: "MH/s" };
  const scored = scoreBuyerOpportunity(row, { marketPrice: 0.000001, marketUnit: "MH/s" });
  assert.equal(scored.buyerRevenueBasis, "normalized-sample");
  assert.ok(Math.abs(scored.poolRevenue - 0.000002) < 1e-15);
  assert.equal(scored.worthIt, false);
  assert.equal(scoreBuyerOpportunity(row, { marketPrice: 0.01, marketUnit: "Sol/s" }).buyerRevenueBasis, null);
  assert.ok(buildAlgoCompare().every(x => x.worthIt === false));
});

test("web buyer and P&L panels distinguish a blank withdrawal fee from zero", async () => {
  const scriptUrl = new URL("../web/hashrate-lab.js", import.meta.url);
  const script = (await readFile(scriptUrl, "utf8")).replace(
    /from "(\.\/[^"]+)"/g,
    (_, path) => 'from "' + new URL(path, scriptUrl).href + '"',
  );
  // Run the shipped renderers with a small DOM stand-in, without booting live scans.
  const elements = new Map(Object.entries({
    "hl-profit-spent": { value: "138" },
    "hl-profit-payout": { value: "144.77" },
    "hl-profit-btc-usd": { value: "" },
    "hl-profit-poolfee": { value: "0" },
    "hl-profit-other": { value: "0" },
    "hl-optimizer-list": {},
    "hl-profit-result": {},
    "hl-profit-band": {},
  }));
  const moduleText = script + '\nexport function renderBuyer(row) { optimizerTab = "buyer"; optimizerPayload = { buyerTop10: [row] }; renderOptimizerList(); }\nexport { renderProfit };';
  const originalDocument = globalThis.document;
  globalThis.document = {
    readyState: "loading",
    addEventListener() {},
    getElementById: (id) => elements.get(id) ?? null,
  };
  try {
    const { renderBuyer, renderProfit } = await import("data:text/javascript," + encodeURIComponent(moduleText));
    const row = { algorithm: "SCRYPT", buyerRevenueBasis: "normalized-sample", marketPrice: 0.001, poolRevenue: 0.001049 };
    const list = elements.get("hl-optimizer-list");
    const fee = elements.get("hl-profit-other");
    const result = elements.get("hl-profit-result");
    for (const blank of ["", " "]) {
      fee.value = blank;
      renderBuyer(row);
      renderProfit();
      assert.match(list.innerHTML, /Net unavailable/);
      assert.doesNotMatch(list.innerHTML, /Sample net/);
      assert.equal(result.textContent, "—");
    }
    fee.value = "0";
    renderBuyer(row);
    renderProfit();
    assert.match(list.innerHTML, /Sample net <strong>\+[^<]+<\/strong>/);
    assert.match(result.textContent, /^\+/);
    fee.value = "1.38";
    renderBuyer(row);
    renderProfit();
    assert.match(list.innerHTML, /Sample net <strong>-[^<]+<\/strong>/);
    assert.match(result.textContent, /^-/);
  } finally {
    if (originalDocument === undefined) delete globalThis.document;
    else globalThis.document = originalDocument;
  }
});
