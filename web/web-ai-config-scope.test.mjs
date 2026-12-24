import fs from 'node:fs'; import vm from 'node:vm'; import assert from 'node:assert/strict'; import test from 'node:test';
function harness(file, opts={}){
 const raw=fs.readFileSync(new URL('./app.js',import.meta.url),'utf8'),start=raw.indexOf('let webConfigLoaded = false;'),end=raw.indexOf('/* ---------- Event Binding ---------- */',start),body=raw.slice(start,end);
 const nodes={'web-ai-input':{value:'test'},'web-ai-status':{dataset:{},textContent:''},'web-ai-send-btn':{disabled:false},'web-ai-badge':{textContent:'',classList:{toggle(){},add(){},remove(){}}}};
 let reqs=0,checks=0,sends=0,release,msgs=[],cfg={}; 
 const gate=new Promise(r=>release=r);const context={window:cfg,location:{hostname:'lg-digital.ca'},fetch:async()=>{reqs++;await gate;return {ok:!opts.failConfig,json:async()=>({projectId:'synthetic'})}},isAppCheckConfigured:()=>!!cfg.__LG_FIREBASE_APPCHECK__,ensureAppCheckInitialized:async()=>{checks++;if(opts.failCheck)throw Error('token unavailable')},getWebAiStatus:()=>({configured:!!cfg.__LG_FIREBASE_APPCHECK__,appCheck:{hasToken:false}}),$:id=>nodes[id],appendWebAiMessage:(role,text)=>msgs.push([role,text]),buildWebAiDeskContext:()=>'',sendWebAiChat:async()=>{sends++;if(!cfg.__LG_FIREBASE_APPCHECK__||opts.failCheck)throw Error('App Check unavailable');return {text:'synthetic response',model:'mock'}},showToast:()=>{}};
 vm.createContext(context);vm.runInContext(body,context);
 const call=()=>vm.runInContext('handleWebAiChatSubmit()',context);
 const boot=()=>vm.runInContext('void ensureWebConfigReady()',context);
 return {call,boot,release,nodes,msgs,stats:()=>({reqs,checks,sends})};
}
test('web AI awaits shared Firebase configuration and keeps App Check failure behavior',async()=>{
 let h=harness('app.js');h.boot();const p=h.call();await Promise.resolve();assert.equal(h.stats().sends,0);assert.equal(h.stats().reqs,1);h.release();await p;assert.equal(h.stats().reqs,1);assert.equal(h.stats().checks,1);assert.equal(h.stats().sends,1);assert.equal(h.msgs.at(-1)[0],'assistant');assert.equal(h.nodes['web-ai-send-btn'].disabled,false);console.log('PASS submit waits for one shared boot promise');
 h=harness('app.js');const q=h.call();await Promise.resolve();assert.equal(h.stats().reqs,1);h.boot();h.release();await q;assert.equal(h.stats().reqs,1);assert.equal(h.stats().sends,1);console.log('PASS early submit initializes once');
 h.nodes['web-ai-input'].value='second';await h.call();assert.equal(h.stats().reqs,1);assert.equal(h.stats().sends,2);console.log('PASS subsequent prompt reuses configuration');
 for(const opts of [{failConfig:true},{failCheck:true}]){h=harness('app.js',opts);h.boot();const z=h.call();h.release();await z;assert.equal(h.msgs.at(-1)[0],'error');assert.equal(h.nodes['web-ai-send-btn'].disabled,false);assert.match(h.nodes['web-ai-status'].textContent,/App Check unavailable/);console.log('PASS unavailable config/token retains error and unlocks button')}
});
