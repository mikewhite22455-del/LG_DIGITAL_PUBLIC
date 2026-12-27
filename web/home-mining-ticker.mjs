import { NICEHASH_PUBLIC } from './nicehash-public.mjs';
import { createSnapshotClient, MAX_SNAPSHOT_AGE_MS } from './mining-snapshot-client.mjs';

const MARKET_NAMES = ['SHA256', 'SCRYPT', 'EQUIHASH'];
const RECENT_MS = 10 * 60_000;
const POLL_MS = 5 * 60_000;
const safeCount = value => typeof value === 'number' && Number.isSafeInteger(value) && value >= 0 ? value : null;
const validTimestamp = (stamp, now) => Number.isFinite(stamp) && stamp <= now && now - stamp <= MAX_SNAPSHOT_AGE_MS;
function unique(items, key, value) {
  const found = items.filter(item => item && item[key] === value);
  return found.length === 1 ? found[0] : null;
}
export function normalizeMiningTicker(meta, current) {
  if (!Array.isArray(meta?.miningAlgorithms) || !Array.isArray(current?.algos)) return [];
  return MARKET_NAMES.map(name => {
    const market = unique(meta.miningAlgorithms, 'algorithm', name);
    const order = safeCount(market?.order);
    const row = market?.enabled === true && order !== null &&
      unique(meta.miningAlgorithms, 'order', order) ? unique(current.algos, 'a', order) : null;
    return { name, rigs: safeCount(row?.r), orders: safeCount(row?.o) };
  }).filter(row => row.rigs !== null || row.orders !== null);
}
export function tickerFreshness(sample, now = Date.now()) {
  if (!sample?.rows?.length || !validTimestamp(sample.at, now)) return 'Unavailable';
  return now - sample.at > RECENT_MS ? 'Delayed snapshot' : 'Recent snapshot';
}
export async function loadMiniMiningTicker({ client = createSnapshotClient(), now = Date.now } = {}) {
  try {
    const [a,b] = await Promise.all([
      client.lookup(NICEHASH_PUBLIC.miningAlgorithms),
      client.lookup(NICEHASH_PUBLIC.statsCurrent),
    ]);
    if (!validTimestamp(a?.observedAt, now()) || !validTimestamp(b?.observedAt, now()) ||
        Math.abs(a.observedAt - b.observedAt) > RECENT_MS) return null;
    const rows = normalizeMiningTicker(a.value, b.value);
    return rows.length ? { at: Math.min(a.observedAt, b.observedAt), rows } : null;
  } catch { return null; }
}
// Use the same documented, fixed NiceHash public endpoints already used by HashLab.
// Both responses must be current browser-readable JSON, or use the independently timestamped snapshot.
export async function loadDirectMiniMiningTicker({ fetchImpl = (...args) => fetch(...args), now = Date.now } = {}) {
  const start = now();
  try {
    const results = await Promise.all([NICEHASH_PUBLIC.miningAlgorithms, NICEHASH_PUBLIC.statsCurrent].map(async url => {
      const response = await fetchImpl(url, {method:'GET',credentials:'omit',cache:'no-store',redirect:'error',referrerPolicy:'no-referrer',signal:AbortSignal.timeout(6500)});
      if (!response.ok || !response.headers.get('content-type')?.includes('application/json')) throw Error('provider unavailable');
      return response.json();
    }));
    const at = now();
    if (at < start || at - start > 15000) return null;
    const rows = normalizeMiningTicker(results[0],results[1]);
    return rows.length ? {at,rows,source:'provider'} : null;
  } catch { return null; }
}
function render(root, sample, now = Date.now()) {
  const freshness = tickerFreshness(sample, now);
  root.querySelector('[data-mini-status]').textContent = freshness === 'Unavailable'
    ? 'Public snapshot unavailable' : (sample.source === 'provider' && freshness === 'Recent snapshot' ? 'NiceHash public response' : freshness) + ' · ' + new Date(sample.at).toLocaleTimeString([], {hour:'2-digit',minute:'2-digit'});
  root.dataset.freshness = freshness === 'Unavailable' ? 'unavailable' : freshness.startsWith('Delayed') ? 'delayed' : 'recent';
  for (const box of root.querySelectorAll('[data-mini-algo]')) {
    const value = freshness === 'Unavailable' ? null : sample.rows.find(r => r.name === box.dataset.miniAlgo);
    for (const key of ['rigs','orders']) box.querySelector('[data-mini-' + key + ']').textContent =
      value?.[key] != null ? value[key].toLocaleString() : '—';
  }
}
export function mountMiniMiningTicker(root) {
  const client = createSnapshotClient();
  let sample, busy = false, nextDirect = 0;
  const tick = () => render(root, sample);
  const refresh = async () => {
    if (busy || document.hidden) return;
    busy = true;
    const button = root.querySelector('[data-mini-refresh]');
    button.disabled = true;
    try {
      let next = null;
      if (Date.now() >= nextDirect) {
        nextDirect = Date.now() + 120_000;
        next = await loadDirectMiniMiningTicker();
      }
      if (!next) next = await loadMiniMiningTicker({client});
      if (next && (!sample || next.at >= sample.at)) sample = next;
      tick();
    } finally { busy = false; button.disabled = false; }
  };
  root.querySelector('[data-mini-refresh]').addEventListener('click', refresh);
  setInterval(refresh, POLL_MS);
  setInterval(tick, 15_000);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) { tick(); refresh(); } });
  refresh();
}
if (typeof document !== 'undefined') {
  const mini = document.querySelector('[data-home-mining-ticker]');
  if (mini) mountMiniMiningTicker(mini);
}
