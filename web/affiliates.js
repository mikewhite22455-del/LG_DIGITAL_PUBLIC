/**
 * LG Digital — 8-Exchange, Crypto Tax & Hardware Cold-Storage Partner Hub
 *
 * HOW TO ACTIVATE YOUR AFFILIATE LINKS ON LG-DIGITAL.CA:
 * Option A (Recommended — Zero Code Edits):
 *   Set any of these environment variables in Render -> lg-digital-ca -> Environment:
 *     Exchanges: KRAKEN_AFFILIATE_URL, COINBASE_AFFILIATE_URL, KUCOIN_AFFILIATE_URL,
 *                BITSTAMP_AFFILIATE_URL, BINANCE_AFFILIATE_URL, GEMINI_AFFILIATE_URL,
 *                NDAX_AFFILIATE_URL, DYDX_AFFILIATE_URL
 *     Tax:       KOINLY_AFFILIATE_URL, COINTRACKER_AFFILIATE_URL, AWAKEN_AFFILIATE_URL
 *     Wallets:   LEDGER_AFFILIATE_URL, TREZOR_AFFILIATE_URL
 *     Mining:    F2POOL_AFFILIATE_URL, VIABTC_AFFILIATE_URL, BRAIINS_AFFILIATE_URL,
 *                COMPASS_MINING_AFFILIATE_URL, SIMPLE_MINING_AFFILIATE_URL
 *   The server exposes them live via /api/affiliates and this module wires every button automatically.
 *
 * Option B (Direct Fallback):
 *   Paste any approved https:// affiliate URL directly into `affiliateUrl` below.
 */

export const AFFILIATE_DISCLOSURE =
  "Partner Disclosure: Some exchange signup links on lg-digital.ca may be affiliate partner links. LG Digital may earn a referral commission at no extra cost to you when you open an account. Always create trade-only API keys with Withdrawals disabled.";

export const TAX_WALLET_DISCLOSURE =
  "Partner Disclosure: Some crypto tax software and hardware wallet links may be affiliate links. LG Digital may earn a commission at no extra cost to you. Informational tools only — not tax, legal, or financial advice.";

export const MINING_PARTNER_DISCLOSURE =
  "Partner Disclosure: Some mining pool and ASIC colocation hosting links on lg-digital.ca may be affiliate partner links. LG Digital may earn a referral commission at no extra cost to you. Mining output varies with network difficulty, coin prices, and electricity rates.";

export const SECURITY_ONRAMP_DISCLOSURE =
  "Partner Disclosure: Some Canadian on-ramp, hardware security, VPN, and charting links on lg-digital.ca may be affiliate partner links. LG Digital may earn a commission at no extra cost to you. Non-custodial software only — not financial, legal, or investment advice.";

