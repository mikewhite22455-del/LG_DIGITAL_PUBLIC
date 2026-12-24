import { compareMiningStrategy, snapshotStatus } from "./adaptive-miner.mjs";
import {
  BUYER_FEE_RATE,
  BUYING_STEPS,
  COINS,
  COMPARE_ROWS,
  MARKETPLACE_RULES,
  ORDER_CREATE_FEE,
  buildAlgoCompare,
  buildHashrateCurve,
  buildRivalBook,
  calcOrderEconomics,
  calcProfit,
  coinEdgePct,
  compareHashBudget,
  estimateBuyerFees,
  sampleVarianceOutcomes,
  sortOrderBook,
} from "./hashrate-lab.mjs";
import {
  comparePhysicalVsRental,
} from "./adaptive-miner-lab.mjs";
import { scanNiceHashProfitOptimizer } from "./nicehash-public.mjs";
import { browserPublicGet, miningFxUsable, readMiningFeed, readMiningFx } from "./mining-feed-client.mjs?v=spark-20261208";
import { withMiningSnapshots } from "./mining-snapshot-client.mjs";
import { scanVirtualPackages } from "./virtual-package-scanner.mjs";
import { scanPoolProfitCompare } from "./pool-profit-compare.mjs";
import {
  fetchDailyPayoutMovers, fetchViaBtcOverview, fetchTwoMinersOverview,
  fetchTwoMinersWallet, rankAsicCatalog,
} from "./mining-hub-live.mjs";

const NH_BUY_URL = "https://www.nicehash.com/marketplace";
const NH_ALGO_BASE = "https://www.nicehash.com/algorithm";
const NH_EASYMINING_URL = "https://www.nicehash.com/easymining";
const VIABTC_REFERRAL_URL = "https://www.viabtc.com/signup?refer=2383321";
let resolvedViaBtcUrl = VIABTC_REFERRAL_URL;
let resolvedNiceHashUrl = null;
const NH_VERIFIED_ALGO_SLUGS = new Set([
  "scrypt", "sha256", "x11", "neoscrypt", "daggerhashimoto", "equihash",
  "sha256asicboost", "zhash", "randomxmonero", "eaglesong", "kawpow",
  "beamv3", "octopus", "autolykos", "etchash", "verushash", "kheavyhash",
  "nexapow", "alephium",
]);

const COIN_COLORS = {
  BTC: { bg: "#F7931A", fg: "#FFFFFF" },
  LTC: { bg: "#345D9D", fg: "#FFFFFF" },
  DOGE: { bg: "#C2A633", fg: "#020A0D" },
  KAS: { bg: "#49EACB", fg: "#082026" },
  ZEC: { bg: "#F4B728", fg: "#020A0D" },
  XMR: { bg: "#FF6600", fg: "#FFFFFF" },
  RVN: { bg: "#384182", fg: "#FFFFFF" },
  ETC: { bg: "#328332", fg: "#FFFFFF" },
  ERG: { bg: "#1E1E1E", fg: "#EDC56A" },
  CFX: { bg: "#1F2937", fg: "#38BDF8" },
  FLUX: { bg: "#2B61D1", fg: "#FFFFFF" },
};

const CURRENCY_STORAGE_KEY = "lgd_hl_currency_v1";
function readSavedCurrency() {
  try {
    const saved = window.localStorage?.getItem(CURRENCY_STORAGE_KEY);
    if (saved === "CAD" || saved === "USD") return saved;
  } catch {}
  return "CAD";
}

const state = {
  currency: readSavedCurrency(), // "CAD" or "USD"
  btcUsd: 100000,
  usdToCad: 1.38,
  marketFx: null,
  btcWasEdited: false,
};

function fiatMultiplier() {
  return state.currency === "CAD" ? state.usdToCad : 1.0;
}

function btcToFiat(btc) {
  if (!Number.isFinite(btc)) return NaN;
  return btc * state.btcUsd * fiatMultiplier();
}

function fiatToBtc(fiat) {
  const rate = state.btcUsd * fiatMultiplier();
  if (!Number.isFinite(fiat) || !Number.isFinite(rate) || rate <= 0) return NaN;
  return fiat / rate;
}

function fmtBtc(n, digits = 6) {
  return Number.isFinite(n) ? n.toFixed(digits) : "—";
}

function fmtFiat(amount, { signed = false, showCode = true } = {}) {
  if (!Number.isFinite(amount)) return "—";
  const abs = Math.abs(amount);
  const digits = abs >= 100 ? 2 : abs >= 1 ? 2 : abs >= 0.01 ? 3 : 4;
  const sign = amount < 0 ? "-" : signed ? "+" : "";
  const formatted = abs.toLocaleString("en-CA", {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
  });
  return `${sign}$${formatted}${showCode ? ` ${state.currency}` : ""}`;
}

function fmtBtcAsFiat(btc, opts = {}) {
  return fmtFiat(btcToFiat(btc), opts);
}

function inferTickerFromAlgo(algo, fallback = "BTC") {
  const a = String(algo || "").toUpperCase();
  if (a.includes("SCRYPT")) return "LTC";
  if (a.includes("KHEAVY")) return "KAS";
  if (a.includes("EQUIHASH") || a.includes("ZELHASH")) return "ZEC";
  if (a.includes("RANDOMX")) return "XMR";
  if (a.includes("KAWPOW")) return "RVN";
  if (a.includes("ETCHASH") || a.includes("DAGGER")) return "ETC";
  if (a.includes("AUTOLYKOS")) return "ERG";
  if (a.includes("OCTOPUS")) return "CFX";
  if (a.includes("SHA256")) return "BTC";
  return fallback || "BTC";
}

function coinBadgeHtml(ticker) {
  const sym = String(ticker || "BTC").toUpperCase().split("/")[0].slice(0, 4);
  const palette = COIN_COLORS[sym] || { bg: "#071E26", fg: "#EDC56A" };
  return `<span class="hl-coin-badge" style="background:${palette.bg};color:${palette.fg}" aria-hidden="true">${sym}</span>`;
}

function nicehashAlgoSlug(algorithm) {
  return String(algorithm || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "");
}

function nicehashTargetUrl(fallbackUrl = NH_BUY_URL) {
  return resolvedNiceHashUrl || fallbackUrl;
}

function nicehashBuyUrl(algorithm) {
  if (resolvedNiceHashUrl) return resolvedNiceHashUrl;
  const slug = nicehashAlgoSlug(algorithm);
  if (!slug || !NH_VERIFIED_ALGO_SLUGS.has(slug)) return NH_BUY_URL;
  return `${NH_ALGO_BASE}/${slug}`;
}

function buyLinkHtml(algorithm, label = "Buy on NiceHash") {
  const href = nicehashBuyUrl(algorithm);
  const rel = resolvedNiceHashUrl ? "noopener noreferrer sponsored" : "noopener noreferrer";
  return `<a class="hl-buy-link" href="${escHtml(href)}" target="_blank" rel="${rel}" data-track-cta="nicehash_buy_row" data-track-cat="hashrate_lab"><img src="/assets/nicehash-mark-yellow.svg" alt="" width="14" height="14">${label}</a>`;
}

function $(id) {
  return document.getElementById(id);
}

function setText(id, value) {
  const el = $(id);
  if (el) el.textContent = value;
}

