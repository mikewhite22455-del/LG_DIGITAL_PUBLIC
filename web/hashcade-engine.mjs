/**
 * HASHCADE — Pure Virtual Arcade & Solo Block-Hunt Telemetry Engine.
 *
 * Compliance & Isolation Rules:
 * - Virtual Hash Credits (HC) are 100% free-to-play with $0 cash value and zero cashout.
 * - No real money, crypto, or purchased hashpower is ever wagered or pooled.
 * - All math is deterministic when given a seeded RNG for transparent verification.
 */

export const INITIAL_CREDITS = 2500;
export const REFILL_THRESHOLD = 50;
export const REFILL_AMOUNT = 1000;
export const DAILY_CHECKIN_REWARD = 500;
export const MAX_HISTORY = 25;

export const SLOT_STAKES = Object.freeze([10, 25, 50, 100, 250]);
export const WHEEL_STAKES = Object.freeze([25, 50, 100, 250]);
export const PLINKO_STAKES = Object.freeze([10, 25, 50, 100, 250]);
export const MINES_STAKES = Object.freeze([25, 50, 100, 250]);
export const MINES_COUNTS = Object.freeze([3, 5, 8]);
export const MINES_GRID_SIZE = 25;
export const PICKEM_STAKES = Object.freeze([25, 50, 100, 250]);

export const PICKEM_MARKETS = Object.freeze([
  {
    id: "btc_cad",
    badge: "BTC / CAD",
    title: "Bitcoin CAD Pulse",
    prompt: "Which side wins the next virtual BTC/CAD candle?",
    optionA: { id: "A", label: "Bull Surge ▲", hint: "Higher Close" },
    optionB: { id: "B", label: "Bear Dip ▼", hint: "Pullback" },
  },
  {
    id: "ltc_scrypt",
    badge: "LTC · SCRYPT",
    title: "Scrypt Miner Momentum",
    prompt: "Will Litecoin + DOGE Scrypt outpace BTC this round?",
    optionA: { id: "A", label: "Scrypt Leads ⚡", hint: "Outperform" },
    optionB: { id: "B", label: "BTC Dominates ₿", hint: "Bitcoin Holds" },
  },
  {
    id: "btc_diff",
    badge: "SHA-256",
    title: "Difficulty Adjustment Call",
    prompt: "Next Proof-of-Work network hashrate pressure?",
    optionA: { id: "A", label: "Hashrate Up ▲", hint: "More ASICs" },
    optionB: { id: "B", label: "Difficulty Cools ▼", hint: "Lower Target" },
  },
  {
    id: "solo_block",
    badge: "SOLO HUNT",
    title: "Solo Block-Hunt Call",
    prompt: "Will the simulated solo hashburst crack the block target?",
    optionA: { id: "A", label: "Block Found 🏆", hint: "Golden Nonce" },
    optionB: { id: "B", label: "No Block Yet 🛡", hint: "Variance Holds" },
  },
]);

export const PICKEM_PARLAY_MULTIPLIERS = Object.freeze({
  0: 0,
  1: 0.5,
  2: 1.5,
  3: 4,
  4: 12,
});

export const SLOT_SYMBOLS = Object.freeze([
  {
    id: "WILD",
    label: "Multiplier Wild",
    short: "2× WILD",
    color: "#45F4EE",
    weight: 4,
    payout3: 75,
    payout2: 6,
    isWild: true,
    description: "Substitutes for any symbol and doubles winning line payouts.",
  },
  {
    id: "BLOCK",
    label: "Golden Block",
    short: "BLOCK",
    color: "#FFDA7B",
    weight: 5,
    payout3: 50,
    payout2: 4,
    isWild: false,
    description: "Rare genesis block hit — top standard 3-of-a-kind multiplier.",
  },
  {
    id: "ASIC",
    label: "Antminer S21",
    short: "S21 ASIC",
    color: "#38BDF8",
    weight: 8,
    payout3: 20,
    payout2: 2,
    isWild: false,
    description: "Flagship SHA-256 miner rack.",
  },
  {
    id: "BOLT",
    label: "NiceHash Bolt",
    short: "NH BOLT",
    color: "#FACC15",
    weight: 10,
    payout3: 12,
    payout2: 1.5,
    isWild: false,
    description: "High-voltage hashpower surge emblem.",
  },
  {
    id: "SHA",
    label: "SHA-256 Core",
    short: "SHA-256",
    color: "#22C55E",
    weight: 13,
    payout3: 8,
    payout2: 0,
    isWild: false,
    description: "Cryptographic hash engine tile.",
  },
  {
    id: "PICK",
    label: "Solo Pickaxe",
    short: "PICKAXE",
    color: "#2DD4BF",
    weight: 16,
    payout3: 5,
    payout2: 0,
    isWild: false,
    description: "Proof-of-work pool mining emblem.",
  },
  {
    id: "FAN",
    label: "Cooling Fan",
    short: "FAN",
    color: "#94A3B8",
    weight: 19,
    payout3: 3,
    payout2: 0,
    isWild: false,
    description: "Dual-ball-bearing ASIC turbine.",
  },
]);

export const SLOT_PAYLINES = Object.freeze([
  { id: 1, name: "Center Hashline", rows: [1, 1, 1], color: "#FFDA7B" },
  { id: 2, name: "Top Stratum", rows: [0, 0, 0], color: "#45F4EE" },
  { id: 3, name: "Bottom Stratum", rows: [2, 2, 2], color: "#42D9D5" },
  { id: 4, name: "Diagonal Surge ↘", rows: [0, 1, 2], color: "#22C55E" },
  { id: 5, name: "Diagonal Surge ↗", rows: [2, 1, 0], color: "#EDC56A" },
]);

