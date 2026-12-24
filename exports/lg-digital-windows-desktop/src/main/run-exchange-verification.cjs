"use strict";

const { runAllExchangeVerifications } = require("./exchange-verification.cjs");

async function main() {
  const report = await runAllExchangeVerifications();
  console.log(JSON.stringify(report, null, 2));
  if (!report.allPassed) {
    process.exitCode = 1;
  }
}

main().catch((err) => {
  console.error(err);
  process.exitCode = 1;
});