export const DEFAULT_EXCHANGE_PARTNERS = [
  {
    id: "kraken",
    name: "Kraken Pro",
    badge: "NATIVE STOP-LOSS · CAD & USD",
    highlight: "Supports native exchange stop-loss orders, CAD & USD spot pairs, and deep North American liquidity.",
    scopeHint: "API Scope: Query + Create/Cancel Orders · Withdrawals OFF",
    officialUrl: "https://www.kraken.com/sign-up",
    affiliateUrl: "",
  },
  {
    id: "coinbase",
    name: "Coinbase Advanced",
    badge: "REGULATED US & CANADA",
    highlight: "Publicly traded exchange with fast CAD/USD bank funding and Advanced Trade API support.",
    scopeHint: "API Scope: View + Spot Trade · Transfers OFF",
    officialUrl: "https://www.coinbase.com/signup",
    affiliateUrl: "",
  },
  {
    id: "kucoin",
    name: "KuCoin Spot",
    badge: "700+ ALTCOINS · INCLUDES KAS",
    highlight: "Huge altcoin catalog including Kaspa (KAS/USDT) and fast global spot liquidity.",
    scopeHint: "API Scope: General + Spot Trade · Withdrawals OFF",
    officialUrl: "https://www.kucoin.com/ucenter/signup",
    affiliateUrl: "",
  },
  {
    id: "bitstamp",
    name: "Bitstamp",
    badge: "EST. 2011 · REGULATED SPOT",
    highlight: "One of the longest-running regulated exchanges with transparent USD & EUR spot books.",
    scopeHint: "API Scope: Balance + Market Orders · Withdrawals OFF",
    officialUrl: "https://www.bitstamp.net/onboarding/register/account-type",
    affiliateUrl: "",
  },
  {
    id: "binance",
    name: "Binance Spot",
    badge: "HIGH GLOBAL VOLUME",
    highlight: "Tightest global USDT/USDC spot spreads and hundreds of high-liquidity trading pairs.",
    scopeHint: "API Scope: Read + Spot Trading · Withdrawals OFF",
    officialUrl: "https://accounts.binance.com/register",
    affiliateUrl: "",
  },
  {
    id: "gemini",
    name: "Gemini",
    badge: "SOC 2 CUSTODY · US & CANADA",
    highlight: "Regulated spot exchange with strict Trader-only API scopes and clean USD spot pairs.",
    scopeHint: "API Scope: Auditor + Trader · Fund Management OFF",
    officialUrl: "https://exchange.gemini.com/register",
    affiliateUrl: "",
  },
  {
    id: "ndax",
    name: "NDAX Canada",
    badge: "CANADIAN CAD · 0.2% SPOT",
    highlight: "FINTRAC-registered Canadian exchange with fast Interac e-Transfer CAD deposits and AlphaPoint spot API.",
    scopeHint: "API Scope: User ID + Trading Key/Secret · Withdrawals OFF",
    officialUrl: "https://ndax.io/",
    affiliateUrl: "",
  },
  {
    id: "dydx",
    name: "dYdX v4",
    badge: "ON-CHAIN PERPS · NON-CUSTODIAL",
    highlight: "Decentralized Cosmos perpetuals orderbook with read-only dydx1... on-chain equity sync (zero seed phrases).",
    scopeHint: "Wallet Sync: Public dydx1... Address + Subaccount # (Sign on dydx.trade)",
    officialUrl: "https://dydx.trade/",
    affiliateUrl: "",
  },
];

export const DEFAULT_TAX_PARTNERS = [
  {
    id: "koinly",
    name: "Koinly",
    badge: "CRA (CANADA) & IRS",
    highlight: "Upload your LG Digital CSV export or read-only exchange feeds for instant capital gains & ACB tax reports.",
    ctaLabel: "Try Koinly Tax ↗",
    officialUrl: "https://koinly.io/",
    affiliateUrl: "",
  },
  {
    id: "cointracker",
    name: "CoinTracker",
    badge: "AUTO CSV & PORTFOLIO",
    highlight: "Import spot trades, track cost basis across all 8 exchanges, and preview tax-loss harvesting opportunities.",
    ctaLabel: "Open CoinTracker ↗",
    officialUrl: "https://www.cointracker.io/",
    affiliateUrl: "",
  },
  {
    id: "awaken",
    name: "Awaken Tax",
    badge: "SPOT + ON-CHAIN DEFI",
    highlight: "Modern crypto tax filing built for active spot & DEX traders with clean CSV imports.",
    ctaLabel: "Explore Awaken Tax ↗",
    officialUrl: "https://awaken.tax/",
    affiliateUrl: "",
  },
];

export const DEFAULT_WALLET_PARTNERS = [
  {
    id: "ledger",
    name: "Ledger",
    badge: "HARDWARE COLD STORAGE",
    highlight: "Sweep long-term trading profits off exchanges into Secure Element offline custody, then track public addresses in LG Digital Vault.",
    ctaLabel: "Shop Official Ledger ↗",
    officialUrl: "https://shop.ledger.com/",
    affiliateUrl: "",
  },
  {
    id: "trezor",
    name: "Trezor",
    badge: "OPEN-SOURCE SELF-CUSTODY",
    highlight: "Open-source Bitcoin and multi-coin hardware wallets with offline signing — pair with LG Digital's Watch-Only Cold Wallet tracker.",
    ctaLabel: "Shop Official Trezor ↗",
    officialUrl: "https://trezor.io/",
    affiliateUrl: "",
  },
];

