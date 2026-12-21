/* LG Digital Command Center. Paper orders only. No live order API calls. */
import { initialAccount, trade, validateAccount, computeRsi } from "./trading.mjs";

const root = document.querySelector(".command-home");
const ACCOUNT_KEY = "lg-digital-paper-account-v1";
const MARKETS = Object.freeze({
  bitcoin: { symbol: "BTC", label: "Bitcoin" },
  ethereum: { symbol: "ETH", label: "Ethereum" },
  zcash: { symbol: "ZEC", label: "Zcash" },
  solana: { symbol: "SOL", label: "Solana" },
  kaspa: { symbol: "KAS", label: "Kaspa" },
  litecoin: { symbol: "LTC", label: "Litecoin" },
  dogecoin: { symbol: "DOGE", label: "Dogecoin" },
  cardano: { symbol: "ADA", label: "Cardano" },
  ripple: { symbol: "XRP", label: "XRP" },
});
const QUOTE_MAX_AGE_MS = 180_000;
let latestQuotes = null;
let account = null;
let observed = [];
let paperBusy = false;

const el = id => root?.querySelector("#" + id);
const usd = v => new Intl.NumberFormat("en-US", { style: "currency", currency: "USD", maximumFractionDigits: 2 }).format(v);
const money = (v, curr) => new Intl.NumberFormat(curr === "cad" ? "en-CA" : "en-US", {
  style: "currency", currency: curr.toUpperCase(), maximumFractionDigits: v < 1 ? 4 : 2,
}).format(v);
const selectedCurrency = () => document.querySelector(".curr-btn.active")?.dataset?.currency === "CAD" ? "cad" : "usd";

function setMessage(message, isError = false) {
  const dest = el("command-paper-message");
  if (!dest) return;
  dest.textContent = message;
  dest.classList.toggle("error", isError);
}

function loadAccount() {
  try {
    const raw = localStorage.getItem(ACCOUNT_KEY);
    account = raw === null ? initialAccount() : validateAccount(JSON.parse(raw));
    return true;
  } catch {
    account = null;
    setMessage("Paper account storage is invalid or unavailable. Open the full Trading Desk to review/reset it.", true);
    return false;
  }
}

function quoteFor(id, now = Date.now()) {
  const q = latestQuotes?.[id];
  if (!q || !Number.isFinite(q.usd) || q.usd <= 0 ||
    !Number.isFinite(q.last_updated_at) || now - q.last_updated_at * 1000 > QUOTE_MAX_AGE_MS ||
    q.last_updated_at * 1000 - now > 60_000) return null;
  return q;
}

function renderPaperAccount() {
  if (!account) {
    el("command-paper-cash").textContent = "Unavailable";
    el("command-paper-total").textContent = "Unavailable";
    el("command-paper-positions").textContent = "Open the Trading Desk to review account storage.";
    el("command-paper-orders").replaceChildren();
    return;
  }
  el("command-paper-cash").textContent = usd(account.cash);
  let value = account.cash;
  let allValued = true;
  const positions = [];
  for (const [id, count] of Object.entries(account.holdings)) {
    if (!count) continue;
    const q = quoteFor(id);
    if (!q) {
      allValued = false;
      positions.push(MARKETS[id]?.symbol || id.toUpperCase() + ": quote unavailable");
      continue;
    }
    const units = count / 1e8;
    const v = units * q.usd;
    value += v;
    positions.push(`${MARKETS[id]?.symbol || id}: ${units.toFixed(8)} (${usd(v)})`);
  }
  el("command-paper-total").textContent = allValued ? usd(value) : "Quote unavailable";
  el("command-paper-positions").textContent = positions.length ? positions.join(" · ") : "No open paper positions";
  const list = el("command-paper-orders");
  list.replaceChildren();
  for (const order of account.orders.slice(0, 4)) {
    const row = document.createElement("li");
    row.textContent = `${order.side} ${order.symbol} · ${usd(order.amount)} at ${usd(order.price)} · ${new Date(order.time).toLocaleString()}`;
    list.append(row);
  }
  if (account.orders.length === 0) {
    const row = document.createElement("li");
    row.textContent = "No paper orders yet.";
    list.append(row);
  }
}

function renderPrices() {
  const curr = selectedCurrency();
  for (const id of Object.keys(MARKETS)) {
    const box = root.querySelector(`[data-coin="${id}"]`);
    if (!box) continue;
    const q = latestQuotes?.[id];
    const price = Number(q?.[curr]), change = Number(q?.[curr + "_24h_change"]);
    box.querySelector("[data-market=price]").textContent = Number.isFinite(price) && price > 0 ? money(price, curr) : "—";
    const delta = box.querySelector("[data-market=change]");
    delta.textContent = Number.isFinite(change) ? `${change >= 0 ? "+" : ""}${change.toFixed(2)}% · 24h` : "Change unavailable";
    delta.classList.toggle("up", Number.isFinite(change) && change >= 0);
    delta.classList.toggle("down", Number.isFinite(change) && change < 0);
  }
  renderPaperAccount();
}