function escHtml(raw) {
  return String(raw ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function usdToFiat(usd) {
  if (!Number.isFinite(usd)) return NaN;
  return usd * fiatMultiplier();
}

function fmtUsdAsFiat(usd, opts = {}) {
  return fmtFiat(usdToFiat(usd), opts);
}

function updateCurrencyChrome() {
  document.querySelectorAll("[data-curr-label]").forEach((el) => {
    el.textContent = state.currency;
  });
  document.querySelectorAll("[data-hl-currency]").forEach((btn) => {
    const active = btn.getAttribute("data-hl-currency") === state.currency;
    btn.classList.toggle("active", active);
    btn.setAttribute("aria-pressed", String(active));
  });
  const btcCad = state.btcUsd * state.usdToCad;
  const usdSource = state.btcWasEdited ? "Manual BTC price"
    : miningFxUsable(state.marketFx, "USD") ? "BTC/USD: CoinGecko"
    : state.marketFx ? "BTC/USD: stale CoinGecko rate" : "BTC/USD: example rate";
  const cadSource = !state.marketFx ? "USD/CAD: example rate"
    : `USD/CAD: Bank of Canada daily rate (${state.marketFx.cadDate})`;
  const fxStatus = `${usdSource} · ${cadSource}`;
  setText(
    "hl-btc-fiat-ref",
    `1 BTC ≈ $${Math.round(btcCad).toLocaleString("en-CA")} CAD ($${Math.round(state.btcUsd).toLocaleString("en-US")} USD) · ${fxStatus}`,
  );
  setText("hl-example-fiat", fmtBtcAsFiat(0.000015, { signed: true }));
  const kwhUsd = typeof asicsState !== "undefined" ? asicsState.kwhUsd : 0.08;
  setText(
    "hl-asic-kwh-label",
    state.currency === "CAD"
      ? `$${usdToFiat(kwhUsd).toFixed(2)}/kWh CAD ($${kwhUsd.toFixed(2)} USD)`
      : `$${kwhUsd.toFixed(2)}/kWh USD`,
  );
}

function renderBoard() {
  const body = $("hl-board-body");
  if (!body) return;
  const rows = buildAlgoCompare();
  body.innerHTML = rows
    .map(
      (row) => `
    <tr data-coin="${row.id}">
      <td>
        <div class="hl-coin-cell">
          ${coinBadgeHtml(row.ticker)}
          <div>
            <strong>${row.ticker}</strong>
            <div class="tool-note tool-note-tight">${row.algorithm}</div>
          </div>
        </div>
      </td>
      <td class="mono">
        <strong>${fmtBtcAsFiat(row.marketPrice)}</strong> <span class="ink-dim">/${row.unit}/d</span>
        <span class="hl-sub-btc">${fmtBtc(row.marketPrice, 8)} BTC</span>
      </td>
      <td class="mono profit-pos">
        <strong>${fmtBtcAsFiat(row.poolRevenue)}</strong>
        <span class="hl-sub-btc">${fmtBtc(row.poolRevenue, 8)} BTC</span>
      </td>
      <td class="mono ${row.edgePct >= 0 ? "profit-pos" : "profit-neg"}">${row.edgePct >= 0 ? "+" : ""}${row.edgePct.toFixed(1)}%</td>
      <td class="mono">~${row.available} ${row.unit}</td>
      <td><span class="venue-pill">${"Sample only"}</span></td>
      <td>${buyLinkHtml(row.algorithm, "View market")}</td>
    </tr>`,
    )
    .join("");
}

function fillCoinSelects() {
  for (const id of ["hl-left-coin", "hl-right-coin", "hl-order-coin", "hl-chart-coin", "hl-book-coin"]) {
    const sel = $(id);
    if (!sel) continue;
    sel.innerHTML = COINS.map(
      (c) => `<option value="${c.id}">${c.ticker} · ${c.algorithm}</option>`,
    ).join("");
  }
  $("hl-left-coin").value = "btc";
  $("hl-right-coin").value = "kas";
  $("hl-order-coin").value = "btc";
  $("hl-chart-coin").value = "btc";
  if ($("hl-book-coin")) $("hl-book-coin").value = "btc";
}

function coinById(id) {
  return COINS.find((c) => c.id === id) || COINS[0];
}

function renderCompare() {
  const units = Number($("hl-units").value);
  setText("hl-units-label", `${units} units / day`);
  const left = coinById($("hl-left-coin").value);
  const right = coinById($("hl-right-coin").value);
  const l = compareHashBudget(left, units);
  const r = compareHashBudget(right, units);

  paintSide("hl-left", left, l);
  paintSide("hl-right", right, r);

  const better =
    l.netDay === r.netDay ? null : l.netDay > r.netDay ? left : right;
  const delta = Math.abs(l.netDay - r.netDay);
  setText(
    "hl-compare-summary",
    better
      ? `At ${units} units/day after the 3% buyer fee, ${better.ticker} nets about ${fmtBtcAsFiat(delta)}/day more (${fmtBtc(delta)} BTC/day) on this sample.`
      : "Both sides land the same net on this sample.",
  );
  updateHudFromCompare(better || left, better === right ? r : l);
}

function paintSide(prefix, coin, calc) {
  setText(`${prefix}-using`, `${calc.capped} ${coin.unit}`);
  setText(`${prefix}-cost`, `${fmtBtcAsFiat(calc.cost)} (${fmtBtc(calc.cost, 5)} BTC)`);
  setText(`${prefix}-revenue`, `${fmtBtcAsFiat(calc.revenue)} (${fmtBtc(calc.revenue, 5)} BTC)`);
  const netEl = $(`${prefix}-net`);
  if (netEl) {
    netEl.textContent = `${fmtBtcAsFiat(calc.netDay, { signed: true })} (${calc.netDay >= 0 ? "+" : ""}${fmtBtc(calc.netDay, 5)} BTC)`;
    netEl.className = calc.netDay >= 0 ? "profit-pos" : "profit-neg";
  }
  setText(`${prefix}-edge`, `${calc.edgePct >= 0 ? "+" : ""}${calc.edgePct.toFixed(1)}%`);
}

function syncOrderBuyLink(coin) {
  const link = $("hl-order-buy");
  if (!link || !coin) return;
  link.href = nicehashBuyUrl(coin.algorithm);
  const span = link.querySelector("span");
  if (span) {
    span.textContent = `Place ${coin.ticker} buy on NiceHash →`;
  } else {
    link.textContent = `Place ${coin.ticker} buy on NiceHash →`;
  }
}

function renderOrder() {
  const coin = coinById($("hl-order-coin").value);
  syncOrderBuyLink(coin);
  const mul = Number($("hl-price-mul").value);
  const limit = Number($("hl-limit").value);
  const budgetFiat = Number($("hl-amount").value);
  const amountBtc = fiatToBtc(budgetFiat);
  const price = coin.marketPrice * mul;
  setText(
    "hl-price-mul-label",
    `${mul.toFixed(2)}× · ${fmtBtcAsFiat(price)}/${coin.unit}/day (${fmtBtc(price, 8)} BTC)`,
  );
  setText("hl-limit-label", `${limit.toFixed(1)} ${coin.unit}`);
  setText("hl-amount-label", `${fmtFiat(budgetFiat)} (≈ ${fmtBtc(amountBtc, 5)} BTC)`);

  const eco = calcOrderEconomics({
    amountBtc,
    pricePerUnitDay: price,
    limit,
  });
  const expectedRevenue =
    coin.marketPrice > 0
      ? (coin.poolRevenue / coin.marketPrice) * eco.projectedSpend
      : 0;
  const profit = calcProfit({
    orderSpent: eco.projectedSpend,
    poolPayoutBtc: expectedRevenue,
    poolFeeRate: 0.01,
    otherFees: 0.000005,
  });

  setText(
    "hl-order-duration",
    eco.durationHours < 1
      ? `${Math.round(eco.durationHours * 60)}m`
      : `${eco.durationHours.toFixed(1)}h`,
  );
  setText("hl-order-spend", fmtBtcAsFiat(eco.projectedSpend));
  setText(
    "hl-order-fee",
    `+${fmtBtcAsFiat(eco.buyerFee)} 3% fee · ${fmtBtc(eco.projectedSpend, 5)} BTC`,
  );
  const spread = expectedRevenue - eco.totalCost;
  const spreadEl = $("hl-order-spread");
  if (spreadEl) {
    spreadEl.textContent = fmtBtcAsFiat(spread, { signed: true });
    spreadEl.className = spread >= 0 ? "profit-pos" : "profit-neg";
  }
  const marginPct =
    eco.totalCost > 0 ? (spread / eco.totalCost) * 100 : 0;
  const band = $("hl-order-band");
  if (band) {
    if (marginPct >= 5) {
      band.className = "hl-band good";
      band.textContent = `Est. margin ~${marginPct.toFixed(1)}% (${fmtBtcAsFiat(spread, { signed: true })}) after fees — uncommon; still subject to pool luck.`;
    } else if (marginPct >= 0) {
      band.className = "hl-band warn";
      band.textContent = `Est. margin ~${marginPct.toFixed(1)}% (${fmtBtcAsFiat(spread, { signed: true })}) — typical thin/break-even zone after the 3% buyer fee.`;
    } else {
      band.className = "hl-band bad";
      band.textContent = `Est. margin ${marginPct.toFixed(1)}% (${fmtBtcAsFiat(spread, { signed: true })}) — likely a loss unless pool luck / coin price helps.`;
    }
  }
  updateHud(profit, {
    spent: eco.projectedSpend,
    payout: expectedRevenue,
    source: "order sim",
    ticker: coin.ticker,
  });
}

function numberInput(id) {
  const value = $(id)?.value?.trim();
  return value ? Number(value) : NaN;
}

function renderProfit() {
  const spentFiat = numberInput("hl-profit-spent");
  const payoutFiat = numberInput("hl-profit-payout");
  const poolFee = numberInput("hl-profit-poolfee");
  const otherFiat = numberInput("hl-profit-other");
  const btcUsdInput = Number($("hl-profit-btc-usd").value);
  if (Number.isFinite(btcUsdInput) && btcUsdInput > 1000) {
    state.btcUsd = btcUsdInput;
    updateCurrencyChrome();
  }

  const spentBtc = fiatToBtc(spentFiat);
  const payoutBtc = fiatToBtc(payoutFiat);
  const otherBtc = fiatToBtc(otherFiat);
  if (![spentBtc, payoutBtc, poolFee, otherBtc].every(Number.isFinite)
      || spentBtc <= 0 || payoutBtc < 0 || poolFee < 0 || poolFee > 1 || otherBtc < 0) {
    for (const id of ["hl-profit-result", "hl-profit-usd", "hl-profit-buyer-fee", "hl-profit-total-cost", "hl-profit-net"]) {
      setText(id, "—");
    }
    const output = $("hl-profit-result");
    if (output) output.className = "";
    const band = $("hl-profit-band");
    if (band) {
      band.className = "hl-band warn";
      band.textContent = "Enter a positive spend, a payout, and both fees. Enter 0 for a fee that does not apply.";
    }
    const hud = $("hl-hud");
    if (hud && $("hl-hud-source")?.textContent?.includes("P&L calc")) hud.hidden = true;
    return;
  }

  const result = calcProfit({
    orderSpent: spentBtc,
    poolPayoutBtc: payoutBtc,
    poolFeeRate: poolFee,
    otherFees: otherBtc,
  });
  const el = $("hl-profit-result");
  if (el) {
    el.textContent = fmtBtcAsFiat(result.profit, { signed: true });
    el.className = result.profit >= 0 ? "profit-pos" : "profit-neg";
  }
  setText(
    "hl-profit-usd",
    `≈ ${result.profit >= 0 ? "+" : ""}${fmtBtc(result.profit, 6)} BTC`,
  );
  setText(
    "hl-profit-buyer-fee",
    `${fmtBtcAsFiat(result.buyerFee)} (${fmtBtc(result.buyerFee, 6)} BTC)`,
  );
  setText(
    "hl-profit-total-cost",
    `${fmtBtcAsFiat(result.totalCost)} (${fmtBtc(result.totalCost, 6)} BTC)`,
  );
  setText(
    "hl-profit-net",
    `${fmtBtcAsFiat(result.netReceived)} (${fmtBtc(result.netReceived, 6)} BTC)`,
  );
  const band = $("hl-profit-band");
  if (band) {
    const fiatProfit = btcToFiat(result.profit);
    if (result.profit > 0.00005) {
      band.className = "hl-band good";
      band.textContent = `Net ${fmtFiat(fiatProfit, { signed: true })} (+${fmtBtc(result.profit)} BTC) — solid for a small order; still not large yield.`;
    } else if (result.profit >= 0) {
      band.className = "hl-band warn";
      band.textContent = `Net ${fmtFiat(fiatProfit, { signed: true })} (+${fmtBtc(result.profit)} BTC) — matches the thin-profit reality after fees.`;
    } else {
      band.className = "hl-band bad";
      band.textContent = `Net ${fmtFiat(fiatProfit, { signed: true })} (${fmtBtc(result.profit)} BTC) — loss after the full fee stack.`;
    }
  }
  updateHud(result, {
    spent: spentBtc,
    payout: payoutBtc,
    source: "P&L calc",
    ticker: state.currency,
  });
}

function renderChart() {
  const coin = coinById($("hl-chart-coin").value);
  const curve = buildHashrateCurve(coin);
  const svg = $("hl-chart-svg");
  if (!svg) return;
  const w = 640;
  const h = 220;
  const pad = 34;
  const maxX = Math.max(...curve.map((p) => p.hashrate), 1);
  const maxY = Math.max(...curve.flatMap((p) => [p.earnings, p.cost]), 1e-12);
  const x = (v) => pad + (v / maxX) * (w - pad * 2);
  const y = (v) => h - pad - (v / maxY) * (h - pad * 2);
  const line = (key) =>
    curve
      .map((p, i) => `${i === 0 ? "M" : "L"}${x(p.hashrate).toFixed(1)} ${y(p[key]).toFixed(1)}`)
      .join(" ");
  const topLabel = fmtBtcAsFiat(maxY, { showCode: true });
  svg.innerHTML = `
    <rect x="0" y="0" width="${w}" height="${h}" fill="transparent"></rect>
    <path d="${line("earnings")}" fill="none" stroke="#42D9D5" stroke-width="2.5"></path>
    <path d="${line("cost")}" fill="none" stroke="#EDC56A" stroke-width="2.5"></path>
    <text x="${pad}" y="16" fill="#EDC56A" font-size="11" font-family="DM Sans, sans-serif" font-weight="700">Pool earnings vs buy cost+3% · ${coin.ticker} (${state.currency}/day)</text>
    <text x="${w - pad}" y="16" text-anchor="end" fill="#42D9D5" font-size="10.5" font-family="DM Mono, monospace">Peak ${topLabel}/d</text>
    <text x="${pad}" y="${h - 8}" fill="#8EAFBA" font-size="10" font-family="DM Mono, monospace">0</text>
    <text x="${w - pad}" y="${h - 8}" text-anchor="end" fill="#8EAFBA" font-size="10" font-family="DM Mono, monospace">${maxX} ${coin.unit}</text>
  `;
}

function updateHudFromCompare(coin, calc) {
  const profit = calcProfit({
    orderSpent: calc.cost / (1 + BUYER_FEE_RATE),
    poolPayoutBtc: calc.revenue,
    poolFeeRate: 0.01,
    otherFees: 0,
  });
  updateHud(profit, {
    spent: calc.cost / (1 + BUYER_FEE_RATE),
    payout: calc.revenue,
    source: "compare",
    ticker: coin.ticker,
  });
}

function updateHud(result, meta) {
  const wrap = $("hl-hud");
  if (!wrap) return;
  wrap.hidden = false;
  setText("hl-hud-source", `Live P&L · ${meta.source} (${state.currency})`);
  setText("hl-hud-ticker", meta.ticker);
  const p = $("hl-hud-profit");
  if (p) {
    p.textContent = fmtBtcAsFiat(result.profit, { signed: true });
    p.className = result.profit >= 0 ? "profit-pos" : "profit-neg";
  }
  setText("hl-hud-spent", fmtBtcAsFiat(meta.spent));
  setText("hl-hud-payout", fmtBtcAsFiat(meta.payout));
  setText("hl-hud-create-fee", `${fmtBtcAsFiat(ORDER_CREATE_FEE)} (${fmtBtc(ORDER_CREATE_FEE, 5)} BTC)`);
}

let optimizerPayload = null;
let optimizerTab = "seller";
let scanning = false;

function renderOptimizerList() {
  const list = $("hl-optimizer-list");
  if (!list) return;
  if (!optimizerPayload) {
    list.innerHTML = "";
    return;
  }
  const buyer = optimizerTab === "buyer";
  const rows = buyer ? optimizerPayload.buyerTop10 : optimizerPayload.sellerTop10;
  list.innerHTML = rows.map(row => {
    const description = buyer
      ? `Minimum bid ${row.minPrice} BTC/${row.unit}/day · ${row.marketPrice > 0 ? "Reference rate " + row.marketPrice + " BTC/" + row.unit + "/day" : "Reference rate unavailable"}`
      : `Raw provider rate ${row.paying} · network speed ${row.speed}`;
    return `<li class="hl-opt-item">
      <div class="hl-coin-cell"><div>
        <strong class="nh-font">${escHtml(row.title || row.algorithm)}</strong>
        <div class="hl-opt-meta">${escHtml(description)}</div>
      </div></div><span class="venue-pill">Quote only</span></li>`;
  }).join("") || '<li class="tool-note">No comparable market quotes.</li>';
}

function renderMiningStrategy() {
  const form = $("hl-strategy-form");
  if (!form) return;
  const fields = Object.fromEntries(
    Array.from(new FormData(form), ([key, value]) => [key, value === "" ? NaN : Number(value)]),
  );
  const result = compareMiningStrategy(fields);
  if (!result) {
    setText("hl-strategy-result", "Enter valid non-negative values and a run time of up to 240 hours.");
    return;
  }
  const days = result.payoutDays === null ? "unavailable" : `${result.payoutDays.toFixed(1)} days`;
  setText("hl-strategy-result", [
    `Estimated gross ${fmtUsdAsFiat(result.gross)}`,
    `Physical net ${fmtUsdAsFiat(result.physicalNet)} (power ${fmtUsdAsFiat(result.power)})`,
    `Rental net ${fmtUsdAsFiat(result.rentalNet)} (cost ${fmtUsdAsFiat(result.rental)}, ${result.withinCap ? "within cap" : "above cap"})`,
    `Payout threshold ${days}`,
  ].join(" · "));
}

function renderBuyerHowto() {
  const steps = $("hl-howto-steps");
  if (steps) {
    steps.innerHTML = BUYING_STEPS.map(
      (step, i) => `
      <li class="hl-opt-item">
        <div>
          <strong class="nh-font">${String(i + 1).padStart(2, "0")} · ${step.title}</strong>
          <small class="ink-dim" style="display:block;margin-top:0.25rem">${step.body}</small>
        </div>
      </li>`,
    ).join("");
  }
  const compare = $("hl-howto-compare");
  if (compare) {
    compare.innerHTML = COMPARE_ROWS.map(
      (row) => `
      <tr>
        <td>${row.label}</td>
        <td class="ink-dim">${row.cloud}</td>
        <td style="color:var(--teal)">${row.nice}</td>
      </tr>`,
    ).join("");
  }
  const rules = $("hl-rules-grid");
  if (rules) {
    rules.innerHTML = MARKETPLACE_RULES.map(
      (rule) => `
      <article>
        <h3>${rule.title}</h3>
        <p>${rule.body}</p>
      </article>`,
    ).join("");
  }
}

function renderBookRank() {
  const coinSel = $("hl-book-coin");
  const mulEl = $("hl-book-price-mul");
  if (!coinSel || !mulEl) return;
  const coin = coinById(coinSel.value);
  const mul = Number(mulEl.value) || 1;
  const price = Number((coin.marketPrice * mul).toFixed(8));
  setText(
    "hl-book-price-label",
    `${mul.toFixed(2)}× · ${fmtBtcAsFiat(price)}/${coin.unit}/day (${fmtBtc(price, 8)} BTC)`,
  );
  const ranked = sortOrderBook(buildRivalBook(coin, price));
  const yourIdx = ranked.findIndex((o) => o.id === "you");
  const yourRank = yourIdx >= 0 ? yourIdx + 1 : ranked.length;
  const winning = yourRank <= 3;
  setText("hl-book-rank-value", `#${yourRank} of ${ranked.length}`);
  setText("hl-book-rank-status", winning ? "Near top of book" : "Raise price to climb");
  const list = $("hl-book-list");
  if (list) {
    list.innerHTML = ranked
      .slice(0, 7)
      .map((order, index) => {
        const isYou = order.id === "you";
        return `
        <li class="hl-opt-item" style="${isYou ? "border-color:rgba(237,197,106,0.65);background:rgba(237,197,106,0.1)" : ""}">
          <div>
            <strong class="nh-font">#${index + 1} · ${isYou ? "YOU" : order.kind.toUpperCase()}</strong>
            <small class="mono ink-dim" style="display:block;margin-top:0.2rem">
              ${fmtBtc(order.price, 8)} BTC/${coin.unit}/day
              ${isYou ? "" : ` · ${order.limit} ${coin.unit}`}
            </small>
          </div>
        </li>`;
      })
      .join("");
  }
  const link = $("hl-book-buy");
  if (link) {
    link.href = nicehashBuyUrl(coin.algorithm);
    link.textContent = `Open ${coin.ticker} on NiceHash`;
  }
}

function renderExtraLabs() {
  const coin = coinById(($("hl-book-coin") || {}).value || "btc");
  const hours = Number(($("hl-var-hours") || {}).value) || 4;
  setText("hl-var-hours-label", `${hours}h`);
  const expectedNet =
    (coin.poolRevenue - coin.marketPrice * (1 + BUYER_FEE_RATE)) *
    Math.min(8, coin.available) *
    (hours / 24);
  const samples = sampleVarianceOutcomes(expectedNet, hours);
  const min = Math.min(...samples);
  const max = Math.max(...samples);
  const span = Math.max(max - min, 1e-12);
  const bars = $("hl-var-bars");
  if (bars) {
    bars.innerHTML = samples
      .map((v) => {
        const h = 12 + ((v - min) / span) * 88;
        return `<span class="${v < 0 ? "neg" : ""}" style="height:${h.toFixed(1)}%"></span>`;
      })
      .join("");
  }
  setText("hl-var-range", `Sample range ${fmtBtc(min, 8)} → ${fmtBtc(max, 8)} BTC`);

  const chase = Number(($("hl-chase-pct") || {}).value) || 0;
  setText("hl-chase-label", `+${chase}%`);
  const baseEdge = coinEdgePct(coin);
  const chasedPrice = coin.marketPrice * (1 + chase / 100);
  const afterEdge =
    chasedPrice > 0 ? ((coin.poolRevenue - chasedPrice) / chasedPrice) * 100 : 0;
  const baseEl = $("hl-chase-base");
  const afterEl = $("hl-chase-after");
  if (baseEl) {
    baseEl.textContent = `${baseEdge >= 0 ? "+" : ""}${baseEdge.toFixed(1)}%`;
    baseEl.className = baseEdge >= 0 ? "profit-pos" : "profit-neg";
  }
  if (afterEl) {
    afterEl.textContent = `${afterEdge >= 0 ? "+" : ""}${afterEdge.toFixed(1)}%`;
    afterEl.className = afterEdge < 3 ? "profit-neg" : "profit-pos";
  }
  setText(
    "hl-chase-bid",
    `Bid ${fmtBtc(chasedPrice, 8)} BTC /${coin.unit}/day · ${fmtBtcAsFiat(chasedPrice)}`,
  );

  setText(
    "hl-radar-copy",
    `Sample available marketplace hashrate near ${coin.ticker}.`,
  );
  setText("hl-radar-units", String(Math.round(coin.available)));
  setText("hl-radar-unit-label", coin.unit);
}

function renderAllViews() {
  renderMiningStrategy();
  renderAdaptiveMinerStrategyLab();
  updateCurrencyChrome();
  renderBuyerHowto();
  renderBookRank();
  renderExtraLabs();
  renderBoard();
  renderCompare();
  renderOrder();
  renderChart();
  renderProfit();
  renderOptimizerList();
  renderVirtualPackagesList();
  renderVirtualSession();
  renderMoversTable();
  renderAsicsTable();
  renderFleetPanel();
  renderBiggestPoolsTable();
  renderViaBtcGrid();
  renderTwoMinersGrid();
  renderTwoMinersWallet();
  renderPoolCompareResult();
}

function switchCurrency(nextCurrency) {
  if (nextCurrency !== "CAD" && nextCurrency !== "USD") return;
  if (state.currency === nextCurrency) return;
  const prevMult = fiatMultiplier();
  state.currency = nextCurrency;
  try {
    window.localStorage?.setItem(CURRENCY_STORAGE_KEY, nextCurrency);
  } catch {}
  const nextMult = fiatMultiplier();
  const ratio = nextMult / prevMult;

  // Convert fiat input boxes smoothly so the user's entered values stay equivalent in the new currency
  for (const id of ["hl-profit-spent", "hl-profit-payout", "hl-profit-other"]) {
    const el = $(id);
    if (el) {
      const val = Number(el.value);
      if (Number.isFinite(val)) {
        el.value = (val * ratio).toFixed(id === "hl-profit-other" ? 2 : 0);
      }
    }
  }
  const amountEl = $("hl-amount");
  if (amountEl) {
    const val = Number(amountEl.value);
    if (Number.isFinite(val)) {
      const snapped = Math.max(25, Math.min(2500, Math.round((val * ratio) / 25) * 25));
      amountEl.value = String(snapped);
    }
  }
  const vmBudgetEl = $("hl-vm-budget");
  if (vmBudgetEl) {
    const curBudget = Number(vmBudgetEl.value) || vmState.budgetFiat;
    const min = Number(vmBudgetEl.min) || 25;
    const max = Number(vmBudgetEl.max) || 1500;
    const snapped = Math.max(min, Math.min(max, Math.round((curBudget * ratio) / 25) * 25));
    vmBudgetEl.value = String(snapped);
    vmState.budgetFiat = snapped;
  } else {
    vmState.budgetFiat = Math.max(25, Math.round((vmState.budgetFiat * ratio) / 25) * 25);
  }
  if (Array.isArray(vmState.points)) {
    vmState.points = vmState.points.map((p) => ({
      ...p,
      payout: p.payout * ratio,
      spend: p.spend * ratio,
    }));
  }
  const alertEl = $("hl-pc-alert-target");
  if (alertEl && alertEl.value !== "") {
    const val = Number(alertEl.value);
    if (Number.isFinite(val)) {
      alertEl.value = (val * ratio).toFixed(2);
    }
  }
  renderAllViews();
}

let pendingMarketFx;
async function fetchLiveBtcRate() {
  if (!pendingMarketFx) {
    pendingMarketFx = readMiningFx().then(quote => {
      if (!quote) return;
      state.marketFx = quote;
      state.usdToCad = quote.usdToCad;
      if (!state.btcWasEdited) {
        state.btcUsd = quote.btcUsd;
        const input = $("hl-profit-btc-usd");
        if (input) input.value = String(quote.btcUsd);
      }
      renderAllViews();
    }).finally(() => { pendingMarketFx = undefined; });
  }
  return pendingMarketFx;
}

function marketInputs() {
  const quote = state.marketFx;
  return { quote, btcUsd: quote?.btcUsd ?? 100000, usdToCad: quote?.usdToCad ?? 1.38 };
}

function marketFiat(usd, quote, opts = {}) {
  return fmtFiat(state.currency === "CAD" ? usd * (quote?.usdToCad ?? 1.38) : usd, opts);
}

function marketFxLabel(quote) {
  if (!miningFxUsable(quote, state.currency)) return "Estimate · exchange rate unavailable or stale";
  return state.currency === "CAD" ? `FX: CoinGecko + Bank of Canada (${quote.cadDate})` : "BTC/USD: CoinGecko";
}

function snapshotSuffix(source) {
  return source.observedAt ? ` · Provider snapshot captured ${new Date(source.observedAt).toLocaleTimeString()}` : "";
}

async function scanNiceHashOptimizer() {
  const source = withMiningSnapshots(browserPublicGet);
  const btn = $("hl-scan-all");
  if (scanning) return;
  scanning = true;
  optimizerPayload = null;
  renderOptimizerList();
  if (btn) {
    btn.disabled = true;
    btn.textContent = "Scanning...";
  }
  setText("hl-optimizer-status", "Scanning NiceHash public algorithms…");
  try {
    let body;
    try {
      body = await readMiningFeed("/api/nicehash/optimizer", {
        valid: data => data?.basis === "quotes-only" && Array.isArray(data.sellerTop10) && Array.isArray(data.buyerTop10),
      });
    } catch {
      body = await scanNiceHashProfitOptimizer(source.fetch);
    }

    const scanned = body.marketsScanned || {};
    const quoteAt = source.observedAt ?? Date.parse(body.scannedAt);
    if (snapshotStatus(quoteAt, Date.now(), 120000) !== "Recent") throw new Error("Expired quotes");
    optimizerPayload = body;
    window.setTimeout(() => {
      if (optimizerPayload !== body) return;
      optimizerPayload = null;
      renderOptimizerList();
      setText("hl-optimizer-status", "Market quotes expired. Refresh the scan.");
    }, Math.max(0, quoteAt + 120001 - Date.now()));
    setText(
      "hl-optimizer-status",
      `${snapshotStatus(quoteAt, Date.now())} market snapshot · ${scanned.sellerAlgorithms || 0} seller algos · ${scanned.buyerAlgorithms || 0} buyer markets · ${new Date(quoteAt).toLocaleTimeString()} · Quotes only`,
    );
    renderOptimizerList();
  } catch {
    optimizerPayload = null;
    renderOptimizerList();
    setText("hl-optimizer-status", "Live NiceHash data unavailable. Real P&L still works with your own numbers.");
  } finally {
    scanning = false;
    if (btn) {
      btn.disabled = false;
      btn.textContent = "Scan All";
    }
  }
}

/* =========================================================================
   v2.5.4 Upgrades: Virtual Mining Studio, Payout Movers, 47 ASICs + Fleet,
   2Miners Live Pool & Wallet Monitor, and NiceHash vs ViaBTC Pool Compare
   ========================================================================= */

const FLEET_STORAGE_KEY = "lgd_my_asic_fleet_v1";

const vmState = {
  mode: "rentals", // "rentals" | "easymining"
  offers: [],
  selectedIdx: 0,
  running: false,
  timerId: null,
  elapsedHours: 0,
  targetHours: 12,
  budgetFiat: 250,
  points: [{ h: 0, payout: 0, spend: 0 }],
};

const moversState = {
  items: [],
  filter: "biggest",
  timerId: null,
  liveSources: [],
};

const asicsState = {
  items: [],
  kwhUsd: 0.08,
  algo: "ALL",
  sort: "net",
  search: "",
  fleet: loadSavedFleet(), // { [id]: qty }
};

const viaBtcState = {
  biggestPools: [],
  coins: [],
  isLive: false,
  liveCount: 0,
};

const twoMinersState = {
  pools: [],
  liveCount: 0,
  walletData: null,
  walletError: null,
};

let poolComparePayload = null;
let poolCompareRequest = 0;
const poolHistory = new Map();


function loadSavedFleet() {
  try {
    const raw = window.localStorage.getItem(FLEET_STORAGE_KEY);
    if (!raw) return { "s21-pro": 1, "antminer-l9-16": 1 };
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === "object" ? parsed : {};
  } catch {
    return { "s21-pro": 1 };
  }
}

function saveFleet() {
  try {
    window.localStorage.setItem(FLEET_STORAGE_KEY, JSON.stringify(asicsState.fleet));
  } catch {
    // Ignore storage restrictions
  }
}

function vmBuyUrl(offer) {
  if (offer?.mode === "easymining") return NH_EASYMINING_URL;
  return nicehashBuyUrl(offer?.algorithm || "SHA256AsicBoost");
}

function renderVirtualPackagesList() {
  const list = $("hl-vm-list");
  if (!list) return;
  if (!vmState.offers.length) {
    list.innerHTML = `<li class="tool-note">No current offers to display.</li>`;
    return;
  }
  list.innerHTML = vmState.offers
    .slice(0, 6)
    .map((offer, idx) => {
      const sym = inferTickerFromAlgo(offer.algorithm, "BTC");
      const active = idx === vmState.selectedIdx;
      const edgeText =
        offer.expectedEdgePct == null
          ? "Net unavailable"
          : `${offer.expectedEdgePct >= 0 ? "+" : ""}${Number(offer.expectedEdgePct).toFixed(1)}% est. edge`;
      const costText = Number(offer.costBtc) > 0 ? `${offer.costBtc} BTC` : "Quote only";
      return `<li class="hl-opt-item ${active ? "top" : ""}" style="cursor:pointer" data-vm-select="${idx}">
        <div class="hl-coin-cell">
          <span class="rank">#${offer.rank || idx + 1}</span>
          ${coinBadgeHtml(sym)}
          <div>
            <div><strong class="nh-font">${escHtml(offer.title || offer.algorithm)}</strong></div>
            <div class="hl-opt-meta">${costText} · ${escHtml(edgeText)} · ${escHtml(offer.detail || "")}</div>
          </div>
        </div>
        <div class="hl-opt-actions">
          <a class="hl-buy-link" href="${vmBuyUrl(offer)}" target="_blank" rel="noopener noreferrer" data-vm-buy-stop="1">
            <img src="/assets/nicehash-mark-yellow.svg" alt="" width="14" height="14">Buy
          </a>
        </div>
      </li>`;
    })
    .join("");
}

function stepVirtualSession(deltaHours) {
  // A standalone educational example. Never derive a payout from a quote or solo odds.
  const nextH = Math.min(vmState.targetHours, vmState.elapsedHours + deltaHours);
  const sample = COINS[0];
  const model = estimateBuyerFees({
    marketPrice: sample.marketPrice, poolRevenue: sample.poolRevenue,
    orderSpent: fiatToBtc(vmState.budgetFiat * nextH / vmState.targetHours),
    poolFeeRate: 0.01, otherFees: 0,
  });
  if (!model) return;
  const spend = btcToFiat(model.totalCost);
  const payout = btcToFiat(model.poolPayoutBtc - model.poolFee);
  vmState.elapsedHours = nextH;
  vmState.points.push({ h: nextH, payout, spend });
  if (vmState.points.length > 48) vmState.points = vmState.points.slice(-48);
  if (vmState.elapsedHours >= vmState.targetHours) {
    stopVirtualTimer();
  }
  renderVirtualSession();
}

function stopVirtualTimer() {
  if (vmState.timerId) {
    window.clearInterval(vmState.timerId);
    vmState.timerId = null;
  }
  vmState.running = false;
}

function resetVirtualSession() {
  stopVirtualTimer();
  vmState.elapsedHours = 0;
  vmState.points = [{ h: 0, payout: 0, spend: 0 }];
  renderVirtualSession();
}

function renderVirtualSession() {
  setText("hl-vm-selected-title", `Sample ${COINS[0].ticker} rental · 1% pool fee · no withdrawal fees`);
  setText("hl-vm-budget-label", `${fmtFiat(vmState.budgetFiat)} · ${vmState.targetHours}h example · ${fmtFiat(btcToFiat(1))}/BTC assumed`);
  const last = vmState.points[vmState.points.length - 1] || { h: 0, payout: 0, spend: 0 };
  const net = last.payout - last.spend;
  const roi = last.spend > 0 ? (net / last.spend) * 100 : 0;
  const pct = Math.min(100, (vmState.elapsedHours / vmState.targetHours) * 100);

  setText("hl-vm-payout", fmtFiat(last.payout));
  setText("hl-vm-spend", fmtFiat(last.spend));
  const netEl = $("hl-vm-net");
  if (netEl) {
    netEl.textContent = fmtFiat(net, { signed: true });
    netEl.className = net >= 0 ? "profit-pos" : "profit-neg";
  }
  setText("hl-vm-elapsed", `Elapsed: ${vmState.elapsedHours.toFixed(1)}h / ${vmState.targetHours.toFixed(1)}h`);
  setText("hl-vm-roi", `ROI: ${roi >= 0 ? "+" : ""}${roi.toFixed(1)}%`);
  const bar = $("hl-vm-progress");
  if (bar) bar.style.width = `${pct.toFixed(1)}%`;

  const pill = $("hl-vm-state-pill");
  if (pill) {
    pill.textContent = vmState.running
      ? "Simulation running"
      : vmState.elapsedHours >= vmState.targetHours
        ? "Completed"
        : vmState.elapsedHours > 0
          ? "Paused"
          : "Ready";
  }
  const toggleBtn = $("hl-vm-toggle");
  if (toggleBtn) {
    toggleBtn.textContent = vmState.running ? "⏸ Pause Session" : vmState.elapsedHours > 0 && vmState.elapsedHours < vmState.targetHours ? "▶ Resume Session" : "Start simulation";
  }

  // The standalone sample chart does not depend on a live marketplace offer.
  const svg = $("hl-vm-chart");
  if (!svg) return;
  const w = 600;
  const h = 185;
  const pad = 32;
  const maxY = Math.max(vmState.budgetFiat * 1.15, ...vmState.points.flatMap((p) => [p.payout, p.spend]), 10);
  const x = (hrs) => pad + (hrs / vmState.targetHours) * (w - pad * 2);
  const y = (val) => h - pad - (val / maxY) * (h - pad * 2);
  const pathFor = (key) =>
    vmState.points
      .map((p, idx) => `${idx === 0 ? "M" : "L"}${x(p.h).toFixed(1)} ${y(p[key]).toFixed(1)}`)
      .join(" ");
  const payoutPath = pathFor("payout");
  const spendPath = pathFor("spend");
  const lastX = x(last.h).toFixed(1);
  const lastPayoutY = y(last.payout).toFixed(1);
  const lastSpendY = y(last.spend).toFixed(1);

  svg.innerHTML = `
    <rect x="0" y="0" width="${w}" height="${h}" fill="transparent"></rect>
    <line x1="${pad}" y1="${h - pad}" x2="${w - pad}" y2="${h - pad}" stroke="rgba(255,255,255,0.12)" stroke-width="1"></line>
    <line x1="${pad}" y1="${pad}" x2="${w - pad}" y2="${pad}" stroke="rgba(255,255,255,0.06)" stroke-dasharray="4 4"></line>
    <path d="${spendPath}" fill="none" stroke="#EDC56A" stroke-width="2.4" stroke-dasharray="5 3"></path>
    <path d="${payoutPath}" fill="none" stroke="#42D9D5" stroke-width="2.8"></path>
    <circle cx="${lastX}" cy="${lastPayoutY}" r="4.5" fill="#42D9D5"></circle>
    <circle cx="${lastX}" cy="${lastSpendY}" r="3.5" fill="#EDC56A"></circle>
    <text x="${pad}" y="17" fill="#EDC56A" font-size="11" font-family="DM Sans, sans-serif" font-weight="700">Sample rental revenue vs spend · ${escHtml(COINS[0].ticker)} (${state.currency})</text>
    <text x="${w - pad}" y="17" text-anchor="end" fill="#42D9D5" font-size="10.5" font-family="DM Mono, monospace">Target ${fmtFiat(maxY, { showCode: false })}</text>
    <text x="${pad}" y="${h - 9}" fill="#8EAFBA" font-size="10" font-family="DM Mono, monospace">0h</text>
    <text x="${w / 2}" y="${h - 9}" text-anchor="middle" fill="#8EAFBA" font-size="10" font-family="DM Mono, monospace">${(vmState.targetHours / 2).toFixed(0)}h</text>
    <text x="${w - pad}" y="${h - 9}" text-anchor="end" fill="#8EAFBA" font-size="10" font-family="DM Mono, monospace">${vmState.targetHours}h</text>
  `;
}

let packageGeneration = 0;
async function fetchVirtualPackages(mode = vmState.mode) {
  const generation = ++packageGeneration;
  const source = withMiningSnapshots(browserPublicGet);
  vmState.mode = mode;
  vmState.offers = [];
  vmState.selectedIdx = 0;
  renderVirtualPackagesList();
  setText("hl-vm-status", "Scanning NiceHash…");
  try {
    const body = await readMiningFeed(`/api/mining/virtual-packages?mode=${encodeURIComponent(mode)}`, {
      fallback: () => scanVirtualPackages(mode, { fetchImpl: source.fetch }),
      valid: data => data?.mode === mode && data.basis === "quotes-and-solo-ev" && Array.isArray(data.offers),
    });
    if (generation !== packageGeneration) return;
    const stamp = source.observedAt ?? body.scannedAtMs;
    if (snapshotStatus(stamp, Date.now(), 120000) !== "Recent") throw new Error("Expired packages");
    vmState.offers = body.offers.filter(row => row.mode === mode);
    setText("hl-vm-status", `${vmState.offers.length} ${mode === "easymining" ? "solo BTC estimates" : "rental quotes · no verified pool revenue"}${snapshotSuffix(source)}`);
    window.setTimeout(() => {
      if (generation !== packageGeneration) return;
      vmState.offers = [];
      renderVirtualPackagesList();
      setText("hl-vm-status", "Expired. Refresh packages.");
    }, Math.max(0, stamp + 120001 - Date.now()));
  } catch {
    if (generation !== packageGeneration) return;
    vmState.offers = [];
    setText("hl-vm-status", "Fresh NiceHash offers unavailable.");
  }
  renderVirtualPackagesList();
}

/* ---- Daily Payout Movers (Biggest Global Pools First + Live Feeds) ---- */
function renderMoversTable() {
  const body = $("hl-movers-body");
  if (!body) return;
  let rows = [...moversState.items];
  if (moversState.filter === "losers") {
    rows.sort((a, b) => a.change24hPct - b.change24hPct);
  } else if (moversState.filter === "gainers") {
    rows.sort((a, b) => b.change24hPct - a.change24hPct);
  } else if (moversState.filter === "viabtc") {
    rows = rows.filter((r) => r.pool === "ViaBTC");
    rows.sort((a, b) => b.usdPerUnitDay - a.usdPerUnitDay);
  } else if (moversState.filter === "2miners") {
    rows = rows.filter((r) => r.pool === "2Miners");
    rows.sort((a, b) => b.usdPerUnitDay - a.usdPerUnitDay);
  } else if (moversState.filter === "nicehash") {
    rows = rows.filter((r) => r.pool === "NiceHash");
    rows.sort((a, b) => b.usdPerUnitDay - a.usdPerUnitDay);
  } else {
    // Default: World's Biggest Pools with Best Payouts First
    rows.sort((a, b) => {
      const ta = Number(a.poolTier) || 99;
      const tb = Number(b.poolTier) || 99;
      if (ta !== tb) return ta - tb;
      return b.usdPerUnitDay - a.usdPerUnitDay;
    });
  }
  if (!rows.length) {
    body.innerHTML = `<tr><td colspan="6" class="tool-note">No payout movers loaded yet. Tap Refresh Live.</td></tr>`;
    return;
  }
  body.innerHTML = rows
    .slice(0, 20)
    .map((r) => {
      const tone = r.change24hPct > 0.2 ? "up" : r.change24hPct < -0.2 ? "down" : "flat";
      const sign = r.change24hPct > 0 ? "+" : "";
      const sym = r.ticker || inferTickerFromAlgo(r.algorithm);
      let safeUrl = /^https:\/\//i.test(String(r.url || "")) ? r.url : NH_BUY_URL;
      if (r.pool === "ViaBTC") safeUrl = resolvedViaBtcUrl;
      else if (r.pool === "NiceHash") safeUrl = nicehashTargetUrl(safeUrl);
      const isSponsored = (r.pool === "ViaBTC") || (r.pool === "NiceHash" && Boolean(resolvedNiceHashUrl));
      const rel = isSponsored ? "noopener noreferrer sponsored" : "noopener noreferrer";
      const tierTag = Number(r.poolTier) >= 1 && Number(r.poolTier) <= 9 ? `#${r.poolTier} ` : "";
      const shareSub = Number(r.sharePct) > 0 ? `${r.sharePct}% share · ` : "";
      const feeSub = r.feePct != null ? `${r.feePct}% fee` : "Live pool";
      return `<tr>
        <td>
          <div class="hl-coin-cell">
            ${coinBadgeHtml(sym)}
            <div>
              <strong>${escHtml(r.algorithm)}</strong>
              <div class="tool-note tool-note-tight">${escHtml(sym)} · per ${escHtml(r.unit)}</div>
            </div>
          </div>
        </td>
        <td>
          <strong>${escHtml(tierTag + r.pool)}</strong>
          <div class="tool-note tool-note-tight">${escHtml(shareSub + feeSub)}</div>
        </td>
        <td class="mono"><strong>${marketFiat(r.usdPerUnitDay, moversState.fx)}</strong> <span class="ink-dim">/${escHtml(r.unit)}/d</span></td>
        <td><span class="hl-delta-pill ${tone}">${sign}${Number(r.change24hPct).toFixed(2)}%</span></td>
        <td><span class="venue-pill">${r.pool === "2Miners" && r.live ? "POOL STATS · BENCHMARK PAYOUT" : r.live ? (moversState.snapshot ? "PROVIDER DATA" : "POOL FEED") : "BENCHMARK"}</span><div class="tool-note">${marketFxLabel(moversState.fx)}</div></td>
        <td><a class="hl-buy-link" href="${escHtml(safeUrl)}" target="_blank" rel="${rel}">${r.pool === "NiceHash" ? "NiceHash →" : r.pool === "ViaBTC" ? "ViaBTC →" : "Pool →"}</a></td>
      </tr>`;
    })
    .join("");
}

let moversRequest = 0;
async function fetchMovers() {
  const request = ++moversRequest;
  const source = withMiningSnapshots(browserPublicGet);
  try {
    await fetchLiveBtcRate();
    const { quote, btcUsd, usdToCad } = marketInputs();
    const body = await readMiningFeed(`/api/mining/movers?btcUsd=${encodeURIComponent(btcUsd)}`, {
      fallback: () => fetchDailyPayoutMovers({
        fetchImpl: source.fetch, btcUsd, usdToCad,
      }),
      valid: data => Array.isArray(data?.items) && data.btcUsd === btcUsd,
    });
    if (request !== moversRequest) return;
    moversState.fx = quote;
    moversState.snapshot = source.observedAt;
    moversState.items = Array.isArray(body.items) ? body.items : [];
    moversState.liveSources = Array.isArray(body.liveSources) ? body.liveSources : [];
    const srcText = moversState.liveSources.length ? `${source.observedAt ? "Provider data" : "Live feeds"}: ${moversState.liveSources.join(", ")}` : "Benchmark only · live rates unavailable";
    setText(
      "hl-movers-status",
      `${moversState.items.length} algorithm/pool pairs across ${body.totalPools || 10} pools · ${srcText}${snapshotSuffix(source)} · Checked ${new Date().toLocaleTimeString()}`,
    );
    renderMoversTable();
  } catch {
    if (request === moversRequest) {
      setText("hl-movers-status", "Could not reach live payout feeds. Tap Refresh Live to retry.");
      moversState.items = [];
      renderMoversTable();
    }
  }
}

/* ---- Top 47 ASIC Miners Leaderboard + My Fleet ROI Builder ---- */
function renderAsicsTable() {
  const body = $("hl-asics-body");
  if (!body) return;
  const q = asicsState.search.trim().toLowerCase();
  let list = asicsState.items.filter((rig) => {
    if (asicsState.algo === "QUIET") {
      if (rig.cooling !== "Quiet Home") return false;
    } else if (asicsState.algo !== "ALL" && rig.algo !== asicsState.algo) {
      return false;
    }
    if (!q) return true;
    return `${rig.model} ${rig.maker} ${rig.coin} ${rig.algo} ${rig.cooling}`.toLowerCase().includes(q);
  });

  if (asicsState.sort === "roi") {
    list.sort((a, b) => (a.paybackDays ?? 999999) - (b.paybackDays ?? 999999));
  } else if (asicsState.sort === "breakeven") {
    list.sort((a, b) => b.breakEvenKwhUsd - a.breakEvenKwhUsd);
  } else if (asicsState.sort === "efficiency") {
    list.sort((a, b) => a.efficiency - b.efficiency);
  } else {
    list.sort((a, b) => b.dailyNetUsd - a.dailyNetUsd);
  }

  setText("hl-asic-count-pill", `${list.length} of ${asicsState.items.length} Machines`);
  if (!list.length) {
    body.innerHTML = `<tr><td colspan="6" class="tool-note">No ASIC machines match that filter.</td></tr>`;
    return;
  }

  body.innerHTML = list
    .map((rig, idx) => {
      const qty = asicsState.fleet[rig.id] || 0;
      const netCls = rig.dailyNetUsd >= 0 ? "profit-pos" : "profit-neg";
      const roiLabel = rig.paybackDays ? `${rig.paybackDays}d (${rig.annualRoiPct}%/yr)` : "Unprofitable";
      return `<tr>
        <td>
          <div class="hl-coin-cell">
            <span class="rank" style="min-width:1.6rem">#${idx + 1}</span>
            ${coinBadgeHtml(rig.coin)}
            <div>
              <strong>${escHtml(rig.model)}</strong>
              <div class="tool-note tool-note-tight">${escHtml(rig.maker)} · ${escHtml(rig.algo)} · ${escHtml(rig.cooling)} · Est. ${fmtUsdAsFiat(rig.priceUsd)}</div>
            </div>
          </div>
        </td>
        <td class="mono">
          <strong>${rig.hashrate} ${escHtml(rig.unit)}</strong>
          <span class="hl-sub-btc">${rig.watts.toLocaleString()} W · ${rig.efficiency} J/${escHtml(rig.unit.split("/")[0])}</span>
        </td>
        <td class="mono">
          ${fmtUsdAsFiat(rig.dailyGrossUsd)}
          <span class="hl-sub-btc">Power -${fmtUsdAsFiat(rig.dailyPowerUsd)}</span>
        </td>
        <td class="mono ${netCls}"><strong>${fmtUsdAsFiat(rig.dailyNetUsd, { signed: true })}</strong>/d</td>
        <td class="mono">
          <strong>${escHtml(roiLabel)}</strong>
          <span class="hl-sub-btc">Break-even $${usdToFiat(rig.breakEvenKwhUsd).toFixed(3)}/kWh ${state.currency}</span>
        </td>
        <td>
          <button type="button" class="hl-chip ${qty > 0 ? "active" : ""}" data-fleet-add="${escHtml(rig.id)}">
            ${qty > 0 ? `In Fleet (${qty}) +` : "+ My Fleet"}
          </button>
        </td>
      </tr>`;
    })
    .join("");
}

function renderFleetPanel() {
  const listEl = $("hl-fleet-list");
  if (!listEl) return;
  const byId = new Map(asicsState.items.map((r) => [r.id, r]));
  const entries = Object.entries(asicsState.fleet)
    .filter(([id, qty]) => qty > 0 && byId.has(id))
    .map(([id, qty]) => ({ rig: byId.get(id), qty }));

  let totalGrossUsd = 0;
  let totalPowerUsd = 0;
  let totalWatts = 0;
  let totalCapexUsd = 0;
  let totalUnits = 0;

  for (const { rig, qty } of entries) {
    totalGrossUsd += rig.dailyGrossUsd * qty;
    totalPowerUsd += rig.dailyPowerUsd * qty;
    totalWatts += rig.watts * qty;
    totalCapexUsd += rig.priceUsd * qty;
    totalUnits += qty;
  }

  const totalNetUsd = totalGrossUsd - totalPowerUsd;
  const totalKw = totalWatts / 1000;
  const amps240 = totalWatts / 240;
  const blendedRoiDays = totalNetUsd > 0 ? Math.round(totalCapexUsd / totalNetUsd) : null;
  const breakEvenKwh = totalWatts > 0 ? totalGrossUsd / ((totalWatts / 1000) * 24) : 0;

  const netEl = $("hl-fleet-net");
  if (netEl) {
    netEl.textContent = `${fmtUsdAsFiat(totalNetUsd, { signed: true })}/d`;
    netEl.className = totalNetUsd >= 0 ? "profit-pos" : "profit-neg";
  }
  setText("hl-fleet-yearly", `${fmtUsdAsFiat(totalNetUsd * 365, { signed: true })} / yr`);
  setText("hl-fleet-power", `${totalKw.toFixed(2)} kW`);
  setText("hl-fleet-amps", `${amps240.toFixed(1)} A @ 240V (${Math.ceil(amps240 / 24)}× 30A circuits)`);
  setText("hl-fleet-capex", fmtUsdAsFiat(totalCapexUsd));
  setText("hl-fleet-units", `${totalUnits} ${totalUnits === 1 ? "rig" : "rigs"} selected`);
  setText("hl-fleet-roi", blendedRoiDays ? `${blendedRoiDays} days` : "—");
  setText("hl-fleet-breakeven", totalWatts > 0 ? `Break-even $${usdToFiat(breakEvenKwh).toFixed(3)}/kWh ${state.currency}` : "Add rigs above");

  if (!entries.length) {
    listEl.innerHTML = `<p class="tool-note" style="margin:0">Tap <strong>+ My Fleet</strong> on any of the 47 machines above to calculate combined profit, 240V breaker load, and electricity stress tests.</p>`;
  } else {
    listEl.innerHTML = entries
      .map(({ rig, qty }) => `<div class="hl-fleet-item">
        <div>
          <strong>${escHtml(rig.model)}</strong>
          <span class="hl-sub-btc">${rig.hashrate * qty} ${escHtml(rig.unit)} · ${((rig.watts * qty) / 1000).toFixed(2)} kW · Net ${fmtUsdAsFiat(rig.dailyNetUsd * qty, { signed: true })}/d</span>
        </div>
        <div class="hl-qty-box">
          <button type="button" class="hl-qty-btn" data-fleet-dec="${escHtml(rig.id)}" aria-label="Remove one">−</button>
          <strong class="mono">${qty}</strong>
          <button type="button" class="hl-qty-btn" data-fleet-add="${escHtml(rig.id)}" aria-label="Add one">+</button>
        </div>
      </div>`)
      .join("");
  }

  // Electricity Rate Stress-Test SVG Chart ($0.04 to $0.20/kWh)
  const svg = $("hl-fleet-stress-svg");
  if (!svg) return;
  const w = 640;
  const h = 165;
  const pad = 34;
  const rates = [0.04, 0.06, 0.08, 0.1, 0.12, 0.14, 0.16, 0.18, 0.2];
  const pts = rates.map((rate) => {
    const netUsd = totalGrossUsd - (totalWatts / 1000) * 24 * rate;
    return { rate, netFiat: usdToFiat(netUsd) };
  });
  const vals = pts.map((p) => p.netFiat);
  const maxAbs = Math.max(Math.abs(Math.max(...vals, 1)), Math.abs(Math.min(...vals, -1)), 10);
  const zeroY = pad + (h - pad * 2) * 0.55;
  const x = (idx) => pad + (idx / (pts.length - 1)) * (w - pad * 2);
  const y = (val) => Math.max(pad, Math.min(h - pad, zeroY - (val / maxAbs) * ((h - pad * 2) * 0.45)));
  const d = pts.map((p, i) => `${i === 0 ? "M" : "L"}${x(i).toFixed(1)} ${y(p.netFiat).toFixed(1)}`).join(" ");
  const bars = pts
    .map((p, i) => {
      const cx = x(i);
      const cy = y(p.netFiat);
      const col = p.netFiat >= 0 ? "#42D9D5" : "#FF5A6E";
      return `<circle cx="${cx.toFixed(1)}" cy="${cy.toFixed(1)}" r="4" fill="${col}"></circle>
        <text x="${cx.toFixed(1)}" y="${h - 9}" text-anchor="middle" fill="#8EAFBA" font-size="9.5" font-family="DM Mono, monospace">$${usdToFiat(p.rate).toFixed(2)}</text>`;
    })
    .join("");

  svg.innerHTML = `
    <rect x="0" y="0" width="${w}" height="${h}" fill="transparent"></rect>
    <line x1="${pad}" y1="${zeroY.toFixed(1)}" x2="${w - pad}" y2="${zeroY.toFixed(1)}" stroke="rgba(255,255,255,0.2)" stroke-dasharray="4 4"></line>
    <path d="${d}" fill="none" stroke="#EDC56A" stroke-width="2.5"></path>
    ${bars}
    <text x="${pad}" y="17" fill="#EDC56A" font-size="11" font-family="DM Sans, sans-serif" font-weight="700">My Fleet Electricity Stress Test · Daily Net (${state.currency}) from $${usdToFiat(0.04).toFixed(2)} to $${usdToFiat(0.2).toFixed(2)}/kWh ${state.currency}</text>
    <text x="${w - pad}" y="${(zeroY - 5).toFixed(1)}" text-anchor="end" fill="#8EAFBA" font-size="9.5" font-family="DM Mono, monospace">Break-even ($0)</text>
  `;
}

async function fetchAsics() {
  try {
    const kwh = asicsState.kwhUsd;
    const body = await readMiningFeed(`/api/mining/asics?kwh=${encodeURIComponent(kwh)}`, {
      fallback: () => ({ items: rankAsicCatalog({ kwhRateUsd: kwh, usdToCad: state.usdToCad }) }),
      valid: data => Array.isArray(data?.items),
    });
    if (kwh !== asicsState.kwhUsd) return;
    asicsState.items = body.items;
    renderAsicsTable();
    renderFleetPanel();
  } catch {
    setText("hl-asic-count-pill", "Sync error");
  }
}

/* ---- World's Biggest Global Pools + ViaBTC Live Multi-Coin Hub ---- */
function renderBiggestPoolsTable() {
  const body = $("hl-biggest-pools-body");
  if (!body) return;
  if (!viaBtcState.biggestPools.length) {
    body.innerHTML = `<tr><td colspan="5" class="tool-note">Loading world's biggest pools ranked by hashrate share &amp; best payouts…</td></tr>`;
    return;
  }
  body.innerHTML = viaBtcState.biggestPools
    .map((p) => {
      let safeUrl = /^https:\/\//i.test(String(p.url || "")) ? p.url : resolvedViaBtcUrl;
      if (p.id === "viabtc") safeUrl = resolvedViaBtcUrl;
      else if (p.id === "nicehash") safeUrl = nicehashTargetUrl(safeUrl);
      const isSponsored = (p.id === "viabtc") || (p.id === "nicehash" && Boolean(resolvedNiceHashUrl));
      const rel = isSponsored ? "noopener noreferrer sponsored" : "noopener noreferrer";
      const badge = `<span class="venue-pill" style="margin-left:0.4rem;font-size:0.64rem">TIER ${Number(p.tier) || 1} · REFERENCE</span>`;
      return `<tr>
        <td>
          <strong>#${Number(p.rank)} ${escHtml(p.name)}</strong>${badge}
          <div class="tool-note tool-note-tight">${escHtml(p.payoutStyle)}</div>
        </td>
        <td class="mono"><strong>${Number(p.sharePct).toFixed(1)}%</strong></td>
        <td>${escHtml(p.feeLabel)}</td>
        <td><span class="tool-note tool-note-tight" style="color:#C7D5D3">${escHtml(p.coins)}</span></td>
        <td><a class="hl-buy-link" href="${escHtml(safeUrl)}" target="_blank" rel="${rel}">Open →</a></td>
      </tr>`;
    })
    .join("");
}

function renderViaBtcGrid() {
  const grid = $("hl-viabtc-grid");
  if (!grid) return;
  if (!viaBtcState.coins.length) {
    grid.innerHTML = `<p class="tool-note">Loading ViaBTC live multi-coin payouts…</p>`;
    return;
  }
  grid.innerHTML = viaBtcState.coins
    .map((c) => {
      const safeUrl = resolvedViaBtcUrl || (/^https:\/\//i.test(String(c.url || "")) ? c.url : VIABTC_REFERRAL_URL);
      const tone = c.change24hPct > 0.2 ? "up" : c.change24hPct < -0.2 ? "down" : "flat";
      const sign = c.change24hPct > 0 ? "+" : "";
      return `<article class="hl-2m-card ${c.status === "live" ? "live" : ""}">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:0.4rem">
          <div class="hl-coin-cell">
            ${coinBadgeHtml(c.coin)}
            <strong>${escHtml(c.coin)}</strong>
          </div>
          <span class="hl-delta-pill ${tone}" style="font-size:0.66rem;padding:0.14rem 0.45rem">${sign}${Number(c.change24hPct).toFixed(1)}%</span>
        </div>
        <div class="tool-note tool-note-tight">${escHtml(c.name)} · ${escHtml(c.algorithm)}</div>
        <div class="hl-stat-row"><span>${c.status === "live" ? (viaBtcState.snapshot ? "Snapshot estimate" : "Pool estimate") : "Benchmark"} / ${escHtml(c.hashUnit)}</span><strong class="profit-pos">${fmtUsdAsFiat(c.unitUsd)}</strong></div>
        <div class="hl-stat-row"><span>Pool speed</span><strong>${escHtml(c.poolHashText)}</strong></div>
        <div class="hl-stat-row"><span>Workers</span><strong>${Number(c.workers || 0).toLocaleString()}</strong></div>
        <div class="hl-stat-row"><span>Fees</span><strong style="font-size:0.74rem">${escHtml(c.feeText)}</strong></div>
        <div class="tool-note tool-note-tight mono" style="font-size:0.68rem;word-break:break-all">${escHtml(c.stratum)}</div>
        <a href="${escHtml(safeUrl)}" target="_blank" rel="noopener noreferrer sponsored" class="hl-buy-link" style="margin-top:0.35rem;justify-content:center">Mine ${escHtml(c.coin)} on ViaBTC →</a>
      </article>`;
    })
    .join("");
}

async function fetchViaBtcPools() {
  const source = withMiningSnapshots(browserPublicGet);
  try {
    const body = await readMiningFeed("/api/mining/viabtc", {
      fallback: () => fetchViaBtcOverview({ fetchImpl: source.fetch, usdToCad: state.usdToCad }),
      valid: data => Array.isArray(data?.coins) && Array.isArray(data?.biggestPools),
    });
    viaBtcState.biggestPools = Array.isArray(body.biggestPools) ? body.biggestPools : [];
    viaBtcState.coins = Array.isArray(body.coins) ? body.coins : [];
    viaBtcState.isLive = Boolean(body.isLive);
    viaBtcState.snapshot = source.observedAt;
    viaBtcState.liveCount = Number(body.liveCount) || 0;
    const modeLabel = viaBtcState.isLive
      ? `ViaBTC ${source.observedAt ? "provider snapshot" : "live feed"} (${viaBtcState.liveCount}/${viaBtcState.coins.length} quotes)${snapshotSuffix(source)}`
      : "ViaBTC live data unavailable · benchmark only";
    setText(
      "hl-viabtc-status",
      `${modeLabel} · Foundry USA, AntPool, ViaBTC, F2Pool, NiceHash, SpiderPool, Luxor, Braiins + 2Miners · Updated ${new Date().toLocaleTimeString()}`,
    );
    renderBiggestPoolsTable();
    renderViaBtcGrid();
  } catch {
    setText("hl-viabtc-status", "ViaBTC public API temporarily unavailable. Tap Sync ViaBTC & Pools to retry.");
  }
}

/* ---- 2Miners Live 7-Coin Pool Hub & Saved Wallet Worker Monitor ---- */
function renderTwoMinersGrid() {
  const grid = $("hl-2m-grid");
  if (!grid) return;
  if (!twoMinersState.pools.length) {
    grid.innerHTML = `<p class="tool-note">Loading 2Miners live pool stats…</p>`;
    return;
  }
  grid.innerHTML = twoMinersState.pools
    .map((p) => {
      const luckLabel = p.luck64Pct != null ? `${p.luck64Pct}% luck` : "Syncing luck";
      const luckColor = p.luck64Pct != null && p.luck64Pct <= 100 ? "profit-pos" : "";
      return `<article class="hl-2m-card ${p.status === "live" ? "live" : ""}">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:0.4rem">
          <div class="hl-coin-cell">
            ${coinBadgeHtml(p.ticker)}
            <strong>${escHtml(p.ticker)}</strong>
          </div>
          <span class="venue-pill" style="font-size:0.65rem">${p.status === "live" ? "LIVE" : "CACHED"}</span>
        </div>
        <div class="tool-note tool-note-tight">${escHtml(p.name)} · ${escHtml(p.algorithm)}</div>
        <div class="hl-stat-row"><span>Pool speed</span><strong>${escHtml(p.poolHashrateText)}</strong></div>
        <div class="hl-stat-row"><span>Miners online</span><strong>${Number(p.minersTotal || 0).toLocaleString()}</strong></div>
        <div class="hl-stat-row"><span>64-blk luck</span><strong class="${luckColor}">${escHtml(luckLabel)}</strong></div>
        <div class="hl-stat-row"><span>Est. / ${escHtml(p.unit)}/d</span><strong class="profit-pos">${fmtUsdAsFiat(p.estUsdPerUnitDay)}</strong></div>
        <a href="${escHtml(p.poolUrl)}" target="_blank" rel="noopener noreferrer" class="hl-buy-link" style="margin-top:0.35rem;justify-content:center">Open ${escHtml(p.ticker)}.2Miners →</a>
      </article>`;
    })
    .join("");
}

function renderTwoMinersWallet() {
  const box = $("hl-2m-wallet-result");
  if (!box) return;
  if (twoMinersState.walletError) {
    box.hidden = false;
    box.innerHTML = `<p class="hl-band bad">${escHtml(twoMinersState.walletError)}</p>`;
    return;
  }
  const d = twoMinersState.walletData;
  if (!d) {
    box.hidden = true;
    return;
  }
  box.hidden = false;
  const workerRows = (d.workers || [])
    .slice(0, 10)
    .map(
      (w) => `<div class="hl-fleet-item">
        <span><strong>${escHtml(w.name)}</strong> · <span class="${w.online ? "profit-pos" : "profit-neg"}">${w.online ? "ONLINE" : "OFFLINE"}</span></span>
        <span class="mono">Now ${escHtml(w.hrText)} · 24h ${escHtml(w.hr24Text)}</span>
      </div>`,
    )
    .join("");

  box.innerHTML = `<div class="hl-fleet-drawer" style="border-color:rgba(66,217,213,0.55)">
    <div style="display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:0.5rem">
      <div>
        <p class="eyebrow" style="margin:0;color:#42D9D5">LIVE 2MINERS WALLET · ${escHtml(d.ticker)} (${escHtml(d.algorithm)})</p>
        <strong class="mono" style="font-size:0.84rem;word-break:break-all">${escHtml(d.wallet)}</strong>
      </div>
      <a href="${escHtml(d.poolUrl)}" target="_blank" rel="noopener noreferrer" class="btn btn-outline btn-sm">Open on 2Miners →</a>
    </div>
    <div class="hl-kpi-row">
      <div class="hl-kpi"><small>Current / 24h Speed</small><strong>${escHtml(d.currentHashrateText)}</strong><small>24h avg ${escHtml(d.hashrate24hText)}</small></div>
      <div class="hl-kpi"><small>Workers Status</small><strong class="${d.workersOffline > 0 ? "profit-neg" : "profit-pos"}">${d.workersOnline} Online</strong><small>${d.workersOffline} Offline</small></div>
      <div class="hl-kpi"><small>24h Earnings</small><strong class="profit-pos">${fmtUsdAsFiat(d.reward24hUsd)}</strong><small>${d.reward24hCoin} ${escHtml(d.ticker)}</small></div>
      <div class="hl-kpi"><small>Unpaid Balance</small><strong>${fmtUsdAsFiat(d.unpaidUsd)}</strong><small>${d.unpaidCoin} ${escHtml(d.ticker)} (${d.payoutProgressPct}% to payout)</small></div>
    </div>
    <div class="hl-progress-bar"><div class="hl-progress-fill" style="width:${d.payoutProgressPct}%"></div></div>
    ${workerRows ? `<div class="hl-fleet-list">${workerRows}</div>` : `<p class="tool-note" style="margin-top:0.65rem">No individual active workers reported for this address yet.</p>`}
  </div>`;
}

async function fetchTwoMinersPools() {
  try {
    const body = await readMiningFeed("/api/mining/2miners", {
      fallback: () => fetchTwoMinersOverview({ fetchImpl: browserPublicGet, usdToCad: state.usdToCad }),
      valid: data => Array.isArray(data?.pools),
    });
    twoMinersState.pools = Array.isArray(body.pools) ? body.pools : [];
    twoMinersState.liveCount = body.liveCount || 0;
    setText(
      "hl-2m-status",
      twoMinersState.liveCount
        ? `${twoMinersState.liveCount}/${twoMinersState.pools.length} 2Miners pools reporting live stats`
        : "2Miners live data unavailable · reference data only",
    );
    renderTwoMinersGrid();
  } catch {
    setText("hl-2m-status", "2Miners API temporarily unavailable. Tap Sync 2Miners to retry.");
  }
}

async function trackTwoMinersWallet(coin, wallet) {
  const clean = String(wallet || "").trim();
  if (!clean) return;
  twoMinersState.walletError = null;
  const btn = $("hl-2m-track-btn");
  if (btn) {
    btn.disabled = true;
    btn.textContent = "Tracking…";
  }

  try {
    let body = null;
    try {
      const res = await fetch(`/api/mining/2miners?coin=${encodeURIComponent(coin)}&wallet=${encodeURIComponent(clean)}`, {
        headers: { Accept: "application/json" },
      });
      const isJson = (res.headers.get("content-type") || "").includes("application/json");
      if (isJson) {
        const parsed = await res.json();
        if (!res.ok) throw new Error(parsed.error || "Wallet lookup failed");
        body = parsed;
      }
    } catch (apiErr) {
      if (apiErr?.message && apiErr.message !== "Failed to fetch" && !/JSON|Unexpected token/i.test(apiErr.message)) {
        throw apiErr;
      }
    }
    if (!body) {
      body = await fetchTwoMinersWallet(coin, clean, { fetchImpl: browserPublicGet, usdToCad: state.usdToCad });
    }
    twoMinersState.walletData = body;
  } catch (err) {
    twoMinersState.walletData = null;
    twoMinersState.walletError = err.message || "Could not load 2Miners wallet stats.";
  } finally {
    if (btn) {
      btn.disabled = false;
      btn.textContent = "Track Live Workers";
    }
    renderTwoMinersWallet();
  }
}

/* ---- Live NiceHash vs ViaBTC Pool Compare ---- */
function renderPoolCompareResult() {
  const profile = $("hl-pc-profile")?.value;
  const payload = poolComparePayload?.profile?.id === profile ? poolComparePayload : null;
  const freshness = snapshotStatus(Date.parse(payload?.observedAt), Date.now(),
    payload?.fromSnapshot ? 12 * 60_000 : undefined);
  const fx = payload?.fx;
  const comparableFx = miningFxUsable(fx, state.currency);
  const sides = [
    ["nh", payload?.niceHash, true],
    ["via", payload?.viaBtc, !!payload?.profile?.viaBtcCoin],
  ];
  for (const [key, side, compatible] of sides) {
    const value = $(`hl-pc-${key}`);
    if (!value) continue;
    value.textContent = side ? `${marketFiat(side.netUsdPerDay, fx, { signed: true })}/d` : "—";
    value.className = side ? (side.netUsdPerDay >= 0 ? "profit-pos" : "profit-neg") : "";
    setText(`hl-pc-${key}-sub`, side
      ? `Gross ${marketFiat(side.grossBtcPerDay * payload.btcUsd, fx)} · Fee ${marketFiat(side.feeBtcPerDay * payload.btcUsd, fx)} · Power ${marketFiat(side.powerCostUsdPerDay, fx)}`
      : (payload && !compatible ? "Unsupported for this profile" : "Quote unavailable"));
  }
  const comparable = !!(payload?.niceHash && payload?.viaBtc);
  setText("hl-pc-winner", comparable && comparableFx && freshness === "Recent" ? (payload.betterVenue || "Tie") : "—");
  setText("hl-pc-delta", payload
    ? `${freshness} ${payload.fromSnapshot ? "scheduled snapshot" : "pool snapshot"} (${new Date(payload.observedAt).toLocaleTimeString()}) · ${marketFxLabel(fx)}${comparable && comparableFx ? ` · Gap ${marketFiat(payload.netDeltaUsdPerDay, fx)}/day` : ""}`
    : "Quote unavailable");
  const targetInput = $("hl-pc-alert-target");
  const target = targetInput?.value === "" ? NaN : Number(targetInput?.value);
  const winner = freshness === "Recent" && comparable && comparableFx && payload.betterVenue;
  const netDeltaFiat = payload ? (state.currency === "CAD" ? payload.netDeltaUsdPerDay * (fx?.usdToCad ?? state.usdToCad) : payload.netDeltaUsdPerDay) : NaN;
  setText("hl-pc-alert", winner && Number.isFinite(target) && target >= 0 && netDeltaFiat >= target
    ? `${winner} leads by ${marketFiat(payload.netDeltaUsdPerDay, fx)}/day. Your threshold was met.` : "");

  const chart = $("hl-pc-history");
  if (!chart) return;
  const history = poolHistory.get(profile) ?? [];
  const empty = "Run comparisons to collect recent observations for this profile.";
  if (history.length < 2) {
    chart.replaceChildren();
    setText("hl-pc-history-status", empty);
    return;
  }
  const values = history.flatMap(({ niceHash, viaBtc }) => [niceHash?.netUsdPerDay, viaBtc?.netUsdPerDay]).filter(Number.isFinite);
  const min = Math.min(0, ...values);
  const span = Math.max(1, Math.max(0, ...values) - min);
  const start = Date.parse(history[0].observedAt);
  const duration = Math.max(1, Date.parse(history.at(-1).observedAt) - start);
  chart.replaceChildren();
  for (const [provider, color] of [["niceHash", "#EDC56A"], ["viaBtc", "#42D9D5"]]) {
    let penDown = false;
    const pathData = history.map((row) => {
      const value = row[provider]?.netUsdPerDay;
      if (!Number.isFinite(value)) { penDown = false; return ""; }
      const x = 16 + 568 * (Date.parse(row.observedAt) - start) / duration;
      const y = 100 - 86 * (value - min) / span;
      const step = `${penDown ? "L" : "M"} ${x} ${y}`;
      penDown = true;
      return step;
    }).join(" ");
    const path = document.createElementNS("http://www.w3.org/2000/svg", "path");
    path.setAttribute("d", pathData);
    path.setAttribute("fill", "none");
    path.setAttribute("stroke", color);
    path.setAttribute("stroke-width", "2");
    chart.append(path);
  }
  setText("hl-pc-history-status", `${history.length} estimates · ${marketFiat(min, fx, { showCode: false })} to ${marketFiat(min + span, fx, { showCode: false })} ${state.currency}/day · NiceHash (gold), ViaBTC (turquoise)`);
}

async function runPoolCompare() {
  const source = withMiningSnapshots(browserPublicGet);
  const profile = $("hl-pc-profile")?.value || "antminer-s21-pro";
  const request = ++poolCompareRequest;
  try {
    const kwhRateUsd = asicsState.kwhUsd;
    await fetchLiveBtcRate();
    const { quote, btcUsd, usdToCad } = marketInputs();
    const params = new URLSearchParams({ profile, kwh: kwhRateUsd, btcUsd });
    const body = await readMiningFeed(`/api/mining/pool-compare?${params}`, {
      fallback: () => scanPoolProfitCompare({
        profileId: profile, kwhRateUsd, btcUsd, usdToCad,
        fetchImpl: source.fetch,
      }),
      valid: data => data?.profile?.id === profile && data.btcUsd === btcUsd,
    });
    if (request !== poolCompareRequest) return;
    poolComparePayload = { ...body, fx: quote, fromSnapshot: Boolean(source.observedAt),
      observedAt: source.observedAt ? new Date(source.observedAt).toISOString() : body.observedAt };
    if ((body.niceHash || body.viaBtc) && miningFxUsable(quote, "USD")) {
      const history = poolHistory.get(profile) ?? [];
      if (history.at(-1)?.kwhRateUsd !== body.kwhRateUsd) history.length = 0;
      const captured = poolComparePayload.observedAt;
      if (Number.isFinite(Date.parse(captured))) {
        const existing = history.findIndex(row => row.observedAt === captured);
        if (existing >= 0) history[existing] = poolComparePayload;
        else history.push(poolComparePayload);
        history.sort((a, b) => Date.parse(a.observedAt) - Date.parse(b.observedAt));
      }
      poolHistory.set(profile, history.slice(-48));
    }
  } catch {
    if (request !== poolCompareRequest) return;
    poolComparePayload = null;
  }
  renderPoolCompareResult();
}

function bindV254Features() {
  // Virtual Mining Studio controls
  document.querySelectorAll("[data-vm-mode]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const mode = btn.getAttribute("data-vm-mode") || "rentals";
      document.querySelectorAll("[data-vm-mode]").forEach((b) => b.classList.toggle("active", b === btn));
      fetchVirtualPackages(mode);
    });
  });
  $("hl-vm-refresh")?.addEventListener("click", () => fetchVirtualPackages(vmState.mode));
  $("hl-vm-list")?.addEventListener("click", (e) => {
    if (e.target.closest("[data-vm-buy-stop]")) return;
    const item = e.target.closest("[data-vm-select]");
    if (!item) return;
    vmState.selectedIdx = Number(item.getAttribute("data-vm-select")) || 0;
    renderVirtualPackagesList();
  });
  $("hl-vm-budget")?.addEventListener("input", () => {
    vmState.budgetFiat = Number($("hl-vm-budget").value) || 250;
    resetVirtualSession();
  });
  $("hl-vm-toggle")?.addEventListener("click", () => {
    if (vmState.running) {
      stopVirtualTimer();
      renderVirtualSession();
      return;
    }
    if (vmState.elapsedHours >= vmState.targetHours) {
      vmState.elapsedHours = 0;
      vmState.points = [{ h: 0, payout: 0, spend: 0 }];
    }
    vmState.running = true;
    stepVirtualSession(0.25);
    vmState.timerId = window.setInterval(() => stepVirtualSession(0.25), 1200);
  });
  $("hl-vm-ff")?.addEventListener("click", () => stepVirtualSession(1.0));
  $("hl-vm-reset")?.addEventListener("click", resetVirtualSession);

  // Payout Movers controls
  document.querySelectorAll("[data-mover-filter]").forEach((btn) => {
    btn.addEventListener("click", () => {
      moversState.filter = btn.getAttribute("data-mover-filter") || "biggest";
      document.querySelectorAll("[data-mover-filter]").forEach((b) => b.classList.toggle("active", b === btn));
      renderMoversTable();
    });
  });
  $("hl-movers-refresh")?.addEventListener("click", fetchMovers);
  const autoBox = $("hl-movers-auto");
  const syncMoversTimer = () => {
    if (moversState.timerId) {
      window.clearInterval(moversState.timerId);
      moversState.timerId = null;
    }
    if (autoBox?.checked) {
      moversState.timerId = window.setInterval(fetchMovers, 30_000);
    }
  };
  autoBox?.addEventListener("change", syncMoversTimer);
  syncMoversTimer();

  // Top 47 ASICs & My Fleet controls
  $("hl-asic-search")?.addEventListener("input", () => {
    asicsState.search = $("hl-asic-search").value || "";
    renderAsicsTable();
  });
  $("hl-asic-sort")?.addEventListener("change", () => {
    asicsState.sort = $("hl-asic-sort").value || "net";
    renderAsicsTable();
  });
  $("hl-asic-kwh")?.addEventListener("input", () => {
    asicsState.kwhUsd = Number($("hl-asic-kwh").value) || 0.08;
    updateCurrencyChrome();
    fetchAsics();
    runPoolCompare();
  });
  document.querySelectorAll("[data-asic-algo]").forEach((btn) => {
    btn.addEventListener("click", () => {
      asicsState.algo = btn.getAttribute("data-asic-algo") || "ALL";
      document.querySelectorAll("[data-asic-algo]").forEach((b) => b.classList.toggle("active", b === btn));
      renderAsicsTable();
    });
  });
  document.addEventListener("click", (e) => {
    const addBtn = e.target.closest("[data-fleet-add]");
    if (addBtn) {
      const id = addBtn.getAttribute("data-fleet-add");
      asicsState.fleet[id] = (asicsState.fleet[id] || 0) + 1;
      saveFleet();
      renderAsicsTable();
      renderFleetPanel();
      return;
    }
    const decBtn = e.target.closest("[data-fleet-dec]");
    if (decBtn) {
      const id = decBtn.getAttribute("data-fleet-dec");
      const next = (asicsState.fleet[id] || 0) - 1;
      if (next <= 0) delete asicsState.fleet[id];
      else asicsState.fleet[id] = next;
      saveFleet();
      renderAsicsTable();
      renderFleetPanel();
    }
  });
  $("hl-fleet-clear")?.addEventListener("click", () => {
    asicsState.fleet = {};
    saveFleet();
    renderAsicsTable();
    renderFleetPanel();
  });

  // ViaBTC & Biggest Global Pools Hub + 2Miners Altcoin Wallet Monitor
  $("hl-viabtc-refresh")?.addEventListener("click", fetchViaBtcPools);
  $("hl-2m-refresh")?.addEventListener("click", fetchTwoMinersPools);
  $("hl-2m-wallet-form")?.addEventListener("submit", (e) => {
    e.preventDefault();
    trackTwoMinersWallet($("hl-2m-coin")?.value || "zec", $("hl-2m-wallet-input")?.value || "");
  });
  // NiceHash vs ViaBTC Pool Compare
  $("hl-pc-run")?.addEventListener("click", runPoolCompare);
  $("hl-pc-profile")?.addEventListener("change", () => {
    poolComparePayload = null;
    renderPoolCompareResult();
    runPoolCompare();
  });
  $("hl-pc-alert-target")?.addEventListener("input", renderPoolCompareResult);
  window.setInterval(renderPoolCompareResult, 30_000);
  window.setInterval(() => {
    if (!document.hidden) void runPoolCompare();
  }, 5 * 60_000);
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden && Date.now() - (Date.parse(poolComparePayload?.observedAt) || 0) >= 5 * 60_000) {
      void runPoolCompare();
    }
  });

  // Initial live scans
  resetVirtualSession();
  fetchVirtualPackages("rentals");
  fetchMovers();
  fetchAsics();
  fetchViaBtcPools();
  fetchTwoMinersPools();
  runPoolCompare();
}

