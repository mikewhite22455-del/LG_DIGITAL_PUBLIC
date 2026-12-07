// Server-side allowlist. No caller-controlled destinations, credentials or headers.
export const PREFIX = "/api/mining-public/v1/";
const nicehash = "https://api2.nicehash.com/main/api/v2/public/";
export const SOURCES = Object.freeze({
  "nh-simple": nicehash + "simplemultialgo/info/",
  "nh-algorithms": "https://api2.nicehash.com/main/api/v2/mining/algorithms",
  "nh-buy-info": nicehash + "buy/info/",
  "nh-global-current": nicehash + "stats/global/current/",
  "nh-global-24h": nicehash + "stats/global/24h/",
  "nh-solo": nicehash + "solo/package",
  "nh-shared": nicehash + "solo/shared/order",
  "viabtc-pools": "https://www.viabtc.com/res/pool/state/new",
});
