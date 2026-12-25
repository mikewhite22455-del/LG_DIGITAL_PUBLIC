import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";

// Exercise the shipped browser entry point with the real page's element IDs.
// Network requests and timers stay inert: this test needs no provider account.
function pageHarness(html) {
  const nodes = [];
  const byId = new Map();
  const documentListeners = new Map();
  for (const [, , rawAttrs] of html.matchAll(/<([a-z][\w-]*)\b([^>]*)>/gi)) {
    const attrs = Object.fromEntries(
      Array.from(rawAttrs.matchAll(/([\w:-]+)(?:="([^"]*)")?/g),
        ([, name, value]) => [name, value ?? ""]),
    );
    const listeners = new Map();
    const node = {
      attrs, listeners,
      value: attrs.value ?? "",
      checked: Object.hasOwn(attrs, "checked"),
      textContent: "", innerHTML: "", style: {},
      classList: { toggle() {}, add() {}, remove() {} },
      getAttribute(name) { return attrs[name] ?? null; },
      setAttribute(name, value) { attrs[name] = value; },
      addEventListener(type, handler) {
        if (!listeners.has(type)) listeners.set(type, []);
        listeners.get(type).push(handler);
      },
      querySelector() { return null; },
      replaceChildren() {},
      append() {},
      dispatch(type) {
        for (const handler of listeners.get(type) ?? []) handler({ target: node });
      },
    };
    nodes.push(node);
    if (attrs.id) byId.set(attrs.id, node);
  }
  const document = {
    readyState: "loading",
    hidden: false,
    getElementById(id) { return byId.get(id) ?? null; },
    querySelectorAll(selector) {
      const attr = /^\[([^\]]+)\]$/.exec(selector)?.[1];
      if (attr) return nodes.filter(node => Object.hasOwn(node.attrs, attr));
      if (selector.startsWith(".")) {
        return nodes.filter(node => (node.attrs.class ?? "").split(/\s+/).includes(selector.slice(1)));
      }
      throw new Error(`Unexpected test selector: ${selector}`);
    },
    addEventListener(type, handler) { documentListeners.set(type, handler); },
  };
  return { document, byId, documentListeners };
}

test("mining page initializes without offers and its sample simulation remains usable", async t => {
  const html = await readFile(new URL("./hashrate-lab.html", import.meta.url), "utf8");
  const page = pageHarness(html);
  const requests = [];
  const replacements = {
    document: page.document,
    window: {
      localStorage: { getItem: () => "{}", setItem() {} },
      setInterval: () => 1, clearInterval() {}, setTimeout: () => 1,
    },
    fetch: url => {
      requests.push(String(url));
      return new Promise(() => {});
    },
  };
  for (const [name, value] of Object.entries(replacements)) {
    const previous = Object.getOwnPropertyDescriptor(globalThis, name);
    Object.defineProperty(globalThis, name, { configurable: true, writable: true, value });
    t.after(() => {
      if (previous) Object.defineProperty(globalThis, name, previous);
      else delete globalThis[name];
    });
  }

  await import("./hashrate-lab.js?startup-regression");
  const start = page.documentListeners.get("DOMContentLoaded");
  assert.equal(typeof start, "function");
  assert.doesNotThrow(() => start());

  // The default sample P&L must never appear as a live payout in the floating HUD.
  const text = id => page.byId.get(id).textContent;
  const hud = page.byId.get("hl-hud");
  function idle(currency) {
    for (const id of ["hl-hud-profit", "hl-hud-spent", "hl-hud-payout", "hl-hud-create-fee"]) {
      assert.equal(text(id), `$0.00 ${currency}`);
    }
    assert.match(text("hl-hud-source"), /No active calculation/);
    assert.doesNotMatch(text("hl-hud-source"), /Live P&L/);
  }
  idle("CAD");
  assert.match(text("hl-hud-ticker"), /no payout recorded/);
  assert.equal(hud.hidden, false);
  // Currency changes do not turn sample defaults into apparent live money.
  page.byId.get("hl-curr-usd").dispatch("click");
  idle("USD");
  page.byId.get("hl-curr-cad").dispatch("click");
  idle("CAD");
  // Explicit calculator interaction activates only the relevant estimate.
  page.byId.get("hl-units").value = "20";
  page.byId.get("hl-units").dispatch("input");
  assert.match(text("hl-hud-source"), /Estimated P&L · comparison sample/);
  assert.match(text("hl-hud-ticker"), /not a verified payout/);
  assert.notEqual(text("hl-hud-spent"), "$0.00 CAD");
  page.byId.get("hl-curr-usd").dispatch("click");
  assert.match(text("hl-hud-source"), /comparison sample.*USD/);
  page.byId.get("hl-curr-cad").dispatch("click");
  page.byId.get("hl-amount").value = "150";
  page.byId.get("hl-amount").dispatch("input");
  assert.match(text("hl-hud-source"), /Estimated P&L · order simulation/);
  page.byId.get("hl-profit-payout").value = "300";
  page.byId.get("hl-profit-payout").dispatch("input");
  assert.match(text("hl-hud-source"), /Calculated P&L · manual inputs/);
  assert.match(text("hl-hud-payout"), /\$300\.00 CAD/);
  assert.match(text("hl-hud-ticker"), /not a verified payout/);
  page.byId.get("hl-profit-spent").value = "";
  page.byId.get("hl-profit-spent").dispatch("input");
  idle("CAD");
  assert.match(text("hl-hud-ticker"), /Enter valid amounts/);
  page.byId.get("hl-hud-close").dispatch("click");
  assert.equal(hud.hidden, true);
  page.byId.get("hl-curr-usd").dispatch("click");
  assert.equal(hud.hidden, true);
  // A new explicit calculator edit can reopen the dismissed HUD.
  page.byId.get("hl-units").dispatch("change");
  assert.equal(hud.hidden, false);
  assert.match(text("hl-hud-source"), /comparison sample.*USD/);
  page.byId.get("hl-curr-cad").dispatch("click");

  const chart = page.byId.get("hl-vm-chart");
  assert.match(chart.innerHTML, /Sample rental revenue vs spend/);
  assert.doesNotMatch(chart.innerHTML, /Live Payout/);
  assert.match(page.byId.get("hl-vm-selected-title").textContent, /Sample BTC rental/);
  assert.match(page.byId.get("hl-vm-list").innerHTML, /No current offers/);

  // These listeners and requests are initialized after the first chart render.
  assert.equal(page.byId.get("hl-pc-run").listeners.get("click")?.length, 1);
  assert.equal(page.byId.get("hl-strategy-refresh").listeners.get("click")?.length, 1);
  assert.ok(requests.includes("/api/nicehash/optimizer"));

  page.byId.get("hl-vm-ff").dispatch("click");
  assert.match(page.byId.get("hl-vm-elapsed").textContent, /Elapsed: 1\.0h/);
  assert.match(chart.innerHTML, /Sample rental revenue vs spend/);
  assert.doesNotMatch(chart.innerHTML, /NaN|undefined/);
  page.byId.get("hl-vm-reset").dispatch("click");
  assert.match(page.byId.get("hl-vm-elapsed").textContent, /Elapsed: 0\.0h/);
});