async function syncPartnerAffiliates() {
  try {
    const res = await fetch("/api/affiliates", { cache: "no-store" });
    if (!res.ok) return;
    const data = await res.json();
    const pools = Array.isArray(data?.miningPools) ? data.miningPools : [];
    const via = pools.find((p) => p?.id === "viabtc");
    const nh = pools.find((p) => p?.id === "nicehash");
    let changed = false;
    if (via?.affiliateActive && /^https:\/\//i.test(String(via.url || ""))) {
      resolvedViaBtcUrl = via.url;
      document.querySelectorAll("[data-viabtc-aff]").forEach((el) => {
        el.setAttribute("href", resolvedViaBtcUrl);
      });
      changed = true;
    }
    if (nh?.affiliateActive && /^https:\/\//i.test(String(nh.url || ""))) {
      resolvedNiceHashUrl = nh.url;
      document.querySelectorAll('a[href^="https://www.nicehash.com/marketplace"], a[href="https://www.nicehash.com/"]').forEach((el) => {
        el.setAttribute("href", resolvedNiceHashUrl);
        el.setAttribute("rel", "noopener noreferrer sponsored");
      });
      changed = true;
    }
    if (changed) {
      renderBiggestPoolsTable();
      renderViaBtcGrid();
      renderMoversTable();
      renderBoard();
    }
  } catch {
    // Keep built-in ViaBTC referral and official NiceHash URLs when offline/static.
  }
}