export const WHEEL_SEGMENTS = Object.freeze([
  { id: "jackpot", label: "50× JACKPOT BLOCK", short: "50×", multiplier: 50, weight: 1, tone: "jackpot", color: "#FFDA7B" },
  { id: "spike1", label: "0× Difficulty Spike", short: "0×", multiplier: 0, weight: 15, tone: "miss", color: "#071E26" },
  { id: "x2a", label: "2× Share Hit", short: "2×", multiplier: 2, weight: 14, tone: "win", color: "#22C55E" },
  { id: "respin1", label: "1× Re-Spin", short: "1×", multiplier: 1, weight: 14, tone: "push", color: "#0E7490" },
  { id: "x5", label: "5× Hash Surge", short: "5×", multiplier: 5, weight: 6, tone: "big", color: "#42D9D5" },
  { id: "spike2", label: "0× Difficulty Spike", short: "0×", multiplier: 0, weight: 15, tone: "miss", color: "#04141B" },
  { id: "x3", label: "3× Pool Boost", short: "3×", multiplier: 3, weight: 10, tone: "win", color: "#14B8A6" },
  { id: "x25", label: "25× Golden Nonce", short: "25×", multiplier: 25, weight: 1.5, tone: "jackpot", color: "#EDC56A" },
  { id: "orphan", label: "0× Orphan Block", short: "0×", multiplier: 0, weight: 14, tone: "miss", color: "#1F1219" },
  { id: "x2b", label: "2× Share Hit", short: "2×", multiplier: 2, weight: 14, tone: "win", color: "#16A34A" },
  { id: "respin2", label: "1× Re-Spin", short: "1×", multiplier: 1, weight: 13, tone: "push", color: "#0284C7" },
  { id: "x10", label: "10× Block Bonus", short: "10×", multiplier: 10, weight: 2.5, tone: "big", color: "#45F4EE" },
]);

export const PLINKO_ROWS = 8;
export const PLINKO_BINS = Object.freeze({
  balanced: Object.freeze([12, 4, 2, 1, 0.5, 1, 2, 4, 12]),
  high: Object.freeze([30, 6, 2, 0.5, 0.2, 0.5, 2, 6, 30]),
});

export const MINER_RANKS = Object.freeze([
  { id: "home_rig", title: "Home Rig", minXp: 0, badge: "⛏" },
  { id: "garage_miner", title: "Garage Miner", minXp: 1500, badge: "⚡" },
  { id: "rack_tech", title: "Rack Tech", minXp: 5000, badge: "🧊" },
  { id: "farm_operator", title: "Farm Operator", minXp: 15000, badge: "🏭" },
  { id: "hash_architect", title: "Hash Architect", minXp: 40000, badge: "💎" },
  { id: "foundry_boss", title: "Foundry Boss", minXp: 100000, badge: "👑" },
]);

export const DAILY_MISSIONS = Object.freeze([
  { id: "spin_5", title: "Spin ASIC Reels or Wheel 5×", target: 5, rewardHc: 250, metric: "spinsToday" },
  { id: "drop_3", title: "Drop 3 Plinko Hash Balls", target: 3, rewardHc: 250, metric: "plinkoToday" },
  { id: "mines_win", title: "Cash Out a Block Mines Round", target: 1, rewardHc: 350, metric: "minesWinsToday" },
  { id: "pickem_1", title: "Lock In a Daily Pick'em Card", target: 1, rewardHc: 300, metric: "pickemToday" },
  { id: "check_solo", title: "Inspect Solo Block-Hunt Odds", target: 1, rewardHc: 200, metric: "soloChecksToday" },
]);

export const ARCADE_BENCHMARK_BOARD = Object.freeze([
  { handle: "FoundryBot · S21", rank: "Foundry Boss", score: 112400, isBenchmark: true },
  { handle: "NonceHunter · CA", rank: "Hash Architect", score: 54800, isBenchmark: true },
  { handle: "HydroRack · 240V", rank: "Farm Operator", score: 21500, isBenchmark: true },
  { handle: "Z15Solo · Lab", rank: "Rack Tech", score: 8900, isBenchmark: true },
  { handle: "BitAxe · Desk", rank: "Garage Miner", score: 3400, isBenchmark: true },
]);

export const SOLO_COIN_PRESETS = Object.freeze([
  {
    id: "btc",
    ticker: "BTC",
    name: "Bitcoin (SHA-256)",
    algorithm: "SHA256ASICBOOST",
    blockRewardCoin: 3.125,
    typicalDenom: 1800,
    typicalPkgBtc: 0.0022,
    externalUrl: "https://www.nicehash.com/easymining",
    note: "Reference Bitcoin EasyMining solo odds (~1 in 1,800 per Bronze/Silver package).",
  },
  {
    id: "ltc",
    ticker: "LTC",
    name: "Litecoin + DOGE (Scrypt)",
    algorithm: "SCRYPT",
    blockRewardCoin: 6.25,
    typicalDenom: 420,
    typicalPkgBtc: 0.00055,
    externalUrl: "https://www.nicehash.com/easymining",
    note: "Faster 2.5-minute Scrypt block interval yields lower 1-in-N denominators than BTC.",
  },
  {
    id: "zec",
    ticker: "ZEC",
    name: "Zcash (Equihash)",
    algorithm: "EQUIHASH",
    blockRewardCoin: 1.25,
    typicalDenom: 180,
    typicalPkgBtc: 0.00035,
    externalUrl: "https://www.viabtc.com/",
    note: "Popular ASIC solo-hunt coin (e.g., Antminer Z15 Pro) with 75-second block target.",
  },
  {
    id: "kas",
    ticker: "KAS",
    name: "Kaspa (kHeavyHash)",
    algorithm: "KHEAVYHASH",
    blockRewardCoin: 78.0,
    typicalDenom: 95,
    typicalPkgBtc: 0.00028,
    externalUrl: "https://www.viabtc.com/",
    note: "High block-rate BlockDAG network with frequent small solo rewards.",
  },
]);

const SYMBOL_BY_ID = Object.freeze(
  Object.fromEntries(SLOT_SYMBOLS.map((s) => [s.id, s])),
);

const TOTAL_SLOT_WEIGHT = SLOT_SYMBOLS.reduce((sum, s) => sum + s.weight, 0);
const TOTAL_WHEEL_WEIGHT = WHEEL_SEGMENTS.reduce((sum, s) => sum + s.weight, 0);

