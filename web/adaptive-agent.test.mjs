import { test } from "node:test";
import assert from "node:assert/strict";
import { createPaperAgent, setPaperAgentMode, stepPaperAgent } from "./adaptive-agent.mjs";

const time = 1_000_000;
const tick = (state, price, offset = 0, change = 2) =>
  stepPaperAgent(state, { price, change, fetchedAt: time + offset }, time + offset);
const start = () => setPaperAgentMode(createPaperAgent(), "running");

test("paper entries require an active session and fresh data; duplicate quotes are ignored", () => {
  const idle = createPaperAgent();
  assert.equal(tick(idle, 100), idle);
  assert.equal(tick(start(), 100, 0, 0).orders.length, 0);
  assert.equal(stepPaperAgent(start(), { price: 100, change: 2, fetchedAt: time }, time + 120_001).orders.length, 0);
  const entered = tick(start(), 100);
  assert.equal(entered.orders[0].amount, 100);
  assert.equal(tick(entered, 90), entered);
});

test("exit-only permits trailing exits and prevents new entries", () => {
  const holding = tick(tick(start(), 100), 110, 1_000);
  const exitOnly = setPaperAgentMode(holding, "exit-only");
  const sold = tick(exitOnly, 105, 2_000);
  assert.equal(sold.orders[0].side, "SELL");
  assert.equal(sold.position, null);
  assert.equal(tick(sold, 115, 1_000_000).orders.length, 2);
});

test("drawdown locks entries, cooldown applies after exits, and restart is paused", () => {
  const initialFill = tick(start(), 100);
  const locked = tick(initialFill, 40, 1_000);
  assert.equal(locked.drawdownLocked, true);
  assert.equal(locked.orders[0].side, "SELL");
  assert.equal(setPaperAgentMode(locked, "running").mode, "exit-only");
  const sold = tick(initialFill, 96, 1_000);
  assert.equal(tick(sold, 110, 60_000).orders.length, 2);
  assert.equal(tick(sold, 110, 901_000).orders[0].side, "BUY");
  assert.equal(createPaperAgent().mode, "paused");
  assert.equal(createPaperAgent().orders.length, 0);
});
