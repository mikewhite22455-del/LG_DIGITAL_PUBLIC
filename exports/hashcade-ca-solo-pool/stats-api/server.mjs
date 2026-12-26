/**
 * HASHCADE Canadian Solo Pool — Unified Read-Only Stats API
 * Merges live telemetry from both Stratum instances (:3333 Standard Rigs + :4444 NiceHash High-Diff)
 * into a single JSON schema compatible with HASHCADE Phase 1 (Solo) and Phase 2 (PPLNS/FPPS + CAD).
 */
import http from "node:http";
import { readFile } from "node:fs/promises";
import path from "node:path";

const PORT = Number(process.env.PORT || 8088);
const POOL_HOST = String(process.env.POOL_PUBLIC_HOST || "ca-solo.lg-digital.ca");
const POOL_FEE_PCT = Number(process.env.POOL_FEE_PCT || 1.0);
const POOL_MODE = ["solo", "pplns", "fpps"].includes(process.env.POOL_MODE) ? process.env.POOL_MODE : "solo";
const STANDARD_LOG_DIR = process.env.STANDARD_LOG_DIR || "/logs/standard";
const NICEHASH_LOG_DIR = process.env.NICEHASH_LOG_DIR || "/logs/nicehash";
const CORS_ORIGIN = process.env.STATS_CORS_ORIGIN || "https://lg-digital.ca";

const BTC_ADDR_RE = /^(bc1[ac-hj-np-z02-9]{25,87}|[13][a-km-zA-HJ-NP-Z1-9]{25,34})$/;

function parseHashrateToGhs(raw) {
  if (typeof raw === "number" && Number.isFinite(raw)) return Math.max(0, raw);
  const m = String(raw || "").trim().match(/^([\d.]+)\s*([kKmMgGtTpPeE])?/);
  if (!m) return 0;
  const n = Number(m[1]);
  const mult = { "": 1e-9, K: 1e-6, M: 1e-3, G: 1, T: 1e3, P: 1e6, E: 1e9 }[(m[2] || "").toUpperCase()] ?? 1;
  return Number.isFinite(n) ? n * mult : 0;
}

async function readJsonSafe(filePath) {
  try {
    const raw = await readFile(filePath, "utf8");
    // CKPool writes newline-separated JSON objects in pool.status; take last valid line or full doc
    try {
      return JSON.parse(raw);
    } catch {
      const lines = raw.trim().split(/\r?\n/).filter(Boolean);
      return lines.reduce((acc, line) => Object.assign(acc, JSON.parse(line)), {});
    }
  } catch {
    return null;
  }
}

function sendJson(res, status, body) {
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    "Access-Control-Allow-Origin": CORS_ORIGIN,
    "Access-Control-Allow-Methods": "GET, OPTIONS",
  });
  res.end(JSON.stringify(body));
}