export function todayKeyUtc(nowMs = Date.now()) {
  return new Date(nowMs).toISOString().slice(0, 10);
}

function createDailyTracker(dayKey = todayKeyUtc()) {
  return {
    dayKey,
    spinsToday: 0,
    plinkoToday: 0,
    minesWinsToday: 0,
    pickemToday: 0,
    soloChecksToday: 0,
    claimedMissionIds: [],
  };
}

export function createInitialAccount(overrides = {}) {
  const dayKey = todayKeyUtc();
  return {
    credits: INITIAL_CREDITS,
    totalSpins: 0,
    totalWon: 0,
    biggestWin: 0,
    currentStreak: 0,
    bestStreak: 0,
    refillsClaimed: 0,
    checkInStreak: 0,
    lastCheckInDay: "",
    soundEnabled: true,
    turboMode: false,
    activeTab: "slots",
    daily: createDailyTracker(dayKey),
    history: [],
    ...overrides,
  };
}

export function sanitizeAccount(raw, nowMs = Date.now()) {
  const dayKey = todayKeyUtc(nowMs);
  if (!raw || typeof raw !== "object") return createInitialAccount();
  const base = createInitialAccount();
  const num = (v, fallback, min = 0) => {
    const n = Number(v);
    return Number.isFinite(n) && n >= min ? Math.floor(n) : fallback;
  };
  const validTab = ["slots", "wheel", "plinko", "mines", "pickem", "tracker", "livepool"].includes(raw.activeTab)
    ? raw.activeTab
    : base.activeTab;
  const history = Array.isArray(raw.history)
    ? raw.history.slice(0, MAX_HISTORY).filter((item) => item && typeof item === "object")
    : [];

  const rawDaily = raw.daily && typeof raw.daily === "object" && raw.daily.dayKey === dayKey
    ? {
      dayKey,
      spinsToday: num(raw.daily.spinsToday, 0, 0),
      plinkoToday: num(raw.daily.plinkoToday, 0, 0),
      minesWinsToday: num(raw.daily.minesWinsToday, 0, 0),
      pickemToday: num(raw.daily.pickemToday, 0, 0),
      soloChecksToday: num(raw.daily.soloChecksToday, 0, 0),
      claimedMissionIds: Array.isArray(raw.daily.claimedMissionIds)
        ? raw.daily.claimedMissionIds.filter((id) => typeof id === "string")
        : [],
    }
    : createDailyTracker(dayKey);

  return {
    credits: num(raw.credits, base.credits, 0),
    totalSpins: num(raw.totalSpins, 0, 0),
    totalWon: num(raw.totalWon, 0, 0),
    biggestWin: num(raw.biggestWin, 0, 0),
    currentStreak: num(raw.currentStreak, 0, 0),
    bestStreak: num(raw.bestStreak, 0, 0),
    refillsClaimed: num(raw.refillsClaimed, 0, 0),
    checkInStreak: num(raw.checkInStreak, 0, 0),
    lastCheckInDay: typeof raw.lastCheckInDay === "string" ? raw.lastCheckInDay : "",
    soundEnabled: typeof raw.soundEnabled === "boolean" ? raw.soundEnabled : true,
    turboMode: typeof raw.turboMode === "boolean" ? raw.turboMode : false,
    activeTab: validTab,
    daily: rawDaily,
    history,
  };
}

function ensureDaily(account, nowMs = Date.now()) {
  const dayKey = todayKeyUtc(nowMs);
  if (account?.daily?.dayKey === dayKey) return account.daily;
  return createDailyTracker(dayKey);
}

export function canAffordStake(account, stake, allowedStakes = SLOT_STAKES) {
  if (!account || !Number.isFinite(stake) || stake <= 0) return false;
  if (!allowedStakes.includes(stake)) return false;
  return account.credits >= stake;
}

export function canClaimRefill(account) {
  if (!account || !Number.isFinite(account.credits)) return false;
  return account.credits < REFILL_THRESHOLD;
}

export function claimFreeRefill(account, nowMs = Date.now()) {
  if (!canClaimRefill(account)) {
    return { ok: false, reason: `Free refill unlocks below ${REFILL_THRESHOLD} HC.`, nextAccount: account };
  }
  const entry = {
    id: `refill-${nowMs}`,
    game: "REFILL",
    stake: 0,
    payout: REFILL_AMOUNT,
    netDelta: REFILL_AMOUNT,
    label: `Free Daily Hash Refill (+${REFILL_AMOUNT} HC)`,
    timestamp: nowMs,
  };
  const nextAccount = {
    ...account,
    credits: account.credits + REFILL_AMOUNT,
    refillsClaimed: account.refillsClaimed + 1,
    history: [entry, ...account.history].slice(0, MAX_HISTORY),
  };
  return { ok: true, amount: REFILL_AMOUNT, nextAccount };
}

/* ── Miner Ranks, Daily Check-In, Missions & Virtual Leaderboard ── */
export function getMinerRank(account) {
  const xp = Math.max(0, (Number(account?.totalWon) || 0) + (Number(account?.totalSpins) || 0) * 40);
  let current = MINER_RANKS[0];
  let next = MINER_RANKS[1] || null;
  for (let i = 0; i < MINER_RANKS.length; i += 1) {
    if (xp >= MINER_RANKS[i].minXp) {
      current = MINER_RANKS[i];
      next = MINER_RANKS[i + 1] || null;
    }
  }
  const progressPct = next
    ? Math.min(100, Math.round(((xp - current.minXp) / (next.minXp - current.minXp)) * 100))
    : 100;
  return { xp, current, next, progressPct };
}

export function canClaimDailyCheckIn(account, nowMs = Date.now()) {
  return String(account?.lastCheckInDay || "") !== todayKeyUtc(nowMs);
}

