import assert from "node:assert/strict";
import { test } from "node:test";
import { createAiReportReceiver } from "./ai-reports.mjs";

const reportId = "4e4e789c-d7dd-45a5-ac80-7b725a004e48";
const valid = { surface: "advisor", reportId, excerpt: "  Selected AI response.  " };

async function invoke({ method = "POST", contentType = true, rawSize = 150,
  token = "example-attestation", body = valid, verifier = () => {},
  storer = () => "accepted" } = {}) {
  const result = { status: 0, writes: [], verified: [], responseHeaders: {} };
  const req = {
    method, rawBody: Buffer.alloc(rawSize), body,
    is: () => contentType, get: () => token,
  };
  const res = {
    setHeader(key, value) { result.responseHeaders[key] = value; },
    status(s) { result.status = s; return this; },
    end() {},
  };
  await createAiReportReceiver({
    verify: async input => { result.verified.push(input); await verifier(input); },
    store: async data => { result.writes.push(data); return storer(data); },
  })(req, res);
  return result;
}

test("all three AI surfaces store only the confirmed selected excerpt and report key", async () => {
  for (const surface of ["advisor", "floating_advisor", "nicehash_support"]) {
    const result = await invoke({ body: { ...valid, surface } });
    assert.equal(result.status, 204);
    assert.equal(result.responseHeaders["Cache-Control"], "no-store");
    assert.deepEqual(result.writes, [{ surface, reportId, excerpt: "Selected AI response." }]);
  }
});

test("config/transport errors and invalid attestation cannot write", async () => {
  for (const [args, code] of [
    [{ method: "GET" }, 405], [{ contentType: false }, 415], [{ token: "" }, 401],
    [{ rawSize: 16001 }, 413], [{ verifier: () => { throw Error(); } }, 401],
  ]) {
    const result = await invoke(args);
    assert.equal(result.status, code);
    assert.deepEqual(result.writes, []);
  }
});

test("rejects prompts, credentials, account context and invalid reports rather than storing them", async () => {
  for (const body of [
    { ...valid, account: { holdings: "test" } }, { ...valid, prompt: "test" },
    { ...valid, token: "test" }, { ...valid, excerpt: "" },
    { ...valid, excerpt: "x".repeat(2501) }, { ...valid, reportId: "bad" },
    { ...valid, surface: "not_an_ai_surface" },
  ]) {
    const result = await invoke({ body });
    assert.equal(result.status, 400);
    assert.deepEqual(result.writes, []);
    assert.deepEqual(result.verified, []);
  }
});

test("only acknowledges persisted or duplicate reports; no false success on failure", async () => {
  assert.equal((await invoke({ storer: () => "duplicate" })).status, 204);
  assert.equal((await invoke({ storer: () => "limited" })).status, 429);
  assert.equal((await invoke({ storer: () => { throw Error(); } })).status, 503);
});
