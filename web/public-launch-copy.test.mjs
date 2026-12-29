import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';

const read = (file) => readFile(new URL(file, import.meta.url), 'utf8');

test('public walkthroughs do not present old exchange setup or trade-enabled scopes', async () => {
  const savedDocument = globalThis.document;
  globalThis.document = { readyState: 'loading', addEventListener() {} };
  try {
    const { WALKTHROUGH_VIDEOS } = await import('./walkthrough-player.js');
    assert.ok(!WALKTHROUGH_VIDEOS.some(({ id }) => id === 'connect-exchanges'));
    const publicTrading = WALKTHROUGH_VIDEOS.filter(({ id }) =>
      ['beginner-5-step', 'paper-start', 'autopilot-guards'].includes(id));
    assert.equal(publicTrading.length, 3);
    assert.ok(publicTrading.every(({ videoUrl }) => !videoUrl));
    assert.doesNotMatch(JSON.stringify(publicTrading), /Trade-Only API|Create\/Cancel Spot Orders|first live test|Kraken Native Stop/i);
    assert.match(await read('walkthrough-player.js'), /\["beginner-5-step", "paper-start", "autopilot-guards"\]\.includes\(remote\.id\)/);
  } finally {
    if (savedDocument === undefined) delete globalThis.document;
    else globalThis.document = savedDocument;
  }
});

test('public landing and partner pages serve cache-versioned guides without stale APK links', async () => {
  for (const file of ['index.html', 'videos.html', 'features.html', 'how-it-works.html']) {
    const html = await read(file);
    assert.match(html, /walkthrough-player\.js\?v=/);
    assert.match(html, /affiliates\.js\?v=/);
    assert.doesNotMatch(html, /connect-exchanges|8 Compatible Exchanges|Spot Trade ON/i);
  }
  for (const file of ['index.html', 'download.html', 'share.html']) {
    assert.doesNotMatch(await read(file), /releases\/download\/v2\.5\.20/);
  }
  assert.doesNotMatch(await read('partners.html'), /8 Venues|GOOGLE PLAY COMPLIANT/);
});

test('public exchange copy and code exclude retired venues while leaving mining and AI available', async () => {
  const retired = /kucoin|bitstamp|binance|gemini activetrader|exchange\.gemini\.com|dydx|(?:8|eight)[ -]exchange/i;
  for (const file of [
    'index.html', 'download.html', 'features.html', 'videos.html', 'trading-desk.html',
    'memberships.html', 'concierge.html', 'miner-store.html', 'faq.html',
    'tools.html', 'how-it-works.html', 'partners.html', 'delete-account.html',
    'privacy.html', 'site-menu.js', 'app.js', 'tools.js', 'affiliates.js', 'trading.mjs', 'server.mjs', 'live-exchange.mjs',
  ]) {
    assert.doesNotMatch(await read(file), retired, file);
  }
  const tools = await read('tools.js');
  const fees = tools.slice(tools.indexOf('const EXCHANGE_FEE_TIERS = ['),
    tools.indexOf('let liveCoinPrices'));
  assert.deepEqual([...fees.matchAll(/id: "([a-z]+)"/g)].map(match => match[1]).sort(),
    ['kraken', 'ndax']);
  for (const file of ['download.html','videos.html','tools.html','how-it-works.html','partners.html','delete-account.html','walkthrough-player.js']) {
    assert.doesNotMatch(await read(file), /coinbase|kucoin/i, file);
  }
  assert.doesNotMatch(await read('affiliates.js'), /id: "coinbase"/i);
  assert.match(await read('partners.js'), /new Set\(\["kraken", "ndax"\]\)/);
  const home = await read('index.html');
  const features = await read('features.html');
  assert.match(home, /NiceHash/);
  assert.match(home, /site-menu\.js/);
  assert.match(await read("site-menu.js"), /Gemini briefings/);
  assert.match(features, /NiceHash/);
  assert.match(features, /Gemini briefings/);
  assert.match(await read('app.js'), /return false; \/\/ The public desk is simulation only\./);
});
