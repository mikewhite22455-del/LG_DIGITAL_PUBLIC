import test from "node:test";
import assert from "node:assert/strict";
import { createApp } from "./server.mjs";
import {
  DAILY_CHECKIN_REWARD,
  INITIAL_CREDITS,
  MAX_HISTORY,
  MINES_GRID_SIZE,
  PICKEM_MARKETS,
  PLINKO_ROWS,
  REFILL_AMOUNT,
  REFILL_THRESHOLD,
  SOLO_COIN_PRESETS,
  WHEEL_SEGMENTS,
  applyPickemSlate,
  applyPlinkoDrop,
  applySlotSpin,
  applyWheelSpin,
  buildVirtualLeaderboard,
  calculateSoloOddsTargets,
  canAffordStake,
  canClaimDailyCheckIn,
  canClaimRefill,
  cashOutMinesRound,
  claimDailyCheckIn,
  claimFreeRefill,
  claimMissionReward,
  computeMinesMultiplier,
  computeWheelLandingAngleDeg,
  createInitialAccount,
  evaluatePayline,
  evaluateSlotGrid,
  getMinerRank,
  getMissionStatuses,
  getPlinkoProbabilities,
  getSlotSymbolFrequencies,
  getWheelProbabilities,
  parseEasyMiningOffer,
  recordSoloTrackerCheck,
  revealMinesTile,
  sanitizeAccount,
  simulatePlinkoPath,
  simulateSoloBlockHunt,
  startMinesRound,
  validatePublicWalletAddress,
} from "./hashcade-engine.mjs";

test("slot payline evaluator handles 3-of-a-kind, Wild 2x boost, 2-of-a-kind, and misses", () => {
  const tripleBlock = evaluatePayline(["BLOCK", "BLOCK", "BLOCK"]);
  assert.equal(tripleBlock.matched, true);
  assert.equal(tripleBlock.symbolId, "BLOCK");
  assert.equal(tripleBlock.lineMultiplier, 50);
  assert.equal(tripleBlock.hasWildBoost, false);

  const wildBoost = evaluatePayline(["ASIC", "WILD", "ASIC"]);
  assert.equal(wildBoost.matched, true);
  assert.equal(wildBoost.symbolId, "ASIC");
  assert.equal(wildBoost.hasWildBoost, true);
  assert.equal(wildBoost.lineMultiplier, 40);

  const tripleWild = evaluatePayline(["WILD", "WILD", "WILD"]);
  assert.equal(tripleWild.matched, true);
  assert.equal(tripleWild.lineMultiplier, 75);

  const pairHigh = evaluatePayline(["BOLT", "BOLT", "FAN"]);
  assert.equal(pairHigh.matched, true);
  assert.equal(pairHigh.count, 2);
  assert.equal(pairHigh.lineMultiplier, 1.5);

  const miss = evaluatePayline(["FAN", "PICK", "SHA"]);
  assert.equal(miss.matched, false);
  assert.equal(miss.lineMultiplier, 0);
});

test("evaluateSlotGrid scores all 5 paylines accurately and detects jackpots", () => {
  const allBlocks = [
    ["BLOCK", "BLOCK", "BLOCK"],
    ["BLOCK", "BLOCK", "BLOCK"],
    ["BLOCK", "BLOCK", "BLOCK"],
  ];
  const res = evaluateSlotGrid(allBlocks, 50);
  assert.equal(res.winningLines.length, 5);
  assert.equal(res.totalPayout, 2500);
  assert.equal(res.isJackpot, true);
});

test("virtual credit ledger enforces non-negative balances, streak bonuses, refills, and history cap", () => {
  let acc = createInitialAccount();
  assert.equal(acc.credits, INITIAL_CREDITS);
  assert.equal(canClaimRefill(acc), false);

  // Refill blocked above threshold
  const blockedRefill = claimFreeRefill(acc);
  assert.equal(blockedRefill.ok, false);

  // Refill allowed below 50 HC
  const lowAcc = createInitialAccount({ credits: REFILL_THRESHOLD - 10 });
  assert.equal(canClaimRefill(lowAcc), true);
  const okRefill = claimFreeRefill(lowAcc, 1000);
  assert.equal(okRefill.ok, true);
  assert.equal(okRefill.nextAccount.credits, REFILL_THRESHOLD - 10 + REFILL_AMOUNT);
  assert.equal(okRefill.nextAccount.refillsClaimed, 1);

  // Cannot spin if stake > credits
  const broke = createInitialAccount({ credits: 5 });
  assert.equal(canAffordStake(broke, 10), false);
  const rejected = applySlotSpin(broke, 10);
  assert.equal(rejected.ok, false);

  // 30 deterministic spins clamp history to MAX_HISTORY (25) and keep credits >= 0
  let cur = createInitialAccount({ credits: 5000 });
  for (let i = 0; i < 30; i += 1) {
    const spin = applySlotSpin(cur, 25, () => 0.01, 2000 + i);
    assert.equal(spin.ok, true);
    cur = spin.nextAccount;
    assert.ok(cur.credits >= 0);
  }
  assert.equal(cur.history.length, MAX_HISTORY);
  assert.equal(cur.totalSpins, 30);
  assert.ok(cur.bestStreak >= 3);
});