export function claimDailyCheckIn(account, nowMs = Date.now()) {
  const today = todayKeyUtc(nowMs);
  if (!canClaimDailyCheckIn(account, nowMs)) {
    return { ok: false, reason: "Daily check-in already claimed today.", nextAccount: account };
  }
  const yesterday = todayKeyUtc(nowMs - 86_400_000);
  const nextStreak = account.lastCheckInDay === yesterday ? (account.checkInStreak || 0) + 1 : 1;
  const streakBonus = Math.min(500, (nextStreak - 1) * 100);
  const reward = DAILY_CHECKIN_REWARD + streakBonus;

  const entry = {
    id: `checkin-${nowMs}`,
    game: "BONUS",
    stake: 0,
    payout: reward,
    netDelta: reward,
    label: `Daily Check-In Day ${nextStreak} (+${reward} HC)`,
    timestamp: nowMs,
  };

  const nextAccount = {
    ...account,
    credits: account.credits + reward,
    checkInStreak: nextStreak,
    lastCheckInDay: today,
    daily: ensureDaily(account, nowMs),
    history: [entry, ...account.history].slice(0, MAX_HISTORY),
  };
  return { ok: true, reward, streak: nextStreak, nextAccount };
}

export function recordSoloTrackerCheck(account, nowMs = Date.now()) {
  const daily = ensureDaily(account, nowMs);
  if (daily.soloChecksToday >= 1) return account;
  return {
    ...account,
    daily: { ...daily, soloChecksToday: daily.soloChecksToday + 1 },
  };
}

export function getMissionStatuses(account, nowMs = Date.now()) {
  const daily = ensureDaily(account, nowMs);
  return DAILY_MISSIONS.map((m) => {
    const progress = Number(daily[m.metric]) || 0;
    const claimed = daily.claimedMissionIds.includes(m.id);
    const completed = progress >= m.target;
    return {
      ...m,
      progress: Math.min(m.target, progress),
      completed,
      claimed,
      claimable: completed && !claimed,
    };
  });
}

export function claimMissionReward(account, missionId, nowMs = Date.now()) {
  const statuses = getMissionStatuses(account, nowMs);
  const mission = statuses.find((m) => m.id === missionId);
  if (!mission) return { ok: false, reason: "Unknown mission.", nextAccount: account };
  if (mission.claimed) return { ok: false, reason: "Mission reward already claimed today.", nextAccount: account };
  if (!mission.completed) return { ok: false, reason: "Complete the mission first.", nextAccount: account };

  const daily = ensureDaily(account, nowMs);
  const entry = {
    id: `mission-${mission.id}-${nowMs}`,
    game: "MISSION",
    stake: 0,
    payout: mission.rewardHc,
    netDelta: mission.rewardHc,
    label: `Mission: ${mission.title}`,
    timestamp: nowMs,
  };

  const nextAccount = {
    ...account,
    credits: account.credits + mission.rewardHc,
    daily: {
      ...daily,
      claimedMissionIds: [...daily.claimedMissionIds, mission.id],
    },
    history: [entry, ...account.history].slice(0, MAX_HISTORY),
  };
  return { ok: true, rewardHc: mission.rewardHc, nextAccount };
}

export function buildVirtualLeaderboard(account) {
  const rank = getMinerRank(account);
  const playerRow = {
    handle: "You (Local Session)",
    rank: rank.current.title,
    score: rank.xp,
    isPlayer: true,
    isBenchmark: false,
  };
  return [...ARCADE_BENCHMARK_BOARD, playerRow]
    .sort((a, b) => b.score - a.score)
    .map((entry, idx) => ({ ...entry, position: idx + 1 }));
}

function pickWeighted(items, totalWeight, rng = Math.random) {
  const roll = Math.min(0.999999999999, Math.max(0, Number(rng()))) * totalWeight;
  let acc = 0;
  for (let i = 0; i < items.length; i += 1) {
    acc += items[i].weight;
    if (roll < acc) return { item: items[i], index: i };
  }
  return { item: items[items.length - 1], index: items.length - 1 };
}

/* ── Game 1: ASIC Reels (Slots) ── */
export function rollSlotGrid(rng = Math.random) {
  const grid = [];
  for (let col = 0; col < 3; col += 1) {
    const column = [];
    for (let row = 0; row < 3; row += 1) {
      column.push(pickWeighted(SLOT_SYMBOLS, TOTAL_SLOT_WEIGHT, rng).item.id);
    }
    grid.push(column);
  }
  return grid;
}

export function evaluatePayline(symbolIds) {
  const [a, b, c] = symbolIds;
  const line = [a, b, c];
  const wildCount = line.filter((id) => id === "WILD").length;
  const nonWilds = line.filter((id) => id !== "WILD");

  if (wildCount === 3) {
    const sym = SYMBOL_BY_ID.WILD;
    return {
      matched: true,
      symbolId: "WILD",
      count: 3,
      hasWildBoost: false,
      lineMultiplier: sym.payout3,
      label: "3× Multiplier Wild",
    };
  }

  if (nonWilds.length > 0 && nonWilds.every((id) => id === nonWilds[0])) {
    const sym = SYMBOL_BY_ID[nonWilds[0]];
    const wildBoost = wildCount > 0 ? 2 : 1;
    return {
      matched: true,
      symbolId: sym.id,
      count: 3,
      hasWildBoost: wildCount > 0,
      lineMultiplier: sym.payout3 * wildBoost,
      label: wildCount > 0 ? `3× ${sym.label} (2× Wild)` : `3× ${sym.label}`,
    };
  }

  const firstTwo = [a, b];
  const firstTwoNonWild = firstTwo.filter((id) => id !== "WILD");
  if (firstTwoNonWild.length === 0) {
    return {
      matched: true,
      symbolId: "WILD",
      count: 2,
      hasWildBoost: false,
      lineMultiplier: SYMBOL_BY_ID.WILD.payout2,
      label: "2× Multiplier Wild",
    };
  }
  if (firstTwoNonWild.length === 1 || firstTwoNonWild[0] === firstTwoNonWild[1]) {
    const sym = SYMBOL_BY_ID[firstTwoNonWild[0]];
    if (sym && sym.payout2 > 0) {
      const hasWild = firstTwo.includes("WILD");
      const wildBoost = hasWild ? 2 : 1;
      return {
        matched: true,
        symbolId: sym.id,
        count: 2,
        hasWildBoost: hasWild,
        lineMultiplier: sym.payout2 * wildBoost,
        label: hasWild ? `2× ${sym.label} (2× Wild)` : `2× ${sym.label}`,
      };
    }
  }

  return {
    matched: false,
    symbolId: null,
    count: 0,
    hasWildBoost: false,
    lineMultiplier: 0,
    label: "",
  };
}

