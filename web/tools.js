/**
 * LG Digital — Free Public SEO Crypto Calculators (/tools)
 * 1. Spot Position Size & Stop-Loss Risk Calculator (with live /api/markets price quick-fill)
 * 2. Canadian Crypto Capital Gains & ACB Tax Estimator (CRA)
 * 3. 8-Exchange Fee & Annual Savings Comparator (hydrated with /api/affiliates links)
 */

const EXCHANGE_FEE_TIERS = [
  {
    id: "binance",
    name: "Binance Spot",
    makerPct: 0.10,
    takerPct: 0.10,
    officialUrl: "https://accounts.binance.com/register",
    note: "Global USDT/USDC pairs",
  },
  {
    id: "kucoin",
    name: "KuCoin Spot",
    makerPct: 0.10,
    takerPct: 0.10,
    officialUrl: "https://www.kucoin.com/ucenter/signup",
    note: "700+ altcoins incl. KAS",
  },
  {
    id: "gemini",
    name: "Gemini ActiveTrader",
    makerPct: 0.20,
    takerPct: 0.40,
    officialUrl: "https://exchange.gemini.com/register",
    note: "US & Canada regulated",
  },
  {
    id: "kraken",
    name: "Kraken Pro",
    makerPct: 0.25,
    takerPct: 0.40,
    officialUrl: "https://www.kraken.com/sign-up",
    note: "CAD/USD · Native Stop-Loss",
  },
  {
    id: "bitstamp",
    name: "Bitstamp",
    makerPct: 0.30,
    takerPct: 0.40,
    officialUrl: "https://www.bitstamp.net/onboarding/register/account-type",
    note: "Est. 2011 · USD/EUR spot",
  },
  {
    id: "dydx",
    name: "dYdX v4",
    makerPct: 0.01,
    takerPct: 0.05,
    officialUrl: "https://dydx.trade/",
    note: "Non-custodial on-chain perps",
  },
  {
    id: "ndax",
    name: "NDAX Canada",
    makerPct: 0.20,
    takerPct: 0.20,
    officialUrl: "https://ndax.io/",
    note: "Canada FINTRAC · Interac CAD spot",
  },
  {
    id: "coinbase",
    name: "Coinbase Advanced",
    makerPct: 0.40,
    takerPct: 0.60,
    officialUrl: "https://www.coinbase.com/signup",
    note: "Public US/CA exchange",
  },
];

let liveCoinPrices = {};
let affiliateUrlMap = new Map();
let currentFeeType = "taker";

function num(id, fallback = 0) {
  const v = Number(document.getElementById(id)?.value);
  return Number.isFinite(v) ? v : fallback;
}

function fmtMoney(value, prefix = "$") {
  const abs = Math.abs(value);
  const formatted = abs.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  return `${value < 0 ? "-" : ""}${prefix}${formatted}`;
}

function fmtUnits(units) {
  if (!Number.isFinite(units) || units <= 0) return "0";
  if (units >= 1000) return units.toLocaleString("en-US", { maximumFractionDigits: 2 });
  if (units >= 1) return units.toLocaleString("en-US", { maximumFractionDigits: 4 });
  return units.toFixed(6);
}

function safeHttps(candidate, fallback) {
  const s = String(candidate || "").trim();
  return /^https:\/\//i.test(s) && !/placeholder/i.test(s) ? s : fallback;
}

function setText(id, value) {
  const node = document.getElementById(id);
  if (node) node.textContent = value;
}

