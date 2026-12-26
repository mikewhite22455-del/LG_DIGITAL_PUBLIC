import {
  MINES_COUNTS,
  MINES_GRID_SIZE,
  MINES_STAKES,
  PICKEM_MARKETS,
  PICKEM_STAKES,
  PLINKO_BINS,
  PLINKO_ROWS,
  PLINKO_STAKES,
  SLOT_PAYLINES,
  SLOT_STAKES,
  SLOT_SYMBOLS,
  SOLO_COIN_PRESETS,
  WHEEL_SEGMENTS,
  WHEEL_STAKES,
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
  createInitialAccount,
  getMinerRank,
  getMissionStatuses,
  getPlinkoProbabilities,
  getSlotSymbolFrequencies,
  getWheelProbabilities,
  parseEasyMiningOffer,
  recordSoloTrackerCheck,
  revealMinesTile,
  rollSlotGrid,
  sanitizeAccount,
  simulateSoloBlockHunt,
  startMinesRound,
  validatePublicWalletAddress,
} from "./hashcade-engine.mjs";
import { browserPublicGet, readMiningFeed, readMiningFx } from "./mining-feed-client.mjs";
import { withMiningSnapshots } from "./mining-snapshot-client.mjs";
import { scanVirtualPackages } from "./virtual-package-scanner.mjs";
import { fetchTwoMinersWallet } from "./mining-hub-live.mjs";
import { initHashcadeLiveMonitor } from "./hashcade-live-monitor.js";

const STORAGE_KEY = "hashcade_state_v1";
const SYMBOL_MAP = Object.fromEntries(SLOT_SYMBOLS.map((s) => [s.id, s]));
let liveMonitor = null;

/* ── Bespoke SVG Icons for Each Mining Slot Symbol ── */
const SYMBOL_SVGS = {
  WILD: `<svg viewBox="0 0 48 48" width="42" height="42" aria-hidden="true">
    <polygon points="24,3 30,16 44,18 33,28 36,43 24,35 12,43 15,28 4,18 18,16" fill="#42D9D5" stroke="#FFDA7B" stroke-width="2.2"/>
    <text x="24" y="28" text-anchor="middle" fill="#020A0D" font-family="Orbitron,sans-serif" font-weight="900" font-size="11">2×</text>
  </svg>`,
  BLOCK: `<svg viewBox="0 0 48 48" width="42" height="42" aria-hidden="true">
    <polygon points="24,5 42,15 42,33 24,43 6,33 6,15" fill="#EDC56A" stroke="#FFDA7B" stroke-width="2"/>
    <polygon points="24,5 42,15 24,25 6,15" fill="#FFDA7B" opacity="0.88"/>
    <line x1="24" y1="25" x2="24" y2="43" stroke="#78350F" stroke-width="2"/>
  </svg>`,
  ASIC: `<svg viewBox="0 0 48 48" width="42" height="42" aria-hidden="true">
    <rect x="6" y="10" width="36" height="28" rx="6" fill="#020B10" stroke="#42D9D5" stroke-width="2.2"/>
    <circle cx="17" cy="24" r="7" fill="none" stroke="#45F4EE" stroke-width="2"/>
    <circle cx="31" cy="24" r="7" fill="none" stroke="#45F4EE" stroke-width="2"/>
    <circle cx="17" cy="24" r="2.2" fill="#FFDA7B"/>
    <circle cx="31" cy="24" r="2.2" fill="#FFDA7B"/>
  </svg>`,
  BOLT: `<svg viewBox="0 0 48 48" width="42" height="42" aria-hidden="true">
    <circle cx="24" cy="24" r="19" fill="#071E26" stroke="#FFDA7B" stroke-width="2.2"/>
    <polygon points="26,8 14,26 23,26 21,40 34,21 25,21" fill="#FFDA7B"/>
  </svg>`,
  SHA: `<svg viewBox="0 0 48 48" width="42" height="42" aria-hidden="true">
    <rect x="9" y="9" width="30" height="30" rx="7" fill="#071E26" stroke="#22C55E" stroke-width="2.2"/>
    <path d="M16 18h16M16 24h16M16 30h10" stroke="#86EFAC" stroke-width="2.4" stroke-linecap="round"/>
    <circle cx="31" cy="30" r="2.5" fill="#45F4EE"/>
  </svg>`,
  PICK: `<svg viewBox="0 0 48 48" width="42" height="42" aria-hidden="true">
    <path d="M12 16 C20 8, 32 8, 39 16" fill="none" stroke="#42D9D5" stroke-width="4" stroke-linecap="round"/>
    <line x1="26" y1="13" x2="12" y2="39" stroke="#FFDA7B" stroke-width="3.6" stroke-linecap="round"/>
  </svg>`,
  FAN: `<svg viewBox="0 0 48 48" width="42" height="42" aria-hidden="true">
    <circle cx="24" cy="24" r="18" fill="#071E26" stroke="#8EAFBA" stroke-width="2"/>
    <path d="M24 24 C20 12, 28 8, 30 16 Z M24 24 C36 20, 40 28, 32 30 Z M24 24 C28 36, 20 40, 18 32 Z M24 24 C12 28, 8 20, 16 18 Z" fill="#C7D5D3"/>
    <circle cx="24" cy="24" r="4" fill="#42D9D5"/>
  </svg>`,
};

/* ── Synthesized Web Audio Cabinet Sound Engine ── */
class ArcadeAudio {
  constructor() {
    this.ctx = null;
  }

  ensureCtx() {
    if (!this.ctx && typeof window !== "undefined") {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (AudioCtx) this.ctx = new AudioCtx();
    }
    if (this.ctx && this.ctx.state === "suspended") {
      this.ctx.resume().catch(() => {});
    }
    return this.ctx;
  }

  tone(freq, duration, type = "triangle", volume = 0.08, delay = 0) {
    if (!account.soundEnabled) return;
    const ctx = this.ensureCtx();
    if (!ctx) return;
    const now = ctx.currentTime + delay;
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freq, now);
    gain.gain.setValueAtTime(0.0001, now);
    gain.gain.exponentialRampToValueAtTime(volume, now + 0.01);
    gain.gain.exponentialRampToValueAtTime(0.0001, now + duration);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start(now);
    osc.stop(now + duration + 0.02);
  }

  reelStop(colIndex) {
    this.tone(175 + colIndex * 45, 0.09, "square", 0.06);
  }

  wheelTick() {
    this.tone(540, 0.032, "triangle", 0.055);
  }

  pegBounce(row) {
    this.tone(360 + row * 48, 0.045, "sine", 0.055);
  }

  safeTile(step) {
    this.tone(420 + step * 55, 0.11, "triangle", 0.075);
  }

  win(isJackpot = false) {
    const notes = isJackpot
      ? [523.25, 659.25, 783.99, 1046.5, 1318.5]
      : [440, 554.37, 659.25, 880];
    notes.forEach((f, idx) => this.tone(f, isJackpot ? 0.22 : 0.14, "triangle", 0.085, idx * 0.075));
  }

  miss() {
    this.tone(190, 0.12, "sawtooth", 0.045, 0);
    this.tone(145, 0.16, "sawtooth", 0.04, 0.09);
  }

  refill() {
    [392, 523.25, 659.25, 783.99].forEach((f, i) => this.tone(f, 0.13, "sine", 0.075, i * 0.06));
  }
}

const sfx = new ArcadeAudio();

/* ── Application State ── */
function loadAccount() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    return raw ? sanitizeAccount(JSON.parse(raw)) : createInitialAccount();
  } catch {
    return createInitialAccount();
  }
}

function saveAccount() {
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(account));
  } catch {
    // Ignore private-mode storage restrictions
  }
}

let account = loadAccount();
let slotStake = 25;
let wheelStake = 50;
let plinkoStake = 25;
let plinkoRisk = "balanced";
let minesStake = 50;
let minesCount = 5;
let activeMinesRound = null;
let pickemStake = 50;
let pickemPicks = {};
let lastPickemOutcome = null;
let isBusy = false;
let autoSpinRemaining = 0;
let currentGrid = rollSlotGrid();
let wheelRotationDeg = 0;
let lastPlinkoHitBin = -1;

// Solo Tracker & Calculator state
const trackerState = {
  currency: "CAD",
  btcUsd: 100000,
  usdToCad: 1.38,
  fxLoaded: false,
  packages: [],
  selectedIndex: 0,
  loading: false,
  loadedOnce: false,
  activePreset: "btc",
};

const partnerState = {
  registerUrl: "https://www.nicehash.com/my/register",
  easyMiningUrl: "https://www.nicehash.com/easymining",
  referralCode: "",
  referralActive: false,
  ndaxUrl: "https://ndax.io/",
  viabtcUrl: "https://www.viabtc.com/signup?refer=2383321",
  krakenUrl: "https://www.kraken.com/",
};

const el = (id) => document.getElementById(id);
const fmtNum = (n) => Math.round(Number(n) || 0).toLocaleString("en-US");
let toastTimer = null;
let lastKnownRankId = getMinerRank(account).current.id;
let shareEmblemImg = null;

if (typeof Image !== "undefined") {
  shareEmblemImg = new Image();
  shareEmblemImg.crossOrigin = "anonymous";
  shareEmblemImg.src = "/assets/android/lg_digital_emblem.png";
}

function showToast(message) {
  const node = el("hc-toast");
  if (!node || !message) return;
  node.textContent = message;
  node.hidden = false;
  if (toastTimer) window.clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => {
    node.hidden = true;
  }, 3400);
}

function triggerConfettiBurst(count = 46) {
  const canvas = el("hc-confetti-canvas");
  if (!canvas || typeof window === "undefined") return;
  if (window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) return;
  const ctx = canvas.getContext("2d");
  if (!ctx) return;

  canvas.width = window.innerWidth;
  canvas.height = window.innerHeight;
  const colors = ["#FFDA7B", "#EDC56A", "#45F4EE", "#42D9D5", "#22C55E", "#F2FAFC"];
  const particles = Array.from({ length: count }, () => {
    const angle = Math.random() * Math.PI * 2;
    const speed = 4 + Math.random() * 9;
    return {
      x: canvas.width * (0.25 + Math.random() * 0.5),
      y: canvas.height * 0.34,
      vx: Math.cos(angle) * speed,
      vy: Math.sin(angle) * speed - 5.5,
      size: 5 + Math.random() * 6,
      rot: Math.random() * Math.PI * 2,
      vrot: (Math.random() - 0.5) * 0.25,
      color: colors[Math.floor(Math.random() * colors.length)],
      life: 1,
    };
  });

  function frame() {
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    let alive = false;
    for (const p of particles) {
      p.x += p.vx;
      p.y += p.vy;
      p.vy += 0.28;
      p.rot += p.vrot;
      p.life -= 0.018;
      if (p.life > 0) {
        alive = true;
        ctx.save();
        ctx.globalAlpha = Math.max(0, p.life);
        ctx.translate(p.x, p.y);
        ctx.rotate(p.rot);
        ctx.fillStyle = p.color;
        ctx.fillRect(-p.size / 2, -p.size / 3, p.size, p.size * 0.65);
        ctx.restore();
      }
    }
    if (alive) {
      window.requestAnimationFrame(frame);
    } else {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
    }
  }
  window.requestAnimationFrame(frame);
}