export function evaluateSlotGrid(grid, stake) {
  const stakePerLine = stake / SLOT_PAYLINES.length;
  const winningLines = [];
  let rawPayout = 0;

  for (const payline of SLOT_PAYLINES) {
    const lineSymbols = [
      grid[0][payline.rows[0]],
      grid[1][payline.rows[1]],
      grid[2][payline.rows[2]],
    ];
    const evalResult = evaluatePayline(lineSymbols);
    if (evalResult.matched) {
      const linePayout = Math.round(stakePerLine * evalResult.lineMultiplier);
      if (linePayout > 0) {
        rawPayout += linePayout;
        winningLines.push({
          paylineId: payline.id,
          paylineName: payline.name,
          rows: payline.rows,
          color: payline.color,
          ...evalResult,
          payout: linePayout,
        });
      }
    }
  }

  const totalPayout = Math.round(rawPayout);
  const netDelta = totalPayout - stake;
  return {
    grid,
    stake,
    totalPayout,
    netDelta,
    winningLines,
    isWin: totalPayout > 0,
    isBigWin: totalPayout >= stake * 5,
    isJackpot: winningLines.some((w) => w.symbolId === "WILD" && w.count === 3) || totalPayout >= stake * 15,
  };
}

export function applySlotSpin(account, stake, rng = Math.random, nowMs = Date.now()) {
  if (!canAffordStake(account, stake, SLOT_STAKES)) {
    return {
      ok: false,
      reason: account.credits < stake ? "Not enough Virtual Hash Credits. Claim a Free Refill or lower stake." : "Invalid stake.",
      nextAccount: account,
      outcome: null,
    };
  }

  const grid = rollSlotGrid(rng);
  const baseEval = evaluateSlotGrid(grid, stake);
  const nextStreak = baseEval.isWin ? account.currentStreak + 1 : 0;
  const streakBonusPct = nextStreak >= 5 ? 0.25 : nextStreak >= 3 ? 0.1 : 0;
  const streakBonus = baseEval.isWin && streakBonusPct > 0
    ? Math.max(1, Math.round(baseEval.totalPayout * streakBonusPct))
    : 0;
  const finalPayout = baseEval.totalPayout + streakBonus;
  const netDelta = finalPayout - stake;

  const outcome = {
    ...baseEval,
    streakBonus,
    streakBonusPct,
    totalPayout: finalPayout,
    netDelta,
    nextStreak,
  };

  const summaryLabel = outcome.winningLines.length > 0
    ? outcome.winningLines.map((w) => w.label).slice(0, 2).join(" + ") + (streakBonus > 0 ? ` (+${streakBonus} streak)` : "")
    : "No payline hit";

  const entry = {
    id: `slot-${nowMs}-${account.totalSpins + 1}`,
    game: "SLOTS",
    stake,
    payout: finalPayout,
    netDelta,
    label: summaryLabel,
    timestamp: nowMs,
  };

  const daily = ensureDaily(account, nowMs);
  const nextAccount = {
    ...account,
    credits: account.credits - stake + finalPayout,
    totalSpins: account.totalSpins + 1,
    totalWon: account.totalWon + finalPayout,
    biggestWin: Math.max(account.biggestWin, finalPayout),
    currentStreak: nextStreak,
    bestStreak: Math.max(account.bestStreak, nextStreak),
    daily: { ...daily, spinsToday: daily.spinsToday + 1 },
    history: [entry, ...account.history].slice(0, MAX_HISTORY),
  };

  return { ok: true, nextAccount, outcome };
}

/* ── Game 2: Block Hunt Wheel ── */
export function getWheelProbabilities() {
  return WHEEL_SEGMENTS.map((seg, index) => ({
    ...seg,
    index,
    probabilityPct: Number(((seg.weight / TOTAL_WHEEL_WEIGHT) * 100).toFixed(2)),
  }));
}

export function getSlotSymbolFrequencies() {
  return SLOT_SYMBOLS.map((sym) => ({
    ...sym,
    frequencyPct: Number(((sym.weight / TOTAL_SLOT_WEIGHT) * 100).toFixed(2)),
  }));
}

export function computeWheelLandingAngleDeg(segmentIndex, totalSegments = WHEEL_SEGMENTS.length) {
  const sliceDeg = 360 / totalSegments;
  const centerDeg = segmentIndex * sliceDeg + sliceDeg / 2;
  return (360 - (centerDeg % 360)) % 360;
}

export function applyWheelSpin(account, stake, rng = Math.random, nowMs = Date.now()) {
  if (!canAffordStake(account, stake, WHEEL_STAKES)) {
    return {
      ok: false,
      reason: account.credits < stake ? "Not enough Virtual Hash Credits. Claim a Free Refill or lower stake." : "Invalid stake.",
      nextAccount: account,
      outcome: null,
    };
  }

  const { item: segment, index: segmentIndex } = pickWeighted(WHEEL_SEGMENTS, TOTAL_WHEEL_WEIGHT, rng);
  const payout = Math.round(stake * segment.multiplier);
  const netDelta = payout - stake;
  const isWin = segment.multiplier >= 2;
  const isPush = segment.multiplier === 1;
  const nextStreak = isWin ? account.currentStreak + 1 : isPush ? account.currentStreak : 0;

  const outcome = {
    segmentIndex,
    segment,
    stake,
    payout,
    netDelta,
    isWin,
    isPush,
    isJackpot: segment.multiplier >= 25,
    landingAngleDeg: computeWheelLandingAngleDeg(segmentIndex, WHEEL_SEGMENTS.length),
    nextStreak,
  };

  const entry = {
    id: `wheel-${nowMs}-${account.totalSpins + 1}`,
    game: "WHEEL",
    stake,
    payout,
    netDelta,
    label: segment.label,
    timestamp: nowMs,
  };

  const daily = ensureDaily(account, nowMs);
  const nextAccount = {
    ...account,
    credits: account.credits - stake + payout,
    totalSpins: account.totalSpins + 1,
    totalWon: account.totalWon + payout,
    biggestWin: Math.max(account.biggestWin, payout),
    currentStreak: nextStreak,
    bestStreak: Math.max(account.bestStreak, nextStreak),
    daily: { ...daily, spinsToday: daily.spinsToday + 1 },
    history: [entry, ...account.history].slice(0, MAX_HISTORY),
  };

  return { ok: true, nextAccount, outcome };
}

