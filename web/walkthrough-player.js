/**
 * LG Digital — Interactive Short Video & Guided Walkthrough Player
 *
 * DROP-IN REAL VIDEO SUPPORT:
 * When you upload short screen-recording walkthroughs (30–60s) to YouTube, YouTube Shorts,
 * Vimeo, or /videos/*.mp4, simply paste the URL into `videoUrl` below.
 * While `videoUrl` is empty, clicking any card plays an interactive animated step-by-step
 * visual walkthrough automatically so visitors never hit a dead link.
 */

export const WALKTHROUGH_VIDEOS = [
  {
    id: "beginner-5-step",
    badge: "START HERE · 5 STEPS",
    duration: "1:15",
    title: "Beginner's 5-Step Guide (Bank → Exchange → API)",
    summary: "Complete beginner roadmap from online banking to signing up on a regulated exchange, learning how order books work, and connecting a Trade-Only API key safely to LG Digital.",
    videoUrl: "",
    scenes: [
      {
        step: "Step 1 of 5",
        screenTitle: "1. ONLINE BANKING READY",
        screenBadge: "CAD OR USD FUNDING",
        accent: "teal",
        uiLines: [
          { label: "Canada Funding", value: "Interac e-Transfer / Wire", tone: "teal" },
          { label: "US / Global", value: "ACH / SEPA / Bank Wire", tone: "gold" },
          { label: "Safety Rule", value: "Start Small · Enable Bank 2FA", tone: "teal" },
        ],
        caption: "Keep your everyday spending money in your bank. Only move a starter amount you can comfortably learn with into a regulated exchange.",
        tip: "Never share your online banking login or password with any trading app—LG Digital never touches your bank.",
      },
      {
        step: "Step 2 of 5",
        screenTitle: "2. OPEN A CRYPTO EXCHANGE",
        screenBadge: "6 SUPPORTED EXCHANGES",
        accent: "gold",
        uiLines: [
          { label: "Recommended Venues", value: "Kraken · Coinbase · KuCoin · Bitstamp · Gemini", tone: "gold" },
          { label: "Canadian On-Ramp", value: "NDAX (Interac e-Transfer CAD)", tone: "teal" },
          { label: "Security Lock", value: "Turn ON Authenticator App 2FA", tone: "teal" },
        ],
        caption: "Sign up on a regulated crypto exchange, verify your ID (standard KYC), turn on authenticator 2FA, and fund your account from your bank.",
        tip: "Your money stays inside your own exchange account—LG Digital is 100% non-custodial.",
      },
      {
        step: "Step 3 of 5",
        screenTitle: "3. HOW AN EXCHANGE WORKS",
        screenBadge: "ORDER BOOK VS INSTANT BUY",
        accent: "teal",
        uiLines: [
          { label: "Spot Wallet", value: "Holds Your Cash (USD/CAD) & Coins", tone: "teal" },
          { label: "Pro Order Book", value: "Lower Fees Than Quick-Buy Buttons", tone: "gold" },
          { label: "Limit & Market", value: "Buy/Sell Directly With Real Liquidity", tone: "teal" },
        ],
        caption: "A crypto exchange works like a digital stock market: buyers and sellers match on live order books with much lower spreads than basic instant-buy apps.",
        tip: "Using spot order books (or LG Digital's trade-only API) avoids steep hidden instant-buy spreads.",
      },
      {
        step: "Step 4 of 5",
        screenTitle: "4. SIGN UP FOR LG DIGITAL",
        screenBadge: "NON-CUSTODIAL COCKPIT",
        accent: "gold",
        uiLines: [
          { label: "What LG Digital Does", value: "Paper Sandbox · Risk Guards · Alerts · Mining Hub", tone: "gold" },
          { label: "What It Never Does", value: "Never Holds Your Cash or Coins", tone: "teal" },
          { label: "Optional Cloud Sync", value: "Google Sign-In Syncs Watchlists Only", tone: "teal" },
        ],
        caption: "LG Digital is your control cockpit: practice risk-free in Paper Mode first, set stop-loss and drawdown guards, export tax CSVs, and monitor mining rigs.",
        tip: "You can test every chart, alert, and calculator in Paper Mode before connecting any API key.",
      },
      {
        step: "Step 5 of 5",
        screenTitle: "5. CONNECT TRADE-ONLY API",
        screenBadge: "WITHDRAWALS OFF",
        accent: "gold",
        uiLines: [
          { label: "Enable Permissions", value: "Query Balances + Create/Cancel Spot Orders", tone: "teal" },
          { label: "Keep UNCHECKED", value: "Withdrawals & Fund Transfers OFF", tone: "crimson" },
          { label: "Device Encryption", value: "AndroidKeyStore AES-256-GCM Vault", tone: "gold" },
        ],
        caption: "Generate a Trade-Only API Key on your exchange with Withdrawals OFF, scan the QR code into LG Digital, and verify your live balance in seconds.",
        tip: "Because Withdrawals are disabled, your API key can never move funds off your exchange.",
      },
    ],
  },
  {
    id: "paper-start",
    badge: "GUIDE 01 · BEGINNER",
    duration: "0:45",
    title: "Start Risk-Free in Paper Mode",
    summary: "Launch the app, explore live 8-exchange prices, and test simulated trades without risking a dollar or adding API keys.",
    videoUrl: "",
    scenes: [
      {
        step: "Step 1 of 4",
        screenTitle: "HOME · PAPER MODE ACTIVE",
        screenBadge: "SIMULATED $10,000",
        accent: "teal",
        uiLines: [
          { label: "Execution Mode", value: "PAPER (No Real Funds)", tone: "teal" },
          { label: "Display Currency", value: "USD / CAD Live Switch", tone: "gold" },
          { label: "Live Market Feeds", value: "8 Exchanges Streaming", tone: "teal" },
        ],
        caption: "LG Digital automatically starts in Paper Mode so you can explore real charts, prices, and strategies with simulated funds.",
        tip: "Zero API keys and zero exchange sign-in are required to explore the app.",
      },
      {
        step: "Step 2 of 4",
        screenTitle: "8-EXCHANGE COIN PICKER",
        screenBadge: "350+ LIVE PAIRS",
        accent: "gold",
        uiLines: [
          { label: "Search Coins", value: "BTC · ETH · SOL · KAS · XRP", tone: "gold" },
          { label: "Filter Venues", value: "Kraken · Coinbase · KuCoin · Bitstamp · Binance · Gemini · NDAX · dYdX v4", tone: "teal" },
          { label: "One-Tap Actions", value: "Open Chart · Ask AI · Watchlist", tone: "teal" },
        ],
        caption: "Tap any coin picker to search live pairs across all 8 compatible exchanges and filter by venue.",
        tip: "Tap the AI sparkle icon next to any coin to ask plain-English questions with live price context.",
      },
      {
        step: "Step 3 of 4",
        screenTitle: "TRADE DESK · PAPER ORDER",
        screenBadge: "INSTANT FILL",
        accent: "teal",
        uiLines: [
          { label: "Pair Selected", value: "BTC / USD (Spot)", tone: "gold" },
          { label: "Simulated Order", value: "BUY $100.00 Paper", tone: "teal" },
          { label: "Fee & Slippage Sim", value: "10 bps Fee · 5 bps Slip", tone: "teal" },
        ],
        caption: "Place a simulated Buy or Sell order on the Trade Desk and watch your Paper Vault, P&L, and chart update immediately.",
        tip: "Run a quick backtest on any coin before turning on automated rules.",
      },
      {
        step: "Step 4 of 4",
        screenTitle: "READY WHEN YOU ARE",
        screenBadge: "YOU STAY IN CONTROL",
        accent: "gold",
        uiLines: [
          { label: "Paper Practice", value: "Unlimited · Reset Anytime", tone: "teal" },
          { label: "Live Trading", value: "Strictly Optional Opt-In", tone: "gold" },
          { label: "Non-Custodial", value: "Funds Stay on Your Exchange", tone: "teal" },
        ],
        caption: "Stay in Paper Mode as long as you want. Only switch to Live Mode once you are comfortable with every guard.",
        tip: "Next up: see how to connect any of our 8 compatible exchanges in under 60 seconds.",
      },
    ],
  },
  {
    id: "connect-exchanges",
    badge: "GUIDE 02 · 8 EXCHANGES",
    duration: "1:00",
    title: "Connect Any of 8 Exchanges Safely",
    summary: "Create a trade-only API key (Withdrawals OFF) on Kraken, Coinbase, KuCoin, Bitstamp, Binance Spot, Gemini, or NDAX Canada—or sync dYdX v4 read-only.",
    videoUrl: "",
    scenes: [
      {
        step: "Step 1 of 4",
        screenTitle: "CREATE TRADE-ONLY KEY",
        screenBadge: "WITHDRAWALS OFF",
        accent: "gold",
        uiLines: [
          { label: "Supported Venues", value: "Kraken · Coinbase · KuCoin · Bitstamp · Binance · Gemini · NDAX · dYdX v4", tone: "teal" },
          { label: "Enable Permissions", value: "Query Balances + Spot Trade", tone: "teal" },
          { label: "Keep DISABLED", value: "Withdrawals & Transfers OFF", tone: "crimson" },
        ],
        caption: "Log into your exchange portal and create a new API key with Spot Trading enabled and Withdrawals turned OFF.",
        tip: "Disabling withdrawals ensures an API key can never move funds off your exchange account.",
      },
      {
        step: "Step 2 of 4",
        screenTitle: "ON-DEVICE QR SCANNER",
        screenBadge: "100% LOCAL ML KIT",
        accent: "teal",
        uiLines: [
          { label: "Vault → Exchange Config", value: "Tap Scan QR or Paste Keys", tone: "gold" },
          { label: "Auto-Detection", value: "Recognizes Exchange Format", tone: "teal" },
          { label: "Privacy Guarantee", value: "Zero Photos Uploaded", tone: "teal" },
        ],
        caption: "Open Exchange Configuration inside LG Digital and scan your exchange QR code locally—or paste your API Key and Secret.",
        tip: "KuCoin also uses an API Passphrase; all other 5 venues only need Key + Secret.",
      },
      {
        step: "Step 3 of 4",
        screenTitle: "ANDROID HARDWARE VAULT",
        screenBadge: "AES-256-GCM",
        accent: "gold",
        uiLines: [
          { label: "Encryption Engine", value: "AndroidKeyStore AES-256-GCM", tone: "teal" },
          { label: "Cloud Backup", value: "Disabled (Device-Only)", tone: "gold" },
          { label: "Biometric Lock", value: "Fingerprint / Face / PIN", tone: "teal" },
        ],
        caption: "Keys are encrypted immediately using your phone's hardware keystore and never leave your device or sync to any cloud.",
        tip: "Turn on Auto-Lock on Background (15s) in Secure Settings for extra protection.",
      },
      {
        step: "Step 4 of 4",
        screenTitle: "LIVE PING & VERIFY ALL",
        screenBadge: "6 / 6 READY",
        accent: "teal",
        uiLines: [
          { label: "Tap Verify All", value: "Tests Signed HTTPS Auth", tone: "teal" },
          { label: "Latency Telemetry", value: "Real-Time ms Readout", tone: "gold" },
          { label: "1-Tap Wipe", value: "Clear Any Exchange Anytime", tone: "teal" },
        ],
        caption: "Tap Verify All to confirm live latency and signed authentication before routing any real order.",
        tip: "You can switch your active live execution venue anytime on the Trade Desk.",
      },
    ],
  },
  {
    id: "autopilot-guards",
    badge: "GUIDE 03 · RISK CONTROLS",
    duration: "1:00",
    title: "Arm Autopilot, Exit-Only Drawdown & Stop-Loss",
    summary: "Understand Conservative order caps, Exit-Only Drawdown Lock, Live Spread Guard, and Kraken Native Stop-Loss in plain English.",
    videoUrl: "",
    scenes: [
      {
        step: "Step 1 of 4",
        screenTitle: "PICK YOUR RISK PROFILE",
        screenBadge: "START CONSERVATIVE",
        accent: "teal",
        uiLines: [
          { label: "Conservative", value: "$25 Max/Order · Tight Stop", tone: "teal" },
          { label: "Medium", value: "Balanced Cap · Standard Trail", tone: "gold" },
          { label: "Aggressive", value: "Higher Cap · Wider Swing", tone: "gold" },
        ],
        caption: "Choose a Risk Profile that enforces hard per-order dollar caps. Start on Conservative ($25 cap) for your first live test.",
        tip: "You can also set a Quiet Window schedule to pause entries overnight.",
      },
      {
        step: "Step 2 of 4",
        screenTitle: "EXIT-ONLY DRAWDOWN LOCK",
        screenBadge: "CAPITAL PROTECTION",
        accent: "gold",
        uiLines: [
          { label: "When Dip Hits Limit", value: "New Buys Pause Automatically", tone: "crimson" },
          { label: "Protective Exits", value: "Stop-Loss & TP Stay ACTIVE", tone: "teal" },
          { label: "Manual Entries", value: "1-Tap Halt / Resume", tone: "gold" },
        ],
        caption: "If your portfolio dips past your Max Drawdown %, LG Digital pauses new buys automatically while keeping protective Stop-Loss and Take-Profit exits running.",
        tip: "Unlike naive bots that freeze completely, Exit-Only Lock still protects open positions.",
      },
      {
        step: "Step 3 of 4",
        screenTitle: "SPREAD GUARD & NATIVE STOP",
        screenBadge: "EXECUTION SHIELD",
        accent: "teal",
        uiLines: [
          { label: "Live Spread Guard", value: "Skips Wide Bid/Ask Spikes", tone: "teal" },
          { label: "Kraken Native Stop", value: "Rests Stop-Loss on Exchange", tone: "gold" },
          { label: "Real Fill Cost Basis", value: "Tracks True Avg Fill Price", tone: "teal" },
        ],
        caption: "Spread Guard blocks entries during thin liquidity spikes, and on Kraken Pro you can rest a native stop-loss order directly on Kraken's book.",
        tip: "Native exchange stops remain active even if your phone loses internet.",
      },
      {
        step: "Step 4 of 4",
        screenTitle: "BACKGROUND AUTOPILOT",
        screenBadge: "1-TAP PAUSE",
        accent: "gold",
        uiLines: [
          { label: "Foreground Service", value: "Persistent Status Notification", tone: "teal" },
          { label: "Instant Control", value: "1-Tap Pause from Lock Screen", tone: "gold" },
          { label: "Collision Guard", value: "Single-Cycle Execution Lock", tone: "teal" },
        ],
        caption: "Enable Background Autopilot only when you want screen-off monitoring, with an always-visible notification and 1-tap Pause.",
        tip: "Everything logs to your Vault audit trail with timestamps and reasons.",
      },
    ],
  },
  {
    id: "csv-cloud-sync",
    badge: "GUIDE 04 · RECORDS & SYNC",
    duration: "0:30",
    title: "Export CSV Ledger & Optional Cloud Sync",
    summary: "Save clean CSV trade reports using zero-permission Android Save and optionally sync your paper workspace with Google Sign-In.",
    videoUrl: "",
    scenes: [
      {
        step: "Step 1 of 3",
        screenTitle: "VAULT · TRADE LEDGER",
        screenBadge: "AUDIT TRAIL",
        accent: "teal",
        uiLines: [
          { label: "Every Fill Logged", value: "Date · Venue · Pair · Price · P&L", tone: "teal" },
          { label: "Real vs Paper Tags", value: "Clearly Separated Ledgers", tone: "gold" },
          { label: "Live Receipts", value: "Exchange Order ID Recorded", tone: "teal" },
        ],
        caption: "Open the Vault tab anytime to inspect your holdings, open orders, equity metrics, and timestamped trade receipts.",
        tip: "Great for reviewing what worked or sharing records with your accountant.",
      },
      {
        step: "Step 2 of 3",
        screenTitle: "1-TAP CSV EXPORT",
        screenBadge: "ZERO STORAGE PERMS",
        accent: "gold",
        uiLines: [
          { label: "Android Save Picker", value: "Storage Access Framework", tone: "teal" },
          { label: "File Format", value: "Standard .CSV (Excel / Sheets)", tone: "gold" },
          { label: "Permissions Needed", value: "Zero Storage Permissions", tone: "teal" },
        ],
        caption: "Tap Export CSV in Vault to save your complete trade history straight to Downloads or Google Drive—no broad storage permissions requested.",
        tip: "The desktop web desk also supports instant CSV and P&L text report exports.",
      },
      {
        step: "Step 3 of 3",
        screenTitle: "OPTIONAL GOOGLE CLOUD SYNC",
        screenBadge: "KEYS NEVER SYNCED",
        accent: "teal",
        uiLines: [
          { label: "Synced Workspace", value: "Watchlists · Alerts · Paper State", tone: "teal" },
          { label: "Exchange API Keys", value: "Stay 100% Local on Device", tone: "gold" },
          { label: "Full Ownership", value: "Delete Account Anytime", tone: "teal" },
        ],
        caption: "Sign in with Google only if you want watchlists, alerts, and paper settings backed up—your exchange API secrets never leave your phone.",
        tip: "You can permanently wipe local and cloud data anytime from Secure Settings or lg-digital.ca/delete-account.",
      },
    ],
  },
  {
    id: "nicehash-virtual-studio",
    badge: "GUIDE 05 · NICEHASH VIRTUAL",
    duration: "1:00",
    title: "NiceHash Virtual Mining & Live Payout Chart",
    summary: "Switch all calculators to CAD or USD, scan live Hashpower Rentals & EasyMining packages, open direct NiceHash purchase links, and track real-time payout progress.",
    videoUrl: "",
    scenes: [
      {
        step: "Step 1 of 4",
        screenTitle: "CAD / USD CURRENCY SWITCH",
        screenBadge: "NO BTC MATH",
        accent: "gold",
        uiLines: [
          { label: "Display Currency", value: "CAD ($) / USD ($) Toggle", tone: "gold" },
          { label: "Live BTC FX Feed", value: "Auto-Synced Spot Rate", tone: "teal" },
          { label: "Fee Stack Included", value: "3% Buyer + Pool + Create Fee", tone: "teal" },
        ],
        caption: "Open the NiceHash Toolkit on the web or Android app and tap CAD ($) or USD ($). Every rental bid, EasyMining ticket, and payout translates automatically.",
        tip: "BTC reference values still appear underneath every fiat price so you can double-check against NiceHash.",
      },
      {
        step: "Step 2 of 4",
        screenTitle: "SCAN RENTALS & EASYMINING",
        screenBadge: "LIVE API v2",
        accent: "teal",
        uiLines: [
          { label: "Hashpower Rentals", value: "Top 10 Live Algo Spreads", tone: "teal" },
          { label: "EasyMining Packs", value: "Live 1-in-N Odds & EV Score", tone: "gold" },
          { label: "Direct Buy Links", value: "Opens Exact NiceHash Market", tone: "teal" },
        ],
        caption: "Switch between Hashpower Rentals and EasyMining Packages to scan live opportunities, then tap Buy on NiceHash to open that exact marketplace package.",
        tip: "LG Digital is 100% read-only—you always review and approve any order directly inside your own NiceHash account.",
      },
      {
        step: "Step 3 of 4",
        screenTitle: "LIVE PAYOUT LINE CHART",
        screenBadge: "REAL-TIME TRACKER",
        accent: "gold",
        uiLines: [
          { label: "Dual Line Series", value: "Cumulative Payout vs Spend", tone: "teal" },
          { label: "Session Controls", value: "Start · +1h Fast-Forward · Pause", tone: "gold" },
          { label: "Live ROI Telemetry", value: "Net P&L + Progress Bar (CAD/USD)", tone: "teal" },
        ],
        caption: "Launch a virtual mining session with your chosen CAD/USD budget to watch cumulative payout, spend curve, and live net P&L evolve in real time.",
        tip: "Test a 1–6 hour simulated run before funding a real NiceHash order so you know how the 3% buyer fee affects break-even.",
      },
      {
        step: "Step 4 of 4",
        screenTitle: "POOL COMPARE & REAL P&L",
        screenBadge: "VERIFY EVERY ORDER",
        accent: "teal",
        uiLines: [
          { label: "NiceHash vs ViaBTC", value: "Side-by-Side Net Daily Delta", tone: "teal" },
          { label: "Real P&L Ledger", value: "Actual Payout − Full Fee Stack", tone: "gold" },
          { label: "Zero Custody", value: "You Own Every Wallet & Order", tone: "teal" },
        ],
        caption: "After an order finishes, enter your actual pool payout in CAD/USD into the Real P&L calculator to verify true net profit after all fees.",
        tip: "Margins are usually thin after fees—skip bids where theoretical edge sits below 3%.",
      },
    ],
  },
  {
    id: "nicehash-api-workers",
    badge: "GUIDE 06 · NICEHASH API",
    duration: "1:15",
    title: "Connect NiceHash Read-Only API & Rig Monitor",
    summary: "Generate a read-only NiceHash Organization ID + API Key + Secret (Withdrawals & Orders OFF), store it locally in AES-256 hardware encryption, and monitor live rigs.",
    videoUrl: "",
    scenes: [
      {
        step: "Step 1 of 4",
        screenTitle: "NICEHASH API KEY PORTAL",
        screenBadge: "READ-ONLY SCOPE",
        accent: "gold",
        uiLines: [
          { label: "Where to Go", value: "NiceHash → Settings → API Keys", tone: "gold" },
          { label: "Enable ONLY", value: "View Balances + View Mining Rigs", tone: "teal" },
          { label: "Keep DISABLED", value: "Withdrawals & Place Orders OFF", tone: "crimson" },
        ],
        caption: "Inside NiceHash Account Settings, create a new API Key with View-Only mining and balance permissions. Leave Withdrawals, Transfers, and Marketplace Orders unchecked.",
        tip: "Copy your Organization ID shown at the top of the NiceHash API page—NiceHash requires all three values (Org ID, API Key, Secret).",
      },
      {
        step: "Step 2 of 4",
        screenTitle: "IMPORT TO AES-256 VAULT",
        screenBadge: "DEVICE-ONLY STORAGE",
        accent: "teal",
        uiLines: [
          { label: "Android Path", value: "Research → Miner → NiceHash Desk", tone: "teal" },
          { label: "Credentials", value: "Org ID + API Key + API Secret", tone: "gold" },
          { label: "Encryption", value: "AndroidKeyStore AES-256-GCM", tone: "teal" },
        ],
        caption: "Paste your Org ID, API Key, and Secret into the NiceHash Worker Monitor inside LG Digital. Credentials are encrypted inside hardware storage and never leave your phone.",
        tip: "You can tap Clear Credentials anytime to wipe your NiceHash key instantly.",
      },
      {
        step: "Step 3 of 4",
        screenTitle: "LIVE RIG & WORKER MONITOR",
        screenBadge: "REAL-TIME TELEMETRY",
        accent: "gold",
        uiLines: [
          { label: "Active Rigs", value: "Hashrate · Temps · Accepted Speed", tone: "teal" },
          { label: "Profitability", value: "Daily Est. in CAD / USD + BTC", tone: "gold" },
          { label: "Offline Detection", value: "Instant Dropped-Worker Flag", tone: "crimson" },
        ],
        caption: "Tap Sync Workers to view live rig status, accepted hashrate, unpaid BTC balance, and projected 24-hour earnings translated into CAD or USD.",
        tip: "Pair with your local electricity rate ($/kWh) to see true net daily profit after power costs.",
      },
      {
        step: "Step 4 of 4",
        screenTitle: "PROFITABILITY ALERTS",
        screenBadge: "SMART WATCHDOG",
        accent: "teal",
        uiLines: [
          { label: "Pool Spread Alert", value: "Ping When Pool Beats NiceHash", tone: "teal" },
          { label: "No Auto-Switching", value: "100% Manual Operator Control", tone: "gold" },
          { label: "Play-Safe Design", value: "Zero On-Device Mining", tone: "teal" },
        ],
        caption: "Set custom daily profit or pool-spread alerts so you get notified if NiceHash paying rates spike above direct pool mining—or vice versa.",
        tip: "Next up: track 2Miners pools and workers with zero API keys needed!",
      },
    ],
  },
  {
    id: "viabtc-top-pools",
    badge: "GUIDE 07 · VIABTC & TOP POOLS",
    duration: "1:00",
    title: "ViaBTC, Biggest Global Pools & 2Miners Setup",
    summary: "Compare the world's biggest best-payout pools first (Foundry USA, AntPool, ViaBTC, F2Pool, NiceHash), configure ViaBTC stratum + LTC/DOGE merged mining, and track 2Miners altcoin workers.",
    videoUrl: "",
    scenes: [
      {
        step: "Step 1 of 4",
        screenTitle: "BIGGEST POOLS RANKED FIRST",
        screenBadge: "TIER-1 PAYOUTS",
        accent: "gold",
        uiLines: [
          { label: "Top Global Share", value: "Foundry USA · AntPool · ViaBTC · F2Pool", tone: "gold" },
          { label: "Live API Feeds", value: "ViaBTC · NiceHash · 2Miners Streaming", tone: "teal" },
          { label: "Best Payout Sort", value: "CAD / USD Net After Pool Fees", tone: "teal" },
        ],
        caption: "Open Top Pools (ViaBTC) or Payout Movers to rank the world's largest, highest-payout mining pools first—so you always compare top-tier FPPS/PPS+ rates before pointing hashrate.",
        tip: "Foundry USA, AntPool, ViaBTC, and F2Pool together mine over 75% of global Bitcoin blocks, minimizing variance.",
      },
      {
        step: "Step 2 of 4",
        screenTitle: "VIABTC LIVE MULTI-COIN HUB",
        screenBadge: "LTC + DOGE MERGED",
        accent: "teal",
        uiLines: [
          { label: "BTC Stratum", value: "stratum+tcp://btc.viabtc.io:3333", tone: "teal" },
          { label: "Scrypt Merged", value: "ltc.viabtc.io:3333 (Free DOGE!)", tone: "gold" },
          { label: "Payout Modes", value: "2% PPLNS · 4% PPS+ · Hourly Convert", tone: "teal" },
        ],
        caption: "Point your ASIC worker string at ViaBTC's regional stratum URL and select PPS+ for steady daily payouts or PPLNS for lower 2% fees—plus automatic merged DOGE rewards on Scrypt.",
        tip: "Use the live NiceHash vs ViaBTC Compare card right below to check which pays higher net CAD/USD today.",
      },
      {
        step: "Step 3 of 4",
        screenTitle: "FOUNDRY · ANTPOOL · F2POOL",
        screenBadge: "COMPARE EVERY FEE",
        accent: "gold",
        uiLines: [
          { label: "Foundry USA", value: "#1 BTC Share · 0–1% Institutional FPPS", tone: "gold" },
          { label: "AntPool & F2Pool", value: "Top BTC · LTC/DOGE · KAS · ETC Payouts", tone: "teal" },
          { label: "Luxor & Braiins", value: "North America FPPS & Stratum V2", tone: "teal" },
        ],
        caption: "Check net payouts side-by-side across Foundry USA, AntPool, ViaBTC, F2Pool, NiceHash, SpiderPool, Luxor, and Braiins Pool—all converted to CAD or USD automatically.",
        tip: "Watch both pool fee % and merged-mining bonuses: a 1–2% fee gap adds up to hundreds of dollars per rig each year.",
      },
      {
        step: "Step 4 of 4",
        screenTitle: "2MINERS ALTCOIN TRACKER",
        screenBadge: "ZERO API KEYS",
        accent: "teal",
        uiLines: [
          { label: "Altcoin Coverage", value: "ZEC · KAS · ETC · RVN · ERG · FLUX · CKB", tone: "teal" },
          { label: "Public Wallet Only", value: "Paste Payout Address — Auto-Saved", tone: "gold" },
          { label: "Live Telemetry", value: "Online Workers · 64-Blk Luck · 24h CAD", tone: "teal" },
        ],
        caption: "Mining ZEC, RVN, ERG, or FLUX on 2Miners? Keep 2Miners right alongside the Tier-1 pools—paste your public address to track live workers and 64-block luck with zero API keys.",
        tip: "Never paste a seed phrase or private key—public wallet tracking only ever uses your receiving payout address.",
      },
    ],
  },
  {
    id: "asic-fleet-movers",
    badge: "GUIDE 08 · ASICS & FLEET",
    duration: "1:00",
    title: "Payout Movers, 47 ASICs & My Fleet ROI",
    summary: "Scan real-time Top Gainers & Losers across 10 pools, sort 47 flagship ASICs by Fastest ROI and break-even $/kWh, and stress-test your custom rig fleet.",
    videoUrl: "",
    scenes: [
      {
        step: "Step 1 of 4",
        screenTitle: "DAILY PAYOUT MOVERS",
        screenBadge: "10 MAJOR POOLS",
        accent: "gold",
        uiLines: [
          { label: "Live Feeds", value: "NiceHash · 2Miners · ViaBTC + 7 Pools", tone: "teal" },
          { label: "Quick Filters", value: "Top Gainers · Top Losers · Highest", tone: "gold" },
          { label: "Auto-Refresh", value: "30-Second Live Ticker Toggle", tone: "teal" },
        ],
        caption: "Open Payout Movers to see which mining algorithms and pools are surging or dropping over the last 24 hours—just like a real-time coin gainers & losers board.",
        tip: "Spot sudden Scrypt, Equihash, or kHeavyHash payout spikes immediately in CAD or USD.",
      },
      {
        step: "Step 2 of 4",
        screenTitle: "47-RIG TOP ASICS LIST",
        screenBadge: "SEARCH & FASTEST ROI",
        accent: "teal",
        uiLines: [
          { label: "Hardware Catalog", value: "47 Flagship Air · Hydro · Home Rigs", tone: "teal" },
          { label: "Sort Modes", value: "Net Profit · Fastest ROI · J/TH", tone: "gold" },
          { label: "Key Metrics", value: "Payback Days + Break-Even $/kWh", tone: "teal" },
        ],
        caption: "Filter all 47 ASIC miners by search term, algorithm, or your exact electricity cost ($/kWh). Sort by Fastest ROI to see shortest payback periods first.",
        tip: "Watch the Break-Even $/kWh readout—if your utility rate exceeds it, that machine runs at a net daily loss.",
      },
      {
        step: "Step 3 of 4",
        screenTitle: "1-TAP + MY FLEET BUILDER",
        screenBadge: "240V BREAKER MATH",
        accent: "gold",
        uiLines: [
          { label: "Build Your Farm", value: "Tap + My Fleet on Any ASIC Model", tone: "gold" },
          { label: "Power Planning", value: "Total kW + 240V Breaker Amps", tone: "teal" },
          { label: "Combined P&L", value: "Daily · Monthly · Yearly Net (CAD/USD)", tone: "teal" },
        ],
        caption: "Tap + My Fleet on any machine to stack multiple units, adjust quantities, and calculate combined revenue, power bill, blended ROI days, and 240V circuit amps.",
        tip: "Always size continuous mining loads to 80% of breaker rating (e.g., max 24A continuous on a 30A 240V circuit).",
      },
      {
        step: "Step 4 of 4",
        screenTitle: "ELECTRICITY STRESS TEST",
        screenBadge: "$0.04 – $0.20 / kWh",
        accent: "teal",
        uiLines: [
          { label: "Stress Curve", value: "Instant Net Profit Across 9 Rates", tone: "teal" },
          { label: "Risk Check", value: "See Exact Rate Where Profit Flips", tone: "gold" },
          { label: "Saved Locally", value: "Fleet Persists Between Sessions", tone: "teal" },
        ],
        caption: "Inspect the built-in Electricity Rate Stress-Test Chart to see how your entire fleet holds up from $0.04/kWh industrial power up to $0.20/kWh residential rates.",
        tip: "Pair high-efficiency hydro or quiet home units with off-peak power plans to maximize annual ROI.",
      },
    ],
  },
];

