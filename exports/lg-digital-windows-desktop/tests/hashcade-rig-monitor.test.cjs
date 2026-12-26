"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const http = require("node:http");
const net = require("node:net");
const fs = require("node:fs");
const path = require("node:path");

const {
  isPrivateRfc1918Ipv4,
  validateLocalLanIp,
  parseLanScanRange,
  probeBitaxeHttp,
  probeCgminerTcp,
  fetchSoloPoolStats,
  fetchNiceHashReadOnlyOrders,
} = require("../src/main/rig-scanner.cjs");

test("rig-scanner enforces strict RFC1918 private LAN IPs and blocks loopback, link-local, public IPs, and > /24", () => {
  assert.equal(isPrivateRfc1918Ipv4("192.168.1.42"), true);
  assert.equal(isPrivateRfc1918Ipv4("10.0.0.5"), true);
  assert.equal(isPrivateRfc1918Ipv4("172.16.4.10"), true);
  assert.equal(isPrivateRfc1918Ipv4("172.31.255.254"), true);

  // Blocked non-LAN ranges
  assert.equal(validateLocalLanIp("127.0.0.1").valid, false);
  assert.equal(validateLocalLanIp("169.254.169.254").valid, false);
  assert.equal(validateLocalLanIp("8.8.8.8").valid, false);
  assert.equal(validateLocalLanIp("172.32.0.1").valid, false);
  assert.equal(validateLocalLanIp("localhost").valid, false);

  // Subnet range parser caps at /24 (254 hosts)
  const cidr24 = parseLanScanRange("192.168.1.0/24");
  assert.equal(cidr24.valid, true);
  assert.equal(cidr24.ips.length, 254);

  const cidr16 = parseLanScanRange("192.168.0.0/16");
  assert.equal(cidr16.valid, false);

  const range = parseLanScanRange("192.168.1.20-25");
  assert.equal(range.valid, true);
  assert.deepEqual(range.ips, [
    "192.168.1.20",
    "192.168.1.21",
    "192.168.1.22",
    "192.168.1.23",
    "192.168.1.24",
    "192.168.1.25",
  ]);
});

test("probeBitaxeHttp reads real HTTP /api/system/info telemetry and flags overheat above 75C", async () => {
  const mockBitaxe = http.createServer((req, res) => {
    if (req.url === "/api/system/info") {
      res.writeHead(200, { "Content-Type": "application/json" });
      res.end(
        JSON.stringify({
          ASICModel: "BM1370",
          hostname: "bitaxe-gamma-ca",
          hashRate: 1320.4,
          temp: 77.6,
          bestDiff: "12.4G",
          bestSessionDiff: "1.8G",
          sharesAccepted: 950,
          sharesRejected: 1,
          power: 19.2,
          fanrpm: 5200,
          uptimeSeconds: 172800,
          stratumURL: "ca-solo.lg-digital.ca",
          stratumPort: 3333,
          stratumUser: "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh.gamma1",
        })
      );
      return;
    }
    res.writeHead(404);
    res.end();
  });

  await new Promise((resolve) => mockBitaxe.listen(0, "127.0.0.1", resolve));
  const { port } = mockBitaxe.address();

  try {
    // Without allowLoopbackForTest, 127.0.0.1 is blocked
    const blocked = await probeBitaxeHttp("127.0.0.1", { port });
    assert.equal(blocked, null);

    // With explicit test flag, telemetry parses cleanly
    const rig = await probeBitaxeHttp("127.0.0.1", { port, allowLoopbackForTest: true });
    assert.ok(rig);
    assert.equal(rig.protocol, "axeos_http");
    assert.equal(rig.model, "BM1370");
    assert.equal(rig.hostname, "bitaxe-gamma-ca");
    assert.equal(rig.hashrateText, "1.32 TH/s");
    assert.equal(rig.status, "overheat");
    assert.equal(rig.tempC, 77.6);
    assert.equal(rig.powerW, 19.2);
    assert.equal(rig.poolUrl, "ca-solo.lg-digital.ca:3333");
  } finally {
    await new Promise((resolve) => mockBitaxe.close(resolve));
  }
});

