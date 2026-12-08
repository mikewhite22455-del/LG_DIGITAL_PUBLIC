import test from "node:test";
import assert from "node:assert/strict";
import { retainFreshFeeds } from "./collect.mjs";

test("partial refresh preserves fresh known rows without resetting their ages", () => {
  const now = 5_000_000;
  const nice = { observedAt: now, value: { new: true } };
  const via = { observedAt: now - 600_000, value: { previous: true } };
  const stale = { observedAt: now - 25 * 60_000 - 1, value: { stale: true } };
  const current = { version: 1, generatedAt: now, feeds: {
    "nh-simple": nice, "viabtc-pools": null, "nh-algorithms": null,
  } };
  const previous = { version: 1, feeds: {
    "nh-simple": via, "viabtc-pools": via, "nh-algorithms": stale, unrelated: via,
  } };
  assert.deepEqual(retainFreshFeeds(current, previous), { ...current, feeds: {
    "nh-simple": nice, "viabtc-pools": via, "nh-algorithms": null,
  } });
});

test("an expired backup is dropped even when neither provider refreshes", () => {
  const now = 5_000_000;
  const current = { version: 1, generatedAt: now, feeds: {
    "nh-simple": null, "viabtc-pools": null,
  } };
  const expired = { observedAt: now - 25 * 60_000 - 1, value: { stale: true } };
  const previous = { version: 1, feeds: { "nh-simple": expired, "viabtc-pools": expired } };
  assert.deepEqual(retainFreshFeeds(current, previous), current);
});
