import React, { useEffect, useRef, useState } from "react";
import { createRoot } from "react-dom/client";
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Line,
  LineChart,
  ReferenceArea,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { CAD_FX_RATE } from "./store.mjs";
import {
  INITIAL_CASH,
  classifyRsi,
  computeDrawdownAndRatios,
  computeOverlayIndicators,
  computeRsiSeries,
  computeVolatilityScore,
  summarizeRsiSeries,
} from "./trading.mjs";

function formatMoney(usdValue, currency = "USD", compact = false) {
  const rate = currency === "CAD" ? CAD_FX_RATE : 1;
  const converted = (Number.isFinite(usdValue) ? usdValue : 0) * rate;
  if (compact) {
    const abs = Math.abs(converted);
    const sign = converted < 0 ? "-" : "";
    const prefix = currency === "CAD" ? "CA$" : "$";
    if (abs >= 1_000_000) return `${sign}${prefix}${(abs / 1_000_000).toFixed(2)}M`;
    if (abs >= 1_000) return `${sign}${prefix}${(abs / 1_000).toFixed(1)}k`;
    return `${sign}${prefix}${abs.toFixed(0)}`;
  }
  const formatted = new Intl.NumberFormat(currency === "CAD" ? "en-CA" : "en-US", {
    style: "currency",
    currency,
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(converted);
  return currency === "CAD" ? `${formatted} CAD` : formatted;
}

function formatSignedMoney(usdValue, currency = "USD") {
  const safe = Number.isFinite(usdValue) ? usdValue : 0;
  if (safe > 0) return `+${formatMoney(safe, currency)}`;
  return formatMoney(safe, currency);
}

function formatSignedPct(pct) {
  const safe = Number.isFinite(pct) ? pct : 0;
  const arrow = safe > 0 ? "▲" : safe < 0 ? "▼" : "•";
  const prefix = safe > 0 ? "+" : "";
  return `${arrow} ${prefix}${safe.toFixed(2)}%`;
}

function formatExactDate(point) {
  if (!point) return "";
  if (point.fullDate) return point.fullDate;
  if (typeof point.date === "string" && /^\d{4}-\d{2}-\d{2}$/.test(point.date)) {
    const [y, m, d] = point.date.split("-").map(Number);
    return new Date(Date.UTC(y, m - 1, d)).toLocaleDateString("en-US", {
      weekday: "short",
      month: "short",
      day: "numeric",
      year: "numeric",
      timeZone: "UTC",
    });
  }
  return point.label || point.date || "";
}

function resolveDailyPnl(point) {
  const prev = Number.isFinite(point?.previousValue) ? point.previousValue : INITIAL_CASH;
  const dailyPnl = Number.isFinite(point?.dailyPnl)
    ? point.dailyPnl
    : Math.round(((point?.value ?? INITIAL_CASH) - prev) * 100) / 100;
  const dailyPnlPct = Number.isFinite(point?.dailyPnlPct)
    ? point.dailyPnlPct
    : (prev > 0 ? Math.round((dailyPnl / prev) * 10_000) / 100 : 0);
  return { previousValue: prev, dailyPnl, dailyPnlPct };
}

function getRsiToneClass(rsi) {
  if (!Number.isFinite(rsi)) return "neutral";
  if (rsi >= 70) return "overbought";
  if (rsi <= 30) return "oversold";
  if (rsi >= 55) return "bullish";
  if (rsi <= 45) return "bearish";
  return "neutral";
}

function CustomTooltip({ active, payload, currency, latestDate, showRsiOverlay, showBollinger, showMovingAverages }) {
  if (!active || !payload || !payload.length) return null;
  const point = payload[0].payload;
  const { previousValue, dailyPnl, dailyPnlPct } = resolveDailyPnl(point);
  const dailyClass = dailyPnl > 0 ? "positive" : dailyPnl < 0 ? "negative" : "neutral";
  const isGain = (point.deltaFromStart || 0) >= 0;
  const isLatest = Boolean(latestDate && point.date === latestDate);
  const hasRsi = Number.isFinite(point.rsi);
  const rsiStatus = classifyRsi(point.rsi);
  const rsiClass = getRsiToneClass(point.rsi);

  return (
    <div className="recharts-lg-tooltip" role="status" aria-live="polite">
      <div className="tooltip-head-row">
        <div>
          <div className="tooltip-date">{formatExactDate(point)}</div>
          <div className="tooltip-iso-tag">UTC · {point.date}</div>
        </div>
        {isLatest && <span className="tooltip-latest-pill">LATEST</span>}
      </div>

      <div className="tooltip-value-wrap">
        <span className="tooltip-value-label">Total Portfolio Value</span>
        <div className="tooltip-value">{formatMoney(point.value, currency)}</div>
      </div>

      <div className={`tooltip-daily-pnl ${dailyClass}`}>
        <div className="tooltip-daily-left">
          <span className="tooltip-daily-label">Daily P&amp;L Change</span>
          <strong className={dailyClass}>{formatSignedMoney(dailyPnl, currency)}</strong>
        </div>
        <span className={`tooltip-daily-pct ${dailyClass}`}>
          {formatSignedPct(dailyPnlPct)}
        </span>
      </div>

      {showRsiOverlay && hasRsi && (
        <div className={`tooltip-rsi-row ${rsiClass}`}>
          <div className="tooltip-rsi-left">
            <span className="tooltip-daily-label">RSI (14) Momentum</span>
            <strong>{point.rsi.toFixed(1)}</strong>
          </div>
          <span className={`rsi-zone-pill ${rsiClass}`}>{rsiStatus.label.toUpperCase()}</span>
        </div>
      )}

      <div className="tooltip-grid">
        <span>Prior Day Close</span>
        <strong>{formatMoney(previousValue, currency)}</strong>
        <span>Vs $100k Baseline</span>
        <strong className={isGain ? "positive" : "negative"}>
          {formatSignedMoney(point.deltaFromStart || 0, currency)}
        </strong>
        {showBollinger && Number.isFinite(point.bbUpper) && (
          <>
            <span>Bollinger (20, 2σ)</span>
            <strong>{formatMoney(point.bbLower, currency, true)} – {formatMoney(point.bbUpper, currency, true)}</strong>
          </>
        )}
        {showMovingAverages && Number.isFinite(point.sma10) && (
          <>
            <span>SMA(10) / EMA(12)</span>
            <strong>{formatMoney(point.sma10, currency, true)} / {formatMoney(point.ema12, currency, true)}</strong>
          </>
        )}
        <span>Cash Balance</span>
        <strong>{formatMoney(point.cash, currency)}</strong>
        <span>Holdings Value</span>
        <strong>{formatMoney(point.holdingsValue, currency)}</strong>
        <span>Day Volume</span>
        <strong>{formatMoney(point.volume || 0, currency)}</strong>
        <span>Simulated Trades</span>
        <strong>
          {point.tradesCount || 0}
          {(point.tradesCount || 0) > 0 ? ` (${point.buyCount || 0}B / ${point.sellCount || 0}S)` : ""}
        </strong>
      </div>
    </div>
  );
}

function DrawdownTooltip({ active, payload, currency }) {
  if (!active || !payload || !payload.length) return null;
  const pt = payload[0].payload;
  return (
    <div className="recharts-lg-tooltip">
      <div className="tooltip-head-row">
        <div>
          <div className="tooltip-date">{formatExactDate(pt)}</div>
          <div className="tooltip-iso-tag">{pt.date} · DRAWDOWN</div>
        </div>
      </div>
      <div className="tooltip-value negative">{(pt.drawdownPct || 0).toFixed(2)}%</div>
      <div className="tooltip-grid">
        <span>Current Equity</span>
        <strong>{formatMoney(pt.value, currency)}</strong>
        <span>Running Peak</span>
        <strong>{formatMoney(pt.peakValue, currency)}</strong>
      </div>
    </div>
  );
}

function VolumeTooltip({ active, payload, currency }) {
  if (!active || !payload || !payload.length) return null;
  const point = payload[0].payload;

  return (
    <div className="recharts-lg-tooltip">
      <div className="tooltip-head-row">
        <div>
          <div className="tooltip-date">{formatExactDate(point)}</div>
          <div className="tooltip-iso-tag">{point.date} · VOLUME</div>
        </div>
      </div>
      <div className="tooltip-value">{formatMoney(point.volume || 0, currency)}</div>
      <div className="tooltip-grid">
        <span>Buy Volume</span>
        <strong className="positive">{formatMoney(point.buyVolume || 0, currency)}</strong>
        <span>Sell Volume</span>
        <strong className="negative">{formatMoney(point.sellVolume || 0, currency)}</strong>
        <span>Executed Orders</span>
        <strong>{point.tradesCount || 0} ({point.buyCount || 0}B / {point.sellCount || 0}S)</strong>
      </div>
    </div>
  );
}

function AssetVolumeTooltip({ active, payload, currency, totalAssetVolume }) {
  if (!active || !payload || !payload.length) return null;
  const point = payload[0].payload;
  const sharePct = totalAssetVolume > 0 ? ((point.volume || 0) / totalAssetVolume) * 100 : 0;
  const netFlow = Number.isFinite(point.netFlow)
    ? point.netFlow
    : (point.buyVolume || 0) - (point.sellVolume || 0);
  const netClass = netFlow > 0 ? "positive" : netFlow < 0 ? "negative" : "";

  return (
    <div className="recharts-lg-tooltip">
      <div className="tooltip-head-row">
        <div>
          <div className="tooltip-date">{point.symbol} · TRADE VOLUME</div>
          <div className="tooltip-iso-tag">{sharePct.toFixed(1)}% OF RANGE VOLUME</div>
        </div>
      </div>
      <div className="tooltip-value-wrap">
        <span className="tooltip-value-label">Total Asset Volume</span>
        <div className="tooltip-value">{formatMoney(point.volume || 0, currency)}</div>
      </div>
      <div className="tooltip-grid">
        <span>Buy Volume ({point.buyCount || 0})</span>
        <strong className="positive">{formatMoney(point.buyVolume || 0, currency)}</strong>
        <span>Sell Volume ({point.sellCount || 0})</span>
        <strong className="negative">{formatMoney(point.sellVolume || 0, currency)}</strong>
        <span>Net Buy/Sell Flow</span>
        <strong className={netClass}>{formatSignedMoney(netFlow, currency)}</strong>
        <span>Executed Orders</span>
        <strong>{point.tradesCount || 0}</strong>
      </div>
    </div>
  );
}

function TradeDot(props) {
  const { cx, cy, payload, index, total, pinnedDate } = props;
  if (!Number.isFinite(cx) || !Number.isFinite(cy)) return null;
  const isLatest = index === total - 1;
  const isPinned = Boolean(pinnedDate && payload && payload.date === pinnedDate);
  const hasTrades = payload && payload.tradesCount > 0;
  if (!hasTrades && !isLatest && !isPinned) return null;

  return (
    <circle
      cx={cx}
      cy={cy}
      r={isPinned ? 6 : isLatest ? 4.5 : 3.5}
      fill={isPinned ? "#F7E19C" : isLatest ? "#F0CE6E" : "#E6D5B8"}
      stroke="#050505"
      strokeWidth={isPinned ? 2.2 : 1.8}
    />
  );
}

function RsiSignalDot(props) {
  const { cx, cy, payload, index, total } = props;
  if (!Number.isFinite(cx) || !Number.isFinite(cy) || !payload || !Number.isFinite(payload.rsi)) return null;
  const isOverbought = payload.rsi >= 70;
  const isOversold = payload.rsi <= 30;
  const isLatest = index === total - 1;
  if (!isOverbought && !isOversold && !isLatest) return null;

  const fill = isOverbought ? "#B8A58A" : isOversold ? "#F0CE6E" : "#E6D5B8";
  return (
    <circle
      cx={cx}
      cy={cy}
      r={isLatest ? 4 : 3.2}
      fill={fill}
      stroke="#050505"
      strokeWidth={1.6}
    />
  );
}

const RANGE_OPTIONS = [
  { days: 7, label: "7D", fullLabel: "7 Days" },
  { days: 30, label: "30D", fullLabel: "30 Days" },
  { days: 90, label: "90D", fullLabel: "90 Days" },
];

function PortfolioProgressionChart({
  data = [],
  assetVolume = [],
  currency = "USD",
  marketAvailable = false,
  rangeDays = 30,
  onRangeChange,
}) {
  const rawSeries = Array.isArray(data) && data.length ? data : [];
  const rsiPeriod = 14;
  const seriesWithRsi = computeRsiSeries(rawSeries, rsiPeriod);
  const series = computeOverlayIndicators(seriesWithRsi, { smaPeriod: 10, emaPeriod: 12, bbPeriod: 20, bbStd: 2 });
  const rsiSummary = summarizeRsiSeries(series, rsiPeriod);
  const drawdown = computeDrawdownAndRatios(series);
  const assetSeries = Array.isArray(assetVolume) ? assetVolume : [];
  const [hoveredDate, setHoveredDate] = useState(null);
  const [pinnedDate, setPinnedDate] = useState(null);
  const [showRsiOverlay, setShowRsiOverlay] = useState(true);
  const [showBollinger, setShowBollinger] = useState(true);
  const [showMovingAverages, setShowMovingAverages] = useState(true);

  useEffect(() => {
    setHoveredDate(null);
    setPinnedDate(null);
  }, [rangeDays]);

  const values = series.map(point => point.value).filter(Number.isFinite);
  const overlayBounds = showBollinger
    ? series.flatMap(pt => [pt.bbLower, pt.bbUpper]).filter(Number.isFinite)
    : [];
  const domainSamples = [...values, ...overlayBounds, INITIAL_CASH];
  const latest = series.length ? series[series.length - 1] : null;
  const first = series.length ? series[0] : null;

  const minVal = domainSamples.length ? Math.min(...domainSamples) : INITIAL_CASH;
  const maxVal = domainSamples.length ? Math.max(...domainSamples) : INITIAL_CASH;
  const spread = maxVal - minVal;
  const pad = spread > 0 ? Math.max(spread * 0.16, 250) : 2500;
  const yDomain = [Math.max(0, Math.floor(minVal - pad)), Math.ceil(maxVal + pad)];
  const ddMin = Math.min(-2, Math.floor((drawdown.maxDrawdownPct || 0) * 1.25));

  const netPeriod = latest && first ? latest.value - first.value : 0;
  const netPct = first && first.value > 0 ? (netPeriod / first.value) * 100 : 0;
  const totalTradesPeriod = series.reduce((sum, pt) => sum + (pt.tradesCount || 0), 0);
  const totalBuyVolume = series.reduce((sum, pt) => sum + (pt.buyVolume || 0), 0);
  const totalSellVolume = series.reduce((sum, pt) => sum + (pt.sellVolume || 0), 0);
  const totalVolumePeriod = totalBuyVolume + totalSellVolume;
  const maxDayVolume = series.reduce((max, pt) => Math.max(max, pt.volume || 0), 0);
  const volumeDomain = [0, maxDayVolume > 0 ? Math.ceil(maxDayVolume * 1.15) : 1000];
  const assetBuyTotal = assetSeries.reduce((sum, pt) => sum + (pt.buyVolume || 0), 0);
  const assetSellTotal = assetSeries.reduce((sum, pt) => sum + (pt.sellVolume || 0), 0);
  const assetTotalVolume = assetBuyTotal + assetSellTotal;
  const maxAssetVolume = assetSeries.reduce((max, pt) => Math.max(max, pt.volume || 0), 0);
  const assetVolumeDomain = [0, maxAssetVolume > 0 ? Math.ceil(maxAssetVolume * 1.15) : 1000];
  const isPositive = netPeriod >= 0;
  const activeOption = RANGE_OPTIONS.find(opt => opt.days === rangeDays) || RANGE_OPTIONS[1];
  const xMinTickGap = rangeDays === 7 ? 12 : rangeDays === 90 ? 44 : 26;
  const volatility = computeVolatilityScore(series);
  const [volUpdating, setVolUpdating] = useState(false);
  const prevVolSigRef = useRef(null);

  useEffect(() => {
    const sig = `${rangeDays}:${volatility.score}:${volatility.dailyStdDevPct}`;
    if (prevVolSigRef.current !== null && prevVolSigRef.current !== sig) {
      setVolUpdating(true);
      const timer = setTimeout(() => setVolUpdating(false), 680);
      prevVolSigRef.current = sig;
      return () => clearTimeout(timer);
    }
    prevVolSigRef.current = sig;
    return undefined;
  }, [rangeDays, volatility.score, volatility.dailyStdDevPct]);

  const hoveredPoint = hoveredDate ? series.find(pt => pt.date === hoveredDate) : null;
  const pinnedPoint = pinnedDate ? series.find(pt => pt.date === pinnedDate) : null;
  const inspectedPoint = hoveredPoint || pinnedPoint || latest;
  const inspectedMode = hoveredPoint ? "INSPECTING" : pinnedPoint ? "PINNED" : "LATEST";
  const inspectedDaily = inspectedPoint ? resolveDailyPnl(inspectedPoint) : { dailyPnl: 0, dailyPnlPct: 0 };
  const inspectedDailyClass = inspectedDaily.dailyPnl > 0 ? "positive" : inspectedDaily.dailyPnl < 0 ? "negative" : "neutral";
  const inspectedRsiClass = getRsiToneClass(inspectedPoint?.rsi);
  const latestRsiClass = getRsiToneClass(rsiSummary.latestRsi);

  function extractPointFromChartEvent(state) {
    if (!state) return null;
    if (Array.isArray(state.activePayload) && state.activePayload.length && state.activePayload[0]?.payload) {
      return state.activePayload[0].payload;
    }
    const idx = Number(state.activeTooltipIndex);
    if (Number.isInteger(idx) && idx >= 0 && idx < series.length) {
      return series[idx];
    }
    if (typeof state.activeLabel === "string") {
      return series.find(pt => pt.label === state.activeLabel || pt.date === state.activeLabel) || null;
    }
    return null;
  }

  function handleChartMouseMove(state) {
    const pt = extractPointFromChartEvent(state);
    if (pt && pt.date !== hoveredDate) {
      setHoveredDate(pt.date);
    }
  }

  function handleChartMouseLeave() {
    setHoveredDate(null);
  }

  function handleChartClick(state) {
    const pt = extractPointFromChartEvent(state);
    if (!pt) return;
    setPinnedDate(prev => (prev === pt.date ? null : pt.date));
  }

  return (
    <div className="portfolio-chart-inner">
      <div className="panel-heading chart-panel-heading">
        <div>
          <p className="eyebrow">{activeOption.label} SIMULATED EQUITY CURVE</p>
          <h3>Portfolio Value Progression (Last {activeOption.fullLabel})</h3>
        </div>
        <div className="chart-header-controls">
          <div className="chart-range-bar" role="group" aria-label="Filter portfolio chart time range">
            {RANGE_OPTIONS.map(option => {
              const active = option.days === activeOption.days;
              return (
                <button
                  key={option.days}
                  type="button"
                  className={`range-btn${active ? " active" : ""}`}
                  aria-pressed={active}
                  onClick={() => onRangeChange && onRangeChange(option.days)}
                >
                  {option.label}
                </button>
              );
            })}
          </div>
          <button
            type="button"
            className={`rsi-toggle-btn${showRsiOverlay ? " active" : ""}`}
            aria-pressed={showRsiOverlay}
            onClick={() => setShowRsiOverlay(prev => !prev)}
            title="Toggle Relative Strength Index (RSI 14) overlay with Overbought (70) and Oversold (30) zones"
          >
            <span className="rsi-toggle-dot" aria-hidden="true" />
            <span>RSI (14)</span>
            {Number.isFinite(rsiSummary.latestRsi) && (
              <strong className={`rsi-toggle-val ${latestRsiClass}`}>{rsiSummary.latestRsi.toFixed(1)}</strong>
            )}
          </button>
          <button
            type="button"
            className={`overlay-toggle-btn bb${showBollinger ? " active" : ""}`}
            aria-pressed={showBollinger}
            onClick={() => setShowBollinger(prev => !prev)}
            title="Toggle Bollinger Bands (20-period, ±2σ volatility envelope)"
          >
            <span className="overlay-dot bb" aria-hidden="true" />
            <span>BB (20, 2σ)</span>
          </button>
          <button
            type="button"
            className={`overlay-toggle-btn ma${showMovingAverages ? " active" : ""}`}
            aria-pressed={showMovingAverages}
            onClick={() => setShowMovingAverages(prev => !prev)}
            title="Toggle SMA(10) and EMA(12) Moving Average trend lines"
          >
            <span className="overlay-dot ma" aria-hidden="true" />
            <span>SMA / EMA</span>
          </button>
          <div className="chart-header-badges">
            <span className={`trend-pill ${isPositive ? "up" : "down"}`}>
              {isPositive ? "▲" : "▼"} {isPositive ? "+" : ""}{formatMoney(netPeriod, currency)} ({isPositive ? "+" : ""}{netPct.toFixed(2)}%)
            </span>
            <span className="chart-feed-tag">
              {marketAvailable ? "LIVE MARK-TO-MARKET" : "CACHED / BASELINE"}
            </span>
          </div>
        </div>
      </div>

      <div className="chart-stats-row">
        <div className="chart-stat">
          <span>{activeOption.label} HIGH</span>
          <strong>{formatMoney(values.length ? Math.max(...values) : INITIAL_CASH, currency)}</strong>
        </div>
        <div className="chart-stat">
          <span>{activeOption.label} LOW</span>
          <strong>{formatMoney(values.length ? Math.min(...values) : INITIAL_CASH, currency)}</strong>
        </div>
        <div className="chart-stat">
          <span>STARTING CAPITAL</span>
          <strong>{formatMoney(INITIAL_CASH, currency)}</strong>
        </div>
        <div className="chart-stat">
          <span>TRADES ({activeOption.label})</span>
          <strong>{totalTradesPeriod}</strong>
        </div>
        <div
          className={`chart-stat chart-stat-volatility vol-${volatility.tone}${volUpdating ? " vol-updating" : ""}`}
          title={`Sample standard deviation of daily returns over ${volatility.sampleDays} days: ${volatility.dailyStdDevPct.toFixed(2)}%/day (${volatility.annualizedPct.toFixed(1)}% annualized)`}
        >
          <span>VOLATILITY SCORE ({activeOption.label})</span>
          <div className="vol-score-row">
            <strong>{volatility.score}<small>/100</small></strong>
            <span className={`vol-tier-pill ${volatility.tone}`}>{volatility.label.toUpperCase()}</span>
          </div>
          <div className="vol-meter-track" aria-hidden="true">
            <div
              className={`vol-meter-fill ${volatility.tone}${volUpdating ? " vol-updating" : ""}`}
              style={{ width: `${Math.max(volatility.score, volatility.score > 0 ? 6 : 0)}%` }}
            />
          </div>
          <small className="vol-sub">
            σ {volatility.dailyStdDevPct.toFixed(2)}%/d · {volatility.annualizedPct.toFixed(1)}% ann.
          </small>
        </div>
        <div
          className={`chart-stat chart-stat-rsi ${latestRsiClass}`}
          title={`14-period Wilder RSI over the ${activeOption.fullLabel} window. >= 70 Overbought, <= 30 Oversold.`}
        >
          <span>RSI (14) MOMENTUM</span>
          <div className="vol-score-row">
            <strong>{Number.isFinite(rsiSummary.latestRsi) ? rsiSummary.latestRsi.toFixed(1) : "—"}</strong>
            <span className={`rsi-zone-pill ${latestRsiClass}`}>{rsiSummary.status.label.toUpperCase()}</span>
          </div>
          <small className="vol-sub">
            OB ≥70: {rsiSummary.overboughtDays}d · OS ≤30: {rsiSummary.oversoldDays}d
          </small>
        </div>
      </div>

      {inspectedPoint && (
        <div className={`chart-hover-strip${hoveredPoint || pinnedPoint ? " active" : ""}`} aria-live="polite">
          <div className="chart-hover-meta">
            <span className={`chart-hover-badge ${inspectedMode.toLowerCase()}`}>{inspectedMode}</span>
            <strong className="chart-hover-date">{formatExactDate(inspectedPoint)}</strong>
            <span className="chart-hover-iso">({inspectedPoint.date})</span>
          </div>
          <div className="chart-hover-metrics">
            <span className="chart-hover-kv">
              <span>Total Value</span>
              <strong>{formatMoney(inspectedPoint.value, currency)}</strong>
            </span>
            <span className="chart-hover-kv">
              <span>Daily P&amp;L</span>
              <strong className={inspectedDailyClass}>
                {formatSignedMoney(inspectedDaily.dailyPnl, currency)} ({formatSignedPct(inspectedDaily.dailyPnlPct)})
              </strong>
            </span>
            {showRsiOverlay && Number.isFinite(inspectedPoint.rsi) && (
              <span className="chart-hover-kv">
                <span>RSI (14)</span>
                <strong className={`rsi-inline-val ${inspectedRsiClass}`}>
                  {inspectedPoint.rsi.toFixed(1)} · {inspectedPoint.rsiLabel || classifyRsi(inspectedPoint.rsi).label}
                </strong>
              </span>
            )}
            {pinnedPoint ? (
              <button
                type="button"
                className="chart-unpin-btn"
                onClick={() => setPinnedDate(null)}
              >
                Unpin
              </button>
            ) : (
              <span className="chart-hover-hint">Hover or click any point</span>
            )}
          </div>
        </div>
      )}

      <div className="rsi-legend-bar" aria-label="Portfolio Value, Bollinger Bands, Moving Averages, and RSI overlay legend">
        <span className="legend-item">
          <i className={`legend-line-swatch ${isPositive ? "equity-up" : "equity-down"}`} aria-hidden="true" />
          Portfolio Value
        </span>
        <span className={`legend-item${showBollinger ? "" : " muted"}`}>
          <i className="legend-line-swatch bb-line" aria-hidden="true" />
          BB (20, 2σ)
        </span>
        <span className={`legend-item${showMovingAverages ? "" : " muted"}`}>
          <i className="legend-line-swatch sma-line" aria-hidden="true" />
          SMA(10)
        </span>
        <span className={`legend-item${showMovingAverages ? "" : " muted"}`}>
          <i className="legend-line-swatch ema-line" aria-hidden="true" />
          EMA(12)
        </span>
        <span className={`legend-item${showRsiOverlay ? "" : " muted"}`}>
          <i className="legend-line-swatch rsi-line" aria-hidden="true" />
          RSI (14) {showRsiOverlay ? "(Right Axis)" : "(Hidden)"}
        </span>
        {showRsiOverlay && (
          <>
            <span className="legend-item">
              <i className="legend-zone-swatch overbought" aria-hidden="true" />
              OB ≥70 ({rsiSummary.overboughtDays}d)
            </span>
            <span className="legend-item">
              <i className="legend-zone-swatch oversold" aria-hidden="true" />
              OS ≤30 ({rsiSummary.oversoldDays}d)
            </span>
          </>
        )}
      </div>

      <div className="recharts-canvas-wrap" aria-label={`${activeOption.fullLabel} simulated portfolio value line chart with RSI overlay`}>
        <ResponsiveContainer width="100%" height={296}>
          <LineChart
            data={series}
            syncId="lg-paper-desk"
            margin={{ top: 14, right: showRsiOverlay ? 14 : 18, left: 6, bottom: 6 }}
            onMouseMove={handleChartMouseMove}
            onMouseLeave={handleChartMouseLeave}
            onClick={handleChartClick}
          >
            <CartesianGrid stroke="rgba(230, 213, 184, 0.16)" strokeDasharray="3 4" vertical={false} />
            <XAxis
              dataKey="label"
              stroke="#B8A58A"
              tick={{ fill: "#B8A58A", fontSize: 11, fontFamily: "DM Mono, monospace" }}
              tickLine={false}
              axisLine={{ stroke: "rgba(212, 175, 55, 0.28)" }}
              minTickGap={xMinTickGap}
            />
            <YAxis
              yAxisId="equity"
              domain={yDomain}
              stroke="#B8A58A"
              tick={{ fill: "#B8A58A", fontSize: 11, fontFamily: "DM Mono, monospace" }}
              tickLine={false}
              axisLine={false}
              width={74}
              tickFormatter={val => formatMoney(val, currency, true)}
            />
            {showRsiOverlay && (
              <YAxis
                yAxisId="rsi"
                orientation="right"
                domain={[0, 100]}
                ticks={[0, 30, 50, 70, 100]}
                stroke="#E6D5B8"
                tick={{ fill: "#E6D5B8", fontSize: 10, fontFamily: "DM Mono, monospace" }}
                tickLine={false}
                axisLine={{ stroke: "rgba(230, 213, 184, 0.35)" }}
                width={38}
              />
            )}
            <Tooltip
              content={
                <CustomTooltip
                  currency={currency}
                  latestDate={latest ? latest.date : null}
                  showRsiOverlay={showRsiOverlay}
                  showBollinger={showBollinger}
                  showMovingAverages={showMovingAverages}
                />
              }
              cursor={{ stroke: "#F0CE6E", strokeWidth: 1.4, strokeDasharray: "4 4" }}
              isAnimationActive={false}
            />
            {showRsiOverlay && (
              <>
                <ReferenceArea
                  yAxisId="rsi"
                  y1={70}
                  y2={100}
                  fill="#B8A58A"
                  fillOpacity={0.11}
                  ifOverflow="extendDomain"
                />
                <ReferenceArea
                  yAxisId="rsi"
                  y1={0}
                  y2={30}
                  fill="#D4AF37"
                  fillOpacity={0.1}
                  ifOverflow="extendDomain"
                />
                <ReferenceLine
                  yAxisId="rsi"
                  y={70}
                  stroke="#B8A58A"
                  strokeDasharray="3 3"
                  strokeOpacity={0.75}
                  label={{
                    value: "OB 70",
                    position: "insideTopRight",
                    fill: "#E6D5B8",
                    fontSize: 10,
                    fontFamily: "DM Mono, monospace",
                  }}
                />
                <ReferenceLine
                  yAxisId="rsi"
                  y={50}
                  stroke="#E6D5B8"
                  strokeDasharray="2 5"
                  strokeOpacity={0.35}
                />
                <ReferenceLine
                  yAxisId="rsi"
                  y={30}
                  stroke="#D4AF37"
                  strokeDasharray="3 3"
                  strokeOpacity={0.75}
                  label={{
                    value: "OS 30",
                    position: "insideBottomRight",
                    fill: "#F0CE6E",
                    fontSize: 10,
                    fontFamily: "DM Mono, monospace",
                  }}
                />
              </>
            )}
            <ReferenceLine
              yAxisId="equity"
              y={INITIAL_CASH}
              stroke="#D4AF37"
              strokeDasharray="4 4"
              strokeOpacity={0.72}
            />
            {pinnedPoint && (
              <ReferenceLine
                yAxisId="equity"
                x={pinnedPoint.label}
                stroke="#F7E19C"
                strokeDasharray="2 3"
                strokeOpacity={0.85}
              />
            )}
            {showBollinger && (
              <>
                <Line
                  yAxisId="equity"
                  type="monotone"
                  dataKey="bbUpper"
                  name="BB Upper (+2σ)"
                  stroke="#FAF8F4"
                  strokeWidth={1.35}
                  strokeDasharray="4 4"
                  strokeOpacity={0.62}
                  dot={false}
                  isAnimationActive={false}
                />
                <Line
                  yAxisId="equity"
                  type="monotone"
                  dataKey="bbLower"
                  name="BB Lower (-2σ)"
                  stroke="#FAF8F4"
                  strokeWidth={1.35}
                  strokeDasharray="4 4"
                  strokeOpacity={0.62}
                  dot={false}
                  isAnimationActive={false}
                />
              </>
            )}
            {showMovingAverages && (
              <>
                <Line
                  yAxisId="equity"
                  type="monotone"
                  dataKey="sma10"
                  name="SMA (10)"
                  stroke="#F7E19C"
                  strokeWidth={1.6}
                  strokeOpacity={0.9}
                  dot={false}
                  isAnimationActive={false}
                />
                <Line
                  yAxisId="equity"
                  type="monotone"
                  dataKey="ema12"
                  name="EMA (12)"
                  stroke="#E6D5B8"
                  strokeWidth={1.5}
                  strokeDasharray="3 2"
                  strokeOpacity={0.88}
                  dot={false}
                  isAnimationActive={false}
                />
              </>
            )}
            <Line
              yAxisId="equity"
              type="monotone"
              dataKey="value"
              name="Portfolio Value"
              stroke={isPositive ? "#F0CE6E" : "#B8A58A"}
              strokeWidth={2.6}
              isAnimationActive={false}
              dot={dotProps => (
                <TradeDot
                  key={`dot-${dotProps.index}`}
                  {...dotProps}
                  total={series.length}
                  pinnedDate={pinnedDate}
                />
              )}
              activeDot={{ r: 6.5, fill: "#F7E19C", stroke: "#050505", strokeWidth: 2.2 }}
            />
            {showRsiOverlay && (
              <Line
                yAxisId="rsi"
                type="monotone"
                dataKey="rsi"
                name="RSI (14)"
                stroke="#E6D5B8"
                strokeWidth={2}
                strokeDasharray="5 3"
                isAnimationActive={false}
                dot={dotProps => (
                  <RsiSignalDot
                    key={`rsi-dot-${dotProps.index}`}
                    {...dotProps}
                    total={series.length}
                  />
                )}
                activeDot={{ r: 5, fill: "#E6D5B8", stroke: "#050505", strokeWidth: 2 }}
              />
            )}
          </LineChart>
        </ResponsiveContainer>
      </div>

      {/* Drawdown & Risk Ratios (Sharpe / Sortino / Calmar) Sub-Chart */}
      <div className="volume-chart-section drawdown-section">
        <div className="volume-chart-header">
          <div>
            <p className="eyebrow">DOWNSIDE RISK &amp; RISK-ADJUSTED RATIOS</p>
            <h4>Max Drawdown, Sharpe &amp; Sortino ({activeOption.fullLabel})</h4>
          </div>
          <div className="drawdown-kpi-pills">
            <span className="drawdown-kpi negative">Max DD: <strong>{drawdown.maxDrawdownPct.toFixed(2)}%</strong></span>
            <span className="drawdown-kpi">Curr DD: <strong>{drawdown.currentDrawdownPct.toFixed(2)}%</strong></span>
            <span className={`drawdown-kpi ${drawdown.sharpeRatio >= 0.75 ? "positive" : drawdown.sharpeRatio < 0 ? "negative" : ""}`}>
              Sharpe: <strong>{drawdown.sharpeRatio.toFixed(2)}</strong>
            </span>
            <span className={`drawdown-kpi ${drawdown.sortinoRatio >= 1.0 ? "positive" : drawdown.sortinoRatio < 0 ? "negative" : ""}`}>
              Sortino: <strong>{drawdown.sortinoRatio.toFixed(2)}</strong>
            </span>
            <span className="drawdown-grade-pill">{drawdown.riskGrade.toUpperCase()}</span>
          </div>
        </div>

        <div className="recharts-canvas-wrap recharts-volume-wrap" aria-label={`${activeOption.fullLabel} equity drawdown area chart`}>
          <ResponsiveContainer width="100%" height={138}>
            <AreaChart data={drawdown.points} syncId="lg-paper-desk" margin={{ top: 8, right: 18, left: 6, bottom: 4 }}>
              <defs>
                <linearGradient id="lgDrawdownFill" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor="#B8A58A" stopOpacity={0.14} />
                  <stop offset="95%" stopColor="#B8A58A" stopOpacity={0.46} />
                </linearGradient>
              </defs>
              <CartesianGrid stroke="rgba(230, 213, 184, 0.14)" strokeDasharray="3 4" vertical={false} />
              <XAxis
                dataKey="label"
                stroke="#B8A58A"
                tick={{ fill: "#B8A58A", fontSize: 10, fontFamily: "DM Mono, monospace" }}
                tickLine={false}
                axisLine={{ stroke: "rgba(212, 175, 55, 0.28)" }}
                minTickGap={xMinTickGap}
              />
              <YAxis
                domain={[ddMin, 0]}
                stroke="#B8A58A"
                tick={{ fill: "#E6D5B8", fontSize: 10, fontFamily: "DM Mono, monospace" }}
                tickLine={false}
                axisLine={false}
                width={74}
                tickFormatter={val => `${Number(val).toFixed(1)}%`}
              />
              <ReferenceLine y={0} stroke="rgba(212, 175, 55, 0.45)" strokeDasharray="3 3" />
              <Tooltip content={<DrawdownTooltip currency={currency} />} isAnimationActive={false} />
              <Area
                type="monotone"
                dataKey="drawdownPct"
                name="Drawdown %"
                stroke="#B8A58A"
                strokeWidth={2}
                fill="url(#lgDrawdownFill)"
                isAnimationActive={false}
              />
            </AreaChart>
          </ResponsiveContainer>
        </div>
      </div>

      <div className="volume-chart-section asset-volume-section">
        <div className="volume-chart-header">
          <div>
            <p className="eyebrow">TRADE ACTIVITY BY ASSET</p>
            <h4>Volume by Asset ({activeOption.fullLabel})</h4>
          </div>
          <div className="volume-chart-meta">
            <span className="volume-metric">
              Assets: <strong>{assetSeries.length}</strong> · Total: <strong>{formatMoney(assetTotalVolume, currency, assetTotalVolume >= 10_000)}</strong>
            </span>
            <span className="volume-legend">
              <span className="legend-item"><i className="legend-swatch buy" aria-hidden="true" /> Buy ({formatMoney(assetBuyTotal, currency, assetBuyTotal >= 10_000)})</span>
              <span className="legend-item"><i className="legend-swatch sell" aria-hidden="true" /> Sell ({formatMoney(assetSellTotal, currency, assetSellTotal >= 10_000)})</span>
            </span>
          </div>
        </div>

        <div className="recharts-canvas-wrap recharts-volume-wrap" aria-label={`${activeOption.fullLabel} trading volume by asset bar chart`}>
          <ResponsiveContainer width="100%" height={165}>
            <BarChart data={assetSeries} margin={{ top: 10, right: 18, left: 6, bottom: 4 }}>
              <CartesianGrid stroke="rgba(230, 213, 184, 0.14)" strokeDasharray="3 4" vertical={false} />
              <XAxis
                dataKey="symbol"
                stroke="#B8A58A"
                tick={{ fill: "#FAF8F4", fontSize: 11, fontFamily: "DM Mono, monospace" }}
                tickLine={false}
                axisLine={{ stroke: "rgba(212, 175, 55, 0.28)" }}
              />
              <YAxis
                domain={assetVolumeDomain}
                stroke="#B8A58A"
                tick={{ fill: "#B8A58A", fontSize: 11, fontFamily: "DM Mono, monospace" }}
                tickLine={false}
                axisLine={false}
                width={74}
                tickFormatter={val => formatMoney(val, currency, true)}
              />
              <Tooltip
                content={<AssetVolumeTooltip currency={currency} totalAssetVolume={assetTotalVolume} />}
                cursor={{ fill: "rgba(212, 175, 55, 0.1)" }}
                isAnimationActive={false}
              />
              <Bar
                dataKey="buyVolume"
                stackId="assetVol"
                name="Buy Volume"
                fill="#D4AF37"
                radius={[3, 3, 0, 0]}
                maxBarSize={38}
                isAnimationActive={false}
              />
              <Bar
                dataKey="sellVolume"
                stackId="assetVol"
                name="Sell Volume"
                fill="#B8A58A"
                radius={[3, 3, 0, 0]}
                maxBarSize={38}
                isAnimationActive={false}
              />
            </BarChart>
          </ResponsiveContainer>
          {assetSeries.length === 0 && (
            <div className="volume-empty-overlay">
              No asset volume in the last {activeOption.fullLabel.toLowerCase()} yet — execute paper buys or sells to compare volume by coin.
            </div>
          )}
        </div>
      </div>

      <div className="volume-chart-section">
        <div className="volume-chart-header">
          <div>
            <p className="eyebrow">SIMULATED TRADING ACTIVITY</p>
            <h4>Daily Trading Volume ({activeOption.fullLabel})</h4>
          </div>
          <div className="volume-chart-meta">
            <span className="volume-metric">
              Total: <strong>{formatMoney(totalVolumePeriod, currency, totalVolumePeriod >= 10_000)}</strong>
            </span>
            <span className="volume-legend">
              <span className="legend-item"><i className="legend-swatch buy" aria-hidden="true" /> Buy ({formatMoney(totalBuyVolume, currency, totalBuyVolume >= 10_000)})</span>
              <span className="legend-item"><i className="legend-swatch sell" aria-hidden="true" /> Sell ({formatMoney(totalSellVolume, currency, totalSellVolume >= 10_000)})</span>
            </span>
          </div>
        </div>

        <div className="recharts-canvas-wrap recharts-volume-wrap" aria-label={`${activeOption.fullLabel} simulated trading volume bar chart`}>
          <ResponsiveContainer width="100%" height={155}>
            <BarChart data={series} syncId="lg-paper-desk" margin={{ top: 10, right: 18, left: 6, bottom: 4 }}>
              <CartesianGrid stroke="rgba(230, 213, 184, 0.14)" strokeDasharray="3 4" vertical={false} />
              <XAxis
                dataKey="label"
                stroke="#B8A58A"
                tick={{ fill: "#B8A58A", fontSize: 11, fontFamily: "DM Mono, monospace" }}
                tickLine={false}
                axisLine={{ stroke: "rgba(212, 175, 55, 0.28)" }}
                minTickGap={xMinTickGap}
              />
              <YAxis
                domain={volumeDomain}
                stroke="#B8A58A"
                tick={{ fill: "#B8A58A", fontSize: 11, fontFamily: "DM Mono, monospace" }}
                tickLine={false}
                axisLine={false}
                width={74}
                tickFormatter={val => formatMoney(val, currency, true)}
              />
              <Tooltip
                content={<VolumeTooltip currency={currency} />}
                cursor={{ fill: "rgba(212, 175, 55, 0.1)" }}
              />
              <Bar
                dataKey="buyVolume"
                stackId="volume"
                name="Buy Volume"
                fill="#D4AF37"
                radius={[3, 3, 0, 0]}
                maxBarSize={24}
                isAnimationActive={false}
              />
              <Bar
                dataKey="sellVolume"
                stackId="volume"
                name="Sell Volume"
                fill="#B8A58A"
                radius={[3, 3, 0, 0]}
                maxBarSize={24}
                isAnimationActive={false}
              />
            </BarChart>
          </ResponsiveContainer>
          {totalVolumePeriod === 0 && (
            <div className="volume-empty-overlay">
              No simulated trades in the last {activeOption.fullLabel.toLowerCase()} yet — place a paper order or rebalance to plot daily volume.
            </div>
          )}
        </div>
      </div>

      <p className="footnote">
        Gold dashed line marks your {formatMoney(INITIAL_CASH, currency)} starting paper capital. Hover either chart to inspect synchronized equity and daily buy/sell trading volume.
      </p>
    </div>
  );
}

export function mountPortfolioChart(container) {
  if (!container) return { update() {}, unmount() {} };
  const root = createRoot(container);
  return {
    update(props) {
      root.render(<PortfolioProgressionChart {...props} />);
    },
    unmount() {
      root.unmount();
    },
  };
}