export const DEFAULT_MINING_POOL_PARTNERS = [
  {
    id: "f2pool",
    name: "F2Pool",
    badge: "BTC · KAS · LTC + DOGE",
    highlight: "Top global Proof-of-Work mining pool supporting SHA-256 Bitcoin, kHeavyHash Kaspa, and merged Scrypt LTC+DOGE payouts.",
    ctaLabel: "Join F2Pool ↗",
    officialUrl: "https://www.f2pool.com/",
    affiliateUrl: "",
  },
  {
    id: "viabtc",
    name: "ViaBTC",
    badge: "HOURLY PAYOUTS · AUTO-CONVERT",
    highlight: "Flexible PPS+/PPLNS pool with hourly settlement, merged LTC/DOGE mining, and built-in auto-conversion to USDT or BTC.",
    ctaLabel: "Join ViaBTC Pool ↗",
    officialUrl: "https://www.viabtc.com/",
    affiliateUrl: "",
  },
  {
    id: "braiins",
    name: "Braiins Pool",
    badge: "0% FEE W/ BRAIINS OS+",
    highlight: "The world's oldest Bitcoin mining pool — unlock 0% pool fees and efficiency autotuning when paired with Braiins OS+ firmware.",
    ctaLabel: "Open Braiins Pool ↗",
    officialUrl: "https://braiins.com/pool",
    affiliateUrl: "",
  },
  {
    id: "luxor",
    name: "Luxor Mining & LuxOS",
    badge: "NORTH AMERICA · FPPS",
    highlight: "North American FPPS Bitcoin and Kaspa mining pool paired with LuxOS efficiency firmware and hashprice tools.",
    ctaLabel: "Explore Luxor Pool ↗",
    officialUrl: "https://luxor.tech/",
    affiliateUrl: "",
  },
  {
    id: "nicehash",
    name: "NiceHash Marketplace",
    badge: "4H BTC PAYOUTS · QUICKMINER",
    highlight: "Hashpower marketplace and QuickMiner/ASIC platform with 4-hour Bitcoin payouts — integrates directly with LG Digital's built-in Portal & Profit Optimizer.",
    ctaLabel: "Open NiceHash ↗",
    officialUrl: "https://www.nicehash.com/",
    affiliateUrl: "",
  },
  {
    id: "hiveos",
    name: "HiveOS Fleet Manager",
    badge: "ASIC & GPU FARM OS",
    highlight: "Monitor ASIC temperatures, hashrate watchdogs, and remote bulk firmware upgrades across home or hosted farms.",
    ctaLabel: "Open HiveOS ↗",
    officialUrl: "https://hiveon.com/os/",
    affiliateUrl: "",
  },
];

export const DEFAULT_ASIC_HOSTING_PARTNERS = [
  {
    id: "compass_mining",
    name: "Compass Mining",
    badge: "TURNKEY NORTH AMERICA",
    highlight: "Host ASIC miners in vetted North American data centers with industrial power rates — no home 240V electrical work or fan noise.",
    ctaLabel: "Explore Compass Hosting ↗",
    officialUrl: "https://compassmining.io/",
    affiliateUrl: "",
  },
  {
    id: "simple_mining",
    name: "Simple Mining",
    badge: "MANAGED US COLOCATION",
    highlight: "Turnkey US ASIC colocation with transparent all-in kWh pricing, onsite maintenance technicians, and remote uptime dashboards.",
    ctaLabel: "Explore Simple Mining ↗",
    officialUrl: "https://simplemining.io/",
    affiliateUrl: "",
  },
  {
    id: "dcentral",
    name: "D-Central Technologies",
    badge: "CANADA · BITAXE & REPAIRS",
    highlight: "Canadian home-mining specialists offering Bitaxe solo miners, quiet space-heater kits, and hashboard repair services.",
    ctaLabel: "Visit D-Central Canada ↗",
    officialUrl: "https://d-central.tech/",
    affiliateUrl: "",
  },
];

