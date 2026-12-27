import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const ui=readFileSync(new URL('./payout-ui.mjs',import.meta.url),'utf8');
const html=readFileSync(new URL('../hashrate-lab.html',import.meta.url),'utf8');
test('public demo is explicitly labelled and contains no private payout address',()=>{
 assert.match(ui,/SIMULATED PREVIEW • NOT CONNECTED/);
 assert.match(ui,/Example fleet: 3 × Z15 Pro/);
 assert.match(ui,/Illustrative white line \(not historical data\)/);
 assert.match(ui,/const DEMO_HASHRATE = Object\.freeze\(\{current:2530000, average:2520000\}\)/);
 assert.doesNotMatch(ui,/\bt[13][1-9A-HJ-NP-Za-km-z]{33}\b/);
 assert.doesNotMatch(ui,/\bu1[0-9a-z]{70,}\b/);
 assert.match(ui,/demo=!ledger/);
 assert.match(ui,/const points=demo\?DEMO_POINTS:samples\.filter/);
});
test('demo is isolated from payout ledger and alert logic, real telemetry unchanged',()=>{
 const ledger=ui.slice(ui.indexOf(' function renderLedger(){'));
 assert.doesNotMatch(ledger,/DEMO_HASHRATE|DEMO_POINTS/);
 assert.match(ledger,/ledger=data;stale=false/);
 assert.match(ledger,/samples=\[\.\.\.samples\.filter/);
 assert.match(ledger,/ledger=null;busy=false;samples=\[\];stale=false/);
 assert.match(ledger,/recordAlerts\(data,seen\)/);
 assert.match(html,/\/hashlab-payouts\/payout-ui\.css\?v=demo-20261227/);
 assert.match(html,/\/hashlab-payouts\/mount-public\.mjs\?v=demo-20261227/);
});