function updateLiveRibbon() {
  const btcCad = Math.round(trackerState.btcUsd * trackerState.usdToCad);
  const cadNode = el("hc-ribbon-btc-cad");
  const usdNode = el("hc-ribbon-btc-usd");
  const mNode = el("hc-ribbon-missions");
  if (cadNode) cadNode.innerHTML = `BTC/CAD: <strong>$${btcCad.toLocaleString("en-US")}</strong>`;
  if (usdNode) usdNode.innerHTML = `BTC/USD: <strong>$${Math.round(trackerState.btcUsd).toLocaleString("en-US")}</strong>`;
  if (mNode) {
    const statuses = getMissionStatuses(account);
    const done = statuses.filter((m) => m.completed).length;
    const ready = statuses.filter((m) => m.claimable).length;
    mNode.innerHTML = ready > 0
      ? `Missions: <strong>${ready} Ready to Claim!</strong>`
      : `Missions: <strong>${done}/${statuses.length}</strong>`;
  }
}

const fmtFiat = (usdAmount) => {
  if (!Number.isFinite(usdAmount)) return "—";
  const mult = trackerState.currency === "CAD" ? trackerState.usdToCad : 1;
  const val = usdAmount * mult;
  const formatted = val >= 1000
    ? val.toLocaleString("en-US", { maximumFractionDigits: 0 })
    : val.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  return `$${formatted} ${trackerState.currency}`;
};

/* ── Render Header, Rank Strip, Wallet & Stats ── */
function renderAccountChrome(pulseWallet = false) {
  el("hc-credits-value").textContent = `${fmtNum(account.credits)} HC`;
  const walletChip = el("hc-wallet-chip");
  if (pulseWallet) {
    walletChip.classList.remove("pulse");
    void walletChip.offsetWidth;
    walletChip.classList.add("pulse");
  }

  const refillAvailable = canClaimRefill(account);
  ["hc-header-refill", "hc-slot-refill-banner", "hc-wheel-refill-banner", "hc-plinko-refill-banner", "hc-mines-refill-banner", "hc-pickem-refill-banner"].forEach((id) => {
    const node = el(id);
    if (node) node.hidden = !refillAvailable;
  });

  // Miner Rank Strip + Rank-Up Celebration
  const rank = getMinerRank(account);
  if (rank.current.id !== lastKnownRankId) {
    lastKnownRankId = rank.current.id;
    showToast(`${rank.current.badge} RANK UP! Welcome to ${rank.current.title}!`);
    triggerConfettiBurst(60);
  }
  el("hc-rank-emblem").textContent = rank.current.badge;
  el("hc-rank-title").textContent = rank.current.title;
  el("hc-rank-xp").textContent = rank.next
    ? `${fmtNum(rank.xp)} / ${fmtNum(rank.next.minXp)} XP → ${rank.next.title}`
    : `${fmtNum(rank.xp)} XP · MAX RANK`;
  el("hc-rank-fill").style.width = `${rank.progressPct}%`;
  updateLiveRibbon();

  // Daily Check-In Button
  const checkInBtn = el("hc-checkin-btn");
  const canCheckIn = canClaimDailyCheckIn(account);
  checkInBtn.disabled = !canCheckIn;
  checkInBtn.textContent = canCheckIn
    ? `🎁 Daily Check-In (+${500 + Math.min(500, (account.checkInStreak || 0) * 100)} HC)`
    : `✓ Checked In (Day ${account.checkInStreak || 1})`;

  // Mission badge count
  const claimableCount = getMissionStatuses(account).filter((m) => m.claimable).length;
  el("hc-missions-btn").textContent = claimableCount > 0
    ? `🏆 Missions (${claimableCount} Ready!)`
    : "🏆 Missions & Ranks";

  el("hc-stat-spins").textContent = fmtNum(account.totalSpins);
  el("hc-stat-biggest").textContent = `${fmtNum(account.biggestWin)} HC`;
  el("hc-stat-won").textContent = `${fmtNum(account.totalWon)} HC`;
  el("hc-stat-streak").textContent = String(account.bestStreak);

  const streakBonusLabel = account.currentStreak >= 5
    ? "+25% active"
    : account.currentStreak >= 3
      ? "+10% active"
      : "3+ = +10% HC";
  el("hc-streak-pill").textContent = `🔥 Streak: ${account.currentStreak} (${streakBonusLabel})`;

  const soundBtn = el("hc-sound-btn");
  soundBtn.classList.toggle("active", account.soundEnabled);
  soundBtn.setAttribute("aria-pressed", String(account.soundEnabled));
  soundBtn.textContent = account.soundEnabled ? "🔊 Sound" : "🔇 Muted";

  const turboBtn = el("hc-turbo-btn");
  turboBtn.classList.toggle("active", account.turboMode);
  turboBtn.setAttribute("aria-pressed", String(account.turboMode));
  turboBtn.textContent = account.turboMode ? "⚡ Turbo: ON" : "⚡ Turbo: OFF";

  el("hc-currency-btn").textContent = `${trackerState.currency} $`;

  renderHistory();
  updateActionButtons();
  if (!el("hc-missions-backdrop").hidden) renderMissionsAndLeaderboard();
}

function updateActionButtons() {
  const slotBtn = el("hc-slot-spin-btn");
  slotBtn.disabled = isBusy || !canAffordStake(account, slotStake, SLOT_STAKES);
  slotBtn.textContent = isBusy ? "HASHING REELS…" : `SPIN REELS · ${slotStake} HC`;

  const wheelBtn = el("hc-wheel-spin-btn");
  wheelBtn.disabled = isBusy || !canAffordStake(account, wheelStake, WHEEL_STAKES);
  wheelBtn.textContent = isBusy ? "WHEEL SPINNING…" : `SPIN WHEEL · ${wheelStake} HC`;
  el("hc-wheel-hub-btn").disabled = wheelBtn.disabled;

  const plinkoBtn = el("hc-plinko-drop-btn");
  plinkoBtn.disabled = isBusy || !canAffordStake(account, plinkoStake, PLINKO_STAKES);
  plinkoBtn.textContent = isBusy ? "BALL DROPPING…" : `DROP HASH BALL · ${plinkoStake} HC`;

  const autoBtn = el("hc-autospin-btn");
  autoBtn.classList.toggle("active", autoSpinRemaining > 0);
  autoBtn.setAttribute("aria-pressed", String(autoSpinRemaining > 0));
  autoBtn.textContent = autoSpinRemaining > 0 ? `⏹ Stop Auto (${autoSpinRemaining})` : "🔁 Auto 5×";

  renderMinesControls();
  renderPickemControls();
}

function renderHistory() {
  const list = el("hc-history-list");
  list.replaceChildren();
  if (!account.history.length) {
    const empty = document.createElement("li");
    empty.className = "hc-history-row";
    empty.style.color = "var(--ink-muted)";
    empty.textContent = "No plays yet — try ASIC Reels, Block Wheel, Plinko Drop, or Block Mines.";
    list.appendChild(empty);
    return;
  }

  for (const item of account.history) {
    const li = document.createElement("li");
    li.className = "hc-history-row";

    const left = document.createElement("div");
    const tag = document.createElement("span");
    tag.className = "hc-history-tag";
    tag.textContent = item.game;
    const label = document.createElement("span");
    label.textContent = item.label;
    left.append(tag, label);

    const right = document.createElement("span");
    const delta = Number(item.netDelta) || 0;
    right.className = delta > 0 ? "hc-delta-pos" : delta < 0 ? "hc-delta-neg" : "hc-delta-flat";
    right.textContent = `${delta > 0 ? "+" : ""}${fmtNum(delta)} HC`;

    li.append(left, right);
    list.appendChild(li);
  }
}

/* ── Tabs ── */
function setActiveTab(tabName) {
  const valid = ["slots", "wheel", "plinko", "mines", "pickem", "tracker", "livepool"].includes(tabName) ? tabName : "slots";
  account.activeTab = valid;
  if (valid === "tracker" || valid === "livepool") {
    account = recordSoloTrackerCheck(account);
  }
  saveAccount();

  document.querySelectorAll("[data-hc-tab]").forEach((btn) => {
    const active = btn.dataset.hcTab === valid;
    btn.classList.toggle("active", active);
    btn.setAttribute("aria-selected", String(active));
  });

  ["slots", "wheel", "plinko", "mines", "pickem", "tracker", "livepool"].forEach((name) => {
    const panel = el(`hc-panel-${name}`);
    if (panel) panel.hidden = valid !== name;
  });

  if (valid === "wheel") {
    drawWheel(wheelRotationDeg);
  } else if (valid === "plinko") {
    drawPlinkoBoard();
  } else if (valid === "mines") {
    renderMinesGrid();
  } else if (valid === "pickem") {
    renderPickemBoard();
    if (!trackerState.fxLoaded && !trackerState.loading) loadSoloTrackerData();
  } else if (valid === "tracker" || valid === "livepool") {
    if (!trackerState.loadedOnce) loadSoloTrackerData();
    if (valid === "livepool") liveMonitor?.onTabActivated();
    renderSoloCalculator();
    renderAccountChrome(false);
  }
}

/* ── Game 1: Slots Rendering & Animation ── */
function renderSlotGrid(grid, winningLines = []) {
  const hitCoords = new Set();
  for (const line of winningLines) {
    line.rows.forEach((rowIdx, colIdx) => {
      if (colIdx < line.count) hitCoords.add(`${colIdx}-${rowIdx}`);
    });
  }

  for (let col = 0; col < 3; col += 1) {
    const colEl = document.querySelector(`[data-reel-col="${col}"]`);
    if (!colEl) continue;
    colEl.replaceChildren();
    for (let row = 0; row < 3; row += 1) {
      const symId = grid[col][row];
      const sym = SYMBOL_MAP[symId] || SLOT_SYMBOLS[SLOT_SYMBOLS.length - 1];
      const cell = document.createElement("div");
      cell.className = `hc-cell${hitCoords.has(`${col}-${row}`) ? " hit" : ""}`;

      const iconWrap = document.createElement("div");
      iconWrap.className = "hc-cell-icon";
      iconWrap.innerHTML = SYMBOL_SVGS[sym.id] || SYMBOL_SVGS.FAN;

      const lbl = document.createElement("span");
      lbl.className = "hc-cell-label";
      lbl.style.color = sym.color;
      lbl.textContent = sym.short;

      cell.append(iconWrap, lbl);
      colEl.appendChild(cell);
    }
  }
}

function renderPaylineOverlay(winningLines = []) {
  const svg = el("hc-payline-svg");
  svg.replaceChildren();
  if (!winningLines.length) return;

  const colX = [100, 300, 500];
  const rowY = [60, 180, 300];
  const ns = "http://www.w3.org/2000/svg";

  for (const line of winningLines) {
    const d = line.rows
      .map((r, c) => `${c === 0 ? "M" : "L"} ${colX[c]} ${rowY[r]}`)
      .join(" ");
    const path = document.createElementNS(ns, "path");
    path.setAttribute("d", d);
    path.setAttribute("stroke", line.color);
    path.setAttribute("class", "hc-payline-path");
    svg.appendChild(path);
  }
}

function setSlotMarquee(message, tone = "") {
  const m = el("hc-slot-marquee");
  m.textContent = message;
  m.className = `hc-marquee-msg${tone ? ` ${tone}` : ""}`;
}