export const DEFAULT_CANADIAN_ONRAMP_PARTNERS = [
  {
    id: "ndax",
    name: "NDAX (Canada)",
    badge: "FINTRAC · INTERAC 0.2%",
    highlight: "Canadian-regulated CAD crypto platform with fast Interac e-Transfer funding and flat 0.2% spot trading fees.",
    ctaLabel: "Open NDAX Canada ↗",
    officialUrl: "https://ndax.io/",
    affiliateUrl: "",
  },
  {
    id: "bull_bitcoin",
    name: "Bull Bitcoin",
    badge: "NON-CUSTODIAL CAD BTC",
    highlight: "Canadian Bitcoin-only non-custodial brokerage — fund with Interac e-Transfer and settle directly to your own cold wallet.",
    ctaLabel: "Explore Bull Bitcoin ↗",
    officialUrl: "https://www.bullbitcoin.com/",
    affiliateUrl: "",
  },
  {
    id: "newton",
    name: "Newton Crypto",
    badge: "REGULATED CANADA · CAD",
    highlight: "Canadian CIRO-regulated CAD on-ramp with instant Interac e-Transfer deposits and clean spot liquidity.",
    ctaLabel: "Open Newton Canada ↗",
    officialUrl: "https://www.newton.co/",
    affiliateUrl: "",
  },
];

export const DEFAULT_OPSEC_PARTNERS = [
  {
    id: "coldcard",
    name: "Coinkite Coldcard",
    badge: "AIR-GAPPED · CANADIAN",
    highlight: "Canadian-engineered air-gapped Bitcoin signing hardware and fireproof Seedplate titanium/steel seed backups.",
    ctaLabel: "Shop Coinkite Store ↗",
    officialUrl: "https://store.coinkite.com/",
    affiliateUrl: "",
  },
  {
    id: "tangem",
    name: "Tangem Wallet",
    badge: "NFC COLD CARDS · EAL6+",
    highlight: "Slim tap-to-sign NFC cold-storage cards built for mobile crypto holders — no batteries or cables required.",
    ctaLabel: "Shop Tangem Cards ↗",
    officialUrl: "https://tangem.com/",
    affiliateUrl: "",
  },
  {
    id: "yubikey",
    name: "Yubico YubiKey",
    badge: "HARDWARE FIDO2 2FA",
    highlight: "Replace vulnerable SMS 2FA with physical hardware security keys on your Kraken, Coinbase, and primary email accounts.",
    ctaLabel: "Get Official YubiKey ↗",
    officialUrl: "https://www.yubico.com/",
    affiliateUrl: "",
  },
  {
    id: "proton_vpn",
    name: "Proton VPN",
    badge: "AUDITED SWISS OPSEC",
    highlight: "Open-source Swiss VPN with strict no-logs policy to shield exchange API sessions when traveling or on public Wi-Fi.",
    ctaLabel: "Get Proton VPN ↗",
    officialUrl: "https://protonvpn.com/",
    affiliateUrl: "",
  },
];

export const DEFAULT_CHARTING_PARTNERS = [
  {
    id: "tradingview",
    name: "TradingView Pro",
    badge: "PRO MULTI-TIMEFRAME",
    highlight: "Pair LG Digital's built-in RSI(14) & execution desk with TradingView's desktop charting, Pine Script alerts, and screeners.",
    ctaLabel: "Try TradingView ↗",
    officialUrl: "https://www.tradingview.com/",
    affiliateUrl: "",
  },
];

