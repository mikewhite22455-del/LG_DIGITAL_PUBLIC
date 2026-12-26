"use strict";

/**
 * LG DIGITAL · HASHCADE Desktop Native Solo Rig Scanner & Live Pool Fetcher
 *
 * Security boundaries:
 * - LAN rig discovery (Bitaxe/AxeOS HTTP :80 and CGMiner/Antminer/WhatsMiner/Braiins TCP :4028)
 *   is strictly restricted to RFC1918 private networks (10.x, 172.16-31.x, 192.168.x), max /24 (254 IPs).
 * - Loopback (127.x), cloud metadata (169.254.x), multicast, and public IPs are blocked for LAN scans.
 * - Outbound solo pool & NiceHash read-only API calls use strict HTTPS host allowlists and redirect: "error".
 */

const net = require("node:net");
const crypto = require("node:crypto");

const TWOMINERS_SOLO_HOSTS = Object.freeze({
  btc: "solo-btc.2miners.com",
  ltc: "solo-ltc.2miners.com",
  zec: "solo-zec.2miners.com",
  kas: "solo-kas.2miners.com",
  rvn: "solo-rvn.2miners.com",
  etc: "solo-etc.2miners.com",
  erg: "solo-erg.2miners.com",
  flux: "solo-flux.2miners.com",
  ckb: "solo-ckb.2miners.com",
});

function parseIpv4Octets(ip) {
  const m = String(ip || "").trim().match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/);
  if (!m) return null;
  const o = m.slice(1).map((x) => Number(x));
  if (o.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) return null;
  return o;
}

function isPrivateRfc1918Ipv4(ip) {
  const o = parseIpv4Octets(ip);
  if (!o) return false;
  if (o[0] === 127 || o[0] === 0 || o[0] >= 224) return false;
  if (o[0] === 169 && o[1] === 254) return false;
  if (o[0] === 10) return true;
  if (o[0] === 172 && o[1] >= 16 && o[1] <= 31) return true;
  if (o[0] === 192 && o[1] === 168) return true;
  return false;
}

function validateLocalLanIp(raw, { allowLoopbackForTest = false } = {}) {
  const clean = String(raw || "").trim().replace(/^https?:\/\//i, "").replace(/\/.*$/, "").replace(/:\d+$/, "");
  const o = parseIpv4Octets(clean);
  if (!o) return { valid: false, error: "Enter a valid local IPv4 address (e.g., 192.168.1.42)." };
  if (allowLoopbackForTest && clean === "127.0.0.1") {
    return { valid: true, ip: "127.0.0.1" };
  }
  if (!isPrivateRfc1918Ipv4(clean)) {
    return {
      valid: false,
      error: "Blocked for safety: only private LAN IPs (192.168.x.x, 10.x.x.x, 172.16–31.x.x) are permitted.",
    };
  }
  if (o[3] === 0 || o[3] === 255) {
    return { valid: false, error: "Enter a device IP (.1 to .254), not a network or broadcast address." };
  }
  return { valid: true, ip: o.join(".") };
}

function parseLanScanRange(raw) {
  const clean = String(raw || "").trim();
  if (!clean) {
    return { valid: false, error: "Enter a LAN subnet (192.168.1.0/24) or range (192.168.1.10-192.168.1.60)." };
  }
  const cidr = clean.match(/^(\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3})\/(\d{1,2})$/);
  if (cidr) {
    if (!isPrivateRfc1918Ipv4(cidr[1])) {
      return { valid: false, error: "Subnet scans are strictly limited to private RFC1918 LAN ranges." };
    }
    const prefix = Number(cidr[2]);
    if (!Number.isInteger(prefix) || prefix < 24 || prefix > 30) {
      return { valid: false, error: "Subnet mask must be between /24 (max 254 hosts) and /30." };
    }
    const o = parseIpv4Octets(cidr[1]);
    const blockSize = 1 << (32 - prefix);
    const startHost = Math.floor(o[3] / blockSize) * blockSize;
    const ips = [];
    for (let h = startHost + 1; h < startHost + blockSize - 1; h += 1) {
      if (h >= 1 && h <= 254) ips.push(`${o[0]}.${o[1]}.${o[2]}.${h}`);
    }
    return { valid: true, label: `${o[0]}.${o[1]}.${o[2]}.${startHost}/${prefix}`, ips };
  }

  const range = clean.match(/^(\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3})\s*-\s*(\d{1,3}(?:\.\d{1,3}\.\d{1,3}\.\d{1,3})?)$/);
  if (range) {
    const startCheck = validateLocalLanIp(range[1]);
    if (!startCheck.valid) return startCheck;
    const sO = parseIpv4Octets(startCheck.ip);
    const endRaw = /^\d{1,3}$/.test(range[2]) ? `${sO[0]}.${sO[1]}.${sO[2]}.${range[2]}` : range[2];
    const endCheck = validateLocalLanIp(endRaw);
    if (!endCheck.valid) return endCheck;
    const eO = parseIpv4Octets(endCheck.ip);
    if (sO[0] !== eO[0] || sO[1] !== eO[1] || sO[2] !== eO[2] || eO[3] < sO[3]) {
      return { valid: false, error: "Range must stay within a single /24 LAN subnet with end >= start." };
    }
    const ips = [];
    for (let h = sO[3]; h <= eO[3]; h += 1) ips.push(`${sO[0]}.${sO[1]}.${sO[2]}.${h}`);
    return { valid: true, label: `${startCheck.ip}-${eO[3]}`, ips };
  }

  const single = validateLocalLanIp(clean);
  if (single.valid) return { valid: true, label: single.ip, ips: [single.ip] };
  return single;
}