async function handleSlotSpin() {
  if (isBusy) return;
  if (!canAffordStake(account, slotStake, SLOT_STAKES)) {
    autoSpinRemaining = 0;
    setSlotMarquee("Not enough Virtual HC for this stake — claim your free +1,000 HC refill or lower stake.", "danger");
    renderAccountChrome();
    return;
  }

  const result = applySlotSpin(account, slotStake);
  if (!result.ok) {
    autoSpinRemaining = 0;
    setSlotMarquee(result.reason, "danger");
    renderAccountChrome();
    return;
  }

  isBusy = true;
  const cabinet = el("hc-slot-cabinet");
  cabinet.classList.remove("win-flash", "jackpot-flash");
  renderPaylineOverlay([]);

  el("hc-credits-value").textContent = `${fmtNum(account.credits - slotStake)} HC`;
  setSlotMarquee(`Hashing ${slotStake} virtual HC across 5 paylines…`);
  updateActionButtons();

  const cols = [0, 1, 2].map((i) => document.querySelector(`[data-reel-col="${i}"]`));
  cols.forEach((c) => {
    c.classList.remove("landed");
    c.classList.add("spinning");
  });

  const baseMs = account.turboMode ? 170 : 420;
  const stepMs = account.turboMode ? 110 : 250;

  const spinInterval = window.setInterval(() => {
    const preview = rollSlotGrid();
    for (let col = 0; col < 3; col += 1) {
      if (cols[col].classList.contains("spinning")) {
        currentGrid[col] = preview[col];
      }
    }
    renderSlotGrid(currentGrid, []);
  }, 85);

  const wait = (ms) => new Promise((resolve) => window.setTimeout(resolve, ms));

  for (let col = 0; col < 3; col += 1) {
    await wait(col === 0 ? baseMs : stepMs);
    cols[col].classList.remove("spinning");
    cols[col].classList.add("landed");
    currentGrid[col] = result.outcome.grid[col];
    renderSlotGrid(currentGrid, []);
    sfx.reelStop(col);
  }

  window.clearInterval(spinInterval);

  account = result.nextAccount;
  saveAccount();

  const { outcome } = result;
  renderSlotGrid(outcome.grid, outcome.winningLines);
  renderPaylineOverlay(outcome.winningLines);

  if (outcome.isWin) {
    cabinet.classList.add(outcome.isJackpot ? "jackpot-flash" : "win-flash");
    sfx.win(outcome.isJackpot);
    const bonusNote = outcome.streakBonus > 0 ? ` (+${fmtNum(outcome.streakBonus)} HC streak bonus!)` : "";
    const prefix = outcome.isJackpot ? "🏆 BLOCK JACKPOT!" : outcome.isBigWin ? "⚡ BIG HASH HIT!" : "✅ PAYLINE WIN!";
    setSlotMarquee(
      `${prefix} +${fmtNum(outcome.totalPayout)} HC across ${outcome.winningLines.length} line${outcome.winningLines.length > 1 ? "s" : ""}${bonusNote}`,
      "win",
    );
    if (outcome.isJackpot || outcome.isBigWin) {
      showToast(`${prefix} +${fmtNum(outcome.totalPayout)} Virtual HC!`);
      triggerConfettiBurst(outcome.isJackpot ? 64 : 36);
    }
  } else {
    sfx.miss();
    setSlotMarquee(`No matching payline (-${slotStake} virtual HC). Try another spin!`, "miss");
  }

  isBusy = false;
  renderAccountChrome(outcome.isWin);

  if (autoSpinRemaining > 0) {
    autoSpinRemaining -= 1;
    updateActionButtons();
    if (autoSpinRemaining > 0 && canAffordStake(account, slotStake, SLOT_STAKES)) {
      window.setTimeout(() => {
        if (autoSpinRemaining > 0 && account.activeTab === "slots") {
          handleSlotSpin();
        }
      }, account.turboMode ? 350 : 780);
    } else {
      autoSpinRemaining = 0;
      updateActionButtons();
    }
  }
}

/* ── Game 2: Block Hunt Wheel ── */
function drawWheel(rotationDeg = 0) {
  const canvas = el("hc-wheel-canvas");
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  if (!ctx) return;

  const size = canvas.width;
  const cx = size / 2;
  const cy = size / 2;
  const radius = size / 2 - 14;
  const count = WHEEL_SEGMENTS.length;
  const sliceRad = (Math.PI * 2) / count;
  const baseAngle = ((rotationDeg - 90) * Math.PI) / 180;

  ctx.clearRect(0, 0, size, size);

  WHEEL_SEGMENTS.forEach((seg, idx) => {
    const start = baseAngle + idx * sliceRad;
    const end = start + sliceRad;

    ctx.beginPath();
    ctx.moveTo(cx, cy);
    ctx.arc(cx, cy, radius, start, end);
    ctx.closePath();
    ctx.fillStyle = seg.color;
    ctx.fill();
    ctx.lineWidth = 2;
    ctx.strokeStyle = "#020A0D";
    ctx.stroke();

    ctx.save();
    ctx.translate(cx, cy);
    ctx.rotate(start + sliceRad / 2);
    ctx.textAlign = "right";
    ctx.fillStyle = seg.tone === "miss" ? "#C7D5D3" : "#020A0D";
    ctx.font = "900 22px Orbitron, sans-serif";
    ctx.fillText(seg.short, radius - 22, 8);
    ctx.restore();

    const pegX = cx + Math.cos(start) * (radius - 4);
    const pegY = cy + Math.sin(start) * (radius - 4);
    ctx.beginPath();
    ctx.arc(pegX, pegY, 4.2, 0, Math.PI * 2);
    ctx.fillStyle = "#FFDA7B";
    ctx.fill();
  });

  ctx.beginPath();
  ctx.arc(cx, cy, 46, 0, Math.PI * 2);
  ctx.fillStyle = "#020A0D";
  ctx.fill();
  ctx.lineWidth = 3;
  ctx.strokeStyle = "#42D9D5";
  ctx.stroke();
}

function handleWheelSpin() {
  if (isBusy) return;
  if (!canAffordStake(account, wheelStake, WHEEL_STAKES)) {
    el("hc-wheel-marquee").textContent = "Not enough Virtual HC for this tier — claim a free refill or choose a lower tier.";
    el("hc-wheel-marquee").className = "hc-marquee-msg danger";
    renderAccountChrome();
    return;
  }

  const result = applyWheelSpin(account, wheelStake);
  if (!result.ok) return;

  isBusy = true;
  const cabinet = el("hc-wheel-cabinet");
  cabinet.classList.remove("win-flash", "jackpot-flash");
  el("hc-credits-value").textContent = `${fmtNum(account.credits - wheelStake)} HC`;
  el("hc-wheel-marquee").textContent = `Spinning Block Hunt Wheel (${wheelStake} virtual HC)…`;
  el("hc-wheel-marquee").className = "hc-marquee-msg";
  el("hc-wheel-last-pill").textContent = "⏳ Hashing…";
  updateActionButtons();

  const startRot = wheelRotationDeg;
  const currentMod = ((startRot % 360) + 360) % 360;
  const targetMod = result.outcome.landingAngleDeg;
  const deltaToTarget = (targetMod - currentMod + 360) % 360;
  const extraTurns = (account.turboMode ? 3 : 5) * 360;
  const totalDelta = extraTurns + deltaToTarget;
  const durationMs = account.turboMode ? 1600 : 3800;
  const startTime = performance.now();
  const sliceDeg = 360 / WHEEL_SEGMENTS.length;
  let lastPegBucket = Math.floor(startRot / sliceDeg);
  const pointer = el("hc-wheel-pointer");

  function animate(now) {
    const t = Math.min(1, (now - startTime) / durationMs);
    const eased = 1 - Math.pow(1 - t, 4);
    wheelRotationDeg = startRot + totalDelta * eased;
    drawWheel(wheelRotationDeg);

    const pegBucket = Math.floor(wheelRotationDeg / sliceDeg);
    if (pegBucket !== lastPegBucket) {
      lastPegBucket = pegBucket;
      sfx.wheelTick();
      pointer.classList.add("tick");
      window.setTimeout(() => pointer.classList.remove("tick"), 65);
    }

    if (t < 1) {
      window.requestAnimationFrame(animate);
      return;
    }

    account = result.nextAccount;
    saveAccount();
    const { outcome } = result;
    const marquee = el("hc-wheel-marquee");
    el("hc-wheel-last-pill").textContent = `🎯 ${outcome.segment.short}`;

    if (outcome.isWin) {
      cabinet.classList.add(outcome.isJackpot ? "jackpot-flash" : "win-flash");
      sfx.win(outcome.isJackpot);
      marquee.textContent = `${outcome.isJackpot ? "🏆" : "✅"} Landed ${outcome.segment.label} — Won +${fmtNum(outcome.payout)} HC!`;
      marquee.className = "hc-marquee-msg win";
      if (outcome.isJackpot) {
        showToast(`🏆 WHEEL JACKPOT! ${outcome.segment.label} → +${fmtNum(outcome.payout)} HC!`);
        triggerConfettiBurst(64);
      }
    } else if (outcome.isPush) {
      sfx.reelStop(1);
      marquee.textContent = `🔄 Landed ${outcome.segment.label} — ${fmtNum(outcome.stake)} HC refunded for another spin.`;
      marquee.className = "hc-marquee-msg";
    } else {
      sfx.miss();
      marquee.textContent = `⚠ Landed ${outcome.segment.label} (-${fmtNum(outcome.stake)} virtual HC). Spin again!`;
      marquee.className = "hc-marquee-msg miss";
    }

    isBusy = false;
    renderAccountChrome(outcome.isWin);
  }

  window.requestAnimationFrame(animate);
}

/* ── Game 3: Plinko Hash Drop ── */
function renderPlinkoBinsAndOdds() {
  const binsEl = el("hc-plinko-bins");
  const bins = PLINKO_BINS[plinkoRisk] || PLINKO_BINS.balanced;
  binsEl.replaceChildren();
  bins.forEach((mult, idx) => {
    const div = document.createElement("div");
    const tier = mult >= 6 ? "edge" : mult >= 1 ? "mid" : "low";
    div.className = `hc-plinko-bin ${tier}${idx === lastPlinkoHitBin ? " hit" : ""}`;
    div.textContent = `${mult}×`;
    binsEl.appendChild(div);
  });

  const tbody = el("hc-plinko-odds-body");
  tbody.replaceChildren();
  for (const row of getPlinkoProbabilities(plinkoRisk)) {
    const tr = document.createElement("tr");
    const td1 = document.createElement("td");
    td1.textContent = `Bin #${row.binIndex + 1}`;
    const td2 = document.createElement("td");
    td2.style.fontFamily = "var(--font-mono)";
    td2.style.color = row.multiplier >= 6 ? "var(--primary-bright)" : row.multiplier >= 1 ? "var(--ink)" : "#FDA4AF";
    td2.textContent = `${row.multiplier}×`;
    const td3 = document.createElement("td");
    td3.style.fontFamily = "var(--font-mono)";
    td3.textContent = `${row.probabilityPct.toFixed(2)}%`;
    tr.append(td1, td2, td3);
    tbody.appendChild(tr);
  }
}

function getPlinkoPegCoord(row, col, width, height) {
  const topY = 34;
  const bottomY = height - 28;
  const rowStep = (bottomY - topY) / PLINKO_ROWS;
  const spacingX = width / (PLINKO_ROWS + 2.4);
  const pegsInRow = row + 1;
  const rowWidth = (pegsInRow - 1) * spacingX;
  const x = width / 2 - rowWidth / 2 + col * spacingX;
  const y = topY + row * rowStep;
  return { x, y };
}

