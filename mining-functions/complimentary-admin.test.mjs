import { test } from "node:test";
import assert from "node:assert/strict";
import { parseRequest, run } from "./complimentary-admin.mjs";

const identity = ["--project", "test-project", "--database", "test-database", "--email", "Friend@example.com"];
const grant = ["grant", ...identity, "--tier", "elite", "--days", "30"];
const revoke = ["revoke", ...identity];
function fixture() {
  let data, writes = 0, resolved;
  const services = {
    user: async email => { resolved = email; return { uid: "fixture-uid", email, emailVerified: true }; },
    ref: uid => {
      assert.equal(uid, "fixture-uid");
      return { set: async value => { writes++; data = value; }, delete: async () => { writes++; data = undefined; },
        get: async () => ({ exists: !!data, data: () => data }) };
    },
    now: () => 0,
    timestamp: v => ({ toMillis: () => v })
  };
  return { services, writes: () => writes, data: () => data, resolved: () => resolved };
}
test("preview resolves only the requested email; it never writes", async () => {
  const f = fixture();
  const result = await run(parseRequest(grant), f.services);
  assert.equal(result.applied, false);
  assert.equal(f.resolved(), "friend@example.com");
  assert.equal(f.writes(), 0);
});
test("apply grants exactly one UID and checks read-back; revoke removes only that document", async () => {
  const f = fixture();
  assert.equal((await run(parseRequest([...grant, "--apply"]), f.services)).applied, true);
  assert.deepEqual(Object.keys(f.data()).sort(), ["expiresAt", "tier", "uid"]);
  assert.equal(f.data().tier, "elite");
  assert.equal(f.data().expiresAt.toMillis(), 30 * 86_400_000);
  await run(parseRequest([...revoke, "--apply"]), f.services);
  assert.equal(f.data(), undefined);
  assert.equal(f.writes(), 2);
});
test("unverified, disabled or different email never receives a grant", async () => {
  for (const override of [{ emailVerified: false }, { disabled: true }, { email: "other@example.com" }]) {
    const f = fixture();
    f.services.user = async () => ({ uid: "fixture-uid", email: "friend@example.com", emailVerified: true, ...override });
    await assert.rejects(run(parseRequest([...grant, "--apply"]), f.services), /exact recipient/);
    assert.equal(f.writes(), 0);
  }
});
test("blankets, founder grants, malformed duration and revoke with extra options are denied", () => {
  for (const args of [
    ["grant", ...identity, "--all", "--tier", "elite", "--days", "30"],
    ["grant", ...identity, "--tier", "founder", "--days", "30"],
    ["grant", ...identity, "--tier", "pro", "--days", "366"],
    ["grant", ...identity, "--tier", "elite", "--days", "1e2"],
    [...revoke, "--tier", "elite"]
  ]) assert.throws(() => parseRequest(args));
});