function bind() {
  $("hl-strategy-form")?.addEventListener("input", renderMiningStrategy);
  $("hl-strategy-form")?.addEventListener("submit", (event) => event.preventDefault());
  syncPartnerAffiliates();

  fillCoinSelects();
  renderAllViews();

  document.querySelectorAll("[data-hl-currency]").forEach((btn) => {
    btn.addEventListener("click", () => {
      switchCurrency(btn.getAttribute("data-hl-currency"));
    });
  });

  for (const id of [
    "hl-units",
    "hl-left-coin",
    "hl-right-coin",
  ]) {
    $(id)?.addEventListener("input", renderCompare);
    $(id)?.addEventListener("change", renderCompare);
  }
  for (const id of [
    "hl-order-coin",
    "hl-price-mul",
    "hl-limit",
    "hl-amount",
  ]) {
    $(id)?.addEventListener("input", renderOrder);
    $(id)?.addEventListener("change", renderOrder);
  }
  for (const id of ["hl-book-coin", "hl-book-price-mul"]) {
    $(id)?.addEventListener("input", () => {
      renderBookRank();
      renderExtraLabs();
    });
    $(id)?.addEventListener("change", () => {
      renderBookRank();
      renderExtraLabs();
    });
  }
  for (const id of ["hl-var-hours", "hl-chase-pct"]) {
    $(id)?.addEventListener("input", renderExtraLabs);
    $(id)?.addEventListener("change", renderExtraLabs);
  }
  for (const id of [
    "hl-profit-spent",
    "hl-profit-payout",
    "hl-profit-poolfee",
    "hl-profit-other",
    "hl-profit-btc-usd",
  ]) {
    $(id)?.addEventListener("input", () => {
      if (id === "hl-profit-btc-usd") {
        const v = Number($("hl-profit-btc-usd").value);
        if (Number.isFinite(v) && v > 1000) {
          state.btcUsd = v;
          state.btcWasEdited = true;
          renderAllViews();
          return;
        }
      }
      renderProfit();
    });
    $(id)?.addEventListener("input", renderOptimizerList);
    $(id)?.addEventListener("change", () => { renderProfit(); renderOptimizerList(); });
  }
  $("hl-chart-coin")?.addEventListener("change", renderChart);
  $("hl-hud-close")?.addEventListener("click", () => {
    const hud = $("hl-hud");
    if (hud) hud.hidden = true;
  });
  $("hl-scan-all")?.addEventListener("click", () => {
    scanNiceHashOptimizer();
  });
  document.querySelectorAll(".hl-opt-tab").forEach((tab) => {
    tab.addEventListener("click", () => {
      optimizerTab = tab.getAttribute("data-opt-tab") || "seller";
      document.querySelectorAll(".hl-opt-tab").forEach((el) => {
        el.classList.toggle("active", el === tab);
        el.classList.toggle("btn-teal", el === tab);
        el.classList.toggle("btn-outline", el !== tab);
      });
      renderOptimizerList();
    });
  });

  // Auto-scan once on load so the Top 10 and all v2.5.4 modules are live immediately.
  scanNiceHashOptimizer();
  bindV254Features();
  bindAdaptiveMinerStrategyLab();
}

