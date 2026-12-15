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
  for (const file of ['index.html', 'how-it-works.html']) {
    const html = await read(file);
    assert.match(html, /walkthrough-player\.js\?v=/);
    assert.match(html, /affiliates\.js\?v=/);
    assert.doesNotMatch(html, /connect-exchanges|8 Compatible Exchanges|Spot Trade ON/i);
  }
  for (const file of ['index.html', 'share.html']) {
    assert.doesNotMatch(await read(file), /releases\/download\/v2\.5\.20/);
  }
  assert.doesNotMatch(await read('partners.html'), /8 Venues|GOOGLE PLAY COMPLIANT/);
});