async function loadMergedMiner(address) {
  // Path traversal guard: strict BTC address regex + basename
  if (!BTC_ADDR_RE.test(address)) return null;
  const safeName = path.basename(address);
  const [std, nh] = await Promise.all([
    readJsonSafe(path.join(STANDARD_LOG_DIR, "users", safeName)),
    readJsonSafe(path.join(NICEHASH_LOG_DIR, "users", safeName)),
  ]);
  if (!std && !nh) return null;

  const sources = [
    std ? { port: 3333, tag: "standard", data: std } : null,
    nh ? { port: 4444, tag: "nicehash", data: nh } : null,
  ].filter(Boolean);

  let hashrateGhs = 0;
  let hashrate1hGhs = 0;
  let shares = 0;
  let bestDiff = 0;
  let bestSessionDiff = 0;
  let lastShareSec = 0;
  const workers = [];

  for (const src of sources) {
    const d = src.data;
    hashrateGhs += parseHashrateToGhs(d.hashrate5m || d.hashrate1m || 0);
    hashrate1hGhs += parseHashrateToGhs(d.hashrate1hr || 0);
    shares += Math.max(0, Math.floor(Number(d.shares) || 0));
    bestDiff = Math.max(bestDiff, Number(d.bestever || d.bestshare || 0));
    bestSessionDiff = Math.max(bestSessionDiff, Number(d.bestshare || 0));
    lastShareSec = Math.max(lastShareSec, Number(d.lastshare || 0));
    if (Array.isArray(d.worker)) {
      for (const w of d.worker) {
        const wGhs = parseHashrateToGhs(w.hashrate5m || w.hashrate1m || 0);
        workers.push({
          name: `${String(w.workername || "rig").split(".").pop() || "rig"} (:${src.port})`,
          port: src.port,
          hashrateGhs: Number(wGhs.toFixed(2)),
          bestDiff: Number(w.bestever || w.bestshare || 0),
          online: wGhs > 0,
        });
      }
    }
  }

  return {
    poolName: "HASHCADE Canada Solo Pool",
    poolHost: POOL_HOST,
    poolMode: POOL_MODE,
    feePct: POOL_FEE_PCT,
    coin: "btc",
    address: safeName,
    hashrateGhs: Number(hashrateGhs.toFixed(2)),
    hashrate1hGhs: Number(hashrate1hGhs.toFixed(2)),
    workersOnline: workers.filter((w) => w.online).length,
    shares,
    bestDiff,
    bestSessionDiff,
    lastShareSec: lastShareSec || null,
    workers,
    pendingPayoutBtc: 0,
    payoutCurrency: "BTC",
    observedAt: Date.now(),
  };
}

const server = http.createServer(async (req, res) => {
  if (req.method === "OPTIONS") {
    res.writeHead(204, {
      "Access-Control-Allow-Origin": CORS_ORIGIN,
      "Access-Control-Allow-Methods": "GET, OPTIONS",
    });
    res.end();
    return;
  }
  if (req.method !== "GET") {
    sendJson(res, 405, { error: "Method not allowed" });
    return;
  }
  const urlObj = new URL(req.url || "/", "http://127.0.0.1");
  if (urlObj.pathname === "/health") {
    sendJson(res, 200, { ok: true, poolHost: POOL_HOST, poolMode: POOL_MODE, feePct: POOL_FEE_PCT });
    return;
  }
  if (urlObj.pathname === "/api/pool/status") {
    const [std, nh] = await Promise.all([
      readJsonSafe(path.join(STANDARD_LOG_DIR, "pool", "pool.status")),
      readJsonSafe(path.join(NICEHASH_LOG_DIR, "pool", "pool.status")),
    ]);
    const totalGhs =
      parseHashrateToGhs(std?.hashrate5m || 0) + parseHashrateToGhs(nh?.hashrate5m || 0);
    sendJson(res, 200, {
      poolName: "HASHCADE Canada Solo Pool",
      poolHost: POOL_HOST,
      poolMode: POOL_MODE,
      feePct: POOL_FEE_PCT,
      ports: { standard: 3333, nicehash: 4444 },
      totalHashrateGhs: Number(totalGhs.toFixed(2)),
      standardWorkers: Number(std?.Workers || 0),
      nicehashWorkers: Number(nh?.Workers || 0),
      phase2Ready: true,
      observedAt: Date.now(),
    });
    return;
  }
  const minerMatch = urlObj.pathname.match(/^\/api\/miners\/([^/]+)$/);
  if (minerMatch) {
    const addr = decodeURIComponent(minerMatch[1]);
    if (!BTC_ADDR_RE.test(addr)) {
      sendJson(res, 400, { error: "Invalid Bitcoin payout address." });
      return;
    }
    const stats = await loadMergedMiner(addr);
    if (!stats) {
      sendJson(res, 404, { error: "No active shares found for this address on HASHCADE CA Solo yet." });
      return;
    }
    sendJson(res, 200, stats);
    return;
  }
  sendJson(res, 404, { error: "Not found" });
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`HASHCADE Pool Stats API listening on :${PORT} (${POOL_MODE} · ${POOL_FEE_PCT}% fee)`);
});