/* ── Game 3: Plinko Hash Drop ── */
function nChooseK(n, k) {
  if (k < 0 || k > n) return 0;
  let num = 1;
  let den = 1;
  for (let i = 1; i <= k; i += 1) {
    num *= (n - (k - i));
    den *= i;
  }
  return num / den;
}

export function getPlinkoProbabilities(riskMode = "balanced") {
  const bins = PLINKO_BINS[riskMode] || PLINKO_BINS.balanced;
  const totalPaths = Math.pow(2, PLINKO_ROWS);
  return bins.map((multiplier, binIndex) => ({
    binIndex,
    multiplier,
    probabilityPct: Number(((nChooseK(PLINKO_ROWS, binIndex) / totalPaths) * 100).toFixed(2)),
  }));
}

export function simulatePlinkoPath(rows = PLINKO_ROWS, rng = Math.random) {
  const steps = [];
  let rights = 0;
  for (let r = 0; r < rows; r += 1) {
    const dir = Number(rng()) < 0.5 ? 0 : 1;
    steps.push(dir);
    rights += dir;
  }
  return { steps, binIndex: rights };
}

export function applyPlinkoDrop(account, stake, riskMode = "balanced", rng = Math.random, nowMs = Date.now()) {
  if (!canAffordStake(account, stake, PLINKO_STAKES)) {
    return {
      ok: false,
      reason: account.credits < stake ? "Not enough Virtual Hash Credits. Claim a Free Refill or lower stake." : "Invalid stake.",
      nextAccount: account,
      outcome: null,
    };
  }
  const mode = riskMode === "high" ? "high" : "balanced";
  const bins = PLINKO_BINS[mode];
  const { steps, binIndex } = simulatePlinkoPath(PLINKO_ROWS, rng);
  const multiplier = bins[binIndex];
  const payout = Math.round(stake * multiplier);
  const netDelta = payout - stake;
  const isWin = multiplier >= 2;
  const isPush = multiplier === 1;
  const nextStreak = isWin ? account.currentStreak + 1 : isPush ? account.currentStreak : 0;

  const outcome = {
    mode,
    steps,
    binIndex,
    multiplier,
    stake,
    payout,
    netDelta,
    isWin,
    isJackpot: multiplier >= 12,
  };

  const entry = {
    id: `plinko-${nowMs}-${account.totalSpins + 1}`,
    game: "PLINKO",
    stake,
    payout,
    netDelta,
    label: `Bin #${binIndex + 1} (${multiplier}× ${mode === "high" ? "HV" : "Bal"})`,
    timestamp: nowMs,
  };

  const daily = ensureDaily(account, nowMs);
  const nextAccount = {
    ...account,
    credits: account.credits - stake + payout,
    totalSpins: account.totalSpins + 1,
    totalWon: account.totalWon + payout,
    biggestWin: Math.max(account.biggestWin, payout),
    currentStreak: nextStreak,
    bestStreak: Math.max(account.bestStreak, nextStreak),
    daily: { ...daily, plinkoToday: daily.plinkoToday + 1 },
    history: [entry, ...account.history].slice(0, MAX_HISTORY),
  };

  return { ok: true, nextAccount, outcome };
}

/* ── Game 4: Block Mines (5×5 Grid) ── */
export function computeMinesMultiplier(revealedSafeCount, mineCount, totalCells = MINES_GRID_SIZE) {
  if (revealedSafeCount <= 0) return 1.0;
  const safeTotal = totalCells - mineCount;
  if (revealedSafeCount > safeTotal) return 1.0;
  let survivalProb = 1.0;
  for (let i = 0; i < revealedSafeCount; i += 1) {
    survivalProb *= (safeTotal - i) / (totalCells - i);
  }
  const fair = (0.97 / survivalProb);
  return Number(Math.max(1.05, fair).toFixed(2));
}

export function startMinesRound(account, stake, mineCount = 5, rng = Math.random) {
  if (!canAffordStake(account, stake, MINES_STAKES)) {
    return {
      ok: false,
      reason: account.credits < stake ? "Not enough Virtual Hash Credits. Claim a Free Refill or lower stake." : "Invalid stake.",
      nextAccount: account,
      round: null,
    };
  }
  const safeMines = MINES_COUNTS.includes(mineCount) ? mineCount : 5;
  const pool = Array.from({ length: MINES_GRID_SIZE }, (_, i) => i);
  const mineIndices = [];
  for (let i = 0; i < safeMines; i += 1) {
    const pickIdx = Math.min(pool.length - 1, Math.floor(Math.max(0, Number(rng())) * pool.length));
    mineIndices.push(pool.splice(pickIdx, 1)[0]);
  }
  mineIndices.sort((a, b) => a - b);

  const nextAccount = {
    ...account,
    credits: account.credits - stake,
  };
  const round = {
    stake,
    mineCount: safeMines,
    mineIndices,
    revealedIndices: [],
    status: "ACTIVE",
    currentMultiplier: 1.0,
    nextMultiplier: computeMinesMultiplier(1, safeMines),
    hitMineIndex: null,
  };
  return { ok: true, nextAccount, round };
}