function renderSessionTrend() {
  const chart = el("command-paper-chart-line"), label = el("command-rsi-label");
  if (!chart || !label) return;
  if (observed.length < 2) {
    chart.setAttribute("d", "");
    label.textContent = "Collecting sampled quotes for session trend and RSI (14)";
    return;
  }
  const vals = observed.map(o => o.price);
  const lo = Math.min(...vals), hi = Math.max(...vals);
  const range = hi - lo || Math.max(hi * 0.001, 1);
  const d = vals.map((price, i) => {
    const x = 3 + i / (vals.length - 1) * 394;
    const y = 95 - (price - lo) / range * 90;
    return (i ? "L" : "M") + x.toFixed(2) + "," + y.toFixed(2);
  }).join(" ");
  chart.setAttribute("d", d);
  const rsi = observed.length >= 15 ? computeRsi(vals, 14) : null;
  label.textContent = rsi === null
    ? `Session line · ${observed.length} real quote samples · RSI (14) needs 15`
    : `Session line · RSI (14): ${rsi.toFixed(1)} · sampled public quotes`;
}

async function updateQuotes() {
  const status = el("command-market-status");
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 10_000);
  try {
    const url = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum,zcash,solana,kaspa,litecoin,dogecoin,cardano,ripple&vs_currencies=usd,cad&include_24hr_change=true&include_last_updated_at=true";
    const response = await fetch(url, { signal: controller.signal, cache: "no-store" });
    if (!response.ok) throw new Error("Market provider unavailable (HTTP " + response.status + ")");
    const data = await response.json();
    const valid = Object.keys(MARKETS).some(id =>
      Number.isFinite(data?.[id]?.usd) && data[id].usd > 0 && Number.isFinite(data[id].last_updated_at));
    if (!valid) throw new Error("No valid public quotes returned");
    latestQuotes = data;
    const btc = quoteFor("bitcoin");
    if (btc) {
      observed.push({ time: Date.now(), price: btc.usd });
      observed = observed.slice(-50);
    }
    renderPrices();
    renderSessionTrend();
    const times = Object.values(MARKETS).map((_, i) => latestQuotes[Object.keys(MARKETS)[i]]?.last_updated_at)
      .filter(Number.isFinite);
    status.textContent = `CoinGecko public prices · ${times.length ? "source update " + new Date(Math.min(...times) * 1000).toLocaleTimeString() : "time not supplied"} · indicative, not executable quotes`;
  } catch (error) {
    renderPrices();
    status.textContent = latestQuotes
      ? "Quote refresh failed · last snapshot shown (paper execution requires fresh quotes)"
      : "Prices unavailable · paper orders paused until fresh quotes arrive";
  } finally {
    clearTimeout(timer);
  }
}

function switchMode(mode) {
  const paper = mode !== "live";
  el("command-paper-content").hidden = !paper;
  el("command-live-content").hidden = paper;
  for (const button of root.querySelectorAll("[data-command-mode]")) {
    const active = button.dataset.commandMode === (paper ? "paper" : "live");
    button.classList.toggle("selected", active);
    button.setAttribute("aria-pressed", String(active));
  }
  // Intentionally no real-order dispatch. Live must have per-user authorization and validated execution first.
}

async function placePaperOrder(event) {
  event.preventDefault();
  if (paperBusy || !account) return;
  const id = el("command-paper-asset").value;
  const side = el("command-paper-side").value;
  const input = el("command-paper-amount").value.trim();
  const q = quoteFor(id);
  if (!q) {
    setMessage("Paper order blocked: current quote is missing or older than 3 minutes.", true);
    return;
  }
  paperBusy = true;
  try {
    // Refresh saved account before each order to avoid overwriting another Trading Desk tab.
    const raw = localStorage.getItem(ACCOUNT_KEY);
    const latestAccount = raw === null ? initialAccount() : validateAccount(JSON.parse(raw));
    const coin = {
      id, symbol: MARKETS[id].symbol, price: q.usd,
      change: Number.isFinite(q.usd_24h_change) ? q.usd_24h_change : null,
    };
    const next = trade(latestAccount, coin, side, input);
    localStorage.setItem(ACCOUNT_KEY, JSON.stringify(next));
    account = next;
    setMessage(`PAPER ${side} recorded for ${coin.symbol} · ${usd(Number(input))}. No real order sent.`);
    el("command-paper-amount").value = "";
    renderPaperAccount();
  } catch (error) {
    setMessage(error.message || "Paper order was not recorded.", true);
  } finally {
    paperBusy = false;
  }
}

if (root) {
  root.querySelectorAll("[data-command-mode]").forEach(btn =>
    btn.addEventListener("click", () => switchMode(btn.dataset.commandMode)));
  el("command-paper-order")?.addEventListener("submit", placePaperOrder);
  root.querySelector("#command-paper-reset")?.addEventListener("click", () => {
    if (!confirm("Reset your shared LG Digital paper portfolio to its starting $100,000? This cannot be undone.")) return;
    try {
      const initial = initialAccount();
      localStorage.setItem(ACCOUNT_KEY, JSON.stringify(initial));
      account = initial;
      renderPaperAccount();
      setMessage("Paper portfolio reset. No real money was affected.");
    } catch {
      setMessage("Unable to reset paper account storage.", true);
    }
  });
  window.addEventListener("storage", event => {
    if (event.key === ACCOUNT_KEY) { loadAccount(); renderPaperAccount(); }
  });
  document.querySelector(".currency-switch")?.addEventListener("click", () => setTimeout(renderPrices, 50));
  switchMode("paper");
  loadAccount();
  renderPaperAccount();
  updateQuotes();
  setInterval(() => { if (!document.hidden) updateQuotes(); }, 90_000);
}