function parseEmbedUrl(rawUrl) {
  const trimmed = String(rawUrl || "").trim();
  if (!trimmed) return null;
  try {
    const u = new URL(trimmed, window.location.origin);
    const host = u.hostname.replace(/^www\./, "").toLowerCase();
    if (host === "youtube.com" || host === "m.youtube.com") {
      if (u.pathname.startsWith("/shorts/")) {
        const id = u.pathname.split("/")[2];
        if (id) return { type: "iframe", src: `https://www.youtube-nocookie.com/embed/${encodeURIComponent(id)}?autoplay=1&rel=0` };
      }
      const id = u.searchParams.get("v");
      if (id) return { type: "iframe", src: `https://www.youtube-nocookie.com/embed/${encodeURIComponent(id)}?autoplay=1&rel=0` };
      if (u.pathname.startsWith("/embed/")) {
        return { type: "iframe", src: trimmed };
      }
    }
    if (host === "youtu.be") {
      const id = u.pathname.replace(/^\//, "").split("/")[0];
      if (id) return { type: "iframe", src: `https://www.youtube-nocookie.com/embed/${encodeURIComponent(id)}?autoplay=1&rel=0` };
    }
    if (host === "vimeo.com") {
      const id = u.pathname.replace(/^\//, "").split("/")[0];
      if (/^\d+$/.test(id)) return { type: "iframe", src: `https://player.vimeo.com/video/${id}?autoplay=1` };
    }
    if (/\.(mp4|webm|ogg)(\?|$)/i.test(u.pathname)) {
      return { type: "video", src: u.href };
    }
  } catch {
    return null;
  }
  return null;
}

function createEl(tag, className, text) {
  const el = document.createElement(tag);
  if (className) el.className = className;
  if (text !== undefined) el.textContent = text;
  return el;
}

function ensureModal() {
  let modal = document.getElementById("walkthrough-player-modal");
  if (modal) return modal;

  modal = document.createElement("div");
  modal.id = "walkthrough-player-modal";
  modal.className = "modal-backdrop";
  modal.setAttribute("role", "dialog");
  modal.setAttribute("aria-modal", "true");
  modal.setAttribute("aria-labelledby", "wt-modal-title");
  modal.hidden = true;

  modal.innerHTML = `
    <div class="modal-card modal-lg wt-modal-card">
      <div class="modal-header">
        <div>
          <p id="wt-modal-badge" class="eyebrow">INTERACTIVE VIDEO GUIDE</p>
          <h3 id="wt-modal-title">Walkthrough</h3>
        </div>
        <button type="button" id="wt-close-btn" class="icon-close" aria-label="Close walkthrough player">&times;</button>
      </div>
      <div id="wt-modal-body" class="wt-modal-body"></div>
      <div class="wt-modal-footer">
        <div class="wt-footer-left">
          <button type="button" id="wt-prev-btn" class="btn btn-ghost btn-sm">Prev</button>
          <button type="button" id="wt-play-btn" class="btn btn-teal btn-sm">Pause</button>
          <button type="button" id="wt-next-btn" class="btn btn-gold btn-sm">Next Step</button>
        </div>
        <div id="wt-switcher" class="wt-switcher" aria-label="Switch video guide"></div>
      </div>
    </div>
  `;
  document.body.appendChild(modal);
  return modal;
}

export function initWalkthroughPlayer() {
  const triggers = document.querySelectorAll("[data-walkthrough-id]");
  if (!triggers.length) return;

  const modal = ensureModal();
  const badgeEl = modal.querySelector("#wt-modal-badge");
  const titleEl = modal.querySelector("#wt-modal-title");
  const bodyEl = modal.querySelector("#wt-modal-body");
  const closeBtn = modal.querySelector("#wt-close-btn");
  const prevBtn = modal.querySelector("#wt-prev-btn");
  const playBtn = modal.querySelector("#wt-play-btn");
  const nextBtn = modal.querySelector("#wt-next-btn");
  const switcherEl = modal.querySelector("#wt-switcher");

  let activeGuide = null;
  let sceneIndex = 0;
  let playing = true;
  let timerId = null;

  function stopTimer() {
    if (timerId) {
      window.clearInterval(timerId);
      timerId = null;
    }
  }

  function startTimer() {
    stopTimer();
    if (!activeGuide || parseEmbedUrl(activeGuide.videoUrl) || !playing) return;
    timerId = window.setInterval(() => {
      if (!activeGuide) return;
      if (sceneIndex < activeGuide.scenes.length - 1) {
        sceneIndex += 1;
        renderActive();
      } else {
        playing = false;
        stopTimer();
        renderControls();
      }
    }, 5500);
  }

  function renderControls() {
    if (!activeGuide) return;
    const isEmbed = Boolean(parseEmbedUrl(activeGuide.videoUrl));
    prevBtn.hidden = isEmbed;
    playBtn.hidden = isEmbed;
    nextBtn.hidden = isEmbed;
    if (!isEmbed) {
      prevBtn.disabled = sceneIndex === 0;
      playBtn.textContent = playing ? "Pause" : (sceneIndex >= activeGuide.scenes.length - 1 ? "Replay" : "Play");
      nextBtn.textContent = sceneIndex >= activeGuide.scenes.length - 1 ? "Restart" : "Next Step";
    }
  }

  function renderSwitcher() {
    switcherEl.innerHTML = "";
    WALKTHROUGH_VIDEOS.forEach((guide, i) => {
      const btn = createEl("button", `preset-chip${activeGuide && guide.id === activeGuide.id ? " active" : ""}`, `0${i + 1}`);
      btn.type = "button";
      btn.title = guide.title;
      btn.setAttribute("aria-label", `Play ${guide.title}`);
      btn.addEventListener("click", () => openGuide(guide.id));
      switcherEl.appendChild(btn);
    });
  }

  function renderActive() {
    if (!activeGuide) return;
    badgeEl.textContent = `${activeGuide.badge} · ${activeGuide.duration}`;
    titleEl.textContent = activeGuide.title;
    bodyEl.innerHTML = "";

    const embed = parseEmbedUrl(activeGuide.videoUrl);
    if (embed) {
      const frameWrap = createEl("div", "wt-video-embed");
      if (embed.type === "iframe") {
        const iframe = document.createElement("iframe");
        iframe.src = embed.src;
        iframe.title = activeGuide.title;
        iframe.allow = "accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture";
        iframe.allowFullscreen = true;
        frameWrap.appendChild(iframe);
      } else {
        const video = document.createElement("video");
        video.src = embed.src;
        video.controls = true;
        video.playsInline = true;
        video.autoplay = true;
        frameWrap.appendChild(video);
      }
      bodyEl.appendChild(frameWrap);
      bodyEl.appendChild(createEl("p", "wt-embed-summary", activeGuide.summary));
      renderControls();
      renderSwitcher();
      return;
    }

    const scene = activeGuide.scenes[sceneIndex];
    const progressWrap = createEl("div", "wt-progress-track");
    activeGuide.scenes.forEach((sc, idx) => {
      const seg = createEl("button", `wt-progress-seg${idx < sceneIndex ? " done" : ""}${idx === sceneIndex ? " active" : ""}`);
      seg.type = "button";
      seg.setAttribute("aria-label", `Jump to ${sc.step}`);
      seg.addEventListener("click", () => {
        sceneIndex = idx;
        renderActive();
        startTimer();
      });
      progressWrap.appendChild(seg);
    });
    bodyEl.appendChild(progressWrap);

    const stage = createEl("div", "wt-stage");

    // Left: Styled Android phone mockup frame for the current scene
    const phone = createEl("div", `wt-phone-preview accent-${scene.accent}`);
    const phoneTop = createEl("div", "wt-phone-top");
    phoneTop.appendChild(createEl("span", "wt-phone-step", scene.step));
    phoneTop.appendChild(createEl("span", "wt-phone-badge", scene.screenBadge));
    phone.appendChild(phoneTop);
    phone.appendChild(createEl("div", "wt-phone-screen-title", scene.screenTitle));

    const linesWrap = createEl("div", "wt-phone-lines");
    scene.uiLines.forEach(item => {
      const row = createEl("div", "wt-phone-row");
      row.appendChild(createEl("span", "wt-phone-label", item.label));
      row.appendChild(createEl("strong", `wt-phone-val tone-${item.tone}`, item.value));
      linesWrap.appendChild(row);
    });
    phone.appendChild(linesWrap);
    stage.appendChild(phone);

    // Right: Plain-English caption + tip
    const info = createEl("div", "wt-scene-info");
    info.appendChild(createEl("span", "wt-scene-kicker", `${scene.step} · INTERACTIVE WALKTHROUGH`));
    info.appendChild(createEl("h4", "wt-scene-heading", scene.screenTitle));
    info.appendChild(createEl("p", "wt-scene-caption", scene.caption));

    const tipBox = createEl("div", "wt-tip-box");
    tipBox.appendChild(createEl("strong", "", "Pro Tip"));
    tipBox.appendChild(createEl("p", "", scene.tip));
    info.appendChild(tipBox);

    stage.appendChild(info);
    bodyEl.appendChild(stage);

    renderControls();
    renderSwitcher();
  }

  function openGuide(id) {
    const found = WALKTHROUGH_VIDEOS.find(v => v.id === id) || WALKTHROUGH_VIDEOS[0];
    activeGuide = found;
    sceneIndex = 0;
    playing = true;
    modal.hidden = false;
    document.body.style.overflow = "hidden";
    renderActive();
    startTimer();
    closeBtn.focus();
  }

  function closeModal() {
    stopTimer();
    modal.hidden = true;
    bodyEl.innerHTML = "";
    document.body.style.overflow = "";
    activeGuide = null;
  }

  triggers.forEach(el => {
    el.addEventListener("click", event => {
      event.preventDefault();
      openGuide(el.getAttribute("data-walkthrough-id"));
    });
  });

  closeBtn.addEventListener("click", closeModal);
  modal.addEventListener("click", event => {
    if (event.target === modal) closeModal();
  });
  document.addEventListener("keydown", event => {
    if (event.key === "Escape" && !modal.hidden) closeModal();
  });

  prevBtn.addEventListener("click", () => {
    if (!activeGuide || sceneIndex <= 0) return;
    sceneIndex -= 1;
    renderActive();
    startTimer();
  });

  nextBtn.addEventListener("click", () => {
    if (!activeGuide) return;
    if (sceneIndex < activeGuide.scenes.length - 1) {
      sceneIndex += 1;
    } else {
      sceneIndex = 0;
      playing = true;
    }
    renderActive();
    startTimer();
  });

  playBtn.addEventListener("click", () => {
    if (!activeGuide) return;
    if (!playing && sceneIndex >= activeGuide.scenes.length - 1) {
      sceneIndex = 0;
      playing = true;
      renderActive();
      startTimer();
      return;
    }
    playing = !playing;
    if (playing) startTimer();
    else stopTimer();
    renderControls();
  });

  // Hydrate optional real YouTube Shorts / Vimeo / MP4 URLs from Render env vars via /api/affiliates
  fetch("/api/affiliates", { headers: { accept: "application/json" } })
    .then(res => (res.ok ? res.json() : null))
    .then(data => {
      if (!Array.isArray(data?.walkthroughVideos)) return;
      for (const remote of data.walkthroughVideos) {
        if (!remote?.id || !remote?.affiliateActive || typeof remote.url !== "string") continue;
        if (!/^https:\/\//i.test(remote.url)) continue;
        const target = WALKTHROUGH_VIDEOS.find(v => v.id === remote.id);
        if (target) target.videoUrl = remote.url;
      }
      if (activeGuide && !modal.hidden) {
        renderActive();
      }
    })
    .catch(() => {
      // Keep interactive animated walkthroughs as seamless fallback
    });
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", initWalkthroughPlayer);
} else {
  initWalkthroughPlayer();
}