function drawPlinkoBoard(ballPos = null, trail = []) {
  const canvas = el("hc-plinko-canvas");
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  if (!ctx) return;

  const { width, height } = canvas;
  ctx.clearRect(0, 0, width, height);

  // Pegs
  for (let r = 0; r < PLINKO_ROWS; r += 1) {
    for (let c = 0; c <= r; c += 1) {
      const { x, y } = getPlinkoPegCoord(r, c, width, height);
      ctx.beginPath();
      ctx.arc(x, y, 5, 0, Math.PI * 2);
      ctx.fillStyle = "#42D9D5";
      ctx.fill();
      ctx.lineWidth = 1.5;
      ctx.strokeStyle = "rgba(255, 218, 123, 0.55)";
      ctx.stroke();
    }
  }

  // Glowing trail
  if (trail.length > 1) {
    ctx.beginPath();
    trail.forEach((pt, idx) => {
      if (idx === 0) ctx.moveTo(pt.x, pt.y);
      else ctx.lineTo(pt.x, pt.y);
    });
    ctx.strokeStyle = "rgba(69, 244, 238, 0.5)";
    ctx.lineWidth = 4;
    ctx.lineCap = "round";
    ctx.stroke();
  }

  // Ball
  if (ballPos) {
    ctx.beginPath();
    ctx.arc(ballPos.x, ballPos.y, 10, 0, Math.PI * 2);
    ctx.fillStyle = "#FFDA7B";
    ctx.shadowColor = "#EDC56A";
    ctx.shadowBlur = 16;
    ctx.fill();
    ctx.shadowBlur = 0;
    ctx.lineWidth = 2;
    ctx.strokeStyle = "#FFFFFF";
    ctx.stroke();
  }
}

function handlePlinkoDrop() {
  if (isBusy) return;
  if (!canAffordStake(account, plinkoStake, PLINKO_STAKES)) {
    el("hc-plinko-marquee").textContent = "Not enough Virtual HC — claim a free refill or choose a smaller ball stake.";
    el("hc-plinko-marquee").className = "hc-marquee-msg danger";
    renderAccountChrome();
    return;
  }

  const res = applyPlinkoDrop(account, plinkoStake, plinkoRisk);
  if (!res.ok) return;

  isBusy = true;
  lastPlinkoHitBin = -1;
  renderPlinkoBinsAndOdds();
  const cabinet = el("hc-plinko-cabinet");
  cabinet.classList.remove("win-flash", "jackpot-flash");
  el("hc-credits-value").textContent = `${fmtNum(account.credits - plinkoStake)} HC`;
  el("hc-plinko-marquee").textContent = `Dropping ${plinkoStake} HC hash ball through 8 difficulty rows…`;
  el("hc-plinko-marquee").className = "hc-marquee-msg";
  el("hc-plinko-last-pill").textContent = "⚡ Dropping…";
  updateActionButtons();

  const canvas = el("hc-plinko-canvas");
  const { width, height } = canvas;
  const waypoints = [{ x: width / 2, y: 14 }];
  let col = 0;
  for (let r = 0; r < PLINKO_ROWS; r += 1) {
    const peg = getPlinkoPegCoord(r, col, width, height);
    waypoints.push({ x: peg.x, y: peg.y - 8 });
    col += res.outcome.steps[r];
  }
  const finalBin = getPlinkoPegCoord(PLINKO_ROWS, res.outcome.binIndex, width, height);
  waypoints.push({ x: finalBin.x, y: height - 10 });

  const segDuration = account.turboMode ? 85 : 155;
  const totalDuration = segDuration * (waypoints.length - 1);
  const startTime = performance.now();
  let lastSeg = -1;
  const trail = [];

  function stepFrame(now) {
    const elapsed = now - startTime;
    const progress = Math.min(1, elapsed / totalDuration);
    const exactSeg = progress * (waypoints.length - 1);
    const segIdx = Math.min(waypoints.length - 2, Math.floor(exactSeg));
    const localT = exactSeg - segIdx;

    if (segIdx !== lastSeg) {
      lastSeg = segIdx;
      sfx.pegBounce(segIdx);
    }

    const from = waypoints[segIdx];
    const to = waypoints[segIdx + 1];
    const arcLift = Math.sin(localT * Math.PI) * 9;
    const x = from.x + (to.x - from.x) * localT;
    const y = from.y + (to.y - from.y) * localT - arcLift;
    trail.push({ x, y });
    if (trail.length > 26) trail.shift();

    drawPlinkoBoard({ x, y }, trail);

    if (progress < 1) {
      window.requestAnimationFrame(stepFrame);
      return;
    }

    account = res.nextAccount;
    saveAccount();
    lastPlinkoHitBin = res.outcome.binIndex;
    renderPlinkoBinsAndOdds();

    const { outcome } = res;
    el("hc-plinko-last-pill").textContent = `⚡ ${outcome.multiplier}×`;
    const mq = el("hc-plinko-marquee");
    if (outcome.isWin) {
      cabinet.classList.add(outcome.isJackpot ? "jackpot-flash" : "win-flash");
      sfx.win(outcome.isJackpot);
      mq.textContent = `${outcome.isJackpot ? "🏆 EDGE JACKPOT!" : "✅ NICE DROP!"} Bin #${outcome.binIndex + 1} (${outcome.multiplier}×) → +${fmtNum(outcome.payout)} HC!`;
      mq.className = "hc-marquee-msg win";
      if (outcome.isJackpot) {
        showToast(`🏆 PLINKO EDGE JACKPOT (${outcome.multiplier}×) → +${fmtNum(outcome.payout)} HC!`);
        triggerConfettiBurst(60);
      }
    } else if (outcome.multiplier === 1) {
      sfx.reelStop(1);
      mq.textContent = `🔄 Landed 1× bin — ${fmtNum(outcome.stake)} HC returned.`;
      mq.className = "hc-marquee-msg";
    } else {
      sfx.miss();
      mq.textContent = `Landed ${outcome.multiplier}× center bin (${fmtNum(outcome.payout)} HC returned). Drop again!`;
      mq.className = "hc-marquee-msg miss";
    }

    isBusy = false;
    renderAccountChrome(outcome.isWin);
  }

  window.requestAnimationFrame(stepFrame);
}

/* ── Game 4: Block Mines (5×5 Grid) ── */
function renderMinesControls() {
  const isActive = activeMinesRound && activeMinesRound.status === "ACTIVE";
  const startBtn = el("hc-mines-start-btn");
  const cashBtn = el("hc-mines-cashout-btn");

  startBtn.disabled = isBusy || isActive || !canAffordStake(account, minesStake, MINES_STAKES);
  startBtn.textContent = isActive
    ? "ROUND IN PROGRESS"
    : `START MINES ROUND · ${minesStake} HC`;

  const revealedCount = activeMinesRound ? activeMinesRound.revealedIndices.length : 0;
  const cashVal = isActive && revealedCount > 0
    ? Math.round(activeMinesRound.stake * activeMinesRound.currentMultiplier)
    : 0;
  cashBtn.disabled = !isActive || revealedCount === 0;
  cashBtn.textContent = `CASH OUT · ${fmtNum(cashVal)} HC`;

  el("hc-mines-found").textContent = String(revealedCount);
  el("hc-mines-curr").textContent = isActive ? `${activeMinesRound.currentMultiplier.toFixed(2)}×` : "1.00×";
  const nextMult = isActive
    ? activeMinesRound.nextMultiplier
    : computeMinesMultiplier(1, minesCount);
  el("hc-mines-next").textContent = `${nextMult.toFixed(2)}×`;
  el("hc-mines-value").textContent = `${fmtNum(cashVal)} HC`;
  el("hc-mines-mult-pill").textContent = `💎 ${isActive ? activeMinesRound.currentMultiplier.toFixed(2) : "1.00"}×`;
}

function renderMinesGrid() {
  const grid = el("hc-mines-grid");
  grid.replaceChildren();
  const isActive = activeMinesRound && activeMinesRound.status === "ACTIVE";
  const isFinished = activeMinesRound && (activeMinesRound.status === "BUST" || activeMinesRound.status === "CASHED");

  for (let i = 0; i < MINES_GRID_SIZE; i += 1) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "hc-mine-tile";
    btn.setAttribute("aria-label", `Mining tile ${i + 1}`);

    const isRevealed = activeMinesRound?.revealedIndices.includes(i);
    const isMine = activeMinesRound?.mineIndices.includes(i);
    const isHitMine = activeMinesRound?.hitMineIndex === i;

    if (isRevealed) {
      btn.classList.add("safe");
      btn.textContent = "💎";
      btn.disabled = true;
    } else if (isHitMine) {
      btn.classList.add("hazard");
      btn.textContent = "🔥";
      btn.disabled = true;
    } else if (isFinished && isMine) {
      btn.classList.add("hazard", "reveal-dim");
      btn.textContent = "🔥";
      btn.disabled = true;
    } else {
      btn.textContent = isActive ? "?" : "⬡";
      btn.disabled = !isActive;
    }

    btn.addEventListener("click", () => handleMinesTileClick(i));
    grid.appendChild(btn);
  }
  renderMinesControls();
}

function handleStartMinesRound() {
  if (isBusy || (activeMinesRound && activeMinesRound.status === "ACTIVE")) return;
  const res = startMinesRound(account, minesStake, minesCount);
  if (!res.ok) {
    el("hc-mines-marquee").textContent = res.reason;
    el("hc-mines-marquee").className = "hc-marquee-msg danger";
    return;
  }
  account = res.nextAccount;
  activeMinesRound = res.round;
  saveAccount();
  el("hc-mines-cabinet").classList.remove("win-flash", "jackpot-flash");
  el("hc-mines-marquee").textContent = `Round active (${minesCount} Overheat tiles hidden). Click safe blocks or Cash Out anytime!`;
  el("hc-mines-marquee").className = "hc-marquee-msg";
  sfx.reelStop(0);
  renderMinesGrid();
  renderAccountChrome(false);
}

function handleMinesTileClick(tileIndex) {
  if (!activeMinesRound || activeMinesRound.status !== "ACTIVE") return;
  const res = revealMinesTile(activeMinesRound, tileIndex, account);
  if (!res.ok) return;

  activeMinesRound = res.round;
  account = res.nextAccount;
  saveAccount();

  const mq = el("hc-mines-marquee");
  const cabinet = el("hc-mines-cabinet");
  if (res.hitMine) {
    sfx.miss();
    mq.textContent = `🔥 OVERHEAT HAZARD! Round ended (-${fmtNum(activeMinesRound.stake)} virtual HC). Start a fresh grid!`;
    mq.className = "hc-marquee-msg danger";
  } else if (res.autoCleared) {
    cabinet.classList.add("jackpot-flash");
    sfx.win(true);
    mq.textContent = `🏆 FULL BOARD CLEARED! Auto-cashed +${fmtNum(res.payout)} HC!`;
    mq.className = "hc-marquee-msg win";
    showToast(`🏆 FULL MINES BOARD CLEARED! +${fmtNum(res.payout)} Virtual HC!`);
    triggerConfettiBurst(72);
  } else {
    sfx.safeTile(activeMinesRound.revealedIndices.length);
    const cashVal = Math.round(activeMinesRound.stake * activeMinesRound.currentMultiplier);
    mq.textContent = `💎 Valid Block #${activeMinesRound.revealedIndices.length}! Multiplier ${activeMinesRound.currentMultiplier.toFixed(2)}× (${fmtNum(cashVal)} HC ready to cash out)`;
    mq.className = "hc-marquee-msg win";
  }

  renderMinesGrid();
  renderAccountChrome(res.autoCleared);
}