function renderAdaptiveMinerStrategyLab() {
  const plan = comparePhysicalVsRental({
    physical: {
      profileId: "antminer-s21-pro",
      name: "Antminer S21 Pro (owned)",
      algorithm: "SHA256",
      hashrate: 234,
      hashrateUnit: "TH/s",
      powerWatts: 3510,
      grossRevenueUsdPerDay: 18,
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
    btcUsd: state.btcUsd,
  });
  const rec = $("hl-strategy-rec");
  const delta = $("hl-strategy-delta");
  const gate = $("hl-strategy-gate");
  const prov = $("hl-strategy-prov");
  const list = $("hl-strategy-list");
  const disclaimer = $("hl-strategy-disclaimer");
  if (rec) rec.textContent = plan.recommended?.title || "—";
  if (delta) delta.textContent = fmtFiat(plan.physicalVsRentalDeltaUsd * fiatMultiplier(), { signed: true });
  if (gate) gate.textContent = "PURCHASES OFF";
  if (prov) prov.textContent = plan.recommended?.provenance?.label || "ESTIMATE";
  if (disclaimer) disclaimer.textContent = plan.disclaimer;
  if (list) {
    list.innerHTML = plan.ranked
      .map(
        (row, i) => `<li class="hl-opt-item${i === 0 ? " top" : ""}">
          <div>
            <div><span class="rank">#${i + 1}</span> <strong class="nh-font">${row.title}</strong></div>
            <div class="hl-opt-meta">${row.kind} · ${row.provenance?.label || "ESTIMATE"} · ${row.notes}</div>
          </div>
          <div class="hl-opt-score">
            <strong>${fmtFiat(row.dailyNetUsd * fiatMultiplier(), { signed: true })}/d</strong>
            <span class="hl-opt-meta">edge ${row.edgePct.toFixed(1)}%</span>
          </div>
        </li>`
      )
      .join("");
  }
}

function bindAdaptiveMinerStrategyLab() {
  $("hl-strategy-refresh")?.addEventListener("click", renderAdaptiveMinerStrategyLab);
  renderAdaptiveMinerStrategyLab();
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", bind);
} else {
  bind();
}
