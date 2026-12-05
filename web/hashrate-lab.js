import {
  BUYER_FEE_RATE,
  COINS,
  ORDER_CREATE_FEE,
  buildAlgoCompare,
  buildHashrateCurve,
  calcOrderEconomics,
  calcProfit,
  compareHashBudget,
} from "./hashrate-lab.mjs";

const NH_BUY_URL = "https://www.nicehash.com/my/marketplace";
const NH_MARKET_BASE = "https://www.nicehash.com/marketplace";

const COIN_COLORS = {
  BTC: { bg: "#F7931A", fg: "#FFFFFF" },
  LTC: { bg: "#345D9D", fg: "#FFFFFF" },
  DOGE: { bg: "#C2A633", fg: "#141414" },
  KAS: { bg: "#49EACB", fg: "#082026" },
  ZEC: { bg: "#F4B728", fg: "#141414" },
  XMR: { bg: "#FF6600", fg: "#FFFFFF" },
  RVN: { bg: "#384182", fg: "#FFFFFF" },
  ETC: { bg: "#328332", fg: "#FFFFFF" },
  ERG: { bg: "#1E1E1E", fg: "#FBC241" },
  CFX: { bg: "#1F2937", fg: "#38BDF8" },
  FLUX: { bg: "#2B61D1", fg: "#FFFFFF" },
};

const state = {
  currency: "CAD", // "CAD" or "USD"
  btcUsd: 100000,
  usdToCad: 1.38,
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
  if (!Number.isFinite(fiat) || rate <= 0) return 0;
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
  const palette = COIN_COLORS[sym] || { bg: "#2B313C", fg: "#FBC241" };
  return `<span class="hl-coin-badge" style="background:${palette.bg};color:${palette.fg}" aria-hidden="true">${sym}</span>`;
}

function nicehashAlgoSlug(algorithm) {
  return String(algorithm || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "");
}

function nicehashBuyUrl(algorithm) {
  const slug = nicehashAlgoSlug(algorithm);
  if (!slug) return NH_BUY_URL;
  return `${NH_MARKET_BASE}/${slug}`;
}

function buyLinkHtml(algorithm, label = "Buy on NiceHash") {
  const href = nicehashBuyUrl(algorithm);
  return `<a class="hl-buy-link" href="${href}" target="_blank" rel="noopener noreferrer" data-track-cta="nicehash_buy_row" data-track-cat="hashrate_lab"><img src="/assets/nicehash-mark-yellow.svg" alt="" width="14" height="14">${label}</a>`;
}

function $(id) {
  return document.getElementById(id);
}