function recalcPositionSize() {
  const account = Math.max(0, num("pos-account", 10000));
  const riskPct = Math.max(0, Math.min(100, num("pos-risk-pct", 1.5)));
  const entry = num("pos-entry", 0);
  const stop = num("pos-stop", 0);
  const target = num("pos-target", 0);

  const maxRiskUsd = account * (riskPct / 100);
  const stopDiff = Math.abs(entry - stop);

  if (entry <= 0 || stop <= 0 || stopDiff <= 0) {
    setText("pos-out-notional", "$0.00");
    setText("pos-out-units", "0");
    setText("pos-out-risk", fmtMoney(maxRiskUsd));
    setText("pos-out-stop-pct", "Enter valid prices");
    setText("pos-out-rr", "—");
    setText("pos-out-profit", "—");
    setText("pos-out-note", "Enter a positive entry price and a stop-loss price different from entry.");
    return;
  }

  const stopPct = (stopDiff / entry) * 100;
  const rawUnits = maxRiskUsd / stopDiff;
  const rawNotional = rawUnits * entry;
  const cappedNotional = Math.min(rawNotional, account);
  const effectiveUnits = cappedNotional / entry;
  const actualRiskUsd = effectiveUnits * stopDiff;
  const equityPct = account > 0 ? (cappedNotional / account) * 100 : 0;
  const wasCapped = rawNotional > account && account > 0;

  let rrText = "—";
  let profitText = "—";
  if (target > 0) {
    const isLong = entry > stop;
    const rewardPerUnit = isLong ? target - entry : entry - target;
    if (rewardPerUnit > 0) {
      const rr = rewardPerUnit / stopDiff;
      rrText = `${rr.toFixed(2)}R`;
      profitText = `+${fmtMoney(effectiveUnits * rewardPerUnit)}`;
    } else {
      rrText = "Invalid target";
      profitText = "$0.00";
    }
  }

  setText("pos-out-notional", fmtMoney(cappedNotional));
  setText("pos-out-units", fmtUnits(effectiveUnits));
  setText("pos-out-risk", fmtMoney(actualRiskUsd));
  setText("pos-out-stop-pct", `${stopPct.toFixed(2)}% · ${equityPct.toFixed(1)}% eq`);
  setText("pos-out-rr", rrText);
  setText("pos-out-profit", profitText);

  setText(
    "pos-out-note",
    wasCapped
      ? `Spot cap applied: Your stop-loss is very tight (${stopPct.toFixed(2)}%), so unleveraged spot sizing was capped at 100% of account equity (${fmtMoney(account)}). Actual risk at stop is ${fmtMoney(actualRiskUsd)}.`
      : `Spot safety check: Position (${fmtMoney(cappedNotional)}) fits cleanly inside your account equity with zero leverage. Arm a Kraken Native Stop-Loss and Exit-Only Drawdown Lock in LG Digital to enforce this plan automatically.`
  );
}

function recalcCanadianTax() {
  const proceeds = Math.max(0, num("tax-proceeds", 0));
  const acb = Math.max(0, num("tax-acb", 0));
  const fees = Math.max(0, num("tax-fees", 0));
  const marginalPct = Math.max(0, Math.min(70, num("tax-marginal", 43.41)));
  const inclusionPct = Math.max(0, Math.min(100, num("tax-inclusion", 50)));

  const netGain = proceeds - acb - fees;
  if (netGain <= 0) {
    const allowableLoss = Math.abs(netGain) * (inclusionPct / 100);
    setText("tax-out-gain", fmtMoney(netGain, "CA$"));
    setText("tax-out-taxable", "CA$0.00");
    setText("tax-out-owed", "CA$0.00");
    setText("tax-out-net", fmtMoney(netGain, "CA$"));
    setText(
      "tax-out-note",
      `Capital loss detected: Approximately ${fmtMoney(allowableLoss, "CA$")} in allowable capital loss (${inclusionPct}% inclusion) may generally offset other Canadian capital gains. Confirm superficial-loss rules with a qualified Canadian CPA.`
    );
    return;
  }

  const taxableGain = netGain * (inclusionPct / 100);
  const taxOwed = taxableGain * (marginalPct / 100);
  const afterTax = netGain - taxOwed;
  const effectiveRate = (taxOwed / netGain) * 100;

  setText("tax-out-gain", fmtMoney(netGain, "CA$"));
  setText("tax-out-taxable", fmtMoney(taxableGain, "CA$"));
  setText("tax-out-owed", fmtMoney(taxOwed, "CA$"));
  setText("tax-out-net", fmtMoney(afterTax, "CA$"));
  setText(
    "tax-out-note",
    `Effective tax on capital gain: ${effectiveRate.toFixed(2)}%. Export your 1-tap CSV trade ledger from LG Digital Vault and import directly into CRA-ready crypto tax software to track pooled ACB across wallets. Informational estimate only — not tax or legal advice.`
  );
}