test("wheel probabilities sum to 100%, landing angles align to 12 o'clock, and wheel spins update ledger", () => {
  const probs = getWheelProbabilities();
  assert.equal(probs.length, WHEEL_SEGMENTS.length);
  const totalPct = probs.reduce((s, p) => s + p.probabilityPct, 0);
  assert.ok(Math.abs(totalPct - 100) < 0.15, `expected ~100%, got ${totalPct}`);

  const slotFreqs = getSlotSymbolFrequencies();
  const totalSlotPct = slotFreqs.reduce((s, x) => s + x.frequencyPct, 0);
  assert.ok(Math.abs(totalSlotPct - 100) < 0.2, `expected ~100%, got ${totalSlotPct}`);

  // Segment 0 spans 0..30 deg, center 15 deg -> landing rotation 345 deg aligns center with 0 deg (top)
  assert.equal(computeWheelLandingAngleDeg(0, 12), 345);

  const acc = createInitialAccount({ credits: 1000 });
  const jackpotSpin = applyWheelSpin(acc, 50, () => 0.0001, 5000);
  assert.equal(jackpotSpin.ok, true);
  assert.equal(jackpotSpin.outcome.segment.multiplier, 50);
  assert.equal(jackpotSpin.outcome.payout, 2500);
  assert.equal(jackpotSpin.nextAccount.credits, 1000 - 50 + 2500);

  // Sanitize malformed stored state safely
  const sanitized = sanitizeAccount({ credits: -50, activeTab: "bogus", history: "bad" });
  assert.equal(sanitized.credits, INITIAL_CREDITS);
  assert.equal(sanitized.activeTab, "slots");
  assert.deepEqual(sanitized.history, []);
});

test("Plinko Hash Drop computes exact binomial probabilities, paths, and balanced/high-voltage payouts", () => {
  const balProbs = getPlinkoProbabilities("balanced");
  assert.equal(balProbs.length, PLINKO_ROWS + 1);
  const totalPct = balProbs.reduce((s, b) => s + b.probabilityPct, 0);
  assert.ok(Math.abs(totalPct - 100) < 0.15, `expected ~100%, got ${totalPct}`);

  const leftPath = simulatePlinkoPath(PLINKO_ROWS, () => 0.1);
  assert.equal(leftPath.steps.length, PLINKO_ROWS);
  assert.equal(leftPath.binIndex, 0);

  const rightPath = simulatePlinkoPath(PLINKO_ROWS, () => 0.9);
  assert.equal(rightPath.binIndex, PLINKO_ROWS);

  const acc = createInitialAccount({ credits: 1000 });
  const balEdge = applyPlinkoDrop(acc, 50, "balanced", () => 0.1, 6000);
  assert.equal(balEdge.ok, true);
  assert.equal(balEdge.outcome.multiplier, 12);
  assert.equal(balEdge.outcome.payout, 600);
  assert.equal(balEdge.nextAccount.credits, 1000 - 50 + 600);
  assert.equal(balEdge.nextAccount.daily.plinkoToday, 1);

  const hvEdge = applyPlinkoDrop(balEdge.nextAccount, 25, "high", () => 0.9, 6001);
  assert.equal(hvEdge.ok, true);
  assert.equal(hvEdge.outcome.multiplier, 30);
  assert.equal(hvEdge.outcome.payout, 750);
  assert.equal(hvEdge.outcome.isJackpot, true);
  assert.equal(hvEdge.nextAccount.daily.plinkoToday, 2);
});

