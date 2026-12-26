"use strict";

const path = require("node:path");
const { spawn } = require("node:child_process");

const rootDir = path.resolve(__dirname, "..");
const electronBin = require("electron");

const child = spawn(electronBin, ["."], {
  cwd: rootDir,
  stdio: "inherit",
  env: {
    ...process.env,
    LG_PRIVATE_OWNER_LIVE: "1",
  },
});

child.on("exit", (code) => {
  process.exit(code ?? 0);
});
