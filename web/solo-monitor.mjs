;(()=>{
"use strict";
/* Shared read-only HashLab ledger core. No DOM, storage, credentials, rig IPs or owner account. */
const HOSTS=Object.freeze({pplns:"zec.2miners.com",solo:"solo-zec.2miners.com"});
const ALPH="123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
const ATOMIC=100000000, MAX=21000000*ATOMIC;
function atomic(v){return Number.isSafeInteger(v)&&v>=0&&v<=MAX?v:null}
async function validZecAddress(s){
 if(typeof s!=="string"||!/^t[13][1-9A-HJ-NP-Za-km-z]{33}$/.test(s))return false;
 let x=0n;for(const c of s)x=x*58n+BigInt(ALPH.indexOf(c));const a=[];while(x){a.unshift(Number(x&255n));x>>=8n}
 if(a.length!==26||a[0]!==0x1c||![0xb8,0xbd].includes(a[1]))return false;
 const data=Uint8Array.from(a.slice(0,22));const h1=await crypto.subtle.digest("SHA-256",data),h2=new Uint8Array(await crypto.subtle.digest("SHA-256",h1));
 return a.slice(22).every((v,i)=>v===h2[i]);
}
const payoutProviders=Object.freeze([{id:"2miners-zec",label:"2Miners ZEC",modes:["pplns","solo"],asset:"ZEC",status:"supported"},{id:"nicehash",label:"NiceHash",status:"requires_readonly_connection"},{id:"viabtc",label:"ViaBTC",status:"planned"},{id:"lg-pool",label:"LG Pool",status:"planned"}]);
function integer(v){return Number.isSafeInteger(v)&&v>=0?v:null}
function projectPayout(data,asOf=Math.floor(Date.now()/1000)){
 if(!data?.stats||typeof data.stats!=="object")throw Error("Pool account not found or ledger unavailable");
 const s=data.stats,total=integer(data.paymentsTotal),unpaid=atomic(s.balance),unconfirmed=atomic(s.immature);
 let paid=atomic(s.paid);if(!Object.hasOwn(s,"paid")&&total===0&&(data.payments==null||Array.isArray(data.payments)&&!data.payments.length))paid=0;
 if([unpaid,unconfirmed,paid].includes(null))throw Error("Pool balance schema incomplete");
 let input=Array.isArray(data.payments)?data.payments:(total===0?[]:null),valid=input!==null; const seen=new Set(),events=[];
 for(const p of (input||[])){
  if(!p||atomic(p.amount)===null||!Number.isSafeInteger(p.timestamp)||p.timestamp<=0||p.timestamp>asOf+120||typeof p.tx!=="string"||!p.tx||p.tx.length>256){valid=false;continue}
  const id=JSON.stringify([p.tx,p.timestamp,p.amount]);if(seen.has(id))continue;seen.add(id);events.push({amount:p.amount,timestamp:p.timestamp,identity:id});
 }
 events.sort((a,b)=>b.timestamp-a.timestamp);
 const complete=valid&&total!==null&&events.length===total;
 const covers=start=>valid&&(complete||(events.length>0&&events.at(-1).timestamp<=start));
 const sum=(start,end)=>events.filter(x=>x.timestamp>=start&&x.timestamp<end).reduce((a,x)=>a+x.amount,0);
 const paid24h=covers(asOf-86400)?sum(asOf-86400,asOf+1):null,previous24h=covers(asOf-172800)?sum(asOf-172800,asOf-86400):null;
 const delta=paid24h!==null&&previous24h!==null?paid24h-previous24h:null;
 const day=Math.floor(asOf/86400)*86400;
 const days=Array.from({length:7},(_,i)=>{const start=day+(i-6)*86400;return {date:new Date(start*1000).toISOString().slice(0,10),amount:covers(start)?sum(start,Math.min(start+86400,asOf+1)):null}});
 return {asset:"ZEC",asOf,unpaid,unconfirmed,paid,accumulated:unpaid+unconfirmed+paid,earned24h:atomic(data["24hreward"]),paid24h,previous24h,delta,changePercent:delta!==null&&previous24h>0?100*delta/previous24h:null,days,events:events.slice(0,100),historyComplete:complete,threshold:atomic(data.config?.minPayout)};
}
function recordAlerts(ledger,previous){
 const ids=new Set(ledger.events.map(e=>e.identity));
 if(!previous)return {ids,newPayments:[]};
 return {ids:new Set([...previous,...ids]),newPayments:ledger.events.filter(e=>!previous.has(e.identity)&&e.timestamp>=ledger.asOf-86400).map(({amount,timestamp})=>({amount,timestamp}))};
}

const algorithms=[
 ["SCRYPT","Scrypt"],["SHA256","SHA-256"],["X11","X11"],["NEOSCRYPT","NeoScrypt"],["DAGGERHASHIMOTO","DaggerHashimoto / Ethash"],["EQUIHASH","Equihash (200,9)"],["SHA256ASICBOOST","SHA-256 AsicBoost"],["ZHASH","ZHash"],["RANDOMXMONERO","RandomX / Monero"],["EAGLESONG","Eaglesong"],["KAWPOW","KawPoW"],["BEAMV3","BeamV3"],["OCTOPUS","Octopus"],["AUTOLYKOS","Autolykos / Autolykos2"],["ETCHASH","Etchash"],["KHEAVYHASH","kHeavyHash"],["NEXAPOW","NexaPow"],["ALEPHIUM","Alephium"],["SHA256ASICBOOST_USDT","SHA-256 AsicBoost (NiceHash USDT)"],["ZELHASH","ZelHash"],["PEARLHASH","PearlHash"],["BLAKE3","Blake3"],["CUCKOO","Cuckoo family"],["CUSTOM","Other / custom algorithm"]
];
const coins=["ZEC","BTC","BCH","LTC","DOGE","XMR","KAS","ETC","ETHW","RVN","ERG","FLUX","CKB","DASH","NEXA","BTG","ZEPH","NEOX","XNA","GRIN","MWC","CTXC","AE","BEAM","QUAI","PRL","CUSTOM"];
const providers=[["2miners","2Miners SOLO","https://2miners.com/"],["ckpool","CKPool Solo","https://solo.ckpool.org/"],["publicpool","Public Pool","https://public-pool.io/"],["miningdutch","Mining-Dutch","https://www.mining-dutch.nl/"],["kryptex","Kryptex Pool","https://pool.kryptex.com/en"],["lgpool","LG Pool (planned)",null],["custom","Other / custom solo pool",null]];
const networks=Object.freeze({"ETHW":["ethw","DAGGERHASHIMOTO"],"ETC":["etc","ETCHASH"],"KAS":["kas","KHEAVYHASH"],"ERG":["erg","AUTOLYKOS"],"NEXA":["nexa","NEXAPOW"],"ZEC":["zec","EQUIHASH"],"RVN":["rvn","KAWPOW"],"ZEPH":["zeph","RANDOMXMONERO"],"XNA":["xna","KAWPOW"],"MWC":["mwc","CUCKOO"],"GRIN":["grin","CUCKOO"],"AE":["ae","CUCKOO"],"CKB":["ckb","EAGLESONG"],"BCH":["bch","SHA256"],"BEAM":["beam","BEAMV3"],"PRL":["prl","PEARLHASH"]});
const root=document.querySelector('[data-hc-universal]');
if(!root)return;
const $=s=>root.querySelector(s),put=(s,v)=>{$(s).textContent=v};
const fields=$('[data-setup-fields]');
const select=(label,options)=>{const l=document.createElement('label');l.textContent=label;const s=document.createElement('select');const blank=document.createElement('option');blank.value="";blank.textContent="Choose "+label.toLowerCase();s.append(blank);for(const [v,n] of options){const o=document.createElement('option');o.value=v;o.textContent=n;s.append(o)}l.append(s);fields.append(l);return s};
const source=select("Mining source",[["owned","My own rigs"],["rented","Rented hashpower (external)"],["other","Other / custom"]]);
const hardware=select("Hardware",[["ASIC","ASIC"],["GPU","GPU"],["CPU","CPU"],["FPGA","FPGA"],["CUSTOM","Other / custom"]]),algo=select("Algorithm",algorithms),coin=select("Coin",coins.map(x=>[x,x==="CUSTOM"?"Other / custom":x])),pool=select("Solo pool",providers.map(x=>[x[0],x[1]]));
let generation=0,netAbort=null,accAbort=null,connection=null,netBusy=false,accBusy=false,seen=null,lastBlocks=null,celebratedBlocks=0;
const number=x=>(typeof x==="number"||typeof x==="string"&&x.trim()!=="")&&Number.isFinite(Number(x))&&Number(x)>=0?Number(x):null;
const fmt=x=>number(x)===null?"—":number(x).toLocaleString("en-CA",{maximumFractionDigits:2});
const zec=v=>Number.isSafeInteger(v)&&v>=0?(v/ATOMIC).toFixed(8)+" ZEC":"—";
const rate=(x,c)=>{const n=number(x);if(n===null)return "—";const u=c==="ZEC"||c==="BEAM"?"Sol/s":(["GRIN","MWC","AE"].includes(c)?"reported rate":"H/s");return u==="reported rate"?fmt(n):n>=1e12?(n/1e12).toFixed(2)+" T"+u:n>=1e9?(n/1e9).toFixed(2)+" G"+u:n>=1e6?(n/1e6).toFixed(2)+" M"+u:n>=1e3?(n/1e3).toFixed(2)+" k"+u:n.toFixed(2)+" "+u};
function chosen(){const ready=Boolean(source.value&&(source.value==="rented"||hardware.value));const net=networks[coin.value];const compatible=net&&(algo.value===net[1]||(coin.value==="BCH"&&algo.value==="SHA256ASICBOOST"));return {provider:providers.find(x=>x[0]===pool.value),coin:coin.value,net:pool.value==="2miners"&&compatible&&ready?net:null,account:pool.value==="2miners"&&["ZEC","ETC","ETHW"].includes(coin.value)&&compatible&&ready}}
async function read(host,path,signal){const r=await fetch("https://"+host+path,{method:"GET",credentials:"omit",cache:"no-store",redirect:"error",referrerPolicy:"no-referrer",headers:{Accept:"application/json"},signal:AbortSignal.any([signal,AbortSignal.timeout(10000)])});if(!r.ok)throw Error("Pool API unavailable");const t=await r.text();if(t.length>2000000)throw Error("Oversized response");return JSON.parse(t)}
function clearData(){for(const s of ["[data-pool-rate]","[data-network-diff]","[data-rig-rate]","[data-workers]","[data-blocks]","[data-earned]"])put(s,"—")}
function clearAccount(){celebratedBlocks=0;$("[data-block-alert]").hidden=true;document.documentElement.classList.remove("hc-pool-block-hit");for(const s of ["[data-rig-rate]","[data-workers]","[data-blocks]","[data-earned]"])put(s,"—");connection=null;seen=null;lastBlocks=null;accAbort?.abort();accBusy=false;put("[data-account-state]","No account connected.")}
function update(){generation++;netAbort?.abort();netBusy=false;clearAccount();clearData();$("[data-address]").value="";const s=chosen(),complete=Boolean(source.value&&(source.value==="rented"||hardware.value)&&algo.value&&coin.value&&pool.value);const display=complete?s.provider?.[1]+" · "+s.coin+" · "+(source.value==="rented"?"External hashpower":"Own/custom rigs"):"No pool selected";put("[data-selected]",display);put("[data-network-state]",s.net?"Connecting to public network…":complete?(pool.value==="lgpool"?"LG Pool · Coming soon. Stratum server not active.":"Setup only · live network adapter not verified for this combination."):"Choose mining source, hardware (if owned), algorithm, coin and pool.");$("[data-address]").disabled=!s.account;$("[data-connect]").disabled=!s.account;$("[data-address]").placeholder=s.account?(s.coin==="ZEC"?"Public transparent ZEC address (t1… or t3…)":"Public EVM payout address (0x…)"):"Select a supported account adapter";put("[data-account-state]",s.account?(s.coin==="ZEC"?"Read-only ZEC account and payout ledger available.":"Read-only rig stats available; payout ledger not yet integrated."):complete?"Account adapter pending for this selection.":"Choose a setup to check availability.");const help=$("[data-provider-link]");if(help){help.hidden=!s.provider?.[2];if(s.provider?.[2]){help.href=s.net?"https://solo-"+s.net[0]+".2miners.com/help":s.provider[2];}else help.removeAttribute("href")}if(s.net)pollNetwork();}
async function pollNetwork(){const s=chosen();if(!s.net||netBusy||document.hidden)return;const id=generation;netBusy=true;netAbort=new AbortController();try{const result=await read("solo-"+s.net[0]+".2miners.com","/api/stats",netAbort.signal);if(id!==generation)return;if(!result?.stats||!Array.isArray(result.nodes)||!result.nodes.length||number(result.hashrate)===null)throw Error("Invalid stats");put("[data-pool-rate]",rate(result.hashrate,s.coin));put("[data-network-diff]",fmt(result.nodes[0].difficulty));put("[data-network-state]","LIVE · "+s.provider[1]+" "+s.coin+" · "+new Date().toLocaleTimeString());}catch{if(id===generation)put("[data-network-state]","Network feed unavailable; any shown values may be stale.")}finally{if(id===generation)netBusy=false}}
async function pollAccount(){const s=chosen();if(!s.account||!connection||accBusy||document.hidden)return;const id=generation,addr=connection;accBusy=true;accAbort=new AbortController();try{const raw=await read("solo-"+s.net[0]+".2miners.com","/api/accounts/"+encodeURIComponent(addr),accAbort.signal);if(!raw?.stats||typeof raw.stats!=="object")throw Error("Invalid pool account");const ledger=s.coin==="ZEC"?projectPayout(raw):null;if(id!==generation||addr!==connection)return;put("[data-rig-rate]",rate(raw.currentHashrate,s.coin));put("[data-workers]",fmt(raw.workersOnline));const count=number(raw.stats?.blocksFound);put("[data-blocks]",fmt(count));const newBlocks=count!==null&&lastBlocks!==null&&count>lastBlocks?count-lastBlocks:0;lastBlocks=count;put("[data-earned]",ledger?zec(ledger.accumulated):"—");put("[data-account-state]","LIVE · "+s.coin+" pool account · "+new Date().toLocaleTimeString());if(newBlocks>0){celebratedBlocks+=newBlocks;put("[data-account-state]","Pool reported "+newBlocks+" additional block(s) · "+new Date().toLocaleTimeString());put("[data-block-message]","Pool reported "+newBlocks+" new block(s) on "+s.coin+" · "+celebratedBlocks+" detected this session. Final confirmation and payout may follow.");$("[data-block-alert]").hidden=false;document.documentElement.classList.remove("hc-pool-block-hit");void root.offsetWidth;document.documentElement.classList.add("hc-pool-block-hit");}if(ledger){const alerts=recordAlerts(ledger,seen);seen=alerts.ids;if(alerts.newPayments.length)put("[data-account-state]","New pool-reported payment · "+zec(alerts.newPayments.reduce((n,p)=>n+p.amount,0)));}}catch{if(id===generation&&addr===connection)put("[data-account-state]","Pool account unavailable. Confirm the address, coin and SOLO pool.");}finally{if(id===generation&&addr===connection)accBusy=false}}
for(const s of [source,hardware,algo,coin,pool])s.addEventListener("change",update);
$("[data-address]").addEventListener("input",()=>{if(connection)clearAccount()});
$("[data-connect]").addEventListener("click",async()=>{const s=chosen();if(!s.account)return;const addr=$("[data-address]").value.trim(),id=generation;clearAccount();try{const valid=s.coin==="ZEC"?await validZecAddress(addr):/^0x[0-9a-fA-F]{40}$/.test(addr);if(!valid){if(id===generation)put("[data-account-state]","Enter a valid public "+s.coin+" receiving address. Never paste a private key.");return}if(id!==generation||addr!==$("[data-address]").value.trim())return;connection=addr;put("[data-account-state]","Connecting read-only…");pollAccount()}catch{if(id===generation)put("[data-account-state]","Address validation unavailable in this browser.");}});
$("[data-disconnect]").addEventListener("click",()=>{clearAccount();$("[data-address]").value="";});
$(".hc-u-dismiss").addEventListener("click",()=>{$("[data-block-alert]").hidden=true;document.documentElement.classList.remove("hc-pool-block-hit")});
document.addEventListener("visibilitychange",()=>{if(!document.hidden){pollNetwork();pollAccount()}});
update();setInterval(()=>{if(!document.hidden){pollNetwork();pollAccount()}},60000);
})();