function parseDifficulty(val) {
  if (typeof val === "number" && Number.isFinite(val)) return Math.max(0, val);
  const s = String(val || "").trim().replace(/,/g, "");
  const m = s.match(/^([\d.]+)\s*([kKmMgGtTpPeE])?$/);
  if (!m) return Math.max(0, Number(s) || 0);
  const mult = { "": 1, K: 1e3, M: 1e6, G: 1e9, T: 1e12, P: 1e15, E: 1e18 }[(m[2] || "").toUpperCase()] || 1;
  return Number(m[1]) * mult;
}

function formatDiff(n) {
  const v = Number(n) || 0;
  if (v >= 1e15) return `${(v / 1e15).toFixed(2)} P`;
  if (v >= 1e12) return `${(v / 1e12).toFixed(2)} T`;
  if (v >= 1e9) return `${(v / 1e9).toFixed(2)} G`;
  if (v >= 1e6) return `${(v / 1e6).toFixed(2)} M`;
  if (v >= 1e3) return `${(v / 1e3).toFixed(2)} K`;
  return `${Math.round(v)}`;
}

function formatHashrateGhs(ghs) {
  const n = Number(ghs) || 0;
  if (n >= 1e6) return `${(n / 1e6).toFixed(2)} PH/s`;
  if (n >= 1e3) return `${(n / 1e3).toFixed(2)} TH/s`;
  if (n >= 1) return `${n.toFixed(1)} GH/s`;
  if (n >= 0.001) return `${(n * 1e3).toFixed(1)} MH/s`;
  return "0 GH/s";
}

function parseHashrateTextToGhs(raw) {
  if (typeof raw === "number" && Number.isFinite(raw)) return Math.max(0, raw);
  const s = String(raw || "").trim().replace(/\/s$/i, "");
  const m = s.match(/^([\d.]+)\s*([kKmMgGtTpPeE])?[hH]?$/);
  if (!m) return 0;
  const mult = { "": 1e-9, K: 1e-6, M: 1e-3, G: 1, T: 1e3, P: 1e6, E: 1e9 }[(m[2] || "").toUpperCase()] ?? 1;
  return Number(m[1]) * mult;
}

function formatUptime(sec) {
  const s = Math.max(0, Math.floor(Number(sec) || 0));
  const d = Math.floor(s / 86400);
  const h = Math.floor((s % 86400) / 3600);
  const m = Math.floor((s % 3600) / 60);
  if (d > 0) return `${d}d ${h}h`;
  if (h > 0) return `${h}h ${m}m`;
  return `${m}m`;
}