function handleMinesCashOut() {
  if (!activeMinesRound || activeMinesRound.status !== "ACTIVE") return;
  const res = cashOutMinesRound(account, activeMinesRound);
  if (!res.ok) return;
  activeMinesRound = res.round;
  account = res.nextAccount;
  saveAccount();

  el("hc-mines-cabinet").classList.add("win-flash");
  sfx.win(res.payout >= activeMinesRound.stake * 3);
  el("hc-mines-marquee").textContent = `✅ Cashed Out ${activeMinesRound.revealedIndices.length} safe blocks @ ${activeMinesRound.currentMultiplier.toFixed(2)}× → +${fmtNum(res.payout)} HC!`;
  el("hc-mines-marquee").className = "hc-marquee-msg win";
  renderMinesGrid();
  renderAccountChrome(true);
}

/* ── Missions, Daily Check-In, Virtual Leaderboard & Share Card PNG ── */
function handleDailyCheckIn() {
  const res = claimDailyCheckIn(account);
  if (!res.ok) return;
  account = res.nextAccount;
  saveAccount();
  sfx.refill();
  setSlotMarquee(`🎁 Daily Check-In Day ${res.streak} claimed: +${fmtNum(res.reward)} Free Virtual HC!`, "win");
  showToast(`🎁 Daily Check-In Day ${res.streak}: +${fmtNum(res.reward)} Free Virtual HC!`);
  triggerConfettiBurst(38);
  renderAccountChrome(true);
}

function renderMissionsAndLeaderboard() {
  const mList = el("hc-missions-list");
  mList.replaceChildren();

  for (const m of getMissionStatuses(account)) {
    const li = document.createElement("li");
    li.className = `hc-mission-item${m.completed ? " done" : ""}`;

    const left = document.createElement("div");
    const title = document.createElement("div");
    title.style.fontFamily = "var(--font-arcade)";
    title.style.fontWeight = "700";
    title.textContent = m.title;
    const prog = document.createElement("div");
    prog.style.fontFamily = "var(--font-mono)";
    prog.style.fontSize = "0.72rem";
    prog.style.color = "var(--ink-muted)";
    prog.textContent = `Progress: ${m.progress} / ${m.target} · Reward: +${m.rewardHc} HC`;
    left.append(title, prog);

    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = m.claimable ? "hc-refill-btn" : "hc-icon-btn";
    btn.disabled = !m.claimable;
    btn.textContent = m.claimed ? "✓ Claimed" : m.claimable ? `Claim +${m.rewardHc} HC` : `${m.progress}/${m.target}`;
    btn.addEventListener("click", () => {
      const res = claimMissionReward(account, m.id);
      if (!res.ok) return;
      account = res.nextAccount;
      saveAccount();
      sfx.win(false);
      renderAccountChrome(true);
      renderMissionsAndLeaderboard();
    });

    li.append(left, btn);
    mList.appendChild(li);
  }

  const lbBody = el("hc-leaderboard-body");
  lbBody.replaceChildren();
  for (const row of buildVirtualLeaderboard(account)) {
    const tr = document.createElement("tr");
    if (row.isPlayer) tr.className = "hc-lb-row-you";

    const tdPos = document.createElement("td");
    tdPos.textContent = `#${row.position}`;
    const tdName = document.createElement("td");
    tdName.textContent = row.isBenchmark ? `${row.handle} (Benchmark)` : row.handle;
    const tdRank = document.createElement("td");
    tdRank.textContent = row.rank;
    const tdXp = document.createElement("td");
    tdXp.style.fontFamily = "var(--font-mono)";
    tdXp.textContent = `${fmtNum(row.score)} XP`;

    tr.append(tdPos, tdName, tdRank, tdXp);
    lbBody.appendChild(tr);
  }
}

function drawShareCardCanvas() {
  const canvas = el("hc-share-canvas");
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  if (!ctx) return;

  const w = canvas.width;
  const h = canvas.height;
  const rank = getMinerRank(account);

  const grad = ctx.createLinearGradient(0, 0, w, h);
  grad.addColorStop(0, "#071E26");
  grad.addColorStop(0.52, "#020A0D");
  grad.addColorStop(1, "#01090E");
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, w, h);

  // Subtle turquoise circuit grid lines
  ctx.strokeStyle = "rgba(66, 217, 213, 0.08)";
  ctx.lineWidth = 1;
  for (let gx = 60; gx < w; gx += 60) {
    ctx.beginPath();
    ctx.moveTo(gx, 28);
    ctx.lineTo(gx, h - 28);
    ctx.stroke();
  }
  for (let gy = 60; gy < h; gy += 60) {
    ctx.beginPath();
    ctx.moveTo(28, gy);
    ctx.lineTo(w - 28, gy);
    ctx.stroke();
  }

  // Outer frame + gold corner brackets
  ctx.strokeStyle = "rgba(66, 217, 213, 0.65)";
  ctx.lineWidth = 4;
  ctx.strokeRect(28, 28, w - 56, h - 56);

  ctx.strokeStyle = "#FFDA7B";
  ctx.lineWidth = 4;
  const bLen = 28;
  [[28, 28, 1, 1], [w - 28, 28, -1, 1], [28, h - 28, 1, -1], [w - 28, h - 28, -1, -1]].forEach(([cx, cy, dx, dy]) => {
    ctx.beginPath();
    ctx.moveTo(cx, cy + dy * bLen);
    ctx.lineTo(cx, cy);
    ctx.lineTo(cx + dx * bLen, cy);
    ctx.stroke();
  });

  // Emblem watermark top-right if loaded
  if (shareEmblemImg && shareEmblemImg.complete && shareEmblemImg.naturalWidth > 0) {
    ctx.save();
    ctx.shadowColor = "rgba(66, 217, 213, 0.5)";
    ctx.shadowBlur = 18;
    ctx.drawImage(shareEmblemImg, w - 186, 62, 112, 112);
    ctx.restore();
  }

  // Header
  ctx.fillStyle = "#FFDA7B";
  ctx.font = "900 50px Orbitron, sans-serif";
  ctx.fillText("LG DIGITAL · HASHCADE", 76, 124);

  ctx.fillStyle = "#42D9D5";
  ctx.font = "700 20px monospace";
  ctx.fillText("TURQUOISE CIRCUIT MINING ARCADE · SOLO BLOCK-HUNT TELEMETRY", 76, 162);

  // Rank Hero
  ctx.fillStyle = "#F2FAFC";
  ctx.font = "800 44px sans-serif";
  ctx.fillText(`${rank.current.badge} Rank: ${rank.current.title}`, 76, 248);

  // 3 KPI Boxes
  const boxes = [
    { label: "VIRTUAL HASH CREDITS", val: `${fmtNum(account.credits)} HC`, color: "#FFDA7B" },
    { label: "BIGGEST ARCADE HIT", val: `${fmtNum(account.biggestWin)} HC`, color: "#45F4EE" },
    { label: "BEST STREAK / PLAYS", val: `${account.bestStreak} / ${fmtNum(account.totalSpins)}`, color: "#EDC56A" },
  ];
  boxes.forEach((b, idx) => {
    const x = 76 + idx * 356;
    const y = 298;
    ctx.fillStyle = "#020B10";
    ctx.fillRect(x, y, 332, 146);
    ctx.strokeStyle = "rgba(66, 217, 213, 0.55)";
    ctx.lineWidth = 2;
    ctx.strokeRect(x, y, 332, 146);

    ctx.fillStyle = "#8EAFBA";
    ctx.font = "700 16px monospace";
    ctx.fillText(b.label, x + 22, y + 46);

    ctx.fillStyle = b.color;
    ctx.font = "900 34px monospace";
    ctx.fillText(b.val, x + 22, y + 106);
  });

  // Compliance Footer Badge
  ctx.fillStyle = "rgba(7, 30, 38, 0.92)";
  ctx.fillRect(76, 496, 1044, 58);
  ctx.strokeStyle = "rgba(237, 197, 106, 0.65)";
  ctx.strokeRect(76, 496, 1044, 58);
  ctx.fillStyle = "#F4DD9A";
  ctx.font = "700 20px monospace";
  ctx.fillText("100% Free Virtual Credits · $0 Cash Value · Non-Custodial · LG DIGITAL (Canada)", 102, 532);
}

/* ── Paytable & Odds Modal ── */
function populateOddsTables() {
  const wheelProbs = getWheelProbabilities();
  const buildWheelRows = (tbody) => {
    tbody.replaceChildren();
    for (const seg of wheelProbs) {
      const tr = document.createElement("tr");
      const tdName = document.createElement("td");
      const sw = document.createElement("span");
      sw.className = "hc-color-swatch";
      sw.style.background = seg.color;
      tdName.append(sw, document.createTextNode(seg.label));

      const tdMult = document.createElement("td");
      tdMult.style.fontFamily = "var(--font-mono)";
      tdMult.textContent = `${seg.multiplier}×`;

      const tdProb = document.createElement("td");
      tdProb.style.fontFamily = "var(--font-mono)";
      tdProb.textContent = `${seg.probabilityPct.toFixed(2)}%`;

      tr.append(tdName, tdMult, tdProb);
      tbody.appendChild(tr);
    }
  };
  buildWheelRows(el("hc-wheel-odds-body"));
  buildWheelRows(el("hc-modal-wheel-body"));

  const slotBody = el("hc-modal-slots-body");
  slotBody.replaceChildren();
  for (const sym of getSlotSymbolFrequencies()) {
    const tr = document.createElement("tr");
    const td1 = document.createElement("td");
    td1.style.fontWeight = "700";
    td1.style.color = sym.color;
    td1.textContent = sym.label;

    const td2 = document.createElement("td");
    td2.style.fontFamily = "var(--font-mono)";
    td2.textContent = `${sym.payout3}×`;

    const td3 = document.createElement("td");
    td3.style.fontFamily = "var(--font-mono)";
    td3.textContent = sym.payout2 > 0 ? `${sym.payout2}×` : "—";

    const td4 = document.createElement("td");
    td4.style.fontFamily = "var(--font-mono)";
    td4.textContent = `${sym.frequencyPct.toFixed(1)}%`;

    const td5 = document.createElement("td");
    td5.style.color = "var(--ink-muted)";
    td5.textContent = sym.description;

    tr.append(td1, td2, td3, td4, td5);
    slotBody.appendChild(tr);
  }

  const plGrid = el("hc-modal-paylines");
  plGrid.replaceChildren();
  for (const pl of SLOT_PAYLINES) {
    const card = document.createElement("div");
    card.className = "hc-payline-card";
    const title = document.createElement("div");
    title.style.color = pl.color;
    title.textContent = `#${pl.id} ${pl.name}`;

    const dots = document.createElement("div");
    dots.className = "hc-mini-dots";
    for (let r = 0; r < 3; r += 1) {
      for (let c = 0; c < 3; c += 1) {
        const dot = document.createElement("span");
        dot.className = "hc-mini-dot";
        if (pl.rows[c] === r) {
          dot.style.background = pl.color;
          dot.style.boxShadow = `0 0 6px ${pl.color}`;
        }
        dots.appendChild(dot);
      }
    }
    card.append(title, dots);
    plGrid.appendChild(card);
  }
}