function renderExchangeFeeTable() {
  const tbody = document.getElementById("fee-table-body");
  if (!tbody) return;
  const tradeSize = Math.max(10, num("fee-trade-size", 500));
  const tradesPerMonth = Math.max(1, num("fee-trades-mo", 20));

  const rows = EXCHANGE_FEE_TIERS.map(ex => {
    const feePct = currentFeeType === "maker" ? ex.makerPct : ex.takerPct;
    const perTrade = tradeSize * (feePct / 100);
    const monthly = perTrade * tradesPerMonth;
    const annual = monthly * 12;
    return { ...ex, feePct, perTrade, monthly, annual };
  }).sort((a, b) => a.annual - b.annual);

  const cheapest = rows[0]?.annual ?? 0;
  const priciest = rows[rows.length - 1]?.annual ?? 0;
  const maxSavings = Math.max(0, priciest - cheapest);
  setText("fee-savings-pill", `Save up to ${fmtMoney(maxSavings)}/yr`);

  tbody.replaceChildren();
  rows.forEach((row, index) => {
    const tr = document.createElement("tr");

    const tdName = document.createElement("td");
    const strong = document.createElement("strong");
    strong.textContent = row.name;
    tdName.appendChild(strong);
    if (index === 0 || row.feePct === rows[0].feePct) {
      const badge = document.createElement("span");
      badge.className = "fee-best-badge";
      badge.textContent = "LOWEST FEE";
      tdName.appendChild(badge);
    }
    const sub = document.createElement("div");
    sub.style.fontSize = "11px";
    sub.style.color = "var(--ink-dim)";
    sub.textContent = row.note;
    tdName.appendChild(sub);

    const tdRate = document.createElement("td");
    tdRate.textContent = `${row.feePct.toFixed(2)}%`;

    const tdTrade = document.createElement("td");
    tdTrade.textContent = fmtMoney(row.perTrade);

    const tdMonth = document.createElement("td");
    tdMonth.textContent = fmtMoney(row.monthly);

    const tdAnnual = document.createElement("td");
    const annStrong = document.createElement("strong");
    annStrong.textContent = fmtMoney(row.annual);
    tdAnnual.appendChild(annStrong);

    const tdCta = document.createElement("td");
    const link = document.createElement("a");
    link.className = "btn btn-teal btn-sm";
    link.href = affiliateUrlMap.get(row.id) || row.officialUrl;
    link.target = "_blank";
    link.rel = "noopener noreferrer sponsored";
    link.setAttribute("data-affiliate-exchange", row.id);
    link.textContent = `Open ${row.name.split(" ")[0]} ↗`;
    tdCta.appendChild(link);

    tr.append(tdName, tdRate, tdTrade, tdMonth, tdAnnual, tdCta);
    tbody.appendChild(tr);
  });
}