async function probeBitaxeHttp(ip, { port = 80, timeoutMs = 1200, fetchImpl = fetch, allowLoopbackForTest = false } = {}) {
  const check = validateLocalLanIp(ip, { allowLoopbackForTest });
  if (!check.valid) return null;
  const safePort = Number.isInteger(port) && port >= 1 && port <= 65535 ? port : 80;
  const url = safePort === 80
    ? `http://${check.ip}/api/system/info`
    : `http://${check.ip}:${safePort}/api/system/info`;

  try {
    const res = await fetchImpl(url, {
      method: "GET",
      redirect: "error",
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(timeoutMs),
    });
    if (!res.ok) return null;
    const raw = await res.json();
    if (!raw || typeof raw !== "object" || (raw.hashRate == null && !raw.ASICModel && !raw.stratumURL)) {
      return null;
    }
    const ghs = Number(raw.hashRate) || 0;
    const tempC = Number(raw.temp ?? raw.vrTemp ?? 0) || 0;
    const bestDiff = parseDifficulty(raw.bestDiff);
    const bestSessionDiff = parseDifficulty(raw.bestSessionDiff);
    const uptimeSec = Math.max(0, Math.floor(Number(raw.uptimeSeconds) || 0));
    const stratumHost = String(raw.stratumURL || "").trim();
    const stratumPort = raw.stratumPort ? `:${raw.stratumPort}` : "";

    return {
      id: `axeos:${check.ip}`,
      ip: check.ip,
      protocol: "axeos_http",
      protocolLabel: "Bitaxe / AxeOS",
      model: String(raw.ASICModel || raw.boardVersion || "Bitaxe / AxeOS").slice(0, 48),
      hostname: String(raw.hostname || `bitaxe-${check.ip.split(".").pop()}`).slice(0, 48),
      hashrateGhs: Number(ghs.toFixed(2)),
      hashrateText: formatHashrateGhs(ghs),
      bestDiff,
      bestDiffText: formatDiff(bestDiff),
      bestSessionDiff,
      bestSessionDiffText: formatDiff(bestSessionDiff),
      sharesAccepted: Math.max(0, Math.floor(Number(raw.sharesAccepted) || 0)),
      sharesRejected: Math.max(0, Math.floor(Number(raw.sharesRejected) || 0)),
      tempC: Number(tempC.toFixed(1)),
      fanRpm: Math.max(0, Math.round(Number(raw.fanrpm ?? raw.fanRpm ?? 0) || 0)),
      powerW: Number((Number(raw.power) || 0).toFixed(1)),
      poolUrl: stratumHost ? `${stratumHost}${stratumPort}` : "Solo Stratum",
      worker: String(raw.stratumUser || "").slice(0, 96),
      uptimeSec,
      uptimeText: formatUptime(uptimeSec),
      status: tempC >= 75 ? "overheat" : "online",
      lastSeenMs: Date.now(),
    };
  } catch {
    return null;
  }
}

function sendCgminerCommand(ip, port, command, timeoutMs = 1200) {
  return new Promise((resolve) => {
    let done = false;
    const chunks = [];
    const finish = (val) => {
      if (done) return;
      done = true;
      try { socket.destroy(); } catch { /* noop */ }
      resolve(val);
    };
    const socket = net.createConnection({ host: ip, port });
    socket.setTimeout(timeoutMs);
    socket.on("connect", () => {
      socket.write(`${JSON.stringify({ command })}\n`);
    });
    socket.on("data", (buf) => {
      chunks.push(buf);
      if (Buffer.concat(chunks).length > 128 * 1024) finish(null);
    });
    socket.on("end", () => {
      const text = Buffer.concat(chunks).toString("utf8").replace(/\0+$/g, "").trim();
      if (!text) return finish(null);
      try {
        finish(JSON.parse(text));
      } catch {
        finish(null);
      }
    });
    socket.on("timeout", () => finish(null));
    socket.on("error", () => finish(null));
  });
}

