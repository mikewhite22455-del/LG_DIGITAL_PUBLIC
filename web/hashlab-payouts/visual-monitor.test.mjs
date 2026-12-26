import assert from 'node:assert/strict';
import test from 'node:test';
import {projectHashrate, projectPayout} from './payout-core.mjs';
test('actual pool account statistics and worker rates use strict types',()=>{
 const data={currentHashrate:2016760,hashrate:1660630,workersOnline:1,workersOffline:0,workers:{rig1:{hr:2016760,hr2:1660630,offline:false}}};
 assert.deepEqual(projectHashrate(data),{current:2016760,average:1660630,online:1,offline:0,workers:[{name:'rig1',current:2016760,average:1660630,online:true}]});
});
test('missing, malformed, and negative values are unavailable, zero is valid',()=>{
 const r=projectHashrate({currentHashrate:'4',hashrate:-1,workersOnline:0,workersOffline:NaN,workers:{unknown:{hr:null,hr2:0}}});
 assert.equal(r.current,null);assert.equal(r.average,null);assert.equal(r.online,0);assert.equal(r.offline,null);assert.deepEqual(r.workers,[{name:'unknown',current:null,average:0,online:null}]);
});
test('telemetry rides on one existing read only payout result, no synthetic rates',()=>{
 const r=projectPayout({stats:{balance:5,immature:2,paid:0},paymentsTotal:0,currentHashrate:0,workersOnline:0,workersOffline:0});
 assert.equal(r.telemetry.current,0);assert.equal(r.telemetry.average,null);assert.equal(r.accumulated,7);assert.equal(r.paid,0);
});