function safeHttpsUrl(candidate, fallback) {
  const trimmed = String(candidate || "").trim();
  if (/^https:\/\//i.test(trimmed) && !/placeholder/i.test(trimmed)) {
    return trimmed;
  }
  return fallback;
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function renderAffiliateHubs(partners) {
  const hubs = document.querySelectorAll("[data-affiliate-hub]");
  hubs.forEach(container => {
    const mode = container.getAttribute("data-affiliate-hub") || "full";
    container.innerHTML = "";

    const header = el("div", "affiliate-hub-head");
    const kicker = el("p", "eyebrow", "OPEN A COMPATIBLE EXCHANGE ACCOUNT · 6 SUPPORTED VENUES");
    const title = el(
      mode === "compact" ? "h3" : "h2",
      "",
      mode === "compact" ? "Need an exchange account to get started?" : "Open a Compatible Exchange Account"
    );
    const sub = el(
      "p",
      "affiliate-hub-sub",
      "LG Digital is 100% non-custodial — your funds stay on your own exchange. Open an account on any of the 6 venues below, create a trade-only API key (Withdrawals OFF), and connect in under 60 seconds."
    );
    header.append(kicker, title, sub);
    container.appendChild(header);

    const grid = el("div", "affiliate-grid");
    partners.forEach(p => {
      const card = el("article", "affiliate-card");
      const top = el("div", "affiliate-card-top");
      top.appendChild(el("h4", "", p.name));
      top.appendChild(el("span", "affiliate-badge", p.badge));
      card.appendChild(top);

      card.appendChild(el("p", "affiliate-desc", p.highlight));
      card.appendChild(el("small", "affiliate-scope", p.scopeHint));

      const cta = el("a", "btn btn-teal btn-sm affiliate-cta", `Open ${p.name} Account ↗`);
      cta.href = p.url;
      cta.target = "_blank";
      cta.rel = "noopener noreferrer sponsored";
      cta.setAttribute("data-affiliate-exchange", p.id);
      card.appendChild(cta);

      grid.appendChild(card);
    });
    container.appendChild(grid);

    const disclosure = el("p", "affiliate-disclosure", AFFILIATE_DISCLOSURE);
    container.appendChild(disclosure);
  });

  document.querySelectorAll("a[data-affiliate-exchange]").forEach(anchor => {
    const id = anchor.getAttribute("data-affiliate-exchange");
    const match = partners.find(p => p.id === id);
    if (match) {
      anchor.href = match.url;
      anchor.rel = "noopener noreferrer sponsored";
    }
  });
}

function renderTaxAndWalletHubs(taxPartners, walletPartners) {
  const hubs = document.querySelectorAll("[data-tax-wallet-hub]");
  hubs.forEach(container => {
    const mode = container.getAttribute("data-tax-wallet-hub") || "full";
    container.innerHTML = "";

    const header = el("div", "affiliate-hub-head");
    header.append(
      el("p", "eyebrow", "CRYPTO TAXES & COLD-STORAGE SELF-CUSTODY"),
      el(
        mode === "compact" ? "h3" : "h2",
        "",
        "Export CSV for Taxes & Protect Profits in Cold Storage"
      ),
      el(
        "p",
        "affiliate-hub-sub",
        "Pair your 1-tap LG Digital CSV trade exports with automated CRA/IRS crypto tax software, and move long-term gains off exchanges into offline hardware wallets."
      )
    );
    container.appendChild(header);

    const split = el("div", "ecosystem-split");

    // Column 1: Crypto Tax Software
    const taxCol = el("div", "ecosystem-group");
    taxCol.appendChild(el("span", "ecosystem-group-label", "CRYPTO TAX REPORTING (IMPORT YOUR CSV)"));
    const taxList = el("div", "ecosystem-list");
    taxPartners.forEach(p => {
      const card = el("article", "affiliate-card");
      const top = el("div", "affiliate-card-top");
      top.appendChild(el("h4", "", p.name));
      top.appendChild(el("span", "affiliate-badge", p.badge));
      card.appendChild(top);
      card.appendChild(el("p", "affiliate-desc", p.highlight));

      const cta = el("a", "btn btn-teal btn-sm affiliate-cta", p.ctaLabel || `Open ${p.name} ↗`);
      cta.href = p.url;
      cta.target = "_blank";
      cta.rel = "noopener noreferrer sponsored";
      cta.setAttribute("data-affiliate-partner", p.id);
      card.appendChild(cta);
      taxList.appendChild(card);
    });
    taxCol.appendChild(taxList);

    // Column 2: Hardware Cold-Storage Wallets
    const walletCol = el("div", "ecosystem-group");
    walletCol.appendChild(el("span", "ecosystem-group-label gold", "HARDWARE COLD WALLETS (OFFLINE SELF-CUSTODY)"));
    const walletList = el("div", "ecosystem-list");
    walletPartners.forEach(p => {
      const card = el("article", "affiliate-card affiliate-card-gold");
      const top = el("div", "affiliate-card-top");
      top.appendChild(el("h4", "", p.name));
      top.appendChild(el("span", "affiliate-badge badge-gold", p.badge));
      card.appendChild(top);
      card.appendChild(el("p", "affiliate-desc", p.highlight));

      const cta = el("a", "btn btn-gold btn-sm affiliate-cta", p.ctaLabel || `Shop ${p.name} ↗`);
      cta.href = p.url;
      cta.target = "_blank";
      cta.rel = "noopener noreferrer sponsored";
      cta.setAttribute("data-affiliate-partner", p.id);
      card.appendChild(cta);
      walletList.appendChild(card);
    });
    walletCol.appendChild(walletList);

    split.append(taxCol, walletCol);
    container.appendChild(split);
    container.appendChild(el("p", "affiliate-disclosure", TAX_WALLET_DISCLOSURE));
  });
}

function renderMiningHubs(poolPartners, hostingPartners) {
  const hubs = document.querySelectorAll("[data-mining-hub]");
  hubs.forEach(container => {
    const mode = container.getAttribute("data-mining-hub") || "full";
    container.innerHTML = "";

    const header = el("div", "affiliate-hub-head");
    header.append(
      el("p", "eyebrow", "MINING POOLS & TURNKEY ASIC COLOCATION HOSTING"),
      el(
        mode === "compact" ? "h3" : "h2",
        "",
        "Connect Your Rig to a Pool or Host at Industrial Power Rates"
      ),
      el(
        "p",
        "affiliate-hub-sub",
        "Point your BTC, Kaspa, or Litecoin/DOGE ASICs to a proven Proof-of-Work pool, or deploy hardware in managed North American hosting facilities if your home electricity rate is high."
      )
    );
    container.appendChild(header);

    const split = el("div", "ecosystem-split");

    // Column 1: Mining Pools
    const poolCol = el("div", "ecosystem-group");
    poolCol.appendChild(el("span", "ecosystem-group-label", "TOP MULTI-COIN MINING POOLS"));
    const poolList = el("div", "ecosystem-list");
    poolPartners.forEach(p => {
      const card = el("article", "affiliate-card");
      const top = el("div", "affiliate-card-top");
      top.appendChild(el("h4", "", p.name));
      top.appendChild(el("span", "affiliate-badge", p.badge));
      card.appendChild(top);
      card.appendChild(el("p", "affiliate-desc", p.highlight));

      const cta = el("a", "btn btn-teal btn-sm affiliate-cta", p.ctaLabel || `Open ${p.name} ↗`);
      cta.href = p.url;
      cta.target = "_blank";
      cta.rel = "noopener noreferrer sponsored";
      cta.setAttribute("data-affiliate-partner", p.id);
      card.appendChild(cta);
      poolList.appendChild(card);
    });
    poolCol.appendChild(poolList);

    // Column 2: ASIC Colocation Hosting
    const hostCol = el("div", "ecosystem-group");
    hostCol.appendChild(el("span", "ecosystem-group-label gold", "TURNKEY ASIC COLOCATION HOSTING"));
    const hostList = el("div", "ecosystem-list");
    hostingPartners.forEach(p => {
      const card = el("article", "affiliate-card affiliate-card-gold");
      const top = el("div", "affiliate-card-top");
      top.appendChild(el("h4", "", p.name));
      top.appendChild(el("span", "affiliate-badge badge-gold", p.badge));
      card.appendChild(top);
      card.appendChild(el("p", "affiliate-desc", p.highlight));

      const cta = el("a", "btn btn-gold btn-sm affiliate-cta", p.ctaLabel || `Explore ${p.name} ↗`);
      cta.href = p.url;
      cta.target = "_blank";
      cta.rel = "noopener noreferrer sponsored";
      cta.setAttribute("data-affiliate-partner", p.id);
      card.appendChild(cta);
      hostList.appendChild(card);
    });
    hostCol.appendChild(hostList);

    split.append(poolCol, hostCol);
    container.appendChild(split);
    container.appendChild(el("p", "affiliate-disclosure", MINING_PARTNER_DISCLOSURE));
  });
}

function renderCanadianAndOpsecHubs(canadianPartners, opsecPartners, chartingPartners) {
  const hubs = document.querySelectorAll("[data-canadian-opsec-hub]");
  hubs.forEach(container => {
    const mode = container.getAttribute("data-canadian-opsec-hub") || "full";
    container.replaceChildren();

    const header = el("div", "affiliate-hub-head");
    header.append(
      el("p", "eyebrow", "CANADIAN CAD ON-RAMPS · PRO CHARTING · TRADER OPSEC STACK"),
      el(
        mode === "compact" ? "h3" : "h2",
        "",
        "Fund with CAD Interac & Lock Down Your Trading OpSec"
      ),
      el(
        "p",
        "affiliate-hub-sub",
        "Built in Canada for security-first traders: fund smoothly via Canadian CAD on-ramps, chart on desktop with TradingView, and harden your accounts with air-gapped signers, hardware FIDO2 2FA, and Swiss VPN protection."
      )
    );
    container.appendChild(header);

    const split = el("div", "ecosystem-split");

    // Column 1: Canadian CAD On-Ramps + Pro Charting
    const cadCol = el("div", "ecosystem-group");
    cadCol.appendChild(el("span", "ecosystem-group-label", "CANADIAN CAD ON-RAMPS & PRO CHARTING"));
    const cadList = el("div", "ecosystem-list");
    [...canadianPartners, ...chartingPartners].forEach(p => {
      const card = el("article", "affiliate-card");
      const top = el("div", "affiliate-card-top");
      top.appendChild(el("h4", "", p.name));
      top.appendChild(el("span", "affiliate-badge", p.badge));
      card.appendChild(top);
      card.appendChild(el("p", "affiliate-desc", p.highlight));

      const cta = el("a", "btn btn-teal btn-sm affiliate-cta", p.ctaLabel || `Open ${p.name} ↗`);
      cta.href = p.url;
      cta.target = "_blank";
      cta.rel = "noopener noreferrer sponsored";
      cta.setAttribute("data-affiliate-partner", p.id);
      card.appendChild(cta);
      cadList.appendChild(card);
    });
    cadCol.appendChild(cadList);

    // Column 2: Trader OpSec & Hardware Security Stack
    const opsecCol = el("div", "ecosystem-group");
    opsecCol.appendChild(el("span", "ecosystem-group-label gold", "TRADER OPSEC & HARDWARE SECURITY STACK"));
    const opsecList = el("div", "ecosystem-list");
    opsecPartners.forEach(p => {
      const card = el("article", "affiliate-card affiliate-card-gold");
      const top = el("div", "affiliate-card-top");
      top.appendChild(el("h4", "", p.name));
      top.appendChild(el("span", "affiliate-badge badge-gold", p.badge));
      card.appendChild(top);
      card.appendChild(el("p", "affiliate-desc", p.highlight));

      const cta = el("a", "btn btn-gold btn-sm affiliate-cta", p.ctaLabel || `Explore ${p.name} ↗`);
      cta.href = p.url;
      cta.target = "_blank";
      cta.rel = "noopener noreferrer sponsored";
      cta.setAttribute("data-affiliate-partner", p.id);
      card.appendChild(cta);
      opsecList.appendChild(card);
    });
    opsecCol.appendChild(opsecList);

    split.append(cadCol, opsecCol);
    container.appendChild(split);
    container.appendChild(el("p", "affiliate-disclosure", SECURITY_ONRAMP_DISCLOSURE));
  });
}

function mergeRemoteList(localList, remoteList) {
  if (!Array.isArray(remoteList)) return localList;
  const byId = new Map(remoteList.map(item => [item.id, item]));
  return localList.map(item => {
    const remote = byId.get(item.id);
    return remote && remote.url
      ? { ...item, url: safeHttpsUrl(remote.url, item.url), affiliateActive: Boolean(remote.affiliateActive) }
      : item;
  });
}

async function loadAffiliatePartners() {
  const localExchanges = DEFAULT_EXCHANGE_PARTNERS.map(p => ({
    ...p,
    url: safeHttpsUrl(p.affiliateUrl, p.officialUrl),
  }));
  const localTax = DEFAULT_TAX_PARTNERS.map(p => ({
    ...p,
    url: safeHttpsUrl(p.affiliateUrl, p.officialUrl),
  }));
  const localWallets = DEFAULT_WALLET_PARTNERS.map(p => ({
    ...p,
    url: safeHttpsUrl(p.affiliateUrl, p.officialUrl),
  }));
  const localPools = DEFAULT_MINING_POOL_PARTNERS.map(p => ({
    ...p,
    url: safeHttpsUrl(p.affiliateUrl, p.officialUrl),
  }));
  const localHosting = DEFAULT_ASIC_HOSTING_PARTNERS.map(p => ({
    ...p,
    url: safeHttpsUrl(p.affiliateUrl, p.officialUrl),
  }));
  const localCanadian = DEFAULT_CANADIAN_ONRAMP_PARTNERS.map(p => ({
    ...p,
    url: safeHttpsUrl(p.affiliateUrl, p.officialUrl),
  }));
  const localOpsec = DEFAULT_OPSEC_PARTNERS.map(p => ({
    ...p,
    url: safeHttpsUrl(p.affiliateUrl, p.officialUrl),
  }));
  const localCharting = DEFAULT_CHARTING_PARTNERS.map(p => ({
    ...p,
    url: safeHttpsUrl(p.affiliateUrl, p.officialUrl),
  }));

  renderAffiliateHubs(localExchanges);
  renderTaxAndWalletHubs(localTax, localWallets);
  renderMiningHubs(localPools, localHosting);
  renderCanadianAndOpsecHubs(localCanadian, localOpsec, localCharting);

  try {
    const res = await fetch("/api/affiliates", { headers: { accept: "application/json" } });
    if (!res.ok) return;
    const data = await res.json();
    if (!data) return;
    renderAffiliateHubs(mergeRemoteList(localExchanges, data.partners));
    renderTaxAndWalletHubs(
      mergeRemoteList(localTax, data.taxPartners),
      mergeRemoteList(localWallets, data.walletPartners)
    );
    renderMiningHubs(
      mergeRemoteList(localPools, data.miningPoolPartners),
      mergeRemoteList(localHosting, data.asicHostingPartners)
    );
    renderCanadianAndOpsecHubs(
      mergeRemoteList(localCanadian, data.canadianOnRamps),
      mergeRemoteList(localOpsec, data.opsecPartners),
      mergeRemoteList(localCharting, data.chartingPartners)
    );
    const apkBtn = document.getElementById("download-apk-btn");
    if (apkBtn && data.androidApkUrl) {
      apkBtn.href = safeHttpsUrl(data.androidApkUrl, apkBtn.href);
    }
    const playBtn = document.getElementById("download-play-btn");
    const safePlay = safeHttpsUrl(data.playStoreUrl, "");
    if (playBtn && safePlay) {
      playBtn.href = safePlay;
      playBtn.hidden = false;
    }
  } catch {
    // Keep official fallback URLs gracefully on network errors
  }
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", loadAffiliatePartners);
} else {
  loadAffiliatePartners();
}