test("Block Mines handles round setup, progressive multipliers, cashout, and overheat bust", () => {
  const m1 = computeMinesMultiplier(1, 5);
  const m3 = computeMinesMultiplier(3, 5);
  const m3Hard = computeMinesMultiplier(3, 8);
  assert.ok(m1 > 1.0);
  assert.ok(m3 > m1);
  assert.ok(m3Hard > m3);

  // Deterministic rng () => 0 places mines at indices [0, 1, 2, 3, 4]
  const acc = createInitialAccount({ credits: 1000 });
  const started = startMinesRound(acc, 50, 5, () => 0);
  assert.equal(started.ok, true);
  assert.equal(started.nextAccount.credits, 950);
  assert.deepEqual(started.round.mineIndices, [0, 1, 2, 3, 4]);
  assert.equal(started.round.status, "ACTIVE");

  // Cannot cash out before revealing 1 tile
  const earlyCash = cashOutMinesRound(started.nextAccount, started.round, 7000);
  assert.equal(earlyCash.ok, false);

  // Reveal 2 safe tiles (indices 5 and 6)
  const safe1 = revealMinesTile(started.round, 5, started.nextAccount, 7001);
  assert.equal(safe1.ok, true);
  assert.equal(safe1.hitMine, false);
  const safe2 = revealMinesTile(safe1.round, 6, safe1.nextAccount, 7002);
  assert.equal(safe2.ok, true);
  assert.equal(safe2.round.revealedIndices.length, 2);
  assert.ok(safe2.round.currentMultiplier > safe1.round.currentMultiplier);

  // Cash out cleanly and update daily mission counter
  const cashed = cashOutMinesRound(safe2.nextAccount, safe2.round, 7003);
  assert.equal(cashed.ok, true);
  assert.equal(cashed.round.status, "CASHED");
  assert.ok(cashed.payout > 50);
  assert.equal(cashed.nextAccount.credits, 950 + cashed.payout);
  assert.equal(cashed.nextAccount.daily.minesWinsToday, 1);

  // Start second round and hit mine at index 0
  const round2 = startMinesRound(cashed.nextAccount, 25, 3, () => 0);
  assert.equal(round2.ok, true);
  assert.ok(MINES_GRID_SIZE === 25);
  const bust = revealMinesTile(round2.round, 0, round2.nextAccount, 7004);
  assert.equal(bust.ok, true);
  assert.equal(bust.hitMine, true);
  assert.equal(bust.round.status, "BUST");
  assert.equal(bust.nextAccount.currentStreak, 0);
});

test("Miner Ranks, Daily Check-In streak, Missions, and Virtual Leaderboard enforce progression and guards", () => {
  const day1 = Date.UTC(2026, 4, 1, 12, 0, 0);
  const day2 = Date.UTC(2026, 4, 2, 12, 0, 0);
  let acc = createInitialAccount();

  // Day 1 check-in succeeds, same-day repeat blocked
  assert.equal(canClaimDailyCheckIn(acc, day1), true);
  const check1 = claimDailyCheckIn(acc, day1);
  assert.equal(check1.ok, true);
  assert.equal(check1.streak, 1);
  assert.equal(check1.reward, DAILY_CHECKIN_REWARD);
  acc = check1.nextAccount;
  assert.equal(canClaimDailyCheckIn(acc, day1), false);
  assert.equal(claimDailyCheckIn(acc, day1).ok, false);

  // Day 2 consecutive check-in increments streak and adds +100 HC streak bonus
  const check2 = claimDailyCheckIn(acc, day2);
  assert.equal(check2.ok, true);
  assert.equal(check2.streak, 2);
  assert.equal(check2.reward, DAILY_CHECKIN_REWARD + 100);
  acc = check2.nextAccount;

  // Complete solo tracker mission and claim once
  assert.equal(claimMissionReward(acc, "check_solo", day2).ok, false);
  acc = recordSoloTrackerCheck(acc, day2);
  const missions = getMissionStatuses(acc, day2);
  const soloMission = missions.find((m) => m.id === "check_solo");
  assert.equal(soloMission.claimable, true);
  const claimed = claimMissionReward(acc, "check_solo", day2);
  assert.equal(claimed.ok, true);
  assert.equal(claimed.rewardHc, soloMission.rewardHc);
  acc = claimed.nextAccount;
  assert.equal(claimMissionReward(acc, "check_solo", day2).ok, false);

  // Rank & Virtual Leaderboard
  const starterRank = getMinerRank(acc);
  assert.equal(starterRank.current.title, "Home Rig");
  const veteranRank = getMinerRank({ totalWon: 95000, totalSpins: 200 });
  assert.equal(veteranRank.current.title, "Foundry Boss");
  const board = buildVirtualLeaderboard(acc);
  assert.ok(board.some((row) => row.isPlayer));
  assert.ok(board.some((row) => row.isBenchmark));
  for (let i = 1; i < board.length; i += 1) {
    assert.ok(board[i - 1].score >= board[i].score);
  }
});