test("probeCgminerTcp reads NUL-terminated CGMiner/Antminer/Braiins TCP JSON-RPC summary, devs, and pools", async () => {
  const mockCgminer = net.createServer((socket) => {
    socket.on("data", (buf) => {
      let cmd = "";
      try {
        cmd = JSON.parse(buf.toString("utf8").trim()).command;
      } catch {
        cmd = "";
      }
      let payload = {};
      if (cmd === "summary") {
        payload = {
          STATUS: [{ STATUS: "S", Description: "Braiins OS+ Antminer S19k Pro" }],
          SUMMARY: [
            {
              "GHS 5s": 136400,
              "Best Share": 85000000000,
              Accepted: 3421,
              Rejected: 7,
              Elapsed: 86400,
              Power: 2980,
            },
          ],
        };
      } else if (cmd === "devs") {
        payload = {
          DEVS: [{ Temperature: 63.5, "Fan Speed In": 4600 }],
        };
      } else if (cmd === "pools") {
        payload = {
          POOLS: [{ URL: "stratum+tcp://ca-solo.lg-digital.ca:3333", User: "bc1qtest.s19k" }],
        };
      }
      // Real CGMiner terminates JSON with trailing NUL byte (\0)
      socket.end(`${JSON.stringify(payload)}\0`);
    });
  });

  await new Promise((resolve) => mockCgminer.listen(0, "127.0.0.1", resolve));
  const { port } = mockCgminer.address();

  try {
    const blocked = await probeCgminerTcp("127.0.0.1", { port });
    assert.equal(blocked, null);

    const rig = await probeCgminerTcp("127.0.0.1", { port, allowLoopbackForTest: true });
    assert.ok(rig);
    assert.equal(rig.protocol, "cgminer_tcp");
    assert.equal(rig.status, "online");
    assert.equal(rig.hashrateGhs, 136400);
    assert.equal(rig.tempC, 63.5);
    assert.equal(rig.bestDiff, 85000000000);
    assert.equal(rig.poolUrl, "stratum+tcp://ca-solo.lg-digital.ca:3333");
  } finally {
    await new Promise((resolve) => mockCgminer.close(resolve));
  }
});

test("fetchSoloPoolStats enforces HTTPS allowlist and fetchNiceHashReadOnlyOrders signs read-only v2 headers", async () => {
  // Rejects non-HTTPS / loopback custom stats URL
  const blockedOwn = await fetchSoloPoolStats({
    pool: "hashcade_ca_solo",
    address: "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
    customStatsUrl: "http://127.0.0.1:8088",
  });
  assert.equal(blockedOwn.ok, false);

  // Normalizes CKPool response cleanly
  const ckStats = await fetchSoloPoolStats(
    {
      pool: "ckpool_solo",
      address: "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
    },
    async (url) => {
      assert.equal(url, "https://solo.ckpool.org/users/bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh");
      return {
        ok: true,
        status: 200,
        json: async () => ({
          hashrate1m: "1.8T",
          workers: 1,
          shares: 800,
          bestshare: 500000000,
          bestever: 2500000000,
          worker: [{ workername: "bc1q.bitaxe1", hashrate1m: "1.8T", bestshare: 500000000 }],
        }),
      };
    }
  );
  assert.equal(ckStats.ok, true);
  assert.equal(ckStats.raw.workers, 1);
  assert.equal(ckStats.raw.bestever, 2500000000);

  // NiceHash read-only order monitor signs HMAC-SHA256 headers and only issues GET
  let capturedInit = null;
  const nhRes = await fetchNiceHashReadOnlyOrders(
    {
      orgId: "org-1234",
      apiKey: "nh-key-abcd",
      apiSecret: "nh-secret-xyz",
    },
    async (url, init) => {
      assert.ok(url.startsWith("https://api2.nicehash.com/main/api/v2/hashpower/myOrders?"));
      capturedInit = init;
      return {
        ok: true,
        status: 200,
        json: async () => ({
          list: [
            {
              id: "ord-1",
              algorithm: { algorithm: "SHA256ASICBOOST" },
              status: { code: "ACTIVE" },
              price: "0.0005",
              limit: "100",
              acceptedCurrentSpeed: "98.5",
              rigsCount: 14,
              availableAmount: "0.004",
              payedAmount: "0.001",
              pool: { host: "ca-solo.lg-digital.ca", port: 4444 },
              alive: true,
            },
          ],
        }),
      };
    }
  );
  assert.equal(nhRes.ok, true);
  assert.equal(nhRes.orders.length, 1);
  assert.equal(nhRes.orders[0].poolPort, 4444);
  assert.equal(capturedInit.method, "GET");
  assert.ok(capturedInit.headers["X-Auth"].startsWith("nh-key-abcd:"));
  assert.equal(capturedInit.headers["X-Organization-Id"], "org-1234");
  assert.ok(capturedInit.headers["X-Time"]);
  assert.ok(capturedInit.headers["X-Nonce"]);
});