function setText(id, value) {
  const el = $(id);
  if (el) el.textContent = value;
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
  setText(
    "hl-btc-fiat-ref",
    `1 BTC ≈ $${Math.round(btcCad).toLocaleString("en-CA")} CAD ($${Math.round(state.btcUsd).toLocaleString("en-US")} USD)`,
  );
  setText("hl-example-fiat", fmtBtcAsFiat(0.000015, { signed: true }));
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
      <td><span class="venue-pill">${row.worthIt ? "Worth a look" : "Thin / skip"}</span></td>
      <td>${buyLinkHtml(row.algorithm, "Buy")}</td>
    </tr>`,
    )
    .join("");
}

function fillCoinSelects() {
  for (const id of ["hl-left-coin", "hl-right-coin", "hl-order-coin", "hl-chart-coin"]) {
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

function renderProfit() {
  const spentFiat = Number($("hl-profit-spent").value);
  const payoutFiat = Number($("hl-profit-payout").value);
  const poolFee = Number($("hl-profit-poolfee").value);
  const otherFiat = Number($("hl-profit-other").value);
  const btcUsdInput = Number($("hl-profit-btc-usd").value);
  if (Number.isFinite(btcUsdInput) && btcUsdInput > 1000) {
    state.btcUsd = btcUsdInput;
    updateCurrencyChrome();
  }

  const spentBtc = fiatToBtc(spentFiat);
  const payoutBtc = fiatToBtc(payoutFiat);
  const otherBtc = fiatToBtc(otherFiat);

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
    <path d="${line("earnings")}" fill="none" stroke="#1CE8D0" stroke-width="2.5"></path>
    <path d="${line("cost")}" fill="none" stroke="#FBC241" stroke-width="2.5"></path>
    <text x="${pad}" y="16" fill="#FBC241" font-size="11" font-family="Open Sans, sans-serif" font-weight="700">Pool earnings vs buy cost+3% · ${coin.ticker} (${state.currency}/day)</text>
    <text x="${w - pad}" y="16" text-anchor="end" fill="#1CE8D0" font-size="10.5" font-family="DM Mono, monospace">Peak ${topLabel}/d</text>
    <text x="${pad}" y="${h - 8}" fill="#799AA6" font-size="10" font-family="DM Mono, monospace">0</text>
    <text x="${w - pad}" y="${h - 8}" text-anchor="end" fill="#799AA6" font-size="10" font-family="DM Mono, monospace">${maxX} ${coin.unit}</text>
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
  const rows =
    optimizerTab === "buyer"
      ? optimizerPayload.buyerTop10 || []
      : optimizerPayload.sellerTop10 || [];
  if (!rows.length) {
    list.innerHTML = `<li class="tool-note">No ranked opportunities in this scan.</li>`;
    return;
  }
  list.innerHTML = rows
    .map((row, idx) => {
      const buy = buyLinkHtml(row.algorithm, optimizerTab === "buyer" ? "Buy on NiceHash" : "Open NiceHash");
      const sym = inferTickerFromAlgo(row.algorithm, row.ticker);
      if (optimizerTab === "buyer") {
        const edge =
          row.edgePct == null
            ? "No pool hint"
            : `${row.edgePct >= 0 ? "+" : ""}${row.edgePct.toFixed(1)}% edge`;
        return `<li class="hl-opt-item ${idx === 0 ? "top" : ""}">
          <div class="hl-coin-cell">
            <span class="rank">#${row.rank}</span>
            ${coinBadgeHtml(sym)}
            <div>
              <div><strong class="nh-font">${row.title || row.algorithm}</strong> · ${row.ticker || sym}</div>
              <div class="hl-opt-meta">Min bid <strong>${fmtBtcAsFiat(row.minPrice)}</strong>/${row.unit}/d (${fmtBtc(row.minPrice, 8)} BTC) · ${edge} · lim ${row.maxLimit}</div>
            </div>
          </div>
          <div class="hl-opt-actions">
            <div class="hl-opt-score"><strong>${row.profitScore}</strong><span>score</span></div>
            ${buy}
          </div>
        </li>`;
      }
      const payingFiat = Number.isFinite(row.paying) ? fmtBtcAsFiat(row.paying) : "—";
      return `<li class="hl-opt-item ${idx === 0 ? "top" : ""}">
        <div class="hl-coin-cell">
          <span class="rank">#${row.rank}</span>
          ${coinBadgeHtml(sym)}
          <div>
            <div><strong class="nh-font">${row.title || row.algorithm}</strong> · ${sym}</div>
            <div class="hl-opt-meta">Paying <strong>${payingFiat}</strong>/unit/d (${fmtBtc(row.paying, 8)} BTC) · speed ${Number(row.speed).toExponential(2)}${row.rigs != null ? ` · ${row.rigs} rigs` : ""}${row.orders != null ? ` · ${row.orders} orders` : ""}</div>
          </div>
        </div>
        <div class="hl-opt-actions">
          <div class="hl-opt-score"><strong>${row.profitScore}</strong><span>score</span></div>
          ${buy}
        </div>
      </li>`;
    })
    .join("");
}

function renderAllViews() {
  updateCurrencyChrome();
  renderBoard();
  renderCompare();
  renderOrder();
  renderChart();
  renderProfit();
  renderOptimizerList();
}

function switchCurrency(nextCurrency) {
  if (nextCurrency !== "CAD" && nextCurrency !== "USD") return;
  if (state.currency === nextCurrency) return;
  const prevMult = fiatMultiplier();
  state.currency = nextCurrency;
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
  renderAllViews();
}

async function fetchLiveBtcRate() {
  try {
    const res = await fetch("/api/prices", { headers: { Accept: "application/json" } });
    if (!res.ok) return;
    const data = await res.json();
    const btcPrice =
      Number(data?.BTC?.usd) ||
      Number(data?.bitcoin?.usd) ||
      Number(data?.prices?.BTC?.usd) ||
      Number(data?.prices?.BTC);
    if (Number.isFinite(btcPrice) && btcPrice > 5000) {
      state.btcUsd = Math.round(btcPrice);
      const input = $("hl-profit-btc-usd");
      if (input) input.value = String(state.btcUsd);
    }
    const btcCad =
      Number(data?.BTC?.cad) ||
      Number(data?.bitcoin?.cad) ||
      Number(data?.prices?.BTC?.cad);
    if (Number.isFinite(btcCad) && btcCad > 5000 && state.btcUsd > 5000) {
      const fx = btcCad / state.btcUsd;
      if (fx > 1.1 && fx < 1.8) state.usdToCad = fx;
    }
    renderAllViews();
  } catch {
    // Keep default BTC/USD & USD/CAD conversion rate cleanly.
  }
}

async function scanNiceHashOptimizer() {
  const btn = $("hl-scan-all");
  if (scanning) return;
  scanning = true;
  if (btn) {
    btn.disabled = true;
    btn.textContent = "Scanning...";
  }
  setText("hl-optimizer-status", "Scanning NiceHash public algorithms…");
  try {
    const res = await fetch("/api/nicehash/optimizer", { headers: { Accept: "application/json" } });
    const body = await res.json();
    if (!res.ok) throw new Error(body.error || "Scan failed");
    optimizerPayload = body;
    const scanned = body.marketsScanned || {};
    setText(
      "hl-optimizer-status",
      `Scanned ${scanned.sellerAlgorithms || 0} seller algos · ${scanned.buyerAlgorithms || 0} buyer markets · ${new Date(body.scannedAt).toLocaleTimeString()} · Showing ${state.currency}`,
    );
    renderOptimizerList();
  } catch (error) {
    optimizerPayload = null;
    renderOptimizerList();
    setText(
      "hl-optimizer-status",
      error.message || "NiceHash public API unavailable. Try again shortly.",
    );
  } finally {
    scanning = false;
    if (btn) {
      btn.disabled = false;
      btn.textContent = "Scan All";
    }
  }
}

function bind() {
  fillCoinSelects();
  renderAllViews();
  fetchLiveBtcRate();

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
          renderAllViews();
          return;
        }
      }
      renderProfit();
    });
    $(id)?.addEventListener("change", renderProfit);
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

  // Auto-scan once on load so the Top 10 is waiting like autopilot results.
  scanNiceHashOptimizer();
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", bind);
} else {
  bind();
}