test("solo mining helpers parse EasyMining offers, calculate solo-odds targets, simulate variance, and validate wallets", () => {
  const parsed = parseEasyMiningOffer({
    title: "Gold M · BTC",
    algorithm: "SHA256ASICBOOST",
    detail: "1 in 250 · 4h · fee-adjusted reward 3.125 BTC",
    costBtc: 0.012,
    expectedRevenueBtc: 0.0125,
    expectedEdgePct: 4.17,
    rank: 1,
  });
  assert.equal(parsed.probabilityDenom, 250);
  assert.equal(parsed.durationHours, 4);
  assert.equal(parsed.rewardBtc, 3.125);

  const sim = simulateSoloBlockHunt(10, 100, () => 0.05);
  assert.equal(sim.trials, 100);
  assert.equal(sim.hits, 100);
  assert.ok(sim.chanceAtLeastOnePct > 99);

  assert.ok(SOLO_COIN_PRESETS.length >= 4);
  const targets = calculateSoloOddsTargets(100, 0.005, 100000);
  assert.deepEqual(targets.map((t) => t.targetPct), [10, 25, 50, 75]);
  // 1-in-100 odds: 50% cumulative hit takes ceil(ln(0.5)/ln(0.99)) = 69 packages
  const fifty = targets.find((t) => t.targetPct === 50);
  assert.equal(fifty.packagesNeeded, 69);
  assert.ok(Math.abs(fifty.totalCostBtc - 0.345) < 1e-9);
  assert.ok(Math.abs(fifty.totalCostUsd - 34500) < 1e-6);
  for (let i = 1; i < targets.length; i += 1) {
    assert.ok(targets[i].packagesNeeded > targets[i - 1].packagesNeeded);
  }

  assert.equal(validatePublicWalletAddress("zec", "").valid, false);
  assert.equal(validatePublicWalletAddress("zec", "short").valid, false);
  assert.equal(validatePublicWalletAddress("badcoin", "t1abcdefghijklmnopqrstuvwxyz12345").valid, false);
  assert.equal(validatePublicWalletAddress("zec", "t1abcdefghijklmnopqrstuvwxyz12345").valid, true);
});