export function revealMinesTile(round, tileIndex, account, nowMs = Date.now()) {
  if (!round || round.status !== "ACTIVE") {
    return { ok: false, reason: "Start a new Block Mines round first.", round, nextAccount: account };
  }
  if (!Number.isInteger(tileIndex) || tileIndex < 0 || tileIndex >= MINES_GRID_SIZE) {
    return { ok: false, reason: "Invalid tile index.", round, nextAccount: account };
  }
  if (round.revealedIndices.includes(tileIndex)) {
    return { ok: false, reason: "Tile already revealed.", round, nextAccount: account };
  }

  if (round.mineIndices.includes(tileIndex)) {
    const bustedRound = {
      ...round,
      status: "BUST",
      hitMineIndex: tileIndex,
      currentMultiplier: 0,
    };
    const entry = {
      id: `mines-bust-${nowMs}-${account.totalSpins + 1}`,
      game: "MINES",
      stake: round.stake,
      payout: 0,
      netDelta: -round.stake,
      label: `Overheat Hit after ${round.revealedIndices.length} safe block${round.revealedIndices.length === 1 ? "" : "s"}`,
      timestamp: nowMs,
    };
    const nextAccount = {
      ...account,
      totalSpins: account.totalSpins + 1,
      currentStreak: 0,
      history: [entry, ...account.history].slice(0, MAX_HISTORY),
    };
    return { ok: true, hitMine: true, autoCleared: false, round: bustedRound, nextAccount };
  }

  const nextRevealed = [...round.revealedIndices, tileIndex];
  const safeTotal = MINES_GRID_SIZE - round.mineCount;
  const currentMultiplier = computeMinesMultiplier(nextRevealed.length, round.mineCount);
  const nextMultiplier = nextRevealed.length < safeTotal
    ? computeMinesMultiplier(nextRevealed.length + 1, round.mineCount)
    : currentMultiplier;

  const updatedRound = {
    ...round,
    revealedIndices: nextRevealed,
    currentMultiplier,
    nextMultiplier,
  };

  // Auto-cashout if all safe tiles cleared!
  if (nextRevealed.length >= safeTotal) {
    const cashed = cashOutMinesRound(account, updatedRound, nowMs);
    return { ok: true, hitMine: false, autoCleared: true, round: cashed.round, nextAccount: cashed.nextAccount, payout: cashed.payout };
  }

  return { ok: true, hitMine: false, autoCleared: false, round: updatedRound, nextAccount: account };
}

export function cashOutMinesRound(account, round, nowMs = Date.now()) {
  if (!round || round.status !== "ACTIVE" || round.revealedIndices.length === 0) {
    return { ok: false, reason: "Reveal at least 1 valid block before cashing out.", round, nextAccount: account, payout: 0 };
  }
  const payout = Math.round(round.stake * round.currentMultiplier);
  const netDelta = payout - round.stake;
  const nextStreak = account.currentStreak + 1;
  const cashedRound = {
    ...round,
    status: "CASHED",
  };
  const entry = {
    id: `mines-win-${nowMs}-${account.totalSpins + 1}`,
    game: "MINES",
    stake: round.stake,
    payout,
    netDelta,
    label: `Cashed ${round.revealedIndices.length} blocks @ ${round.currentMultiplier.toFixed(2)}×`,
    timestamp: nowMs,
  };
  const daily = ensureDaily(account, nowMs);
  const nextAccount = {
    ...account,
    credits: account.credits + payout,
    totalSpins: account.totalSpins + 1,
    totalWon: account.totalWon + payout,
    biggestWin: Math.max(account.biggestWin, payout),
    currentStreak: nextStreak,
    bestStreak: Math.max(account.bestStreak, nextStreak),
    daily: { ...daily, minesWinsToday: daily.minesWinsToday + 1 },
    history: [entry, ...account.history].slice(0, MAX_HISTORY),
  };
  return { ok: true, payout, netDelta, round: cashedRound, nextAccount };
}

/* ── Game 5: Daily Crypto & Mining Pick'em (NDAX Ice-Inspired Prediction Card) ── */
export function applyPickemSlate(account, picks, stake, rng = Math.random, nowMs = Date.now()) {
  if (!canAffordStake(account, stake, PICKEM_STAKES)) {
    return {
      ok: false,
      reason: account.credits < stake ? "Not enough Virtual Hash Credits. Claim a Free Refill or lower stake." : "Invalid stake.",
      nextAccount: account,
      outcome: null,
    };
  }
  if (!picks || typeof picks !== "object") {
    return { ok: false, reason: "Select all 4 Daily Pick'em calls before locking in.", nextAccount: account, outcome: null };
  }

  const results = [];
  let correctCount = 0;

  for (const market of PICKEM_MARKETS) {
    const choice = picks[market.id] === "A" ? "A" : picks[market.id] === "B" ? "B" : null;
    if (!choice) {
      return { ok: false, reason: `Choose an outcome for ${market.title} before locking in.`, nextAccount: account, outcome: null };
    }
    const winningSide = Number(rng()) < 0.5 ? "A" : "B";
    const correct = choice === winningSide;
    if (correct) correctCount += 1;
    results.push({
      marketId: market.id,
      title: market.title,
      badge: market.badge,
      choice,
      winningSide,
      correct,
      winningLabel: winningSide === "A" ? market.optionA.label : market.optionB.label,
    });
  }

  const multiplier = PICKEM_PARLAY_MULTIPLIERS[correctCount] ?? 0;
  const payout = Math.round(stake * multiplier);
  const netDelta = payout - stake;
  const isWin = payout > stake;
  const isSweep = correctCount === PICKEM_MARKETS.length;
  const nextStreak = isWin ? account.currentStreak + 1 : 0;

  const entry = {
    id: `pickem-${nowMs}-${account.totalSpins + 1}`,
    game: "PICKEM",
    stake,
    payout,
    netDelta,
    label: isSweep
      ? `4/4 PERFECT SWEEP (${multiplier}×)`
      : `Pick'em ${correctCount}/${PICKEM_MARKETS.length} (${multiplier}×)`,
    timestamp: nowMs,
  };

  const daily = ensureDaily(account, nowMs);
  const nextAccount = {
    ...account,
    credits: account.credits - stake + payout,
    totalSpins: account.totalSpins + 1,
    totalWon: account.totalWon + payout,
    biggestWin: Math.max(account.biggestWin, payout),
    currentStreak: nextStreak,
    bestStreak: Math.max(account.bestStreak, nextStreak),
    daily: { ...daily, pickemToday: (daily.pickemToday || 0) + 1 },
    history: [entry, ...account.history].slice(0, MAX_HISTORY),
  };

  return {
    ok: true,
    nextAccount,
    outcome: {
      stake,
      payout,
      netDelta,
      multiplier,
      correctCount,
      totalPicks: PICKEM_MARKETS.length,
      isWin,
      isSweep,
      results,
    },
  };
}