async function probeCgminerTcp(ip, { port = 4028, timeoutMs = 1200, allowLoopbackForTest = false } = {}) {
  const check = validateLocalLanIp(ip, { allowLoopbackForTest });
  if (!check.valid) return null;
  const safePort = Number.isInteger(port) && port >= 1 && port <= 65535 ? port : 4028;

  const summaryRaw = await sendCgminerCommand(check.ip, safePort, "summary", timeoutMs);
  const summary = Array.isArray(summaryRaw?.SUMMARY) ? summaryRaw.SUMMARY[0] : null;
  if (!summary || typeof summary !== "object") return null;

  const [devsRaw, poolsRaw] = await Promise.all([
    sendCgminerCommand(check.ip, safePort, "devs", timeoutMs),
    sendCgminerCommand(check.ip, safePort, "pools", timeoutMs),
  ]);

  let ghs = 0;
  if (Number.isFinite(Number(summary["GHS 5s"]))) ghs = Number(summary["GHS 5s"]);
  else if (Number.isFinite(Number(summary["GHS av"]))) ghs = Number(summary["GHS av"]);
  else if (Number.isFinite(Number(summary["MHS 5s"]))) ghs = Number(summary["MHS 5s"]) / 1000;
  else if (Number.isFinite(Number(summary["MHS av"]))) ghs = Number(summary["MHS av"]) / 1000;

  const devs = Array.isArray(devsRaw?.DEVS) ? devsRaw.DEVS : [];
  let maxTemp = 0;
  let fanRpm = 0;
  for (const d of devs) {
    const t = Number(d.Temperature ?? d["Chip Temp Max"] ?? d.temp ?? 0) || 0;
    if (t > maxTemp) maxTemp = t;
    const f = Number(d["Fan Speed In"] ?? d.Fan ?? d.fan ?? 0) || 0;
    if (f > fanRpm) fanRpm = f;
  }

  const pools = Array.isArray(poolsRaw?.POOLS) ? poolsRaw.POOLS : [];
  const activePool = pools.find((p) => p.Status === "Alive" && p.Stratum) || pools[0] || {};
  const statusObj = Array.isArray(summaryRaw?.STATUS) ? summaryRaw.STATUS[0] : {};
  const bestDiff = parseDifficulty(summary["Best Share"] ?? 0);
  const uptimeSec = Math.max(0, Math.floor(Number(summary.Elapsed) || 0));

  return {
    id: `cgminer:${check.ip}`,
    ip: check.ip,
    protocol: "cgminer_tcp",
    protocolLabel: "ASIC · CGMiner :4028",
    model: String(statusObj?.Description || "Antminer / ASIC").slice(0, 48),
    hostname: `asic-${check.ip.split(".").pop()}`,
    hashrateGhs: Number(ghs.toFixed(2)),
    hashrateText: formatHashrateGhs(ghs),
    bestDiff,
    bestDiffText: formatDiff(bestDiff),
    bestSessionDiff: bestDiff,
    bestSessionDiffText: formatDiff(bestDiff),
    sharesAccepted: Math.max(0, Math.floor(Number(summary.Accepted) || 0)),
    sharesRejected: Math.max(0, Math.floor(Number(summary.Rejected) || 0)),
    tempC: Number(maxTemp.toFixed(1)),
    fanRpm: Math.round(fanRpm),
    powerW: Number((Number(summary.Power ?? summary["Power Consumption"] ?? 0) || 0).toFixed(1)),
    poolUrl: String(activePool.URL || "Stratum Pool").slice(0, 96),
    worker: String(activePool.User || "").slice(0, 96),
    uptimeSec,
    uptimeText: formatUptime(uptimeSec),
    status: maxTemp >= 80 ? "overheat" : "online",
    lastSeenMs: Date.now(),
  };
}