test("HASHCADE server routes serve LG Digital themed arcade, legal pages, and share card with compliance copy", async () => {
  const server = createApp({ fetchNiceHash: async () => ({ ok: false, status: 503, json: async () => ({}) }) });
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const base = `http://127.0.0.1:${port}`;

  try {
    const htmlRes = await fetch(`${base}/hashcade`);
    assert.equal(htmlRes.status, 200);
    const html = await htmlRes.text();
    assert.match(html, /HASHCADE/);
    assert.match(html, /LG DIGITAL/i);
    assert.match(html, /lg_digital_emblem\.png/);
    assert.match(html, /lg-coin\.png/);
    assert.match(html, /\$0 Cash Value/i);
    assert.match(html, /Non-Custodial/i);
    assert.match(html, /ASIC Reels/);
    assert.match(html, /Block Hunt Wheel/);
    assert.match(html, /Plinko Hash Drop/);
    assert.match(html, /Block Mines/);
    assert.match(html, /Daily Pick'em/);
    assert.match(html, /NDAX Canada/i);
    assert.match(html, /ViaBTC Pool/i);
    assert.match(html, /Kraken Pro/i);
    assert.match(html, /Solo-Odds Calculator/i);
    assert.match(html, /Create Your NiceHash Account/i);
    assert.match(html, /hc-nh-register-cta/);
    assert.match(html, /\/hashcade-terms/);
    assert.match(html, /\/hashcade-privacy/);
    assert.match(html, /\/hashcade-share-card\.svg/);

    const cssRes = await fetch(`${base}/hashcade.css`);
    assert.equal(cssRes.status, 200);
    const css = await cssRes.text();
    assert.match(css, /lg-turquoise-circuit-background-v1\.webp/);
    assert.match(css, /#42D9D5/i);
    assert.match(css, /#EDC56A/i);

    const defaultPartnerRes = await fetch(`${base}/api/hashcade/partner`);
    assert.equal(defaultPartnerRes.status, 200);
    const defaultPartner = await defaultPartnerRes.json();
    assert.equal(defaultPartner.registerUrl, "https://www.nicehash.com/my/register");
    assert.equal(defaultPartner.easyMiningUrl, "https://www.nicehash.com/easymining");
    assert.equal(defaultPartner.referralActive, false);
    assert.equal(defaultPartner.partners.ndax.url, "https://ndax.io/");
    assert.equal(defaultPartner.partners.viabtc.url, "https://www.viabtc.com/");
    assert.equal(defaultPartner.partners.kraken.url, "https://www.kraken.com/");

    for (const legalPath of ["/hashcade-terms", "/hashcade-privacy"]) {
      const legalRes = await fetch(`${base}${legalPath}`);
      assert.equal(legalRes.status, 200, `Expected 200 for ${legalPath}`);
      const legalHtml = await legalRes.text();
      assert.match(legalHtml, /HASHCADE/);
      assert.match(legalHtml, /lg_digital_emblem\.png/);
    }

    const shareRes = await fetch(`${base}/hashcade-share-card.svg`);
    assert.equal(shareRes.status, 200);
    const shareSvg = await shareRes.text();
    assert.match(shareSvg, /HASHCADE/);
    assert.match(shareSvg, /#42D9D5/i);

    for (const assetPath of [
      "/hashcade.css",
      "/hashcade.js",
      "/hashcade-engine.mjs",
      "/hashcade-favicon.svg",
      "/assets/hashcade/asic-reels.jpg",
      "/assets/hashcade/block-wheel.jpg",
      "/assets/hashcade/plinko-drop.jpg",
      "/assets/hashcade/block-mines.jpg",
      "/assets/hashcade/daily-pickem.jpg",
      "/assets/hashcade/solo-radar.jpg",
    ]) {
      const res = await fetch(`${base}${assetPath}`);
      assert.equal(res.status, 200, `Expected 200 for ${assetPath}`);
      if (assetPath.endsWith(".jpg")) {
        assert.match(html, new RegExp(assetPath.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")));
      }
    }
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test("Daily Pick'em resolves 4-call crypto/mining cards, awards 12x sweep, and triggers daily mission", () => {
  const acc = createInitialAccount({ credits: 1000 });
  const incomplete = applyPickemSlate(acc, { btc_cad: "A" }, 50);
  assert.equal(incomplete.ok, false);

  const allA = Object.fromEntries(PICKEM_MARKETS.map((m) => [m.id, "A"]));
  // rng returning 0.1 always selects option "A" -> 4/4 perfect sweep = 12x
  const sweep = applyPickemSlate(acc, allA, 50, () => 0.1);
  assert.equal(sweep.ok, true);
  assert.equal(sweep.outcome.correctCount, 4);
  assert.equal(sweep.outcome.isSweep, true);
  assert.equal(sweep.outcome.multiplier, 12);
  assert.equal(sweep.outcome.payout, 600);
  assert.equal(sweep.nextAccount.credits, 1550);
  assert.equal(sweep.nextAccount.daily.pickemToday, 1);

  const missions = getMissionStatuses(sweep.nextAccount);
  const pickemMission = missions.find((m) => m.id === "pickem_1");
  assert.equal(pickemMission.claimable, true);
});

test("/api/hashcade/partner applies NiceHash referral code or affiliate URL and rejects placeholders", async () => {
  const codeServer = createApp({
    env: { NICEHASH_REFERRAL_CODE: "HASHCADE99", NICEHASH_AFFILIATE_URL: "NICEHASH_AFFILIATE_URL_PLACEHOLDER" },
  });
  await new Promise((resolve) => codeServer.listen(0, "127.0.0.1", resolve));
  try {
    const { port } = codeServer.address();
    const res = await fetch(`http://127.0.0.1:${port}/api/hashcade/partner`);
    assert.equal(res.status, 200);
    const data = await res.json();
    assert.equal(data.referralActive, true);
    assert.equal(data.referralCode, "HASHCADE99");
    assert.equal(data.registerUrl, "https://www.nicehash.com/my/register?ref=HASHCADE99");
    assert.equal(data.easyMiningUrl, "https://www.nicehash.com/easymining?ref=HASHCADE99");
  } finally {
    await new Promise((resolve) => codeServer.close(resolve));
  }

  const urlServer = createApp({
    env: {
      NICEHASH_AFFILIATE_URL: "https://www.nicehash.com/my/register?ref=ORG777",
      NDAX_AFFILIATE_URL: "https://refer.ndax.io/lgdigital",
      VIABTC_AFFILIATE_URL: "https://www.viabtc.com/signup?refer=999888",
      KRAKEN_AFFILIATE_URL: "https://kraken.app.link/lgdigital",
    },
  });
  await new Promise((resolve) => urlServer.listen(0, "127.0.0.1", resolve));
  try {
    const { port } = urlServer.address();
    const res = await fetch(`http://127.0.0.1:${port}/api/hashcade/partner`);
    assert.equal(res.status, 200);
    const data = await res.json();
    assert.equal(data.referralActive, true);
    assert.equal(data.referralCode, "ORG777");
    assert.equal(data.registerUrl, "https://www.nicehash.com/my/register?ref=ORG777");
    assert.equal(data.easyMiningUrl, "https://www.nicehash.com/easymining?ref=ORG777");
    assert.equal(data.partners.ndax.url, "https://refer.ndax.io/lgdigital");
    assert.equal(data.partners.ndax.affiliateActive, true);
    assert.equal(data.partners.viabtc.url, "https://www.viabtc.com/signup?refer=999888");
    assert.equal(data.partners.viabtc.affiliateActive, true);
    assert.equal(data.partners.kraken.url, "https://kraken.app.link/lgdigital");
    assert.equal(data.partners.kraken.affiliateActive, true);
  } finally {
    await new Promise((resolve) => urlServer.close(resolve));
  }
});

test("hashcade-pool-engine builds dual-port Stratum configs, validates RFC1918 LAN IPs, parses rigs/pools, and calculates CAD power", async () => {
  const poolEngine = await import("./hashcade-pool-engine.mjs");

  // Dual-port Stratum config for own Canadian pool (:3333 standard + :4444 NiceHash)
  const ownCfg = poolEngine.buildDualPortStratumConfig({
    poolId: "hashcade_ca_solo",
    walletAddress: "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
    workerName: "bitaxe-gamma-1",
    customHost: "ca-solo.lg-digital.ca",
  });
  assert.equal(ownCfg.poolId, "hashcade_ca_solo");
  assert.equal(ownCfg.standard.stratumUrl, "stratum+tcp://ca-solo.lg-digital.ca:3333");
  assert.equal(ownCfg.nicehash.stratumUrl, "stratum+tcp://ca-solo.lg-digital.ca:4444");
  assert.equal(ownCfg.nicehash.port, 4444);
  assert.equal(ownCfg.nicehash.extranonce2Bytes >= 4, true);
  assert.equal(ownCfg.standard.username, "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh.bitaxe-gamma-1");

  // 2Miners SOLO LTC dual-port preset
  const twoMinersLtc = poolEngine.buildDualPortStratumConfig({
    poolId: "twominers_solo",
    coin: "ltc",
    walletAddress: "ltc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
    workerName: "l7-garage",
  });
  assert.equal(twoMinersLtc.coin, "ltc");
  assert.equal(twoMinersLtc.standard.port, 9090);
  assert.equal(twoMinersLtc.nicehash.port, 19090);

  // Strict RFC1918 IPv4 & /24 subnet validation (SSRF defense)
  assert.equal(poolEngine.validatePrivateLanIp("192.168.1.42").valid, true);
  assert.equal(poolEngine.validatePrivateLanIp("10.0.0.15").valid, true);
  assert.equal(poolEngine.validatePrivateLanIp("172.16.5.20").valid, true);
  assert.equal(poolEngine.validatePrivateLanIp("127.0.0.1").valid, false);
  assert.equal(poolEngine.validatePrivateLanIp("169.254.169.254").valid, false);
  assert.equal(poolEngine.validatePrivateLanIp("8.8.8.8").valid, false);
  assert.equal(poolEngine.parsePrivateLanRange("192.168.1.0/24").ips.length, 254);
  assert.equal(poolEngine.parsePrivateLanRange("192.168.1.0/16").valid, false);
  assert.equal(poolEngine.parsePrivateLanRange("192.168.1.10-15").ips.length, 6);

  // Bitaxe / AxeOS parser & overheat detection
  const bitaxe = poolEngine.parseBitaxeSystemInfo("192.168.1.42", {
    ASICModel: "BM1370",
    hostname: "bitaxe-gamma",
    hashRate: 1245.5,
    temp: 78.2,
    bestDiff: "4.82G",
    bestSessionDiff: "812M",
    sharesAccepted: 420,
    sharesRejected: 2,
    power: 18.4,
    fanrpm: 5100,
    uptimeSeconds: 93600,
    stratumURL: "ca-solo.lg-digital.ca",
    stratumPort: 3333,
    stratumUser: "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh.gamma1",
  });
  assert.equal(bitaxe.protocol, "axeos_http");
  assert.equal(bitaxe.model, "BM1370");
  assert.equal(bitaxe.status, "overheat");
  assert.equal(bitaxe.hashrateText, "1.25 TH/s");
  assert.ok(bitaxe.bestDiff > 4.8e9);

  // CGMiner / Antminer / Braiins OS+ parser
  const cg = poolEngine.parseCgminerResponses(
    "192.168.1.50",
    {
      SUMMARY: [{ "GHS 5s": 140500, "Best Share": 95000000000, Accepted: 1200, Rejected: 5, Elapsed: 7200, Power: 3010 }],
      STATUS: [{ Description: "Braiins OS+ S19k Pro" }],
    },
    { DEVS: [{ Temperature: 64.5, "Fan Speed In": 4800 }] },
    { POOLS: [{ URL: "stratum+tcp://ca-solo.lg-digital.ca:3333", User: "bc1qtest.s19k" }] }
  );
  assert.equal(cg.protocol, "cgminer_tcp");
  assert.equal(cg.status, "online");
  assert.equal(cg.tempC, 64.5);
  assert.equal(cg.hashrateGhs, 140500);

  // Pool stats parsers (CKPool, Own Phase 1/2 Pool, Public Pool)
  const ck = poolEngine.parseCkpoolStats("bc1qtest", {
    hashrate1m: "1.25T",
    hashrate5m: "1.20T",
    workers: 2,
    shares: 5000,
    bestshare: 1200000000,
    bestever: 4500000000,
    worker: [{ workername: "bc1qtest.gamma1", hashrate1m: "1.25T", bestshare: 1200000000 }],
  });
  assert.equal(ck.workersOnline, 2);
  assert.ok(ck.hashrateGhs >= 1200);
  assert.equal(ck.poolMode, "solo");

  const ownPool = poolEngine.parseHashcadeOwnPoolStats("bc1qtest", {
    poolMode: "pplns",
    poolFeePct: 1.0,
    hashrate1mGhs: 145000,
    workersCount: 3,
    bestEverDiff: 98000000000,
    pendingPayoutBtc: 0.0042,
    payoutCurrency: "CAD",
  });
  assert.equal(ownPool.poolMode, "pplns");
  assert.equal(ownPool.pendingPayoutBtc, 0.0042);
  assert.equal(ownPool.payoutCurrency, "CAD");

  // Block-Shot Meter & CAD power cost
  const progress = poolEngine.calculateBestDiffProgress(11_000_000_000, 110_000_000_000_000);
  assert.ok(progress.logMeterPct > 0 && progress.logMeterPct < 100);
  assert.ok(progress.linearPct < 100);
  const blockHit = poolEngine.calculateBestDiffProgress(115_000_000_000_000, 110_000_000_000_000);
  assert.equal(blockHit.linearPct, 100);
  assert.equal(blockHit.logMeterPct, 100);

  const powerCad = poolEngine.calculateRigPowerCost({ powerW: 1000, kwhRateCad: 0.10, currency: "CAD", usdToCad: 1.4 });
  assert.equal(powerCad.kwhPerDay, 24);
  assert.equal(powerCad.dailyCad, 2.4);

  // 6-partner affiliate resolver
  const links = poolEngine.resolvePartnerLinks({
    dcentral: { url: "https://d-central.tech/?ref=hashcade", affiliateActive: true },
    miningrigrentals: { url: "https://www.miningrigrentals.com/register?ref=12345", affiliateActive: true },
  });
  assert.ok(links.length >= 7);
  assert.equal(links.find((p) => p.id === "dcentral").url, "https://d-central.tech/?ref=hashcade");
  assert.equal(links.find((p) => p.id === "miningrigrentals").affiliateActive, true);
});

test("/api/hashcade/partner returns all 6 solo-mining partners + pool config, and /api/hashcade/solo-pool enforces SSRF protections", async () => {
  const mockedCkpool = {
    hashrate1m: "2.5T",
    hashrate5m: "2.4T",
    workers: 2,
    shares: 10420,
    bestshare: 4200000000,
    bestever: 9900000000,
    worker: [{ workername: "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh.rig1", hashrate1m: "2.5T", bestshare: 4200000000 }],
  };

  const server = createApp({
    env: {
      HASHCADE_POOL_HOST: "ca-solo.lg-digital.ca",
      HASHCADE_POOL_FEE_PCT: "1.0",
      DCENTRAL_AFFILIATE_URL: "https://d-central.tech/?ref=lgdigital",
      SOLO_SATOSHI_AFFILIATE_URL: "https://www.solosatoshi.com/?ref=lgdigital",
      MINING_RIG_RENTALS_AFFILIATE_URL: "https://www.miningrigrentals.com/register?ref=998877",
      BRAIINS_AFFILIATE_URL: "https://braiins.com/?ref=lgdigital",
      LEDGER_AFFILIATE_URL: "https://shop.ledger.com/?r=lgdigital",
      TREZOR_AFFILIATE_URL: "https://affil.trezor.io/aff_c?offer_id=133&aff_id=999",
    },
    fetchNiceHash: async (url) => {
      if (url.startsWith("https://solo.ckpool.org/users/")) {
        return { ok: true, status: 200, json: async () => mockedCkpool };
      }
      return { ok: false, status: 404, json: async () => ({}) };
    },
  });

  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const base = `http://127.0.0.1:${port}`;

  try {
    // 1. Partner config includes all 6 new partners + pool settings
    const pRes = await fetch(`${base}/api/hashcade/partner`);
    assert.equal(pRes.status, 200);
    const pData = await pRes.json();
    assert.equal(pData.hashcadePool.host, "ca-solo.lg-digital.ca");
    assert.equal(pData.hashcadePool.standardPort, 3333);
    assert.equal(pData.hashcadePool.nicehashPort, 4444);
    assert.equal(pData.partners.dcentral.affiliateActive, true);
    assert.equal(pData.partners.solosatoshi.affiliateActive, true);
    assert.equal(pData.partners.miningrigrentals.affiliateActive, true);
    assert.equal(pData.partners.braiins.affiliateActive, true);
    assert.equal(pData.partners.ledger.affiliateActive, true);
    assert.equal(pData.partners.trezor.affiliateActive, true);

    // 2. Rejects invalid wallet addresses
    const badWallet = await fetch(`${base}/api/hashcade/solo-pool?pool=ckpool_solo&address=../../etc/passwd`);
    assert.equal(badWallet.status, 400);

    // 3. Returns configured: false cleanly when HASHCADE_POOL_STATS_URL is not set
    const unconfiguredOwn = await fetch(
      `${base}/api/hashcade/solo-pool?pool=hashcade_ca_solo&address=bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh`
    );
    assert.equal(unconfiguredOwn.status, 200);
    const ownJson = await unconfiguredOwn.json();
    assert.equal(ownJson.configured, false);

    // 4. Normalizes CKPool live response cleanly
    const ckRes = await fetch(
      `${base}/api/hashcade/solo-pool?pool=ckpool_solo&address=bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh`
    );
    assert.equal(ckRes.status, 200);
    const ckJson = await ckRes.json();
    assert.equal(ckJson.configured, true);
    assert.equal(ckJson.workersOnline, 2);
    assert.equal(ckJson.bestDiff, 9900000000);

    // 5. Web serves new Live Pool & Rigs assets cleanly
    for (const asset of ["/hashcade-pool-engine.mjs", "/hashcade-live-monitor.js"]) {
      const r = await fetch(`${base}${asset}`);
      assert.equal(r.status, 200, `Expected 200 for ${asset}`);
    }
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }

  // 6. SSRF Guard: private/loopback HASHCADE_POOL_STATS_URL is explicitly rejected (400, never fetched)
  let fetchCalled = false;
  const ssrfServer = createApp({
    env: { HASHCADE_POOL_STATS_URL: "https://127.0.0.1:8088" },
    fetchNiceHash: async () => {
      fetchCalled = true;
      return { ok: true, status: 200, json: async () => ({}) };
    },
  });
  await new Promise((resolve) => ssrfServer.listen(0, "127.0.0.1", resolve));
  try {
    const { port: sPort } = ssrfServer.address();
    const res = await fetch(
      `http://127.0.0.1:${sPort}/api/hashcade/solo-pool?pool=hashcade_ca_solo&address=bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh`
    );
    assert.equal(res.status, 400);
    assert.equal(fetchCalled, false, "SSRF guard must block loopback HASHCADE_POOL_STATS_URL before fetch");
  } finally {
    await new Promise((resolve) => ssrfServer.close(resolve));
  }
});

