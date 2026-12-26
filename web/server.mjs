import { fetchMiningFx, miningFxUsable } from "./mining-feed-client.mjs";
import http from "node:http";
import { readFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import {
  executeLiveExchangeOrder,
  fetchLiveExchangeAccount,
  getLiveExchangeStatus,
} from "./live-exchange.mjs";
import { createGrowthStore } from "./growth-store.mjs";
import { scanNiceHashProfitOptimizer } from "./nicehash-public.mjs";
import { HARDWARE_PROFILES, scanPoolProfitCompare } from "./pool-profit-compare.mjs";
import { scanVirtualPackages } from "./virtual-package-scanner.mjs";
import {
  fetchDailyPayoutMovers,
  fetchTwoMinersOverview,
  fetchTwoMinersWallet,
  fetchViaBtcOverview,
  rankAsicCatalog,
} from "./mining-hub-live.mjs";
import {
  comparePhysicalVsRental,
  createMiningOrderQuote,
  executeMiningOrderQuote,
  LIVE_PURCHASES_ENABLED,
} from "./adaptive-miner-lab.mjs";
import {
  TWOMINERS_SOLO_COIN_PORTS,
  isPrivateRfc1918Ipv4,
  parseCkpoolStats,
  parseHashcadeOwnPoolStats,
  parsePublicPoolStats,
  parseTwoMinersSoloStats,
  sanitizeStratumHost,
  validateSoloPoolAddress,
} from "./hashcade-pool-engine.mjs";

const root = fileURLToPath(new URL(".", import.meta.url));
const files = {
  "/": ["index.html", "text/html; charset=utf-8"],
  "/index.html": ["index.html", "text/html; charset=utf-8"],
  "/download": ["download.html", "text/html; charset=utf-8"],
  "/download.html": ["download.html", "text/html; charset=utf-8"],
  "/features": ["features.html", "text/html; charset=utf-8"],
  "/features.html": ["features.html", "text/html; charset=utf-8"],
  "/videos": ["videos.html", "text/html; charset=utf-8"],
  "/videos.html": ["videos.html", "text/html; charset=utf-8"],
  "/trading-desk": ["trading-desk.html", "text/html; charset=utf-8"],
  "/trading-desk.html": ["trading-desk.html", "text/html; charset=utf-8"],
  "/live-desk": ["trading-desk.html", "text/html; charset=utf-8"],
  "/live-desk.html": ["trading-desk.html", "text/html; charset=utf-8"],
  "/desk": ["trading-desk.html", "text/html; charset=utf-8"],
  "/memberships": ["memberships.html", "text/html; charset=utf-8"],
  "/memberships.html": ["memberships.html", "text/html; charset=utf-8"],
  "/concierge": ["concierge.html", "text/html; charset=utf-8"],
  "/concierge.html": ["concierge.html", "text/html; charset=utf-8"],
  "/miner-store": ["miner-store.html", "text/html; charset=utf-8"],
  "/miner-store.html": ["miner-store.html", "text/html; charset=utf-8"],
  "/faq": ["faq.html", "text/html; charset=utf-8"],
  "/faq.html": ["faq.html", "text/html; charset=utf-8"],
  "/privacy": ["privacy.html", "text/html; charset=utf-8"],
  "/privacy.html": ["privacy.html", "text/html; charset=utf-8"],
  "/terms": ["terms.html", "text/html; charset=utf-8"],
  "/terms.html": ["terms.html", "text/html; charset=utf-8"],
  "/delete-account": ["delete-account.html", "text/html; charset=utf-8"],
  "/delete-account.html": ["delete-account.html", "text/html; charset=utf-8"],
  "/how-it-works": ["how-it-works.html", "text/html; charset=utf-8"],
  "/how-it-works.html": ["how-it-works.html", "text/html; charset=utf-8"],
  "/links": ["links.html", "text/html; charset=utf-8"],
  "/links.html": ["links.html", "text/html; charset=utf-8"],
  "/share": ["share.html", "text/html; charset=utf-8"],
  "/share.html": ["share.html", "text/html; charset=utf-8"],
  "/enterprise": ["enterprise.html", "text/html; charset=utf-8"],
  "/enterprise.html": ["enterprise.html", "text/html; charset=utf-8"],
  "/partners": ["partners.html", "text/html; charset=utf-8"],
  "/partners.html": ["partners.html", "text/html; charset=utf-8"],
  "/tools": ["tools.html", "text/html; charset=utf-8"],
  "/tools.html": ["tools.html", "text/html; charset=utf-8"],
  "/hashrate-lab": ["hashrate-lab.html", "text/html; charset=utf-8"],
  "/hashrate-lab.html": ["hashrate-lab.html", "text/html; charset=utf-8"],
  "/hashcade": ["hashcade.html", "text/html; charset=utf-8"],
  "/hashcade.html": ["hashcade.html", "text/html; charset=utf-8"],
  "/hashcade-terms": ["hashcade-terms.html", "text/html; charset=utf-8"],
  "/hashcade-terms.html": ["hashcade-terms.html", "text/html; charset=utf-8"],
  "/hashcade-privacy": ["hashcade-privacy.html", "text/html; charset=utf-8"],
  "/hashcade-privacy.html": ["hashcade-privacy.html", "text/html; charset=utf-8"],
  "/owner": ["owner.html", "text/html; charset=utf-8"],
  "/owner.html": ["owner.html", "text/html; charset=utf-8"],
  "/command": ["command.html", "text/html; charset=utf-8"],
  "/command.html": ["command.html", "text/html; charset=utf-8"],
  "/start": ["command.html", "text/html; charset=utf-8"],
  "/mobile": ["command.html", "text/html; charset=utf-8"],
  "/app.js": ["app.js", "text/javascript; charset=utf-8"],
  "/firebase-app-check.js": ["firebase-app-check.js", "text/javascript; charset=utf-8"],
  "/firebase-ai-chat.js": ["firebase-ai-chat.js", "text/javascript; charset=utf-8"],
  "/legal.js": ["legal.js", "text/javascript; charset=utf-8"],
  "/walkthrough-player.js": ["walkthrough-player.js", "text/javascript; charset=utf-8"],
  "/screen-recorder.js": ["screen-recorder.js", "text/javascript; charset=utf-8"],
  "/screen-recorder.mjs": ["screen-recorder.mjs", "text/javascript; charset=utf-8"],
  "/affiliates.js": ["affiliates.js", "text/javascript; charset=utf-8"],
  "/links.js": ["links.js", "text/javascript; charset=utf-8"],
  "/share.js": ["share.js", "text/javascript; charset=utf-8"],
  "/enterprise.js": ["enterprise.js", "text/javascript; charset=utf-8"],
  "/partners.js": ["partners.js", "text/javascript; charset=utf-8"],
  "/tools.js": ["tools.js", "text/javascript; charset=utf-8"],
  "/hashrate-lab.js": ["hashrate-lab.js", "text/javascript; charset=utf-8"],
  "/hashrate-lab.mjs": ["hashrate-lab.mjs", "text/javascript; charset=utf-8"],
  "/adaptive-miner.mjs": ["adaptive-miner.mjs", "text/javascript; charset=utf-8"],
  "/adaptive-miner-lab.mjs": ["adaptive-miner-lab.mjs", "text/javascript; charset=utf-8"],
  "/nicehash-public.mjs": ["nicehash-public.mjs", "text/javascript; charset=utf-8"],
  "/pool-profit-compare.mjs": ["pool-profit-compare.mjs", "text/javascript; charset=utf-8"],
  "/virtual-package-scanner.mjs": ["virtual-package-scanner.mjs", "text/javascript; charset=utf-8"],
  "/mining-feed-client.mjs": ["mining-feed-client.mjs", "text/javascript; charset=utf-8"],
  "/mining-snapshot-client.mjs": ["mining-snapshot-client.mjs", "text/javascript; charset=utf-8"],
  "/mining-hub-live.mjs": ["mining-hub-live.mjs", "text/javascript; charset=utf-8"],
  "/lead-funnel.js": ["lead-funnel.js", "text/javascript; charset=utf-8"],
  "/analytics.js": ["analytics.js", "text/javascript; charset=utf-8"],
  "/owner.js": ["owner.js", "text/javascript; charset=utf-8"],
  "/portfolio-chart.bundle.js": ["portfolio-chart.bundle.js", "text/javascript; charset=utf-8"],
  "/store.mjs": ["store.mjs", "text/javascript; charset=utf-8"],
  "/trading.mjs": ["trading.mjs", "text/javascript; charset=utf-8"],
  "/replay.mjs": ["replay.mjs", "text/javascript; charset=utf-8"],
  "/qr.mjs": ["qr.mjs", "text/javascript; charset=utf-8"],
  "/hashcade.js": ["hashcade.js", "text/javascript; charset=utf-8"],
  "/hashcade-engine.mjs": ["hashcade-engine.mjs", "text/javascript; charset=utf-8"],
  "/hashcade-pool-engine.mjs": ["hashcade-pool-engine.mjs", "text/javascript; charset=utf-8"],
  "/hashcade-live-monitor.js": ["hashcade-live-monitor.js", "text/javascript; charset=utf-8"],
  "/command.js": ["command.js", "text/javascript; charset=utf-8"],
  "/site-menu.js": ["site-menu.js", "text/javascript; charset=utf-8"],
  "/site-menu.css": ["site-menu.css", "text/css; charset=utf-8"],
  "/site-ticker.js": ["site-ticker.js", "text/javascript; charset=utf-8"],
  "/site-ticker.css": ["site-ticker.css", "text/css; charset=utf-8"],
  "/site-ticker-widget.html": ["site-ticker-widget.html", "text/html; charset=utf-8"],
  "/site-ticker-widget.js": ["site-ticker-widget.js", "text/javascript; charset=utf-8"],
  "/styles.css": ["styles.css", "text/css; charset=utf-8"],
  "/hashcade.css": ["hashcade.css", "text/css; charset=utf-8"],
  "/command.css": ["command.css", "text/css; charset=utf-8"],
  "/favicon.svg": ["favicon.svg", "image/svg+xml; charset=utf-8"],
  "/hashcade-favicon.svg": ["hashcade-favicon.svg", "image/svg+xml; charset=utf-8"],
  "/hashcade-share-card.svg": ["hashcade-share-card.svg", "image/svg+xml; charset=utf-8"],
  "/assets/hashcade/asic-reels.jpg": ["assets/hashcade/asic-reels.jpg", "image/jpeg"],
  "/assets/hashcade/block-wheel.jpg": ["assets/hashcade/block-wheel.jpg", "image/jpeg"],
  "/assets/hashcade/plinko-drop.jpg": ["assets/hashcade/plinko-drop.jpg", "image/jpeg"],
  "/assets/hashcade/block-mines.jpg": ["assets/hashcade/block-mines.jpg", "image/jpeg"],
  "/assets/hashcade/daily-pickem.jpg": ["assets/hashcade/daily-pickem.jpg", "image/jpeg"],
  "/assets/hashcade/solo-radar.jpg": ["assets/hashcade/solo-radar.jpg", "image/jpeg"],
  "/assets/nicehash-logo.svg": ["assets/nicehash-logo.svg", "image/svg+xml; charset=utf-8"],
  "/assets/nicehash-mark-yellow.svg": ["assets/nicehash-mark-yellow.svg", "image/svg+xml; charset=utf-8"],
  "/assets/nicehash-mark.svg": ["assets/nicehash-mark.svg", "image/svg+xml; charset=utf-8"],
  "/assets/nicehash-favicon.png": ["assets/nicehash-favicon.png", "image/png"],
  "/assets/lg-turquoise-circuit-background-v1.webp": ["assets/lg-turquoise-circuit-background-v1.webp", "image/webp"],
  "/assets/lg-turquoise-circuit-background-mobile-v1.webp": ["assets/lg-turquoise-circuit-background-mobile-v1.webp", "image/webp"],
  "/assets/mining-circuit-circle.jpg": ["assets/mining-circuit-circle.jpg", "image/jpeg"],
  "/assets/lg-ae2-miner-status-v1.jpg": ["assets/lg-ae2-miner-status-v1.jpg", "image/jpeg"],
  "/assets/lg-coin.png": ["assets/lg-coin.png", "image/png"],
  "/assets/app/img_user_lg_coin.png": ["assets/app/img_user_lg_coin.png", "image/png"],
  "/assets/coins/coin_btc.png": ["assets/coins/coin_btc.png", "image/png"],
  "/assets/coins/coin_eth.png": ["assets/coins/coin_eth.png", "image/png"],
  "/assets/coins/coin_zec.png": ["assets/coins/coin_zec.png", "image/png"],
  "/assets/android/lg_digital_emblem.png": ["assets/android/lg_digital_emblem.png", "image/png"],
  "/assets/android/dm_sans.ttf": ["assets/android/dm_sans.ttf", "font/ttf"],
  "/assets/android/chakra_petch.ttf": ["assets/android/chakra_petch.ttf", "font/ttf"],
  "/assets/android/orbitron.ttf": ["assets/android/orbitron.ttf", "font/ttf"],
  "/assets/android/dm_mono.ttf": ["assets/android/dm_mono.ttf", "font/ttf"],
  "/assets/brand-art/command-portrait.webp": ["assets/brand-art/command-portrait.webp", "image/webp"],
  "/assets/brand-art/command-center.webp": ["assets/brand-art/command-center.webp", "image/webp"],
  "/assets/brand-art/strategy-circuit.webp": ["assets/brand-art/strategy-circuit.webp", "image/webp"],
  "/assets/brand-art/advisor-portrait.webp": ["assets/brand-art/advisor-portrait.webp", "image/webp"],
  "/assets/brand-art/mining-racks.webp": ["assets/brand-art/mining-racks.webp", "image/webp"],
  "/assets/brand-art/market-circuit.webp": ["assets/brand-art/market-circuit.webp", "image/webp"],
  "/assets/og-share-card.png": ["assets/og-share-card.png", "image/png"],
  "/assets/lg-digital-share-hero.webp": ["assets/lg-digital-share-hero.webp", "image/webp"],
  "/assets/lg-digital-share-square.png": ["assets/lg-digital-share-square.png", "image/png"],
  "/assets/screenshots/01_live_telemetry_scanner.webp": ["assets/screenshots/01_live_telemetry_scanner.webp", "image/webp"],
  "/assets/screenshots/02_live_spot_markets.webp": ["assets/screenshots/02_live_spot_markets.webp", "image/webp"],
  "/assets/screenshots/03_automated_risk_controls.webp": ["assets/screenshots/03_automated_risk_controls.webp", "image/webp"],
  "/assets/screenshots/07_paper_portfolio_analytics.webp": ["assets/screenshots/07_paper_portfolio_analytics.webp", "image/webp"],
  "/assets/screenshots/08_adaptive_miner_nicehash.webp": ["assets/screenshots/08_adaptive_miner_nicehash.webp", "image/webp"],
  "/robots.txt": ["robots.txt", "text/plain; charset=utf-8"],
  "/sitemap.xml": ["sitemap.xml", "application/xml; charset=utf-8"],
};
const marketUrl = "https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd&ids=bitcoin,ethereum,solana,kaspa,litecoin,dogecoin,cardano,xrp&order=market_cap_desc&per_page=8&page=1&sparkline=true";
const coinbaseStatsUrl = pair => `https://api.exchange.coinbase.com/products/${pair}/stats`;

const EXCHANGE_CATALOG = [
  { id: "bitcoin", name: "Bitcoin", symbol: "BTC", coinbasePair: "BTC-USD" },
  { id: "ethereum", name: "Ethereum", symbol: "ETH", coinbasePair: "ETH-USD" },
  { id: "solana", name: "Solana", symbol: "SOL", coinbasePair: "SOL-USD" },
  { id: "kaspa", name: "Kaspa", symbol: "KAS", coinbasePair: null },
  { id: "litecoin", name: "Litecoin", symbol: "LTC", coinbasePair: "LTC-USD" },
  { id: "dogecoin", name: "Dogecoin", symbol: "DOGE", coinbasePair: "DOGE-USD" },
  { id: "cardano", name: "Cardano", symbol: "ADA", coinbasePair: "ADA-USD" },
  { id: "ripple", name: "XRP", symbol: "XRP", coinbasePair: "XRP-USD" },
];

const AFFILIATE_CATALOG = [
  { id: "kraken", name: "Kraken Pro", envKey: "KRAKEN_AFFILIATE_URL", officialUrl: "https://www.kraken.com/sign-up" },
  { id: "coinbase", name: "Coinbase Advanced", envKey: "COINBASE_AFFILIATE_URL", officialUrl: "https://www.coinbase.com/signup" },
  { id: "ndax", name: "NDAX Canada", envKey: "NDAX_AFFILIATE_URL", officialUrl: "https://ndax.io/" },
];

const TAX_AFFILIATE_CATALOG = [
  { id: "koinly", name: "Koinly", envKey: "KOINLY_AFFILIATE_URL", officialUrl: "https://koinly.io/" },
  { id: "cointracker", name: "CoinTracker", envKey: "COINTRACKER_AFFILIATE_URL", officialUrl: "https://www.cointracker.io/" },
  { id: "awaken", name: "Awaken Tax", envKey: "AWAKEN_AFFILIATE_URL", officialUrl: "https://awaken.tax/" },
];

const WALLET_AFFILIATE_CATALOG = [
  { id: "ledger", name: "Ledger", envKey: "LEDGER_AFFILIATE_URL", officialUrl: "https://shop.ledger.com/" },
  { id: "trezor", name: "Trezor", envKey: "TREZOR_AFFILIATE_URL", officialUrl: "https://trezor.io/" },
];

const MINING_POOL_AFFILIATE_CATALOG = [
  { id: "f2pool", name: "F2Pool", envKey: "F2POOL_AFFILIATE_URL", officialUrl: "https://www.f2pool.com/" },
  { id: "viabtc", name: "ViaBTC", envKey: "VIABTC_AFFILIATE_URL", defaultAffiliate: "https://www.viabtc.com/signup?refer=2383321", officialUrl: "https://www.viabtc.com/" },
  { id: "braiins", name: "Braiins Pool", envKey: "BRAIINS_AFFILIATE_URL", officialUrl: "https://braiins.com/pool" },
  { id: "luxor", name: "Luxor Mining & LuxOS", envKey: "LUXOR_AFFILIATE_URL", officialUrl: "https://luxor.tech/" },
  { id: "nicehash", name: "NiceHash Marketplace", envKey: "NICEHASH_AFFILIATE_URL", officialUrl: "https://www.nicehash.com/" },
  { id: "hiveos", name: "HiveOS Fleet Manager", envKey: "HIVEOS_AFFILIATE_URL", officialUrl: "https://hiveon.com/os/" },
];

const ASIC_HOSTING_AFFILIATE_CATALOG = [
  { id: "compass_mining", name: "Compass Mining", envKey: "COMPASS_MINING_AFFILIATE_URL", officialUrl: "https://compassmining.io/" },
  { id: "simple_mining", name: "Simple Mining", envKey: "SIMPLE_MINING_AFFILIATE_URL", officialUrl: "https://simplemining.io/" },
  { id: "dcentral", name: "D-Central Technologies", envKey: "DCENTRAL_AFFILIATE_URL", officialUrl: "https://d-central.tech/" },
];

const CANADIAN_ONRAMP_CATALOG = [
  { id: "ndax", name: "NDAX (Canada)", envKey: "NDAX_AFFILIATE_URL", officialUrl: "https://ndax.io/" },
  { id: "bull_bitcoin", name: "Bull Bitcoin", envKey: "BULL_BITCOIN_AFFILIATE_URL", officialUrl: "https://www.bullbitcoin.com/" },
  { id: "newton", name: "Newton Crypto", envKey: "NEWTON_AFFILIATE_URL", officialUrl: "https://www.newton.co/" },
];

const OPSEC_SECURITY_CATALOG = [
  { id: "coldcard", name: "Coinkite Coldcard", envKey: "COLDCARD_AFFILIATE_URL", officialUrl: "https://store.coinkite.com/" },
  { id: "tangem", name: "Tangem Wallet", envKey: "TANGEM_AFFILIATE_URL", officialUrl: "https://tangem.com/" },
  { id: "yubikey", name: "Yubico YubiKey", envKey: "YUBIKEY_AFFILIATE_URL", officialUrl: "https://www.yubico.com/" },
  { id: "proton_vpn", name: "Proton VPN", envKey: "PROTON_VPN_AFFILIATE_URL", officialUrl: "https://protonvpn.com/" },
];

const CHARTING_PARTNER_CATALOG = [
  { id: "tradingview", name: "TradingView Pro", envKey: "TRADINGVIEW_AFFILIATE_URL", officialUrl: "https://www.tradingview.com/" },
];

const CONCIERGE_BOOKING_CATALOG = [
  { id: "concierge_quickstart", name: "API & App Quick-Start Call", envKey: "CONCIERGE_QUICKSTART_URL", officialUrl: "" },
  { id: "concierge_pro_setup", name: "Pro Desk, Risk & Tax Calibration", envKey: "CONCIERGE_PRO_SETUP_URL", officialUrl: "" },
  { id: "concierge_asic_blueprint", name: "ASIC Rig, Pool & Hosting Blueprint", envKey: "CONCIERGE_ASIC_URL", officialUrl: "" },
];

function resolveAffiliateCatalog(catalog, env = {}) {
  return catalog.map(item => {
    const raw = String(env[item.envKey] || "").trim();
    const validAffiliate = /^https:\/\//i.test(raw) && !/placeholder/i.test(raw);
    return {
      id: item.id,
      name: item.name,
      url: validAffiliate ? raw : (item.defaultAffiliate || item.officialUrl),
      affiliateActive: validAffiliate || Boolean(item.defaultAffiliate),
    };
  });
}

function getAffiliatePartners(env = {}) {
  return resolveAffiliateCatalog(AFFILIATE_CATALOG, env);
}

function getTaxPartners(env = {}) {
  return resolveAffiliateCatalog(TAX_AFFILIATE_CATALOG, env);
}

function getWalletPartners(env = {}) {
  return resolveAffiliateCatalog(WALLET_AFFILIATE_CATALOG, env);
}

function getMiningPoolPartners(env = {}) {
  return resolveAffiliateCatalog(MINING_POOL_AFFILIATE_CATALOG, env);
}

function getAsicHostingPartners(env = {}) {
  return resolveAffiliateCatalog(ASIC_HOSTING_AFFILIATE_CATALOG, env);
}

function getCanadianOnRampPartners(env = {}) {
  return resolveAffiliateCatalog(CANADIAN_ONRAMP_CATALOG, env);
}

function getOpsecPartners(env = {}) {
  return resolveAffiliateCatalog(OPSEC_SECURITY_CATALOG, env);
}

function getChartingPartners(env = {}) {
  return resolveAffiliateCatalog(CHARTING_PARTNER_CATALOG, env);
}

function getConciergeBookingLinks(env = {}) {
  return resolveAffiliateCatalog(CONCIERGE_BOOKING_CATALOG, env);
}

function getFounderPassLink(env = {}) {
  const raw = String(env.FOUNDER_STRIPE_URL || "").trim();
  return /^https:\/\//i.test(raw) && !/placeholder/i.test(raw) ? raw : "";
}

const WALKTHROUGH_VIDEO_CATALOG = [
  { id: "beginner-5-step", name: "Beginner's 5-Step Start-Here Guide (Bank → Exchange → API)", envKey: "VIDEO_BEGINNER_GUIDE_URL", officialUrl: "" },
  { id: "paper-start", name: "Start Risk-Free in Paper Mode", envKey: "VIDEO_PAPER_URL", officialUrl: "" },
  { id: "autopilot-guards", name: "Set Up Exit-Only Drawdown & Stop-Loss", envKey: "VIDEO_RISK_URL", officialUrl: "" },
  { id: "csv-cloud-sync", name: "Export CSV Ledger & Cloud Sync", envKey: "VIDEO_CSV_URL", officialUrl: "" },
  { id: "nicehash-virtual-studio", name: "NiceHash Virtual Mining & Live Payout Chart", envKey: "VIDEO_NICEHASH_VIRTUAL_URL", officialUrl: "" },
  { id: "nicehash-api-workers", name: "Connect NiceHash Read-Only API & Rig Monitor", envKey: "VIDEO_NICEHASH_API_URL", officialUrl: "" },
  { id: "viabtc-top-pools", name: "ViaBTC, Biggest Global Pools & 2Miners Setup", envKey: "VIDEO_VIABTC_POOLS_URL", officialUrl: "" },
  { id: "asic-fleet-movers", name: "Payout Movers, 47 ASICs & My Fleet ROI Builder", envKey: "VIDEO_ASIC_FLEET_URL", officialUrl: "" },
];

const SOCIAL_CHANNEL_CATALOG = [
  { id: "youtube", name: "YouTube Shorts", envKey: "SOCIAL_YOUTUBE_URL", officialUrl: "https://www.youtube.com/" },
  { id: "tiktok", name: "TikTok", envKey: "SOCIAL_TIKTOK_URL", officialUrl: "https://www.tiktok.com/" },
  { id: "x", name: "X / Twitter", envKey: "SOCIAL_X_URL", officialUrl: "https://x.com/" },
  { id: "instagram", name: "Instagram Reels", envKey: "SOCIAL_INSTAGRAM_URL", officialUrl: "https://www.instagram.com/" },
  { id: "telegram", name: "Telegram", envKey: "SOCIAL_TELEGRAM_URL", officialUrl: "https://t.me/" },
];

function getWalkthroughVideos(env = {}) {
  return resolveAffiliateCatalog(WALKTHROUGH_VIDEO_CATALOG, env);
}

function getSocialLinks(env = {}) {
  return resolveAffiliateCatalog(SOCIAL_CHANNEL_CATALOG, env);
}

const DEFAULT_PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.aistudio.lgdigital.kxrmqp";

function getPlayStoreUrl(env = {}) {
  const raw = String(env.PLAY_STORE_URL || "").trim();
  return /^https:\/\//i.test(raw) && !/placeholder/i.test(raw) ? raw : DEFAULT_PLAY_STORE_URL;
}

function getAndroidApkUrl(env = {}) {
  const raw = String(env.ANDROID_APK_URL || "").trim();
  // An installer must be explicitly configured after verification; never advertise a stale fallback.
  return /^https:\/\//i.test(raw) && !/placeholder/i.test(raw) ? raw : "";
}

function getEnterpriseCallUrl(env = {}) {
  const raw = String(env.ENTERPRISE_CALL_URL || "").trim();
  return /^https:\/\//i.test(raw) && !/placeholder/i.test(raw) ? raw : "";
}

function getHashcadeNiceHashPartner(env = {}) {
  const rawUrl = String(env.NICEHASH_AFFILIATE_URL || "").trim();
  const validUrl = /^https:\/\//i.test(rawUrl) && !/placeholder/i.test(rawUrl) ? rawUrl : "";

  const rawCode = String(env.NICEHASH_REFERRAL_CODE || "").trim();
  let referralCode = /^[A-Za-z0-9_-]{2,64}$/.test(rawCode) && !/placeholder/i.test(rawCode) ? rawCode : "";

  if (!referralCode && validUrl) {
    try {
      const parsed = new URL(validUrl);
      const fromQuery = (parsed.searchParams.get("ref") || parsed.searchParams.get("r") || "").trim();
      if (/^[A-Za-z0-9_-]{2,64}$/.test(fromQuery) && !/placeholder/i.test(fromQuery)) {
        referralCode = fromQuery;
      }
    } catch {
      // Ignore malformed URL query extraction
    }
  }

  const registerUrl = validUrl
    ? validUrl
    : referralCode
      ? `https://www.nicehash.com/my/register?ref=${encodeURIComponent(referralCode)}`
      : "https://www.nicehash.com/my/register";

  const easyMiningUrl = validUrl && /easymining/i.test(validUrl)
    ? validUrl
    : referralCode
      ? `https://www.nicehash.com/easymining?ref=${encodeURIComponent(referralCode)}`
      : validUrl || "https://www.nicehash.com/easymining";

  const safeAffiliate = (key, fallback) => {
    const val = String(env[key] || "").trim();
    const active = /^https:\/\//i.test(val) && !/placeholder/i.test(val);
    return { url: active ? val : fallback, affiliateActive: active };
  };

  const ndax = safeAffiliate("NDAX_AFFILIATE_URL", "https://ndax.io/");
  const viabtc = safeAffiliate("VIABTC_AFFILIATE_URL", "https://www.viabtc.com/");
  const kraken = safeAffiliate("KRAKEN_AFFILIATE_URL", "https://www.kraken.com/");
  const dcentral = safeAffiliate("DCENTRAL_AFFILIATE_URL", "https://d-central.tech/");
  const solosatoshi = safeAffiliate("SOLO_SATOSHI_AFFILIATE_URL", "https://www.solosatoshi.com/");
  const miningrigrentals = safeAffiliate("MINING_RIG_RENTALS_AFFILIATE_URL", "https://www.miningrigrentals.com/");
  const braiins = safeAffiliate("BRAIINS_AFFILIATE_URL", "https://braiins.com/os-firmware");
  const ledger = safeAffiliate("LEDGER_AFFILIATE_URL", "https://www.ledger.com/");
  const trezor = safeAffiliate("TREZOR_AFFILIATE_URL", "https://trezor.io/");

  const poolHost = sanitizeStratumHost(env.HASHCADE_POOL_HOST, "ca-solo.lg-digital.ca");
  const rawPoolStatsUrl = String(env.HASHCADE_POOL_STATS_URL || "").trim();
  const poolStatsConfigured = /^https:\/\//i.test(rawPoolStatsUrl) && !/placeholder/i.test(rawPoolStatsUrl);
  const poolFeePct = Number.isFinite(Number(env.HASHCADE_POOL_FEE_PCT)) && Number(env.HASHCADE_POOL_FEE_PCT) >= 0 && Number(env.HASHCADE_POOL_FEE_PCT) <= 5
    ? Number(env.HASHCADE_POOL_FEE_PCT)
    : 1.0;

  return {
    partner: "NiceHash",
    registerUrl,
    easyMiningUrl,
    referralCode,
    referralActive: Boolean(validUrl || referralCode),
    hashcadePool: {
      host: poolHost,
      standardPort: 3333,
      nicehashPort: 4444,
      feePct: poolFeePct,
      poolMode: "solo",
      statsConfigured: poolStatsConfigured,
      phase2Roadmap: "Canadian Pooled Mining (PPLNS -> FPPS + Stratum V2 + CAD Off-Ramp)",
    },
    partners: {
      nicehash: {
        name: "NiceHash",
        registerUrl,
        easyMiningUrl,
        referralCode,
        referralActive: Boolean(validUrl || referralCode),
      },
      ndax: {
        name: "NDAX Canada",
        url: ndax.url,
        affiliateActive: ndax.affiliateActive,
        region: "Canada · Interac e-Transfer CAD",
      },
      viabtc: {
        name: "ViaBTC Pool",
        url: viabtc.url,
        affiliateActive: viabtc.affiliateActive,
        region: "Global · BTC / LTC / ZEC / KAS Pool",
      },
      kraken: {
        name: "Kraken Pro",
        url: kraken.url,
        affiliateActive: kraken.affiliateActive,
        region: "Global · Spot Liquidity & CAD/USD",
      },
      dcentral: {
        name: "D-Central Technologies",
        url: dcentral.url,
        affiliateActive: dcentral.affiliateActive,
        region: "Canada · Montreal Bitaxe & ASIC Hardware",
      },
      solosatoshi: {
        name: "Solo Satoshi",
        url: solosatoshi.url,
        affiliateActive: solosatoshi.affiliateActive,
        region: "Global · Open-Source Bitaxe Gamma",
      },
      miningrigrentals: {
        name: "MiningRigRentals",
        url: miningrigrentals.url,
        affiliateActive: miningrigrentals.affiliateActive,
        region: "Global · P2P Hashpower Rental Substitute",
      },
      braiins: {
        name: "Braiins OS+",
        url: braiins.url,
        affiliateActive: braiins.affiliateActive,
        region: "Global · ASIC Firmware & Stratum V2",
      },
      ledger: {
        name: "Ledger",
        url: ledger.url,
        affiliateActive: ledger.affiliateActive,
        region: "Global · Cold Storage BTC Payouts",
      },
      trezor: {
        name: "Trezor",
        url: trezor.url,
        affiliateActive: trezor.affiliateActive,
        region: "Global · Open-Source Cold Storage",
      },
    },
    disclosure: "Independent companion tool. Outbound links may carry NiceHash, MiningRigRentals, D-Central Canada, Solo Satoshi, Braiins, Ledger, Trezor, NDAX, ViaBTC, or Kraken referral tags at no extra cost to you. Account signup, KYC, hardware purchases, and real hashpower orders happen exclusively on those partner platforms.",
  };
}

function extractSparkline(rawPrices, currentPrice) {
  const valid = Array.isArray(rawPrices)
    ? rawPrices.filter(v => Number.isFinite(v) && v > 0)
    : [];
  if (!valid.length) return [];
  const tail = valid.slice(-24);
  if (Number.isFinite(currentPrice) && currentPrice > 0 && tail[tail.length - 1] !== currentPrice) {
    tail.push(currentPrice);
  }
  return tail.slice(-24);
}

async function fetchCoinbaseVenue(fetchFn) {
  const supported = EXCHANGE_CATALOG.filter(asset => Boolean(asset.coinbasePair));
  const settled = await Promise.allSettled(
    supported.map(async asset => {
      const response = await fetchFn(coinbaseStatsUrl(asset.coinbasePair), {
        headers: { accept: "application/json", "user-agent": "LGDigital-Web/1.0" },
        signal: AbortSignal.timeout(8_000),
      });
      if (!response.ok) throw new Error(`Coinbase ${asset.coinbasePair} HTTP ${response.status}`);
      const stats = await response.json();
      const price = Number(stats?.last);
      if (!Number.isFinite(price) || price <= 0) throw new Error(`Invalid Coinbase price for ${asset.coinbasePair}`);
      const open = Number(stats?.open);
      const baseVol = Number(stats?.volume);
      const high = Number(stats?.high);
      const low = Number(stats?.low);
      const change = Number.isFinite(open) && open > 0
        ? Math.round(((price - open) / open) * 10_000) / 100
        : null;
      const volume24h = Number.isFinite(baseVol) && baseVol > 0 ? Math.round(baseVol * price) : null;
      return [asset.id, {
        id: asset.id,
        name: asset.name,
        symbol: asset.symbol,
        pair: asset.coinbasePair,
        price,
        change,
        volume24h,
        high24h: Number.isFinite(high) && high > 0 ? high : null,
        low24h: Number.isFinite(low) && low > 0 ? low : null,
      }];
    })
  );

  const quotes = {};
  for (const res of settled) {
    if (res.status === "fulfilled" && res.value) {
      const [id, quote] = res.value;
      quotes[id] = quote;
    }
  }
  if (!Object.keys(quotes).length) throw new Error("Coinbase Exchange API returned no valid quotes");
  return quotes;
}

/**
 * Live exchange order/account routes require either:
 * - Authorization: Bearer <LG_LIVE_API_TOKEN>, or
 * - a valid owner-session bearer from /api/owner/auth/login
 * When neither token nor owner auth can succeed and LG_LIVE_API_TOKEN is unset, returns 503.
 */
async function authorizeLiveTrading(req, growth, env) {
  const configured = String(env?.LG_LIVE_API_TOKEN || "").trim();
  const authHeader = String(req.headers.authorization || "");
  if (configured && authHeader === `Bearer ${configured}`) {
    return { ok: true };
  }
  if (await growth.verifyBearerHeader(authHeader)) {
    return { ok: true };
  }
  if (!configured) {
    return {
      ok: false,
      status: 503,
      error: "Live exchange endpoints are disabled until LG_LIVE_API_TOKEN or owner authentication is configured.",
    };
  }
  return {
    ok: false,
    status: 401,
    error: "Live trading authentication required.",
  };
}

async function readJsonBody(req, maxBytes = 16_384) {
  const chunks = [];
  let total = 0;
  for await (const chunk of req) {
    total += chunk.length;
    if (total > maxBytes) {
      const err = new Error("Request body too large.");
      err.statusCode = 413;
      throw err;
    }
    chunks.push(chunk);
  }
  const raw = Buffer.concat(chunks).toString("utf8").trim();
  if (!raw) return {};
  try {
    return JSON.parse(raw);
  } catch {
    const err = new Error("Invalid JSON request body.");
    err.statusCode = 400;
    throw err;
  }
}

export function createApp({
  fetchMarket = fetch,
  fetchCoinbase = fetch,
  fetchLive = fetch,
  fetchWebhook = fetch,
  fetchNiceHash = fetch,
  env = process.env,
  now = Date.now,
  growthPersist = true,
  growthDataFile = null,
} = {}) {
  let cached;
  let pending;
  let cachedExchanges;
  let pendingExchanges;
  let cachedNiceHash;
  let pendingNiceHash;
  let cachedMovers;
  let pendingMovers;
  let cachedViaBtc;
  let pendingViaBtc;
  let cachedTwoMiners;
  let pendingTwoMiners;
  let cachedMiningFx;
  let pendingMiningFx;
  const growth = createGrowthStore({
    dataFile: growthDataFile,
    persist: growthPersist,
    env,
    fetchFn: fetchWebhook,
    now,
  });

  async function markets() {
    if (cached && now() - cached.fetchedAt < 30_000) return cached;
    if (!pending) {
      pending = (async () => {
        const response = await fetchMarket(marketUrl, {
          headers: { accept: "application/json" },
          signal: AbortSignal.timeout(10_000),
        });
        if (!response.ok) throw new Error(`Market provider returned HTTP ${response.status}`);
        const data = await response.json();
        if (!Array.isArray(data)) throw new Error("Market provider returned invalid data");
        const coins = data.filter(coin =>
          typeof coin.id === "string" && typeof coin.name === "string" &&
          typeof coin.symbol === "string" && Number.isFinite(coin.current_price) &&
          coin.current_price > 0
        ).map(coin => ({
          id: coin.id,
          name: coin.name,
          symbol: coin.symbol.toUpperCase(),
          price: coin.current_price,
          change: Number.isFinite(coin.price_change_percentage_24h) ? coin.price_change_percentage_24h : null,
          sparkline: extractSparkline(coin.sparkline_in_7d?.price, coin.current_price),
          ...(Number.isFinite(coin.total_volume) && coin.total_volume > 0 ? { volume24h: Math.round(coin.total_volume) } : {}),
          ...(Number.isFinite(coin.high_24h) && coin.high_24h > 0 ? { high24h: coin.high_24h } : {}),
          ...(Number.isFinite(coin.low_24h) && coin.low_24h > 0 ? { low24h: coin.low_24h } : {}),
        }));
        if (!coins.length) throw new Error("Market provider returned no valid prices");
        cached = { coins, fetchedAt: now() };
        return cached;
      })().finally(() => { pending = undefined; });
    }
    return pending;
  }

  async function exchanges() {
    if (cachedExchanges && now() - cachedExchanges.fetchedAt < 30_000) return cachedExchanges;
    if (!pendingExchanges) {
      pendingExchanges = (async () => {
        const quotes = await fetchCoinbaseVenue(fetchCoinbase);
        const venues = { coinbase: { status: "live", error: null, quotes } };

        cachedExchanges = { fetchedAt: now(), venues };
        return cachedExchanges;
      })().finally(() => { pendingExchanges = undefined; });
    }
    return pendingExchanges;
  }

  async function miningFx() {
    if (cachedMiningFx && now() - cachedMiningFx.observedAt < 60_000) return cachedMiningFx;
    if (!pendingMiningFx) {
      pendingMiningFx = fetchMiningFx(fetchMarket, now)
        .then(fx => { cachedMiningFx = fx; return fx; })
        .finally(() => { pendingMiningFx = undefined; });
    }
    return pendingMiningFx;
  }

  return http.createServer(async (req, res) => {
    res.setHeader("X-Content-Type-Options", "nosniff");
    res.setHeader("X-Frame-Options", "DENY");
    res.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
    res.setHeader("Permissions-Policy", "camera=(), microphone=(self), display-capture=(self), geolocation=()");
    res.setHeader(
      "Content-Security-Policy",
      "default-src 'self'; connect-src 'self' https://raw.githubusercontent.com https://www.bankofcanada.ca https://api.coingecko.com https://api.kraken.com https://api.exchange.coinbase.com https://api.coinbase.com https://api.ndax.io:8443 https://firestore.googleapis.com https://identitytoolkit.googleapis.com https://securetoken.googleapis.com https://firebaseappcheck.googleapis.com https://content-firebaseappcheck.googleapis.com https://firebasevertexai.googleapis.com https://www.google.com https://www.gstatic.com; style-src 'self' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; script-src 'self' https://www.google.com https://www.gstatic.com; img-src 'self' data:; frame-src https://www.youtube.com https://www.youtube-nocookie.com https://player.vimeo.com https://www.google.com; media-src 'self' https: blob:; base-uri 'none'; frame-ancestors 'none'"
    );
    if (req.method !== "GET" && req.method !== "POST") {
      res.writeHead(405, { Allow: "GET, POST" }).end();
      return;
    }
    const urlObj = new URL(req.url, "http://localhost");
    const path = urlObj.pathname;
    if (req.method === "GET" || req.method === "HEAD") {
      const target = path === "/membership" ? "/memberships" : path === "/app-info" ? "/features" : null;
      if (target) {
        res.writeHead(301, { Location: target + urlObj.search });
        return res.end();
      }
    }

    const clientIp = String(req.headers["x-forwarded-for"] || req.socket?.remoteAddress || "unknown").split(",")[0].trim();

    if (req.method === "POST") {
      // Block cross-site state-changing requests when the browser sends Sec-Fetch-Site.
      // Do not refuse requests that omit the header (non-browser / older clients).
      const fetchSite = String(req.headers["sec-fetch-site"] || "").toLowerCase();
      if (fetchSite && fetchSite !== "same-origin" && fetchSite !== "none") {
        res.writeHead(403, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "Cross-site requests are not allowed." }));
        return;
      }
      if (path === "/api/leads") {
        try {
          const body = await readJsonBody(req, 8_192);
          const result = await growth.captureLead(body, clientIp);
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(result));
        } catch (error) {
          const code = Number.isInteger(error.statusCode) ? error.statusCode : 400;
          res.writeHead(code, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: error.message || "Could not save checklist request." }));
        }
        return;
      }
      if (path === "/api/analytics/event") {
        try {
          const body = await readJsonBody(req, 4_096);
          const result = await growth.recordEvent(body, clientIp);
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(result));
        } catch (error) {
          const code = Number.isInteger(error.statusCode) ? error.statusCode : 400;
          res.writeHead(code, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: error.message || "Could not record event." }));
        }
        return;
      }
      if (path === "/api/owner/auth/setup") {
        try {
          const body = await readJsonBody(req, 4_096);
          const result = await growth.setupOwnerPasscode(body?.passcode);
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(result));
        } catch (error) {
          const code = Number.isInteger(error.statusCode) ? error.statusCode : 400;
          res.writeHead(code, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: error.message || "Owner setup failed." }));
        }
        return;
      }
      if (path === "/api/owner/auth/login") {
        try {
          const body = await readJsonBody(req, 4_096);
          const result = await growth.loginOwner(body?.passcode, clientIp);
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(result));
        } catch (error) {
          const code = Number.isInteger(error.statusCode) ? error.statusCode : 401;
          res.writeHead(code, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: error.message || "Owner login failed." }));
        }
        return;
      }
      if (path === "/api/owner/auth/logout") {
        growth.revokeBearerHeader(req.headers.authorization);
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ ok: true }));
        return;
      }
      if (path === "/api/mining/quote") {
        if (!LIVE_PURCHASES_ENABLED) {
          res.writeHead(403, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ status: "EXECUTE_DISABLED", livePurchasesEnabled: false }));
          return;
        }
        try {
          const body = await readJsonBody(req, 8_192);
          const quote = createMiningOrderQuote(body || {});
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(quote));
        } catch (error) {
          res.writeHead(400, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: error.message || "Could not create mining quote." }));
        }
        return;
      }
      if (path !== "/api/live/order") {
        res.writeHead(405, { Allow: "GET" }).end();
        return;
      }
      {
        const gate = await authorizeLiveTrading(req, growth, env);
        if (!gate.ok) {
          res.writeHead(gate.status, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: gate.error }));
          return;
        }
      }
      try {
        const body = await readJsonBody(req);
        const receipt = await executeLiveExchangeOrder(body, { env, fetchFn: fetchLive });
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(receipt));
      } catch (error) {
        const code = Number.isInteger(error.statusCode) ? error.statusCode : 500;
        res.writeHead(code, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: error.message || "Live order execution failed." }));
      }
      return;
    }

    if (path === "/healthz") {
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify({ status: "ok", version: "2.5.24", releaseStatus: "live", domain: "lg-digital.ca" }));
      return;
    }
    if (path === "/api/firebase-web-config") {
      // Public Firebase web client config only (same class of values as google-services / firebaseConfig).
      const scrub = value => {
        const text = String(value || "").trim();
        if (!text || /placeholder/i.test(text)) return "";
        return text;
      };
      const apiKey = scrub(env.FIREBASE_WEB_API_KEY) || "AIzaSyAQAySB9a93driXymRBN7STLJ7MgZXqLWk";
      const appId = scrub(env.FIREBASE_WEB_APP_ID);
      const recaptchaSiteKey = scrub(env.FIREBASE_WEB_RECAPTCHA_SITE_KEY);
      const projectId = scrub(env.FIREBASE_WEB_PROJECT_ID) || "gen-lang-client-0651956804";
      const authDomain = scrub(env.FIREBASE_WEB_AUTH_DOMAIN) || `${projectId}.firebaseapp.com`;
      const storageBucket = scrub(env.FIREBASE_WEB_STORAGE_BUCKET) || `${projectId}.firebasestorage.app`;
      const messagingSenderId = scrub(env.FIREBASE_WEB_MESSAGING_SENDER_ID) || "1087142581413";
      const configured = Boolean(apiKey && appId && recaptchaSiteKey);
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify({
        apiKey,
        appId,
        recaptchaSiteKey,
        projectId,
        authDomain,
        storageBucket,
        messagingSenderId,
        configured,
        appCheckSdk: "firebase-js-official"
      }));
      return;
    }
    if (path === "/api/owner/auth/status") {
      const status = await growth.getAuthStatus();
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify(status));
      return;
    }
    if (path === "/api/owner/summary") {
      const authorized = await growth.verifyBearerHeader(req.headers.authorization);
      if (!authorized) {
        res.writeHead(401, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "Owner authentication required." }));
        return;
      }
      const summary = await growth.getOwnerSummary();
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify(summary));
      return;
    }
    if (path === "/api/owner/leads.csv") {
      const authorized = await growth.verifyBearerHeader(req.headers.authorization);
      if (!authorized) {
        res.writeHead(401, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "Owner authentication required." }));
        return;
      }
      const csv = await growth.exportLeadsCsv();
      res.writeHead(200, {
        "Content-Type": "text/csv; charset=utf-8",
        "Content-Disposition": 'attachment; filename="lg-digital-leads.csv"',
        "Cache-Control": "no-store",
      });
      res.end(csv);
      return;
    }
    if (path === "/api/affiliates") {
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify({
        partners: getAffiliatePartners(env),
        taxPartners: getTaxPartners(env),
        walletPartners: getWalletPartners(env),
        miningPoolPartners: getMiningPoolPartners(env),
        asicHostingPartners: getAsicHostingPartners(env),
        canadianOnRamps: getCanadianOnRampPartners(env),
        opsecPartners: getOpsecPartners(env),
        chartingPartners: getChartingPartners(env),
        conciergeSessions: getConciergeBookingLinks(env),
        founderPassUrl: getFounderPassLink(env),
        playStoreUrl: getPlayStoreUrl(env),
        androidApkUrl: getAndroidApkUrl(env),
        appVersion: "2.5.24",
        appReleaseStatus: "live",
        walkthroughVideos: getWalkthroughVideos(env),
        socialLinks: getSocialLinks(env),
        enterpriseCallUrl: getEnterpriseCallUrl(env),
      }));
      return;
    }
    if (path === "/api/hashcade/partner") {
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify(getHashcadeNiceHashPartner(env)));
      return;
    }
    if (path === "/api/hashcade/solo-pool") {
      try {
        const pool = String(urlObj.searchParams.get("pool") || "ckpool_solo").toLowerCase();
        const coin = String(urlObj.searchParams.get("coin") || "btc").toLowerCase();
        const address = String(urlObj.searchParams.get("address") || "").trim();
        const check = validateSoloPoolAddress(pool === "twominers_solo" ? coin : "btc", address);
        if (!check.valid) {
          res.writeHead(400, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: check.error }));
          return;
        }

        const safeAddr = encodeURIComponent(check.address);
        let upstreamUrl = "";
        let parser = null;

        if (pool === "ckpool_solo") {
          upstreamUrl = `https://solo.ckpool.org/users/${safeAddr}`;
          parser = (raw) => parseCkpoolStats(check.address, raw, "ckpool_solo");
        } else if (pool === "ckpool_eu_solo") {
          upstreamUrl = `https://eusolo.ckpool.org/users/${safeAddr}`;
          parser = (raw) => parseCkpoolStats(check.address, raw, "ckpool_eu_solo");
        } else if (pool === "public_pool") {
          upstreamUrl = `https://web.public-pool.io:40557/api/client/${safeAddr}`;
          parser = (raw) => parsePublicPoolStats(check.address, raw);
        } else if (pool === "twominers_solo") {
          const entry = TWOMINERS_SOLO_COIN_PORTS[coin];
          if (!entry) {
            res.writeHead(400, { "Content-Type": "application/json", "Cache-Control": "no-store" });
            res.end(JSON.stringify({ error: "Unsupported 2Miners SOLO coin." }));
            return;
          }
          upstreamUrl = `https://${entry.host}/api/accounts/${safeAddr}`;
          parser = (raw) => parseTwoMinersSoloStats(coin, check.address, raw);
        } else if (pool === "hashcade_ca_solo") {
          const configuredBase = String(env.HASHCADE_POOL_STATS_URL || "").trim().replace(/\/+$/, "");
          if (!configuredBase || !/^https:\/\//i.test(configuredBase)) {
            res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
            res.end(JSON.stringify({
              configured: false,
              poolId: "hashcade_ca_solo",
              poolMode: "solo",
              message: "Deploy the HASHCADE Canadian Solo Pool Docker Kit on your VPS and set HASHCADE_POOL_STATS_URL to stream live own-pool stats—or monitor CKPool Solo, Public Pool, or 2Miners SOLO live right now.",
            }));
            return;
          }
          // Strict SSRF guard: never allow private, loopback, or metadata hosts from cloud server
          const parsedBase = new URL(configuredBase);
          const h = parsedBase.hostname.toLowerCase();
          if (
            h === "localhost" ||
            h.endsWith(".local") ||
            h.endsWith(".internal") ||
            h.startsWith("127.") ||
            h.startsWith("169.254.") ||
            isPrivateRfc1918Ipv4(h)
          ) {
            res.writeHead(400, { "Content-Type": "application/json", "Cache-Control": "no-store" });
            res.end(JSON.stringify({ error: "HASHCADE_POOL_STATS_URL must be a public HTTPS hostname." }));
            return;
          }
          upstreamUrl = `${parsedBase.origin}${parsedBase.pathname.replace(/\/+$/, "")}/api/miners/${safeAddr}`;
          parser = (raw) => parseHashcadeOwnPoolStats(check.address, raw);
        } else {
          res.writeHead(400, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: "Unsupported solo pool id." }));
          return;
        }

        const upstream = await fetchNiceHash(upstreamUrl, {
          method: "GET",
          redirect: "error",
          headers: { Accept: "application/json", "User-Agent": "LGDigital-HASHCADE/2.6" },
          signal: AbortSignal.timeout(7000),
        });
        if (!upstream.ok) {
          res.writeHead(upstream.status === 404 ? 404 : 502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({
            error: upstream.status === 404
              ? "No active shares found for that wallet address on this pool yet."
              : `Solo pool API returned HTTP ${upstream.status}.`,
          }));
          return;
        }
        const raw = await upstream.json();
        const normalized = parser(raw);
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ configured: true, ...normalized }));
      } catch (error) {
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "Could not reach live solo pool stats right now. Verify pool & wallet address." }));
      }
      return;
    }
    if (path === "/api/live/status") {
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify({ venues: getLiveExchangeStatus(env) }));
      return;
    }
    if (path === "/api/live/account") {
      {
        const gate = await authorizeLiveTrading(req, growth, env);
        if (!gate.ok) {
          res.writeHead(gate.status, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: gate.error }));
          return;
        }
      }
      try {
        const venue = urlObj.searchParams.get("venue") || "coinbase";
        const account = await fetchLiveExchangeAccount(venue, { env, fetchFn: fetchLive });
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(account));
      } catch (error) {
        const code = Number.isInteger(error.statusCode) ? error.statusCode : 502;
        res.writeHead(code, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: error.message || "Could not sync live exchange account." }));
      }
      return;
    }
    if (path === "/api/markets") {
      try {
        const result = await markets();
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(result));
      } catch (error) {
        console.error("Market data request failed:", error.message);
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "Live prices are unavailable. Try again shortly." }));
      }
      return;
    }
    if (path === "/api/exchanges") {
      try {
        const result = await exchanges();
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(result));
      } catch (error) {
        console.error("Exchange API request failed:", error.message);
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "Coinbase public quotes are currently unavailable." }));
      }
      return;
    }
    if (path === "/api/nicehash/optimizer") {
      try {
        if (cachedNiceHash && now() - cachedNiceHash.scannedAtMs < 60_000) {
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(cachedNiceHash.payload));
          return;
        }
        if (!pendingNiceHash) {
          pendingNiceHash = (async () => {
            const payload = await scanNiceHashProfitOptimizer(fetchNiceHash, { limit: 10 });
            cachedNiceHash = { scannedAtMs: now(), payload };
            return payload;
          })().finally(() => { pendingNiceHash = undefined; });
        }
        const payload = await pendingNiceHash;
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(payload));
      } catch (error) {
        console.error("NiceHash optimizer scan failed:", error.message);
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({
          error: "NiceHash public API is unavailable. Try Scan All again shortly.",
        }));
      }
      return;
    }
    if (path === "/api/mining/virtual-packages") {
      try {
        const url = new URL(req.url, "http://127.0.0.1");
        const mode = url.searchParams.get("mode") === "easymining" ? "easymining" : "rentals";
        const payload = await scanVirtualPackages(mode, { fetchImpl: fetchNiceHash, limit: 10 });
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({
          ...payload,
          disclaimer: "Educational virtual-mining estimates only. No orders or EasyMining tickets are placed.",
        }));
      } catch (error) {
        console.error("Virtual package scan failed:", error.message);
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "NiceHash public package feeds unavailable." }));
      }
      return;
    }
    if (path === "/api/mining/pool-compare") {
      try {
        const url = new URL(req.url, "http://127.0.0.1");
        const profileId = url.searchParams.get("profile") || "antminer-s21-pro";
        const allowed = HARDWARE_PROFILES.some((p) => p.id === profileId);
        if (!allowed) {
          res.writeHead(400, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: "Unknown hardware profile.", profiles: HARDWARE_PROFILES.map((p) => p.id) }));
          return;
        }
        const kwh = Number(url.searchParams.get("kwh") || 0.1);
        const fx = await miningFx().catch(() => null);
        const btcUsd = Number(url.searchParams.get("btcUsd") || fx?.btcUsd || 90000);
        const cadVerified = miningFxUsable(fx, "CAD", now());
        const payload = await scanPoolProfitCompare({
          profileId,
          kwhRateUsd: Number.isFinite(kwh) ? kwh : 0.1,
          btcUsd: Number.isFinite(btcUsd) && btcUsd > 0 ? btcUsd : (fx?.btcUsd || 90000),
          usdToCad: cadVerified ? fx.usdToCad : undefined,
          fetchImpl: fetchNiceHash,
        });
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({
          ...payload,
          fxProvenance: {
            btcUsd: fx?.btcUsd === payload.btcUsd && miningFxUsable(fx, "USD", now()) ? fx.btcSource : "scenario",
            usdToCad: cadVerified ? fx.cadSource : "example",
            cadDate: cadVerified ? fx.cadDate : null,
          },
          disclaimer: "Educational estimate only. LG Digital does not buy hashpower or switch pools.",
        }));
      } catch (error) {
        console.error("Pool compare failed:", error.message);
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "NiceHash or ViaBTC public feed unavailable." }));
      }
      return;
    }
    if (path === "/api/mining/movers") {
      try {
        const btcUsd = Number(urlObj.searchParams.get("btcUsd") || 100000);
        const safeBtc = Number.isFinite(btcUsd) && btcUsd > 5000 ? btcUsd : 100000;
        if (cachedMovers && now() - cachedMovers.fetchedAt < 45_000 && cachedMovers.btcUsd === safeBtc) {
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(cachedMovers));
          return;
        }
        if (pendingMovers && pendingMovers.btcUsd !== safeBtc) {
          res.writeHead(503, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify({ error: "A scan at a different BTC price is already running." }));
          return;
        }
        if (!pendingMovers) {
          const promise = fetchDailyPayoutMovers({ fetchImpl: fetchNiceHash, btcUsd: safeBtc })
            .then((payload) => { cachedMovers = payload; return payload; })
            .finally(() => { pendingMovers = undefined; });
          pendingMovers = { btcUsd: safeBtc, promise };
        }
        const payload = await pendingMovers.promise;
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(payload));
      } catch (error) {
        console.error("Mining movers scan failed:", error.message);
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "Mining payout feeds unavailable." }));
      }
      return;
    }
    if (path === "/api/mining/viabtc") {
      try {
        if (cachedViaBtc && now() - cachedViaBtc.fetchedAt < 45_000) {
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(cachedViaBtc));
          return;
        }
        if (!pendingViaBtc) {
          pendingViaBtc = fetchViaBtcOverview({ fetchImpl: fetchNiceHash })
            .then((payload) => {
              cachedViaBtc = payload;
              return payload;
            })
            .finally(() => { pendingViaBtc = undefined; });
        }
        const payload = await pendingViaBtc;
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(payload));
      } catch (error) {
        console.error("ViaBTC public pool scan failed:", error.message);
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: "ViaBTC public API unavailable." }));
      }
      return;
    }
    if (path === "/api/mining/2miners") {
      try {
        const coin = urlObj.searchParams.get("coin");
        const wallet = urlObj.searchParams.get("wallet");
        if (wallet) {
          const payload = await fetchTwoMinersWallet(coin || "zec", wallet, { fetchImpl: fetchNiceHash });
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(payload));
          return;
        }
        if (cachedTwoMiners && now() - cachedTwoMiners.fetchedAt < 45_000) {
          res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
          res.end(JSON.stringify(cachedTwoMiners));
          return;
        }
        if (!pendingTwoMiners) {
          pendingTwoMiners = fetchTwoMinersOverview({ fetchImpl: fetchNiceHash })
            .then((payload) => {
              cachedTwoMiners = payload;
              return payload;
            })
            .finally(() => { pendingTwoMiners = undefined; });
        }
        const payload = await pendingTwoMiners;
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(payload));
      } catch (error) {
        const code = Number.isInteger(error.statusCode) ? error.statusCode : 502;
        res.writeHead(code, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: error.message || "2Miners public API unavailable." }));
      }
      return;
    }
    if (path === "/api/mining/asics") {
      const kwh = Number(urlObj.searchParams.get("kwh") || 0.08);
      const items = rankAsicCatalog({ kwhRateUsd: Number.isFinite(kwh) && kwh >= 0 ? kwh : 0.08 });
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify({
        count: items.length,
        kwhRateUsd: Number.isFinite(kwh) && kwh >= 0 ? kwh : 0.08,
        items,
        disclaimer: "Hardware street prices and daily estimates are educational references only.",
      }));
      return;
    }
    if (path === "/api/mining/strategy-lab") {
      const btcUsd = Number(urlObj.searchParams.get("btcUsd") || 100000);
      const plan = comparePhysicalVsRental({
        physical: {
          profileId: "antminer-s21-pro",
          name: "Antminer S21 Pro (owned)",
          algorithm: "SHA256",
          hashrate: 234,
          hashrateUnit: "TH/s",
          powerWatts: 3510,
          grossRevenueUsdPerDay: Number(urlObj.searchParams.get("grossUsd") || 18),
          poolFeePercent: 2,
        },
        rental: {
          label: "NiceHash SHA256 rental",
          algorithm: "SHA256",
          units: 1,
          unitLabel: "PH/s",
          marketPriceBtcPerUnitDay: 0.000412,
          poolRevenueBtcPerUnitDay: 0.000445,
          durationHours: 24,
          isEasyMining: false,
        },
        btcUsd: Number.isFinite(btcUsd) && btcUsd > 1000 ? btcUsd : 100000,
      });
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify(plan));
      return;
    }
    if (path === "/api/mining/fx") {
      try {
        const fx = await miningFx();
        res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify(fx));
      } catch (error) {
        res.writeHead(502, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ error: error.message || "Could not fetch BTC/CAD FX rates." }));
      }
      return;
    }
    if (path === "/api/mining/quote") {
      if (!LIVE_PURCHASES_ENABLED) {
        res.writeHead(403, { "Content-Type": "application/json", "Cache-Control": "no-store" });
        res.end(JSON.stringify({ status: "EXECUTE_DISABLED", livePurchasesEnabled: false }));
        return;
      }
      const quoteId = urlObj.searchParams.get("quoteId") || "";
      const accountId = urlObj.searchParams.get("accountId") || "";
      const executed = executeMiningOrderQuote(quoteId, accountId);
      res.writeHead(200, { "Content-Type": "application/json", "Cache-Control": "no-store" });
      res.end(JSON.stringify({
        ...executed,
        livePurchasesEnabled: LIVE_PURCHASES_ENABLED,
        note: "GET runs the disabled execute gate for reconciliation tests; live buys remain off. POST /api/mining/quote to create a quote.",
      }));
      return;
    }
    const file = files[path];
    if (!file) {
      res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" }).end("Not found");
      return;
    }
    try {
      const contents = await readFile(new URL(file[0], `file://${root}`));
      res.writeHead(200, { "Content-Type": file[1], "Cache-Control": "no-cache" }).end(contents);
    } catch (error) {
      console.error("Static file read failed:", error.message);
      res.writeHead(500).end("Server error");
    }
  });
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  const port = Number(process.env.PORT || 3000);
  createApp().listen(port, "0.0.0.0", () => console.log(`LG Digital web listening on ${port}`));
}