/* ── Solo Mining & Odds Calculator Helpers ── */
export function parseEasyMiningOffer(offer) {
  if (!offer || typeof offer !== "object") return null;
  const detail = String(offer.detail || "");
  const probMatch = detail.match(/1\s+in\s+([\d.,]+)/i);
  const durMatch = detail.match(/([\d.]+)\s*h/i);
  const rewardMatch = detail.match(/reward\s+([\d.]+)\s*BTC/i);

  const probabilityDenom = probMatch ? Number(probMatch[1].replace(/,/g, "")) : null;
  const durationHours = durMatch ? Number(durMatch[1]) : null;
  const rewardBtc = rewardMatch
    ? Number(rewardMatch[1])
    : (Number.isFinite(offer.expectedRevenueBtc) && Number.isFinite(probabilityDenom)
      ? offer.expectedRevenueBtc * probabilityDenom
      : null);

  return {
    title: String(offer.title || "Solo Package · BTC"),
    algorithm: String(offer.algorithm || "SHA256ASICBOOST"),
    detail,
    costBtc: Number.isFinite(offer.costBtc) ? offer.costBtc : null,
    expectedRevenueBtc: Number.isFinite(offer.expectedRevenueBtc) ? offer.expectedRevenueBtc : null,
    expectedEdgePct: Number.isFinite(offer.expectedEdgePct) ? offer.expectedEdgePct : null,
    probabilityDenom: Number.isFinite(probabilityDenom) && probabilityDenom >= 1 ? probabilityDenom : null,
    durationHours: Number.isFinite(durationHours) && durationHours > 0 ? durationHours : null,
    rewardBtc: Number.isFinite(rewardBtc) && rewardBtc > 0 ? rewardBtc : null,
    rank: Number.isFinite(offer.rank) ? offer.rank : null,
  };
}

export function simulateSoloBlockHunt(probabilityDenom, trials = 100, rng = Math.random) {
  const denom = Number(probabilityDenom);
  const safeTrials = Math.min(1000, Math.max(1, Math.floor(Number(trials) || 100)));
  if (!Number.isFinite(denom) || denom < 1) {
    return {
      trials: safeTrials,
      hits: 0,
      hitRatePct: 0,
      expectedHits: 0,
      chanceAtLeastOnePct: 0,
    };
  }
  const p = 1 / denom;
  let hits = 0;
  for (let i = 0; i < safeTrials; i += 1) {
    if (rng() < p) hits += 1;
  }
  const chanceAtLeastOnePct = (1 - Math.pow(1 - p, safeTrials)) * 100;
  return {
    trials: safeTrials,
    hits,
    hitRatePct: Number(((hits / safeTrials) * 100).toFixed(2)),
    expectedHits: Number((safeTrials * p).toFixed(3)),
    chanceAtLeastOnePct: Number(chanceAtLeastOnePct.toFixed(2)),
  };
}

/**
 * Calculates how many solo packages are mathematically required to hit 10%, 25%, 50%, and 75%
 * cumulative probability of finding at least one block at stated 1-in-N odds.
 */
export function calculateSoloOddsTargets(probabilityDenom, packageCostBtc, btcUsd = 100000) {
  const denom = Number(probabilityDenom);
  const costBtc = Number(packageCostBtc);
  const safeBtcUsd = Number.isFinite(btcUsd) && btcUsd > 0 ? btcUsd : 100000;
  const targets = [0.1, 0.25, 0.5, 0.75];

  if (!Number.isFinite(denom) || denom <= 1) {
    return targets.map((t) => ({
      targetPct: Math.round(t * 100),
      packagesNeeded: 1,
      totalCostBtc: Number.isFinite(costBtc) ? costBtc : null,
      totalCostUsd: Number.isFinite(costBtc) ? costBtc * safeBtcUsd : null,
    }));
  }

  const p = 1 / denom;
  return targets.map((target) => {
    const packagesNeeded = Math.max(1, Math.ceil(Math.log(1 - target) / Math.log(1 - p)));
    const totalCostBtc = Number.isFinite(costBtc) && costBtc > 0 ? packagesNeeded * costBtc : null;
    return {
      targetPct: Math.round(target * 100),
      packagesNeeded,
      totalCostBtc,
      totalCostUsd: totalCostBtc !== null ? totalCostBtc * safeBtcUsd : null,
    };
  });
}

export function validatePublicWalletAddress(coin, address) {
  const clean = String(address || "").trim();
  if (!clean) return { valid: false, error: "Enter a public mining wallet address (read-only, never a private key)." };
  if (clean.length < 16 || clean.length > 120) {
    return { valid: false, error: "Public wallet addresses are typically 26–95 characters long." };
  }
  if (!/^[a-zA-Z0-9:_-]+$/.test(clean)) {
    return { valid: false, error: "Address contains unsupported characters." };
  }
  const supported = ["zec", "kas", "etc", "rvn", "erg", "flux", "ckb"];
  const normalizedCoin = String(coin || "zec").toLowerCase();
  if (!supported.includes(normalizedCoin)) {
    return { valid: false, error: "Select a supported 2Miners coin." };
  }
  return { valid: true, coin: normalizedCoin, address: clean };
}
