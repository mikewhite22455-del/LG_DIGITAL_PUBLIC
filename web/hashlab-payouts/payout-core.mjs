/* Shared read-only HashLab ledger core. No DOM, storage, credentials, rig IPs or owner account. */
const HOSTS=Object.freeze({pplns:"zec.2miners.com",solo:"solo-zec.2miners.com"});
const ALPH="123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
export const ATOMIC=100000000, MAX=21000000*ATOMIC;
export function atomic(v){return Number.isSafeInteger(v)&&v>=0&&v<=MAX?v:null}
export async function validZecAddress(s){
 if(typeof s!=="string"||!/^t[13][1-9A-HJ-NP-Za-km-z]{33}$/.test(s))return false;
 let x=0n;for(const c of s)x=x*58n+BigInt(ALPH.indexOf(c));const a=[];while(x){a.unshift(Number(x&255n));x>>=8n}
 if(a.length!==26||a[0]!==0x1c||![0xb8,0xbd].includes(a[1]))return false;
 const data=Uint8Array.from(a.slice(0,22));const h1=await crypto.subtle.digest("SHA-256",data),h2=new Uint8Array(await crypto.subtle.digest("SHA-256",h1));
 return a.slice(22).every((v,i)=>v===h2[i]);
}
export const payoutProviders=Object.freeze([{id:"2miners-zec",label:"2Miners ZEC",modes:["pplns","solo"],asset:"ZEC",status:"supported"},{id:"nicehash",label:"NiceHash",status:"requires_readonly_connection"},{id:"viabtc",label:"ViaBTC",status:"planned"},{id:"lg-pool",label:"LG Pool",status:"planned"}]);
function integer(v){return Number.isSafeInteger(v)&&v>=0?v:null}
// Pool-reported rates are in solutions per second for this ZEC adapter.
// Missing data is unavailable, never silently substituted with a zero.
function rate(v){return typeof v==="number"&&Number.isFinite(v)&&v>=0&&v<=1e18?v:null}
export function projectHashrate(data){
 const workers=Object.entries(data?.workers&&typeof data.workers==="object"&&!Array.isArray(data.workers)?data.workers:{}).slice(0,200).map(([name,w])=>({
   name:name.slice(0,120),current:rate(w?.hr),average:rate(w?.hr2),online:typeof w?.offline==="boolean"?!w.offline:null
 }));
 return {current:rate(data?.currentHashrate),average:rate(data?.hashrate),online:integer(data?.workersOnline),offline:integer(data?.workersOffline),workers};
}
export function projectPayout(data,asOf=Math.floor(Date.now()/1000)){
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
 return {asset:"ZEC",asOf,telemetry:projectHashrate(data),unpaid,unconfirmed,paid,accumulated:unpaid+unconfirmed+paid,earned24h:atomic(data["24hreward"]),paid24h,previous24h,delta,changePercent:delta!==null&&previous24h>0?100*delta/previous24h:null,days,events:events.slice(0,100),historyComplete:complete,threshold:atomic(data.config?.minPayout)};
}
export async function fetchZecPool({mode,address,fetchImpl=fetch,signal}){
 if(!Object.hasOwn(HOSTS,mode)||await validZecAddress(address)!==true)throw Error("Enter a valid transparent ZEC public payout address and select Pool or Solo");
 const url="https://"+HOSTS[mode]+"/api/accounts/"+encodeURIComponent(address);
 const response=await fetchImpl(url,{method:"GET",credentials:"omit",cache:"no-store",redirect:"error",referrerPolicy:"no-referrer",headers:{Accept:"application/json"},signal:signal?AbortSignal.any([signal,AbortSignal.timeout(10000)]):AbortSignal.timeout(10000)});
 if(!response.ok)throw Error("Pool ledger temporarily unavailable");
 const raw=await response.text();if(raw.length>2_000_000)throw Error("Pool response limit");
 return projectPayout(JSON.parse(raw));
}
export function recordAlerts(ledger,previous){
 const ids=new Set(ledger.events.map(e=>e.identity));
 if(!previous)return {ids,newPayments:[]};
 return {ids:new Set([...previous,...ids]),newPayments:ledger.events.filter(e=>!previous.has(e.identity)&&e.timestamp>=ledger.asOf-86400).map(({amount,timestamp})=>({amount,timestamp}))};
}