test("Desktop HASHCADE bundle, preload, main IPC, and iframe bridge are wired cleanly with zero relative asset leaks", () => {
  const desktopRoot = path.join(__dirname, "..");
  const mainCjs = fs.readFileSync(path.join(desktopRoot, "src", "main", "main.cjs"), "utf8");
  const preloadCjs = fs.readFileSync(path.join(desktopRoot, "src", "main", "preload.cjs"), "utf8");
  const appJs = fs.readFileSync(path.join(desktopRoot, "src", "renderer", "app.js"), "utf8");
  const hashcadeHtml = fs.readFileSync(path.join(desktopRoot, "src", "renderer", "hashcade.html"), "utf8");

  // Main process IPC & partner allowlist & preload attached to popup window
  assert.equal(mainCjs.includes('ipcMain.handle("lg:hashcadeProbeRig"'), true);
  assert.equal(mainCjs.includes('ipcMain.handle("lg:hashcadeScanLan"'), true);
  assert.equal(mainCjs.includes('ipcMain.handle("lg:hashcadeFetchSoloPool"'), true);
  assert.equal(mainCjs.includes('ipcMain.handle("lg:hashcadeFetchNiceHashOrders"'), true);
  assert.equal(mainCjs.includes('"d-central.tech"'), true);
  assert.equal(mainCjs.includes('"www.miningrigrentals.com"'), true);
  assert.equal(mainCjs.includes('"braiins.com"'), true);
  assert.equal(mainCjs.includes('"shop.ledger.com"'), true);
  assert.equal(mainCjs.includes('"trezor.io"'), true);

  // Preload & renderer iframe RPC bridge
  assert.equal(preloadCjs.includes("hashcadeProbeRig"), true);
  assert.equal(preloadCjs.includes("hashcadeScanLan"), true);
  assert.equal(preloadCjs.includes("hashcadeFetchSoloPool"), true);
  assert.equal(preloadCjs.includes("hashcadeFetchNiceHashOrders"), true);
  assert.equal(appJs.includes('ns !== "hashcade_desktop_rpc"'), true);

  // Synced desktop hashcade.html has all Live Pool & Rigs panels and zero /assets/hashcade/ relative paths
  assert.equal(hashcadeHtml.includes('id="hc-tab-livepool"'), true);
  assert.equal(hashcadeHtml.includes('id="hc-panel-livepool"'), true);
  assert.equal(hashcadeHtml.includes('id="hc-stratum-nh-url"'), true);
  assert.equal(hashcadeHtml.includes('id="hc-rig-single-form"'), true);
  assert.equal(hashcadeHtml.includes('id="hc-obs-overlay"'), true);
  assert.equal(hashcadeHtml.includes('id="hc-live-partners-grid"'), true);
  assert.equal(hashcadeHtml.includes("/assets/hashcade/"), false);
});