/* ── Live Solo-Mining Tracker & Solo-Odds Calculator ── */
function applySoloPreset(presetId) {
  trackerState.activePreset = presetId;
  document.querySelectorAll("[data-solo-preset]").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.soloPreset === presetId);
  });

  if (presetId === "live") {
    const pkg = trackerState.packages[trackerState.selectedIndex];
    if (pkg && pkg.probabilityDenom) {
      el("hc-calc-denom").value = String(Math.round(pkg.probabilityDenom));
      if (pkg.costBtc) el("hc-calc-cost-btc").value = String(Number(pkg.costBtc.toFixed(6)));
      el("hc-calc-note").textContent = `Loaded live EasyMining package: ${pkg.title} (${pkg.algorithm}).`;
      el("hc-calc-ext-link").href = partnerState.easyMiningUrl;
      renderSoloCalculator();
      return;
    }
  }

  const preset = SOLO_COIN_PRESETS.find((p) => p.id === presetId) || SOLO_COIN_PRESETS[0];
  el("hc-calc-denom").value = String(preset.typicalDenom);
  el("hc-calc-cost-btc").value = String(preset.typicalPkgBtc);
  el("hc-calc-note").textContent = preset.note;
  el("hc-calc-ext-link").href = /nicehash\.com/i.test(preset.externalUrl)
    ? partnerState.easyMiningUrl
    : /viabtc\.com/i.test(preset.externalUrl)
      ? partnerState.viabtcUrl
      : preset.externalUrl;
  renderSoloCalculator();
}

/* ── Game 5: Daily Crypto & Mining Pick'em ── */
function renderPickemControls() {
  const lockBtn = el("hc-pickem-lock-btn");
  if (!lockBtn) return;
  const selectedCount = PICKEM_MARKETS.filter((m) => pickemPicks[m.id] === "A" || pickemPicks[m.id] === "B").length;
  const allChosen = selectedCount === PICKEM_MARKETS.length;
  lockBtn.disabled = isBusy || !allChosen || !canAffordStake(account, pickemStake, PICKEM_STAKES);
  lockBtn.textContent = allChosen
    ? `LOCK IN 4-PICK CARD · ${pickemStake} HC`
    : `SELECT ALL 4 CALLS (${selectedCount}/4) · ${pickemStake} HC`;
  const pill = el("hc-pickem-score-pill");
  if (pill && !lastPickemOutcome) {
    pill.textContent = `⚡ ${selectedCount}/4 Selected`;
  }
  const btcCadEl = el("hc-pickem-btc-cad");
  if (btcCadEl) {
    const cadPrice = Math.round(trackerState.btcUsd * trackerState.usdToCad);
    btcCadEl.textContent = `Live BTC/CAD Reference: $${cadPrice.toLocaleString("en-US")} CAD (USD/CAD ${trackerState.usdToCad.toFixed(4)})`;
  }
}

function renderPickemBoard() {
  const grid = el("hc-pickem-grid");
  if (!grid) return;
  grid.replaceChildren();

  const resultByMarket = lastPickemOutcome
    ? Object.fromEntries(lastPickemOutcome.results.map((r) => [r.marketId, r]))
    : {};

  for (const market of PICKEM_MARKETS) {
    const res = resultByMarket[market.id];
    const card = document.createElement("article");
    card.className = `hc-pickem-card${res ? (res.correct ? " hit" : " miss") : ""}`;

    const top = document.createElement("div");
    top.className = "hc-pickem-card-top";
    const badge = document.createElement("span");
    badge.className = "hc-pickem-badge";
    badge.textContent = market.badge;
    const status = document.createElement("span");
    status.className = "hc-pickem-status";
    status.textContent = res
      ? (res.correct ? `✓ HIT (${res.winningLabel})` : `✕ ${res.winningLabel}`)
      : (pickemPicks[market.id] ? "Picked" : "Open");
    top.append(badge, status);

    const title = document.createElement("h4");
    title.textContent = market.title;
    const prompt = document.createElement("p");
    prompt.textContent = market.prompt;

    const choices = document.createElement("div");
    choices.className = "hc-pickem-choices";

    for (const opt of [market.optionA, market.optionB]) {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `hc-pickem-choice${pickemPicks[market.id] === opt.id ? " selected" : ""}`;
      btn.innerHTML = `<span>${opt.label}</span><small>${opt.hint}</small>`;
      btn.addEventListener("click", () => {
        if (isBusy) return;
        lastPickemOutcome = null;
        pickemPicks[market.id] = opt.id;
        sfx.reelStop(0);
        renderPickemBoard();
      });
      choices.appendChild(btn);
    }

    card.append(top, title, prompt, choices);
    grid.appendChild(card);
  }

  renderPickemControls();
}

function handlePickemQuickPick() {
  if (isBusy) return;
  lastPickemOutcome = null;
  for (const market of PICKEM_MARKETS) {
    pickemPicks[market.id] = Math.random() < 0.5 ? "A" : "B";
  }
  sfx.reelStop(1);
  renderPickemBoard();
}

function handlePickemLockIn() {
  if (isBusy) return;
  const res = applyPickemSlate(account, pickemPicks, pickemStake);
  if (!res.ok) {
    el("hc-pickem-marquee").textContent = res.reason;
    el("hc-pickem-marquee").className = "hc-marquee-msg danger";
    return;
  }

  account = res.nextAccount;
  saveAccount();
  lastPickemOutcome = res.outcome;

  const cabinet = el("hc-pickem-cabinet");
  cabinet.classList.remove("win-flash", "jackpot-flash");
  const mq = el("hc-pickem-marquee");
  el("hc-pickem-score-pill").textContent = `⚡ ${res.outcome.correctCount}/4 (${res.outcome.multiplier}×)`;

  if (res.outcome.isSweep) {
    cabinet.classList.add("jackpot-flash");
    sfx.win(true);
    mq.textContent = `🏆 4/4 PERFECT SWEEP! Won +${fmtNum(res.outcome.payout)} HC (${res.outcome.multiplier}×) — pick again!`;
    mq.className = "hc-marquee-msg win";
    showToast(`🏆 4/4 PERFECT SWEEP! +${fmtNum(res.outcome.payout)} Virtual HC!`);
    triggerConfettiBurst(64);
  } else if (res.outcome.isWin) {
    cabinet.classList.add("win-flash");
    sfx.win(false);
    mq.textContent = `✅ ${res.outcome.correctCount}/4 Calls Hit (${res.outcome.multiplier}×) — Won +${fmtNum(res.outcome.payout)} HC!`;
    mq.className = "hc-marquee-msg win";
  } else {
    sfx.miss();
    mq.textContent = `${res.outcome.correctCount}/4 Calls Hit (${res.outcome.multiplier}× · ${fmtNum(res.outcome.payout)} HC returned). Try another 4-pick card!`;
    mq.className = "hc-marquee-msg miss";
  }

  renderPickemBoard();
  renderAccountChrome(res.outcome.isWin);
}