async function probeSoloRig(ip, opts = {}) {
  const check = validateLocalLanIp(ip, { allowLoopbackForTest: Boolean(opts.allowLoopbackForTest) });
  if (!check.valid) return { found: false, ip: String(ip || ""), error: check.error };

  const [axe, cg] = await Promise.all([
    probeBitaxeHttp(check.ip, {
      port: opts.httpPort || 80,
      timeoutMs: opts.timeoutMs || 1200,
      fetchImpl: opts.fetchImpl || fetch,
      allowLoopbackForTest: Boolean(opts.allowLoopbackForTest),
    }),
    probeCgminerTcp(check.ip, {
      port: opts.cgminerPort || 4028,
      timeoutMs: opts.timeoutMs || 1200,
      allowLoopbackForTest: Boolean(opts.allowLoopbackForTest),
    }),
  ]);

  const rig = axe || cg;
  if (!rig) {
    return {
      found: false,
      ip: check.ip,
      error: `No Bitaxe (HTTP :80) or ASIC CGMiner (TCP :4028) API responded at ${check.ip}.`,
    };
  }
  return { found: true, rig };
}

async function scanLanForSoloRigs(rangeInput, { concurrency = 24, timeoutMs = 1100, fetchImpl = fetch } = {}) {
  const parsed = parseLanScanRange(rangeInput);
  if (!parsed.valid) return { ok: false, error: parsed.error, rigs: [], scanned: 0 };

  const ips = parsed.ips;
  const rigs = [];
  let cursor = 0;

  async function worker() {
    while (cursor < ips.length) {
      const idx = cursor;
      cursor += 1;
      const res = await probeSoloRig(ips[idx], { timeoutMs, fetchImpl });
      if (res.found && res.rig) rigs.push(res.rig);
    }
  }

  const workers = Array.from({ length: Math.min(concurrency, ips.length) }, () => worker());
  await Promise.all(workers);

  return {
    ok: true,
    range: parsed.label,
    scanned: ips.length,
    rigs,
  };
}

async function fetchSoloPoolStats({ pool = "ckpool_solo", coin = "btc", address = "", customStatsUrl = "" } = {}, fetchImpl = fetch) {
  const cleanAddr = String(address || "").trim();
  if (!cleanAddr || cleanAddr.length < 18 || cleanAddr.length > 120 || !/^[a-zA-Z0-9:_-]+$/.test(cleanAddr)) {
    return { ok: false, error: "Enter a valid public mining payout address." };
  }
  const safeAddr = encodeURIComponent(cleanAddr);
  let url = "";

  if (pool === "ckpool_solo") {
    url = `https://solo.ckpool.org/users/${safeAddr}`;
  } else if (pool === "ckpool_eu_solo") {
    url = `https://eusolo.ckpool.org/users/${safeAddr}`;
  } else if (pool === "public_pool") {
    url = `https://web.public-pool.io:40557/api/client/${safeAddr}`;
  } else if (pool === "twominers_solo") {
    const host = TWOMINERS_SOLO_HOSTS[String(coin || "btc").toLowerCase()];
    if (!host) return { ok: false, error: "Unsupported 2Miners SOLO coin." };
    url = `https://${host}/api/accounts/${safeAddr}`;
  } else if (pool === "hashcade_ca_solo") {
    const base = String(customStatsUrl || "").trim().replace(/\/+$/, "");
    if (!base) {
      return {
        ok: true,
        configured: false,
        poolId: "hashcade_ca_solo",
        message: "Deploy the HASHCADE Canadian Solo Pool Docker Kit on your VPS and paste its HTTPS Stats URL to monitor your own pool live—or select CKPool Solo / Public Pool / 2Miners SOLO today.",
      };
    }
    let parsedUrl;
    try {
      parsedUrl = new URL(base);
    } catch {
      return { ok: false, error: "Custom pool stats URL must be a valid public HTTPS endpoint." };
    }
    const host = parsedUrl.hostname.toLowerCase();
    if (
      parsedUrl.protocol !== "https:" ||
      host === "localhost" ||
      host.endsWith(".local") ||
      host.endsWith(".internal") ||
      host.startsWith("127.") ||
      host.startsWith("169.254.") ||
      isPrivateRfc1918Ipv4(host)
    ) {
      return { ok: false, error: "Custom pool stats URL must be a valid public HTTPS endpoint." };
    }
    url = `${parsedUrl.origin}${parsedUrl.pathname.replace(/\/+$/, "")}/api/miners/${safeAddr}`;
  } else {
    return { ok: false, error: "Unsupported solo pool id." };
  }

  try {
    const res = await fetchImpl(url, {
      method: "GET",
      redirect: "error",
      headers: { Accept: "application/json", "User-Agent": "LGDigital-HASHCADE-Desktop/2.6" },
      signal: AbortSignal.timeout(7000),
    });
    if (!res.ok) {
      return {
        ok: false,
        error: res.status === 404
          ? "No active shares found for this payout address on the selected pool yet."
          : `Solo pool returned HTTP ${res.status}.`,
      };
    }
    const raw = await res.json();
    return { ok: true, configured: true, poolId: pool, coin, address: cleanAddr, raw };
  } catch (err) {
    return { ok: false, error: err?.message || "Could not reach solo pool API." };
  }
}

