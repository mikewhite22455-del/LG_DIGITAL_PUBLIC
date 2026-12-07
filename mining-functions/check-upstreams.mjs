import { SOURCES } from "./routes.mjs";

const checks = {
  "nh-simple": body => body?.miningAlgorithms?.some(row =>
    row.algorithm?.toUpperCase() === "EQUIHASH" && Number(row.paying) > 0),
  "viabtc-pools": body => body?.data?.some(row =>
    row.coin?.toUpperCase() === "ZEC" && Number(row.unit_output_currency) > 0 && Boolean(row.hash_unit)),
};

let failed = false;
await Promise.all(Object.entries(checks).map(async ([id, validate]) => {
  try {
    const response = await fetch(SOURCES[id], {
      headers: { Accept: "application/json" }, redirect: "error", signal: AbortSignal.timeout(8000),
    });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    if (!response.headers.get("content-type")?.includes("application/json")) {
      throw new Error("not JSON");
    }
    if (!validate(await response.json())) throw new Error("missing usable Z15 Pro quote fields");
    console.log(`${id}: usable public quote shape`);
  } catch (error) {
    console.error(`${id}: ${error.message}`);
    failed = true;
  }
}));
if (failed) process.exitCode = 1;