async function hydrateLiveData() {
  // 1. Live market spot prices for Position Size quick-fill (Node /api/markets with CoinGecko static-host fallback)
  try {
    let hydrated = false;
    try {
      const res = await fetch("/api/markets", { headers: { accept: "application/json" } });
      if (res.ok && (res.headers.get("content-type") || "").includes("application/json")) {
        const data = await res.json();
        if (Array.isArray(data?.coins)) {
          data.coins.forEach(c => {
            if (c?.id && Number.isFinite(c.price) && c.price > 0) {
              liveCoinPrices[c.id] = c.price;
            }
          });
          hydrated = Object.keys(liveCoinPrices).length > 0;
        }
      }
    } catch {
      // Fall through to CoinGecko public API
    }

    if (!hydrated) {
      const cg = await fetch(
        "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum,solana,kaspa,litecoin&vs_currencies=usd",
        { headers: { accept: "application/json" } },
      );
      if (cg.ok) {
        const map = await cg.json();
        for (const [id, entry] of Object.entries(map || {})) {
          if (Number.isFinite(entry?.usd) && entry.usd > 0) {
            liveCoinPrices[id] = entry.usd;
          }
        }
        hydrated = Object.keys(liveCoinPrices).length > 0;
      }
    }

    if (hydrated) {
      document.querySelectorAll("[data-live-coin]").forEach(btn => {
        const id = btn.getAttribute("data-live-coin");
        const px = liveCoinPrices[id];
        if (px) {
          const sym = btn.textContent.split(" ")[0];
          const pxLabel = px >= 100 ? `$${Math.round(px).toLocaleString("en-US")}` : `$${px.toFixed(px >= 1 ? 2 : 4)}`;
          btn.textContent = `${sym} · ${pxLabel}`;
        }
      });
      setText("pos-live-feed-pill", "Live spot feeds connected");
    }
  } catch {
    // Keep manual inputs gracefully
  }

  // 2. Affiliate links for Exchange Comparator & Tax Software CTAs
  try {
    const res = await fetch("/api/affiliates", { headers: { accept: "application/json" } });
    if (!res.ok) return;
    const data = await res.json();
    (data?.partners || []).forEach(p => {
      if (p?.id && p?.url) affiliateUrlMap.set(p.id, safeHttps(p.url, ""));
    });
    renderExchangeFeeTable();

    const koinly = (data?.taxPartners || []).find(p => p.id === "koinly");
    const cointracker = (data?.taxPartners || []).find(p => p.id === "cointracker");
    if (koinly?.url) {
      const el = document.getElementById("tools-koinly-cta");
      if (el) el.href = safeHttps(koinly.url, "https://koinly.io/");
    }
    if (cointracker?.url) {
      const el = document.getElementById("tools-cointracker-cta");
      if (el) el.href = safeHttps(cointracker.url, "https://www.cointracker.io/");
    }
  } catch {
    // Keep official fallback URLs
  }
}

function bindTools() {
  ["pos-account", "pos-risk-pct", "pos-entry", "pos-stop", "pos-target"].forEach(id => {
    document.getElementById(id)?.addEventListener("input", recalcPositionSize);
  });

  document.querySelectorAll("[data-risk-preset]").forEach(btn => {
    btn.addEventListener("click", () => {
      document.querySelectorAll("[data-risk-preset]").forEach(b => b.classList.remove("active"));
      btn.classList.add("active");
      const input = document.getElementById("pos-risk-pct");
      if (input) input.value = btn.getAttribute("data-risk-preset") || "1.5";
      recalcPositionSize();
    });
  });

  document.querySelectorAll("[data-live-coin]").forEach(btn => {
    btn.addEventListener("click", () => {
      const id = btn.getAttribute("data-live-coin");
      const px = liveCoinPrices[id];
      if (!px) return;
      document.querySelectorAll("[data-live-coin]").forEach(b => b.classList.remove("active"));
      btn.classList.add("active");
      const decimals = px >= 100 ? 2 : px >= 1 ? 3 : 5;
      const entryEl = document.getElementById("pos-entry");
      const stopEl = document.getElementById("pos-stop");
      const targetEl = document.getElementById("pos-target");
      if (entryEl) entryEl.value = px.toFixed(decimals);
      if (stopEl) stopEl.value = (px * 0.95).toFixed(decimals);
      if (targetEl) targetEl.value = (px * 1.10).toFixed(decimals);
      recalcPositionSize();
    });
  });

  ["tax-proceeds", "tax-acb", "tax-fees", "tax-marginal", "tax-inclusion"].forEach(id => {
    document.getElementById(id)?.addEventListener("input", recalcCanadianTax);
  });

  document.getElementById("tax-province")?.addEventListener("change", event => {
    const marginalEl = document.getElementById("tax-marginal");
    if (marginalEl) marginalEl.value = event.target.value;
    recalcCanadianTax();
  });

  ["fee-trade-size", "fee-trades-mo"].forEach(id => {
    document.getElementById(id)?.addEventListener("input", renderExchangeFeeTable);
  });

  document.querySelectorAll("[data-fee-type]").forEach(btn => {
    btn.addEventListener("click", () => {
      document.querySelectorAll("[data-fee-type]").forEach(b => b.classList.remove("active"));
      btn.classList.add("active");
      currentFeeType = btn.getAttribute("data-fee-type") === "maker" ? "maker" : "taker";
      renderExchangeFeeTable();
    });
  });

  recalcPositionSize();
  recalcCanadianTax();
  renderExchangeFeeTable();
  hydrateLiveData();
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", bindTools);
} else {
  bindTools();
}