function applyPartnerConfig() {
  const setHref = (id, url) => {
    const node = el(id);
    if (node && /^https:\/\//i.test(url)) node.href = url;
  };
  setHref("hc-nh-header-signup", partnerState.registerUrl);
  setHref("hc-nh-register-cta", partnerState.registerUrl);
  setHref("hc-nh-easy-cta", partnerState.easyMiningUrl);
  setHref("hc-nh-buy-link", partnerState.easyMiningUrl);
  setHref("hc-nh-badge-link", partnerState.easyMiningUrl);
  setHref("hc-ndax-pickem-cta", partnerState.ndaxUrl);
  setHref("hc-ndax-partner-cta", partnerState.ndaxUrl);
  setHref("hc-viabtc-partner-cta", partnerState.viabtcUrl);
  setHref("hc-worker-viabtc-cta", partnerState.viabtcUrl);
  setHref("hc-kraken-partner-cta", partnerState.krakenUrl);
  setHref("hc-ribbon-nh", partnerState.registerUrl);
  setHref("hc-ribbon-ndax", partnerState.ndaxUrl);
  setHref("hc-ribbon-viabtc", partnerState.viabtcUrl);
  setHref("hc-ribbon-kraken", partnerState.krakenUrl);

  if (trackerState.activePreset === "btc" || trackerState.activePreset === "ltc" || trackerState.activePreset === "live") {
    setHref("hc-calc-ext-link", partnerState.easyMiningUrl);
  } else if (trackerState.activePreset === "zec" || trackerState.activePreset === "kas") {
    setHref("hc-calc-ext-link", partnerState.viabtcUrl);
  }

  const badge = el("hc-nh-ref-badge");
  const codeEl = el("hc-nh-ref-code");
  if (badge && codeEl) {
    if (partnerState.referralCode) {
      codeEl.textContent = partnerState.referralCode;
      badge.hidden = false;
    } else {
      badge.hidden = true;
    }
  }
}

async function loadPartnerConfig() {
  try {
    const res = await fetch("/api/hashcade/partner");
    if (!res.ok) return;
    const data = await res.json();
    if (/^https:\/\//i.test(data?.registerUrl)) partnerState.registerUrl = data.registerUrl;
    if (/^https:\/\//i.test(data?.easyMiningUrl)) partnerState.easyMiningUrl = data.easyMiningUrl;
    if (/^https:\/\//i.test(data?.partners?.ndax?.url)) partnerState.ndaxUrl = data.partners.ndax.url;
    if (data?.partners?.viabtc?.active && /^https:\/\//i.test(data?.partners?.viabtc?.url)) {
      partnerState.viabtcUrl = data.partners.viabtc.url;
    }
    if (/^https:\/\//i.test(data?.partners?.kraken?.url)) partnerState.krakenUrl = data.partners.kraken.url;
    partnerState.referralCode = typeof data?.referralCode === "string" ? data.referralCode : "";
    partnerState.referralActive = Boolean(data?.referralActive);
    if (data?.disclosure && el("hc-nh-disclosure")) {
      el("hc-nh-disclosure").textContent = data.disclosure;
    }
    applyPartnerConfig();
    liveMonitor?.updatePartnerOverrides(data);
  } catch {
    // Keep official partner fallback URLs on network failure
  }
}

function renderSoloCalculator() {
  const denom = Number(el("hc-calc-denom")?.value);
  const costBtc = Number(el("hc-calc-cost-btc")?.value);
  const grid = el("hc-solo-calc-grid");
  if (!grid) return;
  grid.replaceChildren();

  const rows = calculateSoloOddsTargets(denom, costBtc, trackerState.btcUsd);
  for (const row of rows) {
    const tile = document.createElement("div");
    tile.className = "hc-kpi-tile";

    const lbl = document.createElement("small");
    lbl.textContent = `${row.targetPct}% Hit Chance`;

    const pkgs = document.createElement("strong");
    pkgs.style.color = "var(--primary-bright)";
    pkgs.textContent = `${fmtNum(row.packagesNeeded)} pkg${row.packagesNeeded === 1 ? "" : "s"}`;

    const est = document.createElement("small");
    est.style.marginTop = "4px";
    est.style.color = "var(--ink-muted)";
    est.textContent = row.totalCostUsd !== null
      ? `≈ ${fmtFiat(row.totalCostUsd)} (${row.totalCostBtc.toFixed(4)} BTC)`
      : "Enter BTC cost for fiat total";

    tile.append(lbl, pkgs, est);
    grid.appendChild(tile);
  }
}

async function loadSoloTrackerData() {
  if (trackerState.loading) return;
  trackerState.loading = true;
  trackerState.loadedOnce = true;

  const statusEl = el("hc-tracker-status");
  statusEl.className = "hc-alert-banner";
  statusEl.textContent = "Scanning live NiceHash EasyMining packages & BTC/CAD spot rates…";

  try {
    const [fxRes, pkgRes] = await Promise.allSettled([
      readMiningFx(),
      readMiningFeed("/api/mining/virtual-packages?mode=easymining", {
        valid: (data) => Array.isArray(data?.offers),
        fallback: () => {
          const snap = withMiningSnapshots(browserPublicGet);
          return scanVirtualPackages("easymining", { fetchImpl: snap.fetch, limit: 10 });
        },
      }),
    ]);

    if (fxRes.status === "fulfilled" && fxRes.value) {
      const fx = fxRes.value;
      if (Number.isFinite(fx?.btcUsd) && fx.btcUsd > 1000) trackerState.btcUsd = fx.btcUsd;
      if (Number.isFinite(fx?.usdToCad) && fx.usdToCad > 0.5) trackerState.usdToCad = fx.usdToCad;
      trackerState.fxLoaded = true;
      el("hc-tracker-fx-bar").textContent =
        `Live Reference: 1 BTC ≈ ${fmtFiat(trackerState.btcUsd)} · USD/CAD ${trackerState.usdToCad.toFixed(4)} (${fx.cadDate || "reference"})`;
    } else {
      el("hc-tracker-fx-bar").textContent =
        `Reference FX fallback: 1 BTC ≈ ${fmtFiat(trackerState.btcUsd)} · live feed temporarily unreachable.`;
    }

    if (pkgRes.status === "fulfilled" && pkgRes.value) {
      const payload = pkgRes.value;
      const offers = Array.isArray(payload?.offers) ? payload.offers : [];
      trackerState.packages = offers.map(parseEasyMiningOffer).filter(Boolean);
      trackerState.selectedIndex = 0;

      if (trackerState.packages.length > 0) {
        statusEl.className = "hc-alert-banner";
        statusEl.textContent = `Live NiceHash EasyMining feed synced (${trackerState.packages.length} solo packages) · Read-only telemetry, zero in-app purchases.`;
      } else {
        statusEl.className = "hc-alert-banner warn";
        statusEl.textContent = "NiceHash returned 0 open solo BTC packages right now. Refresh shortly or check NiceHash directly.";
      }
    } else {
      trackerState.packages = [];
      statusEl.className = "hc-alert-banner warn";
      statusEl.textContent = "Public NiceHash EasyMining feed is temporarily unreachable. Tap Refresh Live or open NiceHash EasyMining directly.";
    }
  } catch {
    trackerState.packages = [];
    statusEl.className = "hc-alert-banner error";
    statusEl.textContent = "Network error while syncing public mining feeds. Try Refresh Live shortly.";
  } finally {
    trackerState.loading = false;
    renderTrackerPackages();
    renderSelectedRadar();
    renderSoloCalculator();
    renderPickemControls();
    updateLiveRibbon();
  }
}

function renderTrackerPackages() {
  const list = el("hc-pkg-list");
  list.replaceChildren();

  if (!trackerState.packages.length) {
    const empty = document.createElement("li");
    empty.className = "hc-pkg-item";
    empty.style.cursor = "default";
    empty.textContent = "No live solo packages loaded. Use Refresh Live or visit nicehash.com/easymining directly.";
    list.appendChild(empty);
    return;
  }

  trackerState.packages.forEach((pkg, idx) => {
    const li = document.createElement("li");
    li.className = `hc-pkg-item${idx === trackerState.selectedIndex ? " selected" : ""}`;
    li.setAttribute("role", "button");
    li.setAttribute("tabindex", "0");

    const left = document.createElement("div");
    const title = document.createElement("div");
    title.className = "hc-pkg-title";
    title.textContent = pkg.title;
    const meta = document.createElement("div");
    meta.className = "hc-pkg-meta";
    const oddsText = pkg.probabilityDenom ? `1 in ${Math.round(pkg.probabilityDenom).toLocaleString("en-US")}` : "Live odds";
    const durText = pkg.durationHours ? `${pkg.durationHours}h` : "—";
    meta.textContent = `${pkg.algorithm} · ${oddsText} · ${durText}`;
    left.append(title, meta);

    const right = document.createElement("div");
    right.className = "hc-pkg-price";
    const priceStrong = document.createElement("strong");
    priceStrong.textContent = pkg.costBtc ? fmtFiat(pkg.costBtc * trackerState.btcUsd) : "—";
    const priceSub = document.createElement("small");
    priceSub.textContent = pkg.costBtc ? `${pkg.costBtc.toFixed(6)} BTC` : "Quote";
    right.append(priceStrong, priceSub);

    li.append(left, right);

    const selectPkg = () => {
      trackerState.selectedIndex = idx;
      renderTrackerPackages();
      renderSelectedRadar();
      if (trackerState.activePreset === "live") applySoloPreset("live");
    };
    li.addEventListener("click", selectPkg);
    li.addEventListener("keydown", (e) => {
      if (e.key === "Enter" || e.key === " ") {
        e.preventDefault();
        selectPkg();
      }
    });

    list.appendChild(li);
  });
}

function renderSelectedRadar() {
  const pkg = trackerState.packages[trackerState.selectedIndex];
  if (!pkg) {
    el("hc-radar-title").textContent = "Block-Hunt Radar";
    el("hc-radar-odds").textContent = "—";
    el("hc-radar-algo").textContent = "NO PACKAGE";
    el("hc-radar-cost").textContent = "—";
    el("hc-radar-reward").textContent = "—";
    el("hc-radar-duration").textContent = "—";
    el("hc-radar-edge").textContent = "—";
    return;
  }

  el("hc-radar-title").textContent = pkg.title;
  el("hc-radar-odds").textContent = pkg.probabilityDenom
    ? `1 : ${Math.round(pkg.probabilityDenom).toLocaleString("en-US")}`
    : "LIVE";
  el("hc-radar-algo").textContent = pkg.algorithm;
  el("hc-radar-cost").textContent = pkg.costBtc ? fmtFiat(pkg.costBtc * trackerState.btcUsd) : "—";
  el("hc-radar-reward").textContent = pkg.rewardBtc ? `${pkg.rewardBtc.toFixed(3)} BTC` : "—";
  el("hc-radar-duration").textContent = pkg.durationHours ? `${pkg.durationHours} hours` : "—";
  el("hc-radar-edge").textContent = Number.isFinite(pkg.expectedEdgePct)
    ? `${pkg.expectedEdgePct >= 0 ? "+" : ""}${pkg.expectedEdgePct.toFixed(1)}%`
    : "—";

  if (pkg.probabilityDenom) {
    const sim = simulateSoloBlockHunt(pkg.probabilityDenom, 100);
    el("hc-sim-variance-out").textContent =
      `100-package variance preview at 1-in-${Math.round(pkg.probabilityDenom).toLocaleString("en-US")}: ` +
      `Chance of ≥1 block in 100 tries = ${sim.chanceAtLeastOnePct}% (expected ${sim.expectedHits} blocks).`;
  }
}

/* ── Public Wallet Worker Monitor ── */
async function handleWalletLookup(event) {
  event.preventDefault();
  const coin = el("hc-wallet-coin").value;
  const address = el("hc-wallet-address").value;
  const statusEl = el("hc-wallet-status");
  const resultWrap = el("hc-wallet-result");

  const check = validatePublicWalletAddress(coin, address);
  if (!check.valid) {
    resultWrap.hidden = true;
    statusEl.hidden = false;
    statusEl.className = "hc-alert-banner error";
    statusEl.textContent = check.error;
    return;
  }

  const submitBtn = el("hc-wallet-submit");
  submitBtn.disabled = true;
  submitBtn.textContent = "Checking…";
  statusEl.hidden = false;
  statusEl.className = "hc-alert-banner";
  statusEl.textContent = `Querying read-only 2Miners ${check.coin.toUpperCase()} public worker stats…`;

  try {
    const data = await readMiningFeed(
      `/api/mining/2miners?coin=${encodeURIComponent(check.coin)}&wallet=${encodeURIComponent(check.address)}`,
      {
        valid: (d) => Boolean(d && typeof d === "object" && !d.error),
        fallback: () => fetchTwoMinersWallet(check.coin, check.address, { fetchImpl: browserPublicGet }),
      },
    );

    statusEl.hidden = true;
    resultWrap.hidden = false;
    el("hc-w-workers").textContent = `${data.workersOnline ?? 0} online / ${data.workersOffline ?? 0} offline`;
    el("hc-w-hashrate").textContent = data.currentHashrateText || "0 H/s";

    const unpaidFiat = trackerState.currency === "CAD"
      ? `$${Number(data.unpaidCad || 0).toFixed(2)} CAD`
      : `$${Number(data.unpaidUsd || 0).toFixed(2)} USD`;
    el("hc-w-unpaid").textContent = `${data.unpaidCoin ?? 0} ${data.ticker || ""} (${unpaidFiat})`;

    const rewFiat = trackerState.currency === "CAD"
      ? `$${Number(data.reward24hCad || 0).toFixed(2)} CAD`
      : `$${Number(data.reward24hUsd || 0).toFixed(2)} USD`;
    el("hc-w-reward24").textContent = `${data.reward24hCoin ?? 0} ${data.ticker || ""} (${rewFiat})`;

    const pct = Math.min(100, Math.max(0, Number(data.payoutProgressPct) || 0));
    el("hc-w-progress-label").textContent = `Pool payout threshold progress: ${pct}%`;
    el("hc-w-progress-fill").style.width = `${pct}%`;
    if (data.poolUrl && /^https:\/\//i.test(data.poolUrl)) {
      el("hc-w-pool-link").href = data.poolUrl;
    }

    const pills = el("hc-worker-pills");
    pills.replaceChildren();
    const workers = Array.isArray(data.workers) ? data.workers : [];
    if (!workers.length) {
      const note = document.createElement("span");
      note.style.color = "var(--ink-muted)";
      note.style.fontSize = "0.78rem";
      note.textContent = "No active workers reported for this public address on 2Miners right now.";
      pills.appendChild(note);
    } else {
      for (const w of workers) {
        const pill = document.createElement("span");
        pill.className = "hc-worker-pill";
        const lamp = document.createElement("span");
        lamp.className = `hc-lamp ${w.online ? "online" : "offline"}`;
        const txt = document.createElement("span");
        txt.textContent = `${w.name} · ${w.hrText || "0 H/s"}`;
        pill.append(lamp, txt);
        pills.appendChild(pill);
      }
    }
  } catch (err) {
    resultWrap.hidden = true;
    statusEl.hidden = false;
    statusEl.className = "hc-alert-banner warn";
    statusEl.textContent = err.message || "Could not load public wallet workers right now. Verify coin & address and retry.";
  } finally {
    submitBtn.disabled = false;
    submitBtn.textContent = "Check Workers";
  }
}

/* ── Claim Free Refill ── */
function handleClaimRefill() {
  const res = claimFreeRefill(account);
  if (!res.ok) return;
  account = res.nextAccount;
  saveAccount();
  sfx.refill();
  setSlotMarquee(`⚡ Claimed +${fmtNum(res.amount)} Free Virtual Hash Credits!`, "win");
  el("hc-wheel-marquee").textContent = `⚡ Claimed +${fmtNum(res.amount)} Free Virtual Hash Credits!`;
  el("hc-plinko-marquee").textContent = `⚡ Claimed +${fmtNum(res.amount)} Free Virtual Hash Credits!`;
  el("hc-mines-marquee").textContent = `⚡ Claimed +${fmtNum(res.amount)} Free Virtual Hash Credits!`;
  renderAccountChrome(true);
}

/* ── Modals ── */
function closeAllModals() {
  ["hc-modal-backdrop", "hc-missions-backdrop", "hc-share-backdrop"].forEach((id) => {
    el(id).hidden = true;
  });
}

/* ── Boot ── */
function boot() {
  populateOddsTables();
  renderSlotGrid(currentGrid, []);
  drawWheel(wheelRotationDeg);
  renderPlinkoBinsAndOdds();
  drawPlinkoBoard();
  renderMinesGrid();
  renderPickemBoard();
  applySoloPreset("btc");
  liveMonitor = initHashcadeLiveMonitor({
    getFxState: () => ({
      currency: trackerState.currency,
      btcUsd: trackerState.btcUsd,
      usdToCad: trackerState.usdToCad,
    }),
    playAlertTone: (kind) => {
      if (kind === "record") sfx.jackpot();
      else if (kind === "warn") sfx.miss();
      else sfx.win();
    },
    showToast,
  });
  renderAccountChrome(false);
  setActiveTab(account.activeTab);
  loadPartnerConfig();
  loadSoloTrackerData();

  // Copy NiceHash referral code badge
  el("hc-nh-ref-badge")?.addEventListener("click", async () => {
    if (!partnerState.referralCode) return;
    const label = el("hc-nh-ref-copy-label");
    try {
      await navigator.clipboard.writeText(partnerState.referralCode);
      if (label) label.textContent = "✓ Copied!";
      window.setTimeout(() => {
        if (label) label.textContent = "📋 Copy";
      }, 2200);
    } catch {
      if (label) label.textContent = partnerState.referralCode;
    }
  });

  // Tabs
  document.querySelectorAll("[data-hc-tab]").forEach((btn) => {
    btn.addEventListener("click", () => setActiveTab(btn.dataset.hcTab));
  });

  // Slot Stakes
  document.querySelectorAll("[data-slot-stake]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (isBusy) return;
      const val = Number(btn.dataset.slotStake);
      if (!SLOT_STAKES.includes(val)) return;
      slotStake = val;
      document.querySelectorAll("[data-slot-stake]").forEach((b) => {
        b.classList.toggle("active", Number(b.dataset.slotStake) === slotStake);
      });
      updateActionButtons();
    });
  });

  // Wheel Stakes
  document.querySelectorAll("[data-wheel-stake]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (isBusy) return;
      const val = Number(btn.dataset.wheelStake);
      if (!WHEEL_STAKES.includes(val)) return;
      wheelStake = val;
      document.querySelectorAll("[data-wheel-stake]").forEach((b) => {
        b.classList.toggle("active", Number(b.dataset.wheelStake) === wheelStake);
      });
      updateActionButtons();
    });
  });

  // Plinko Stakes & Risk Mode
  document.querySelectorAll("[data-plinko-stake]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (isBusy) return;
      const val = Number(btn.dataset.plinkoStake);
      if (!PLINKO_STAKES.includes(val)) return;
      plinkoStake = val;
      document.querySelectorAll("[data-plinko-stake]").forEach((b) => {
        b.classList.toggle("active", Number(b.dataset.plinkoStake) === plinkoStake);
      });
      updateActionButtons();
    });
  });

  document.querySelectorAll("[data-plinko-risk]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (isBusy) return;
      plinkoRisk = btn.dataset.plinkoRisk === "high" ? "high" : "balanced";
      lastPlinkoHitBin = -1;
      document.querySelectorAll("[data-plinko-risk]").forEach((b) => {
        b.classList.toggle("active", b.dataset.plinkoRisk === plinkoRisk);
      });
      renderPlinkoBinsAndOdds();
    });
  });

  // Block Mines Stakes & Hazard Count
  document.querySelectorAll("[data-mines-stake]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (activeMinesRound && activeMinesRound.status === "ACTIVE") return;
      const val = Number(btn.dataset.minesStake);
      if (!MINES_STAKES.includes(val)) return;
      minesStake = val;
      document.querySelectorAll("[data-mines-stake]").forEach((b) => {
        b.classList.toggle("active", Number(b.dataset.minesStake) === minesStake);
      });
      renderMinesControls();
    });
  });

  document.querySelectorAll("[data-mines-count]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (activeMinesRound && activeMinesRound.status === "ACTIVE") return;
      const val = Number(btn.dataset.minesCount);
      if (!MINES_COUNTS.includes(val)) return;
      minesCount = val;
      document.querySelectorAll("[data-mines-count]").forEach((b) => {
        b.classList.toggle("active", Number(b.dataset.minesCount) === minesCount);
      });
      renderMinesControls();
    });
  });

  // Primary Game Actions
  el("hc-slot-spin-btn").addEventListener("click", () => {
    autoSpinRemaining = 0;
    handleSlotSpin();
  });

  el("hc-autospin-btn").addEventListener("click", () => {
    if (autoSpinRemaining > 0) {
      autoSpinRemaining = 0;
      updateActionButtons();
      return;
    }
    autoSpinRemaining = 5;
    updateActionButtons();
    if (!isBusy) handleSlotSpin();
  });

  el("hc-turbo-btn").addEventListener("click", () => {
    account.turboMode = !account.turboMode;
    saveAccount();
    renderAccountChrome(false);
  });

  el("hc-wheel-spin-btn").addEventListener("click", handleWheelSpin);
  el("hc-wheel-hub-btn").addEventListener("click", handleWheelSpin);
  el("hc-plinko-drop-btn").addEventListener("click", handlePlinkoDrop);
  el("hc-mines-start-btn").addEventListener("click", handleStartMinesRound);
  el("hc-mines-cashout-btn").addEventListener("click", handleMinesCashOut);
  el("hc-pickem-quick-btn")?.addEventListener("click", handlePickemQuickPick);
  el("hc-pickem-lock-btn")?.addEventListener("click", handlePickemLockIn);

  document.querySelectorAll("[data-pickem-stake]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (isBusy) return;
      const val = Number(btn.dataset.pickemStake);
      if (!PICKEM_STAKES.includes(val)) return;
      pickemStake = val;
      document.querySelectorAll("[data-pickem-stake]").forEach((b) => {
        b.classList.toggle("active", Number(b.dataset.pickemStake) === pickemStake);
      });
      renderPickemControls();
    });
  });

  // Refill & Daily Check-In
  ["hc-header-refill", "hc-slot-refill-btn", "hc-wheel-refill-btn", "hc-plinko-refill-btn", "hc-mines-refill-btn", "hc-pickem-refill-btn"].forEach((id) => {
    el(id)?.addEventListener("click", handleClaimRefill);
  });
  el("hc-checkin-btn").addEventListener("click", handleDailyCheckIn);

  // Sound & Currency
  el("hc-sound-btn").addEventListener("click", () => {
    account.soundEnabled = !account.soundEnabled;
    saveAccount();
    renderAccountChrome(false);
  });

  el("hc-currency-btn").addEventListener("click", () => {
    trackerState.currency = trackerState.currency === "CAD" ? "USD" : "CAD";
    renderAccountChrome(false);
    if (trackerState.fxLoaded) {
      el("hc-tracker-fx-bar").textContent =
        `Live Reference: 1 BTC ≈ ${fmtFiat(trackerState.btcUsd)} · USD/CAD ${trackerState.usdToCad.toFixed(4)}`;
    }
    renderTrackerPackages();
    renderSelectedRadar();
    renderSoloCalculator();
    liveMonitor?.refreshCurrency();
  });

  // Reset Session
  el("hc-reset-ledger-btn").addEventListener("click", () => {
    if (isBusy) return;
    autoSpinRemaining = 0;
    activeMinesRound = null;
    account = createInitialAccount({
      soundEnabled: account.soundEnabled,
      turboMode: account.turboMode,
      activeTab: account.activeTab,
    });
    saveAccount();
    renderPaylineOverlay([]);
    renderMinesGrid();
    setSlotMarquee("Session reset to 2,500 free Virtual Hash Credits.");
    renderAccountChrome(true);
  });

  // Modals: Paytable, Missions, Share Card
  el("hc-paytable-btn").addEventListener("click", () => {
    el("hc-modal-backdrop").hidden = false;
    el("hc-modal-close").focus();
  });
  el("hc-slot-paytable-btn").addEventListener("click", () => {
    el("hc-modal-backdrop").hidden = false;
    el("hc-modal-close").focus();
  });
  el("hc-modal-close").addEventListener("click", closeAllModals);

  el("hc-missions-btn").addEventListener("click", () => {
    renderMissionsAndLeaderboard();
    el("hc-missions-backdrop").hidden = false;
    el("hc-missions-close").focus();
  });
  el("hc-missions-close").addEventListener("click", closeAllModals);

  el("hc-share-btn").addEventListener("click", () => {
    drawShareCardCanvas();
    el("hc-share-status").hidden = true;
    el("hc-share-backdrop").hidden = false;
    el("hc-share-close").focus();
  });
  el("hc-share-close").addEventListener("click", closeAllModals);

  ["hc-modal-backdrop", "hc-missions-backdrop", "hc-share-backdrop"].forEach((id) => {
    el(id).addEventListener("click", (e) => {
      if (e.target === el(id)) closeAllModals();
    });
  });

  el("hc-share-download-btn").addEventListener("click", () => {
    drawShareCardCanvas();
    const link = document.createElement("a");
    link.download = `hashcade-rank-${Date.now()}.png`;
    link.href = el("hc-share-canvas").toDataURL("image/png");
    link.click();
    const st = el("hc-share-status");
    st.hidden = false;
    st.textContent = "PNG Share Card downloaded! Ready to post on X, YouTube, or TikTok.";
  });

  el("hc-share-copy-btn").addEventListener("click", async () => {
    const shareUrl = `${window.location.origin}/hashcade`;
    const st = el("hc-share-status");
    st.hidden = false;
    try {
      await navigator.clipboard.writeText(shareUrl);
      st.textContent = `Copied link: ${shareUrl}`;
    } catch {
      st.textContent = `Share link: ${shareUrl}`;
    }
  });

  // Solo Tracker & Calculator Events
  el("hc-tracker-refresh").addEventListener("click", loadSoloTrackerData);
  document.querySelectorAll("[data-solo-preset]").forEach((btn) => {
    btn.addEventListener("click", () => applySoloPreset(btn.dataset.soloPreset));
  });
  el("hc-calc-denom").addEventListener("input", renderSoloCalculator);
  el("hc-calc-cost-btc").addEventListener("input", renderSoloCalculator);

  el("hc-sim-variance-btn").addEventListener("click", () => {
    const pkg = trackerState.packages[trackerState.selectedIndex];
    const denom = pkg?.probabilityDenom || Number(el("hc-calc-denom").value);
    if (!Number.isFinite(denom) || denom < 2) {
      el("hc-sim-variance-out").textContent = "Enter valid 1-in-N odds or sync live packages first.";
      return;
    }
    const sim = simulateSoloBlockHunt(denom, 100);
    el("hc-sim-variance-out").textContent =
      `Monte Carlo Run (100 solo tries @ 1-in-${Math.round(denom).toLocaleString("en-US")}): ` +
      `Found ${sim.hits} block${sim.hits === 1 ? "" : "s"} (${sim.hitRatePct}% observed vs ${sim.chanceAtLeastOnePct}% theoretical ≥1 hit chance).`;
  });
  el("hc-wallet-form").addEventListener("submit", handleWalletLookup);

  // Keyboard shortcuts
  window.addEventListener("keydown", (e) => {
    if (e.key === "Escape") {
      closeAllModals();
      return;
    }
    const anyModalOpen = !el("hc-modal-backdrop").hidden || !el("hc-missions-backdrop").hidden || !el("hc-share-backdrop").hidden;
    const tag = (e.target?.tagName || "").toUpperCase();
    if (e.code === "Space" && !anyModalOpen && !["INPUT", "SELECT", "TEXTAREA", "BUTTON", "A"].includes(tag)) {
      if (account.activeTab === "slots") {
        e.preventDefault();
        autoSpinRemaining = 0;
        handleSlotSpin();
      } else if (account.activeTab === "wheel") {
        e.preventDefault();
        handleWheelSpin();
      } else if (account.activeTab === "plinko") {
        e.preventDefault();
        handlePlinkoDrop();
      }
    }
  });
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", boot);
} else {
  boot();
}
