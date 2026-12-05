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

const fmtBtc = (n, digits = 6) =>
  Number.isFinite(n) ? n.toFixed(digits) : "—";

const NH_BUY_URL = "https://www.nicehash.com/my/marketplace";
const NH_MARKET_BASE = "https://www.nicehash.com/marketplace";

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

function buyLinkHtml(algorithm, label = "Buy") {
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

function renderBoard() {
  const body = $("hl-board-body");
  if (!body) return;
  const rows = buildAlgoCompare();
  body.innerHTML = rows
    .map(
      (row) => `
    <tr data-coin="${row.id}">
      <td>
        <strong>${row.ticker}</strong>
        <div class="tool-note tool-note-tight">${row.algorithm}</div>
      </td>
      <td class="mono">${fmtBtc(row.marketPrice, 8)} <span class="ink-dim">/${row.unit}/d</span></td>
      <td class="mono profit-pos">${fmtBtc(row.poolRevenue, 8)}</td>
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
      ? `At ${units} units/day after the 3% buyer fee, ${better.ticker} nets about ${fmtBtc(delta)} BTC/day more on this sample.`
      : "Both sides land the same net on this sample.",
  );
  updateHudFromCompare(better || left, better === right ? r : l);
}

function paintSide(prefix, coin, calc) {
  setText(`${prefix}-using`, `${calc.capped} ${coin.unit}`);
  setText(`${prefix}-cost`, `${fmtBtc(calc.cost)} BTC`);
  setText(`${prefix}-revenue`, `${fmtBtc(calc.revenue)} BTC`);
  const netEl = $(`${prefix}-net`);
  if (netEl) {
    netEl.textContent = `${calc.netDay >= 0 ? "+" : ""}${fmtBtc(calc.netDay)} BTC`;
    netEl.className = calc.netDay >= 0 ? "profit-pos" : "profit-neg";
  }
  setText(`${prefix}-edge`, `${calc.edgePct >= 0 ? "+" : ""}${calc.edgePct.toFixed(1)}%`);
}

function syncOrderBuyLink(coin) {
  const link = $("hl-order-buy");
  if (!link || !coin) return;
  link.href = nicehashBuyUrl(coin.algorithm);
  link.textContent = `Place ${coin.ticker} buy on NiceHash →`;
}

function renderOrder() {
  const coin = coinById($("hl-order-coin").value);
  syncOrderBuyLink(coin);
  const mul = Number($("hl-price-mul").value);
  const limit = Number($("hl-limit").value);
  const amount = Number($("hl-amount").value);
  const price = coin.marketPrice * mul;
  setText("hl-price-mul-label", `${mul.toFixed(2)}× · ${fmtBtc(price, 8)} BTC/${coin.unit}/day`);
  setText("hl-limit-label", `${limit.toFixed(1)} ${coin.unit}`);
  setText("hl-amount-label", `${fmtBtc(amount, 5)} BTC`);

  const eco = calcOrderEconomics({
    amountBtc: amount,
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
  setText("hl-order-spend", `${fmtBtc(eco.projectedSpend)} BTC`);
  setText("hl-order-fee", `+${fmtBtc(eco.buyerFee)} fee`);
  const spread = expectedRevenue - eco.totalCost;
  const spreadEl = $("hl-order-spread");
  if (spreadEl) {
    spreadEl.textContent = `${spread >= 0 ? "+" : ""}${fmtBtc(spread)} BTC`;
    spreadEl.className = spread >= 0 ? "profit-pos" : "profit-neg";
  }
  const marginPct =
    eco.totalCost > 0 ? (spread / eco.totalCost) * 100 : 0;
  const band = $("hl-order-band");
  if (band) {
    if (marginPct >= 5) {
      band.className = "hl-band good";
      band.textContent = `Est. margin ~${marginPct.toFixed(1)}% after fees — uncommon; still subject to pool luck.`;
    } else if (marginPct >= 0) {
      band.className = "hl-band warn";
      band.textContent = `Est. margin ~${marginPct.toFixed(1)}% — typical thin/break-even zone after the 3% buyer fee.`;
    } else {
      band.className = "hl-band bad";
      band.textContent = `Est. margin ${marginPct.toFixed(1)}% — likely a loss unless pool luck / coin price helps.`;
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
  const spent = Number($("hl-profit-spent").value);
  const payout = Number($("hl-profit-payout").value);
  const poolFee = Number($("hl-profit-poolfee").value);
  const other = Number($("hl-profit-other").value);
  const btcUsd = Number($("hl-profit-btc-usd").value);
  const result = calcProfit({
    orderSpent: spent,
    poolPayoutBtc: payout,
    poolFeeRate: poolFee,
    otherFees: other,
  });
  const el = $("hl-profit-result");
  if (el) {
    el.textContent = `${result.profit >= 0 ? "+" : ""}${fmtBtc(result.profit)} BTC`;
    el.className = result.profit >= 0 ? "profit-pos" : "profit-neg";
  }
  setText(
    "hl-profit-usd",
    `≈ ${result.profit >= 0 ? "+" : ""}${(result.profit * btcUsd).toFixed(2)} USD`,
  );
  setText("hl-profit-buyer-fee", `${fmtBtc(result.buyerFee)} BTC`);
  setText("hl-profit-total-cost", `${fmtBtc(result.totalCost)} BTC`);
  setText("hl-profit-net", `${fmtBtc(result.netReceived)} BTC`);
  const band = $("hl-profit-band");
  if (band) {
    const usd = result.profit * btcUsd;
    if (result.profit > 0.00005) {
      band.className = "hl-band good";
      band.textContent = `Net +${fmtBtc(result.profit)} BTC (≈ $${usd.toFixed(2)}) — solid for a small order; still not large yield.`;
    } else if (result.profit >= 0) {
      band.className = "hl-band warn";
      band.textContent = `Net +${fmtBtc(result.profit)} BTC (≈ $${usd.toFixed(2)}) — matches the thin-profit reality after fees.`;
    } else {
      band.className = "hl-band bad";
      band.textContent = `Net ${fmtBtc(result.profit)} BTC (≈ $${usd.toFixed(2)}) — loss after the full fee stack.`;
    }
  }
  updateHud(result, {
    spent,
    payout,
    source: "P&L calc",
    ticker: "—",
  });
}

function renderChart() {
  const coin = coinById($("hl-chart-coin").value);
  const curve = buildHashrateCurve(coin);
  const svg = $("hl-chart-svg");
  if (!svg) return;
  const w = 640;
  const h = 220;
  const pad = 28;
  const maxX = Math.max(...curve.map((p) => p.hashrate), 1);
  const maxY = Math.max(...curve.flatMap((p) => [p.earnings, p.cost]), 1e-12);
  const x = (v) => pad + (v / maxX) * (w - pad * 2);
  const y = (v) => h - pad - (v / maxY) * (h - pad * 2);
  const line = (key, color) =>
    curve
      .map((p, i) => `${i === 0 ? "M" : "L"}${x(p.hashrate).toFixed(1)} ${y(p[key]).toFixed(1)}`)
      .join(" ");
  svg.innerHTML = `
    <rect x="0" y="0" width="${w}" height="${h}" fill="transparent"></rect>
    <path d="${line("earnings", "#1CE8D0")}" fill="none" stroke="#1CE8D0" stroke-width="2.5"></path>
    <path d="${line("cost", "#E5B84B")}" fill="none" stroke="#E5B84B" stroke-width="2.5"></path>
    <text x="${pad}" y="16" fill="#799AA6" font-size="11" font-family="DM Mono, monospace">Earnings vs buy cost+3% · ${coin.ticker}</text>
    <text x="${pad}" y="${h - 8}" fill="#799AA6" font-size="10" font-family="DM Mono, monospace">0</text>
    <text x="${w - pad - 40}" y="${h - 8}" fill="#799AA6" font-size="10" font-family="DM Mono, monospace">${maxX} ${coin.unit}</text>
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
  setText("hl-hud-source", `Live P&L · ${meta.source}`);
  setText("hl-hud-ticker", meta.ticker);
  const p = $("hl-hud-profit");
  if (p) {
    p.textContent = `${result.profit >= 0 ? "+" : ""}${fmtBtc(result.profit)} BTC`;
    p.className = result.profit >= 0 ? "profit-pos" : "profit-neg";
  }
  setText("hl-hud-spent", fmtBtc(meta.spent));
  setText("hl-hud-payout", fmtBtc(meta.payout));
  setText("hl-hud-create-fee", fmtBtc(ORDER_CREATE_FEE));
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
      const buy = buyLinkHtml(row.algorithm, optimizerTab === "buyer" ? "Buy now" : "Open market");
      if (optimizerTab === "buyer") {
        const edge =
          row.edgePct == null
            ? "No pool hint"
            : `${row.edgePct >= 0 ? "+" : ""}${row.edgePct.toFixed(1)}% edge`;
        return `<li class="hl-opt-item ${idx === 0 ? "top" : ""}">
          <div>
            <div><span class="rank">#${row.rank}</span> <strong>${row.title || row.algorithm}</strong> · ${row.ticker}</div>
            <div class="hl-opt-meta">Min bid ${fmtBtc(row.minPrice, 8)} BTC/${row.unit}/day · ${edge} · lim ${row.maxLimit}</div>
          </div>
          <div class="hl-opt-actions">
            <div class="hl-opt-score"><strong>${row.profitScore}</strong><span>score</span></div>
            ${buy}
          </div>
        </li>`;
      }
      return `<li class="hl-opt-item ${idx === 0 ? "top" : ""}">
        <div>
          <div><span class="rank">#${row.rank}</span> <strong>${row.title || row.algorithm}</strong></div>
          <div class="hl-opt-meta">Paying ${fmtBtc(row.paying, 10)} · speed ${Number(row.speed).toExponential(2)}${row.rigs != null ? ` · ${row.rigs} rigs` : ""}${row.orders != null ? ` · ${row.orders} orders` : ""}</div>
        </div>
        <div class="hl-opt-actions">
          <div class="hl-opt-score"><strong>${row.profitScore}</strong><span>score</span></div>
          ${buy}
        </div>
      </li>`;
    })
    .join("");
}

async function scanNiceHashOptimizer() {
  const btn = $("hl-scan-all");
  const status = $("hl-optimizer-status");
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
      `Scanned ${scanned.sellerAlgorithms || 0} seller algos · ${scanned.buyerAlgorithms || 0} buyer markets · ${new Date(body.scannedAt).toLocaleTimeString()}`,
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
  renderBoard();
  renderCompare();
  renderOrder();
  renderProfit();
  renderChart();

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
    $(id)?.addEventListener("input", renderProfit);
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
