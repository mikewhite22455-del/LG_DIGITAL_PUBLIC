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
