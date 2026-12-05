const QUOTE_MAX_AGE_MS = 120_000;
const BUY_COOLDOWN_MS = 15 * 60_000;
const PAPER_BUDGET = 1_000;
const ORDER_CAP = 100;
const TRAILING_STOP = 0.03;
const MAX_DRAWDOWN = 0.05;

export function createPaperAgent() {
  return {
    mode: "paused",
    cash: PAPER_BUDGET,
    position: null,
    peakEquity: PAPER_BUDGET,
    equity: PAPER_BUDGET,
    drawdownLocked: false,
    lastQuoteAt: 0,
    lastTradeAt: null,
    orders: [],
    status: "Paper autopilot paused.",
  };
}

export function setPaperAgentMode(state, mode) {
  if (!["running", "exit-only", "paused"].includes(mode)) throw new RangeError("Invalid paper mode.");
  const nextMode = mode === "running" && state.drawdownLocked ? "exit-only" : mode;
  return { ...state, mode: nextMode, status: `Paper autopilot: ${nextMode}.` };
}

export function stepPaperAgent(state, quote, now = Date.now()) {
  if (state.mode === "paused") return state;

  const { price, change, fetchedAt } = quote || {};
  if (!Number.isFinite(price) || price <= 0 || !Number.isFinite(fetchedAt) ||
      fetchedAt > now || now - fetchedAt > QUOTE_MAX_AGE_MS) {
    return { ...state, status: "Waiting for a fresh BTC market quote." };
  }
  if (fetchedAt <= state.lastQuoteAt) return state;

  const equity = state.cash + (state.position?.quantity ?? 0) * price;
  const peakEquity = Math.max(state.peakEquity, equity);
  const drawdownLocked = state.drawdownLocked || equity <= peakEquity * (1 - MAX_DRAWDOWN);
  const mode = drawdownLocked ? "exit-only" : state.mode;
  const next = { ...state, equity, peakEquity, drawdownLocked, mode, lastQuoteAt: fetchedAt };
  const record = (side, amount, changes) => ({
    ...next,
    ...changes,
    lastTradeAt: fetchedAt,
    orders: [{ side, price, amount, fetchedAt }, ...state.orders].slice(0, 20),
  });

  if (state.position) {
    const peakPrice = Math.max(state.position.peakPrice, price);
    if (drawdownLocked || price <= peakPrice * (1 - TRAILING_STOP)) {
      const proceeds = state.position.quantity * price;
      return record("SELL", proceeds, { cash: state.cash + proceeds, position: null, status: "Protective paper exit filled." });
    }
    return { ...next, position: { ...state.position, peakPrice }, status: "Tracking the open BTC paper position." };
  }

  const cooledDown = state.lastTradeAt === null || fetchedAt - state.lastTradeAt >= BUY_COOLDOWN_MS;
  if (mode === "running" && cooledDown && Number.isFinite(change) && change >= 1 && state.cash >= ORDER_CAP) {
    return record("BUY", ORDER_CAP, {
      cash: state.cash - ORDER_CAP,
      position: { quantity: ORDER_CAP / price, peakPrice: price },
      status: "BTC paper entry filled.",
    });
  }
  return { ...next, status: mode === "exit-only" ? "Exit-only. No new paper entries." : "Waiting for a BTC paper entry signal." };
}