async function fetchNiceHashReadOnlyOrders({ orgId = "", apiKey = "", apiSecret = "" } = {}, fetchImpl = fetch) {
  const cleanOrg = String(orgId || "").trim();
  const cleanKey = String(apiKey || "").trim();
  const cleanSecret = String(apiSecret || "").trim();
  if (!cleanOrg || !cleanKey || !cleanSecret) {
    return { ok: false, error: "Enter your read-only NiceHash Organization ID, API Key, and API Secret." };
  }
  const pathStr = "/main/api/v2/hashpower/myOrders";
  const queryStr = "status=ACTIVE&size=25";
  const xTime = String(Date.now());
  const xNonce = crypto.randomUUID();
  const sigInput = `${cleanKey}\0${xTime}\0${xNonce}\0\0${cleanOrg}\0\0GET\0${pathStr}\0${queryStr}`;
  const sig = crypto.createHmac("sha256", cleanSecret).update(sigInput).digest("hex");

  try {
    const res = await fetchImpl(`https://api2.nicehash.com${pathStr}?${queryStr}`, {
      method: "GET",
      redirect: "error",
      headers: {
        Accept: "application/json",
        "X-Time": xTime,
        "X-Nonce": xNonce,
        "X-Organization-Id": cleanOrg,
        "X-Request-Id": xNonce,
        "X-Auth": `${cleanKey}:${sig}`,
      },
      signal: AbortSignal.timeout(7000),
    });
    if (!res.ok) {
      return { ok: false, error: `NiceHash API returned HTTP ${res.status}. Verify read-only Hashpower permissions.` };
    }
    const data = await res.json();
    const list = Array.isArray(data?.list) ? data.list : [];
    const orders = list.map((o) => ({
      id: String(o.id || ""),
      algorithm: String(o.algorithm?.algorithm || o.algorithm || "SHA256ASICBOOST"),
      status: String(o.status?.code || o.status || "ACTIVE"),
      priceBtc: Number(o.price) || 0,
      limitSpeed: Number(o.limit) || 0,
      acceptedSpeed: Number(o.acceptedCurrentSpeed) || 0,
      rigsCount: Number(o.rigsCount) || 0,
      availableAmountBtc: Number(o.availableAmount) || 0,
      payedAmountBtc: Number(o.payedAmount) || 0,
      poolHost: String(o.pool?.host || ""),
      poolPort: Number(o.pool?.port) || 0,
      alive: Boolean(o.alive),
    }));
    return { ok: true, orders, fetchedAt: Date.now() };
  } catch (err) {
    return { ok: false, error: err?.message || "Could not reach NiceHash API." };
  }
}

module.exports = {
  isPrivateRfc1918Ipv4,
  validateLocalLanIp,
  parseLanScanRange,
  parseHashrateTextToGhs,
  probeBitaxeHttp,
  probeCgminerTcp,
  probeSoloRig,
  scanLanForSoloRigs,
  fetchSoloPoolStats,
  fetchNiceHashReadOnlyOrders,
};
