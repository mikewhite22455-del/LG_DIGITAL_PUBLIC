'use strict';
const homeCoinArtwork=Object.freeze({
 BTC:'btc.png',ETH:'eth.png',ZEC:'zec.png',SOL:'sol.png',KAS:'kas.svg',
 LTC:'ltc.png',DOGE:'doge.png',ADA:'ada.png',XRP:'xrp.png'
});
const homeCoinIcon=symbol=>'/assets/coins/coin_'+homeCoinArtwork[symbol];
const hashRoutes = {
    "#download": "/download",
    "#app-screens": "/download#app-screens",
    "#features": "/features",
    "#nicehash-toolkit-preview": "/features#nicehash-toolkit-preview",
    "#videos": "/videos",
    "#partner-exchanges": "/videos#partner-exchanges",
    "#tax-wallet-partners": "/videos#tax-wallet-partners",
    "#canadian-opsec-partners": "/videos#canadian-opsec-partners",
    "#live-desk": "/trading-desk",
    "#trade-form": "/trading-desk#trade-form",
    "#portfolio-chart-root": "/trading-desk#portfolio-chart-root",
    "#volatility-heatmap-panel": "/trading-desk#volatility-heatmap-panel",
    "#price-alerts-panel": "/trading-desk#price-alerts-panel",
    "#memberships": "/memberships",
    "#concierge": "/concierge",
    "#miner-store": "/miner-store",
    "#mining-partners": "/miner-store#mining-partners",
    "#checklist": "/faq#checklist",
    "#faq": "/faq",
  };
const bookmark=location.hash.toLowerCase();
if(Object.hasOwn(hashRoutes,bookmark)) location.replace(hashRoutes[bookmark]);
document.querySelector('#menu-links a[href="#mining"]').addEventListener('click',()=>showMenu(false));
const drawer=document.getElementById('drawer'),trigger=document.getElementById('menu-trigger'),mobileTrigger=document.getElementById('mobile-menu');
let activeTrigger=trigger;
function showMenu(open,opener){
 if(opener)activeTrigger=opener;
 drawer.classList.toggle('open',open);for(const btn of [trigger,mobileTrigger])btn.setAttribute('aria-expanded',String(open&&btn===activeTrigger));
 if(open)drawer.querySelector('button[data-close]').focus();else activeTrigger.focus();
}
trigger.addEventListener('click',()=>showMenu(true,trigger));mobileTrigger.addEventListener('click',()=>showMenu(true,mobileTrigger));
drawer.addEventListener('click',e=>{if(e.target.closest('[data-close]'))showMenu(false)});
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&drawer.classList.contains('open'))showMenu(false)});

// Strictly synthetic market simulation. Never route orders or use API credentials.
const chart=document.getElementById('chart'),ctx=chart.getContext('2d'),pair=document.getElementById('pair'),tf=document.getElementById('tf');
const values={BTC:63000,ETH:2100,ZEC:430};let candles=[],rsi=[],seed=1,playing=false;
function random(){seed=(seed*1664525+1013904223)>>>0;return seed/4294967296}
function makeCandles(){seed=pair.selectedIndex*200+tf.selectedIndex*71+8731;let price=values[pair.value];candles=[];for(let i=0;i<45;i++){const open=price,change=(random()-.48)*price*.018;price=Math.max(price*.6,open+change);candles.push({o:open,c:price,h:Math.max(open,price)+random()*price*.004,l:Math.min(open,price)-random()*price*.004})}rsi=calcRsi(candles.map(c=>c.c));document.getElementById('pair-label').textContent=pair.value+'/CAD'; document.getElementById('sandbox-pair-icon').src=homeCoinIcon(pair.value);draw()}
function calcRsi(prices){let x=[];for(let i=0;i<prices.length;i++){if(i<14){x.push(50);continue}let g=0,l=0;for(let j=i-13;j<=i;j++){const diff=prices[j]-prices[j-1];g+=Math.max(0,diff);l+=Math.max(0,-diff)}x.push(l===0?100:100-100/(1+g/l))}return x}
function draw(){const rect=chart.getBoundingClientRect();let width=Math.max(50,rect.width),height=Math.max(100,rect.height);const dpr=Math.min(window.devicePixelRatio||1,2);chart.width=Math.round(width*dpr);chart.height=Math.round(height*dpr);ctx.setTransform(dpr,0,0,dpr,0,0);ctx.clearRect(0,0,width,height);const topH=height*.72,lo=Math.min(...candles.map(c=>c.l)),hi=Math.max(...candles.map(c=>c.h)),span=hi-lo||1;ctx.strokeStyle='rgba(69,244,238,.11)';ctx.lineWidth=1;for(let i=0;i<6;i++){let y=8+i*topH/5;ctx.beginPath();ctx.moveTo(0,y);ctx.lineTo(width,y);ctx.stroke()}for(let i=0;i<8;i++){let x=i*width/7;ctx.beginPath();ctx.moveTo(x,0);ctx.lineTo(x,height);ctx.stroke()}const xstep=width/(candles.length+1);candles.forEach((c,i)=>{let x=xstep*(i+1),y=v=>9+(hi-v)/span*(topH-18),positive=c.c>=c.o;ctx.strokeStyle=positive?'#20ddbe':'#f66c57';ctx.fillStyle=ctx.strokeStyle;ctx.beginPath();ctx.moveTo(x,y(c.h));ctx.lineTo(x,y(c.l));ctx.stroke();ctx.fillRect(x-xstep*.3,Math.min(y(c.o),y(c.c)),xstep*.6,Math.max(2,Math.abs(y(c.c)-y(c.o))))});ctx.strokeStyle='#fed84e';ctx.lineWidth=2;ctx.beginPath();let sma=candles.map((_,i)=>candles.slice(Math.max(0,i-5),i+1).reduce((sum,c)=>sum+c.c,0)/Math.min(6,i+1));sma.forEach((p,i)=>{let x=xstep*(i+1),y=9+(hi-p)/span*(topH-18);if(i===0)ctx.moveTo(x,y);else ctx.lineTo(x,y)});ctx.stroke();ctx.fillStyle='#e6caf4';ctx.font='10px sans-serif';ctx.fillText('RSI (14)',6,topH+10);ctx.strokeStyle='#c46cf5';ctx.lineWidth=1.8;ctx.beginPath();rsi.forEach((v,i)=>{let x=xstep*(i+1),y=topH+15+(100-v)/100*(height-topH-17);if(!i)ctx.moveTo(x,y);else ctx.lineTo(x,y)});ctx.stroke();const p=candles.at(-1).c;document.getElementById('fake-price').textContent='SIM '+p.toLocaleString('en-CA',{maximumFractionDigits:2});document.getElementById('rsi-readout').textContent='RSI(14): '+rsi.at(-1).toFixed(1)}
function stepSim(){if(!candles.length)return;let last=candles.at(-1).c,close=Math.max(1,last*(1+(random()-.49)*.02));candles.shift();candles.push({o:last,c:close,h:Math.max(last,close)*(1+random()*.003),l:Math.min(last,close)*(1-random()*.003)});rsi=calcRsi(candles.map(x=>x.c));draw()}
let timer=null;function stopSim(){playing=false;if(timer)clearInterval(timer);timer=null;document.getElementById('run').textContent='▶ Run Simulation'}
document.getElementById('run').addEventListener('click',()=>{if(playing){stopSim();document.getElementById('sim-status').textContent='Simulation paused — no orders';return}playing=true;document.getElementById('run').textContent='Ⅱ Pause Simulation';document.getElementById('sim-status').textContent='Running synthetic candles — NO ORDERS';stepSim();timer=setInterval(stepSim,1300)});
document.getElementById('reset').addEventListener('click',()=>{stopSim();makeCandles();document.getElementById('sim-status').textContent='Simulation reset — no orders'});
[pair,tf].forEach(el=>el.addEventListener('change',()=>{stopSim();makeCandles()}));window.addEventListener('resize',()=>{if(candles.length)draw()});
makeCandles();

// Read-only public CAD quotes. Never substitute synthetic prices or treat USD as CAD.
let nextMarketAllowed=0,marketBusy=false;
const status=document.getElementById('market-status'),refresh=document.getElementById('refresh');
const cadSource=document.getElementById('market-source');
const cad=new Intl.NumberFormat('en-CA',{style:'currency',currency:'CAD',maximumFractionDigits:2,minimumFractionDigits:2});
const cadAssets={bitcoin:'BTC',ethereum:'ETH',zcash:'ZEC'};
function sparkline(values){if(!Array.isArray(values)||values.length<2)return '';const a=values.filter(Number.isFinite);if(a.length<2)return '';const lo=Math.min(...a),hi=Math.max(...a),span=hi-lo||1;return a.map((n,i)=>(i?'L':'M')+(i/(a.length-1)*180).toFixed(2)+' '+(65-(n-lo)/span*56).toFixed(2)).join(' ')}
async function cadJson(url,timeout=4500){
 const r=await fetch(url,{signal:AbortSignal.timeout(timeout),credentials:'omit',headers:{Accept:'application/json'}});
 if(!r.ok)throw new Error('Public CAD quote request failed');
 return r.json();
}
function validCadPrice(n){return typeof n==='number'&&Number.isFinite(n)&&n>0;}
function freshQuoteTime(time,now){return Number.isFinite(time)&&time>=now-180000&&time<=now+30000;}
async function loadMarket(force=false){
 const now=Date.now();
 if(marketBusy||now<(force?nextMarketAllowed-40000:nextMarketAllowed)||(!force&&document.hidden))return;
 marketBusy=true;nextMarketAllowed=now+60000;refresh.disabled=true;status.textContent='Fetching public CAD prices…';
 const ids=Object.keys(cadAssets),quotes=new Map();
 try{
  const rich='https://api.coingecko.com/api/v3/coins/markets?vs_currency=cad&ids='+ids.join(',')+'&per_page=3&page=1&sparkline=true&price_change_percentage=24h';
  const rows=await cadJson(rich).catch(()=>[]);
  if(Array.isArray(rows))for(const row of rows){
   if(!row||!Object.hasOwn(cadAssets,row.id)||!validCadPrice(row.current_price)||!freshQuoteTime(Date.parse(row.last_updated),Date.now()))continue;
   quotes.set(row.id,{price:row.current_price,change:row.price_change_percentage_24h,history:row.sparkline_in_7d?.price,source:'CoinGecko'});
  }
  const missing=ids.filter(id=>!quotes.has(id));
  if(missing.length){
   const simple='https://api.coingecko.com/api/v3/simple/price?ids='+missing.join(',')+'&vs_currencies=cad&include_last_updated_at=true';
   const simpleRequest=cadJson(simple).catch(()=>null);
   const otherRequests=missing.map(async id=>{
    const symbol=cadAssets[id],row=(await cadJson('https://api.coinbase.com/v2/prices/'+symbol+'-CAD/spot').catch(()=>null))?.data;
    const price=typeof row?.amount==='string'&&row.amount.trim()?Number(row.amount):NaN;
    return row?.base===symbol&&row?.currency==='CAD'&&validCadPrice(price)?{price,source:'Coinbase'}:null;
   });
   const [simpleRows,...other]=await Promise.all([simpleRequest,...otherRequests]);
   missing.forEach((id,i)=>{
    const row=simpleRows?.[id];
    const isFresh=validCadPrice(row?.cad)&&freshQuoteTime(row.last_updated_at*1000,Date.now());
    if(isFresh)quotes.set(id,{price:row.cad,source:'CoinGecko'});
    else if(other[i])quotes.set(id,other[i]);
   });
  }
  for(const id of ids){
   const el=document.querySelector('[data-coin="'+id+'"]'),q=quotes.get(id),change=el.querySelector('.change');
   el.querySelector('.price').textContent=q?cad.format(q.price):'—';
   const pct=q?.change;
   if(Number.isFinite(pct)){change.textContent=(pct>=0?'+':'')+pct.toFixed(2)+'% / 24h';change.className='change '+(pct>=0?'positive':'negative');}
   else{change.textContent=q?'24h change unavailable':'Unavailable';change.className='change';}
   el.querySelector('svg path').setAttribute('d',sparkline(q?.history));
  }
  const providers=new Set([...quotes.values()].map(x=>x.source));
  cadSource.textContent=providers.size>1?'CoinGecko / Coinbase':providers.values().next().value||'CoinGecko / Coinbase';
  cadSource.href=providers.size===1&&providers.has('Coinbase')?'https://www.coinbase.com/':'https://www.coingecko.com/';
  status.textContent=quotes.size?'CAD spot snapshots · Retrieved '+new Date().toLocaleTimeString('en-CA',{hour:'numeric',minute:'2-digit'})+(quotes.size<ids.length?' · Some prices unavailable':''):'Public CAD prices unavailable · Retrying in one minute';
 }finally{marketBusy=false;refresh.disabled=false;}
}
refresh.addEventListener('click',()=>loadMarket(true));loadMarket();
setInterval(()=>loadMarket(),60000);
document.addEventListener('visibilitychange',()=>{if(!document.hidden)loadMarket();});

// Match the reviewed typography without changing navigation or destinations.
for (const link of document.querySelectorAll('.drawer-links a')) {
  const label = document.createElement('span');
  label.className = 'menu-title';
  const words = link.textContent.trim().split(/\s+/);
  const accent = document.createElement('span');
  accent.className = 'menu-accent';
  accent.textContent = words.pop();
  label.append(words.length ? words.join(' ') + ' ' : '', accent);
  link.replaceChildren(label);
}

(() => {
 const bar=document.querySelector('.ticker-bar'), track=bar.querySelector('.ticker-track');
 const status=bar.querySelector('[role=status]');
 const assets=[['bitcoin','BTC'],['ethereum','ETH'],['solana','SOL'],['kaspa','KAS'],['litecoin','LTC'],['dogecoin','DOGE'],['cardano','ADA'],['ripple','XRP']];
 const pairs=assets.filter(([,symbol])=>symbol!=='KAS').map(([,symbol])=>symbol+'-USD');
 const feed=(currency)=>'https://api.coingecko.com/api/v3/coins/markets?vs_currency='+currency.toLowerCase()+'&ids='+assets.map(([id])=>id).join(',')+'&order=market_cap_desc&per_page=8&page=1&sparkline=true';
 const currencyButtons=[...document.querySelectorAll('[data-home-currency]')];
 const carts=[...document.querySelectorAll('.home-cart-btn')];
 let currency='USD', generation=0;
 const prices=new Map();
 const format=(n)=>n.toLocaleString('en-US',{style:'currency',currency,minimumFractionDigits:n<1?4:2,maximumFractionDigits:n<1?4:2});
 const el=(type,name,text)=>{const n=document.createElement(type);n.className=name;n.textContent=text;return n;};
 let ws,clock,retry,attempts=0,lastSignal=0,lastPoll=0,failed=false;
 const now=()=>Date.now();
 function commit(symbol,price,change,time,source){
  if(!assets.some(([,s])=>s===symbol)||!Number.isFinite(price)||price<=0||!Number.isFinite(time)||time>now()+30_000)return;
  const prior=prices.get(symbol);
  if(prior&&time<prior.time)return;
  prices.set(symbol,{price,change:Number.isFinite(change)?change:null,time,source});
 }
 function render(){
  let valid=0,streamed=0;
  for(const item of track.querySelectorAll('[data-spot-symbol]')){
   const q=prices.get(item.dataset.spotSymbol);
   const fresh=q&&now()-q.time<(q.source==='stream'?90_000:180_000);
   if(fresh){valid++;if(q.source==='stream')streamed++;}
   const amount=item.querySelector('[data-spot-price]'), trend=item.querySelector('[data-spot-trend]');
   const output=fresh?format(q.price):'—';
   if(amount.textContent!==output)amount.textContent=output;
   const pct=fresh?q.change:null;
   trend.hidden=pct==null;
   if(pct!=null){const trendText=(pct>=0?'▲ ':'▼ ')+Math.abs(pct).toFixed(2)+'%';if(trend.textContent!==trendText)trend.textContent=trendText;trend.className='trend-pill '+(pct>=0?'up':'down');}
  }
  const connected=ws?.readyState===WebSocket.OPEN&&now()-lastSignal<15000;
  const label=connected&&streamed?'LIVE SPOT':valid?'SPOT QUOTES':failed?'FEED OFFLINE':'CONNECTING';
  if(status.textContent!==label)status.textContent=label;
  bar.dataset.live=String(label==='LIVE SPOT');
 }
 for(const [,symbol] of assets){
  const item=el('span','ticker-item','');item.dataset.spotSymbol=symbol;
  const price=el('span','','—');price.dataset.spotPrice='';
  const trend=el('span','trend-pill','');trend.dataset.spotTrend='';trend.hidden=true;trend.title='24-hour change';
  const icon=el('img','ticker-coin-icon','');icon.src=homeCoinIcon(symbol);icon.alt='';icon.width=16;icon.height=16;icon.decoding='async';
  item.append(icon,el('strong','',symbol),price,trend);track.append(item);
 }
 async function snapshot(){
  if(document.hidden||now()-lastPoll<60_000)return;
  lastPoll=now();
  const requestedGeneration=generation;
  try{
   const r=await fetch(feed(currency),{cache:'no-store',credentials:'omit',signal:AbortSignal.timeout(10000)});
   if(!r.ok)throw Error('Prices unavailable');
   const raw=await r.json();if(!Array.isArray(raw))throw Error('Prices unavailable');
   if(requestedGeneration!==generation)return;
   for(const q of raw){const chosen=assets.find(([id])=>id===q.id);const stamp=Date.parse(q.last_updated);if(chosen)commit(chosen[1],q.current_price,q.price_change_percentage_24h,stamp,'snapshot');}
   failed=false;
  }catch{if(requestedGeneration!==generation)return;failed=true;}
  render();
 }
 function connect(){
  if(currency!=='USD'||ws||document.hidden)return;
  try{const s=new WebSocket('wss://ws-feed.exchange.coinbase.com');ws=s;lastSignal=now();
   s.onopen=()=>s.send(JSON.stringify({type:'subscribe',product_ids:pairs,channels:['ticker','heartbeat']}));
   s.onmessage=({data})=>{
    if(ws!==s||currency!=='USD')return;
    let q;try{q=JSON.parse(data);}catch{return;}
    if(q.type==='error'){s.close();return;}
    if(!['ticker','heartbeat'].includes(q.type)||!pairs.includes(q.product_id))return;
    lastSignal=now();attempts=0;
    if(q.type==='ticker'){
     const price=Number(q.price),open=Number(q.open_24h);
     commit(q.product_id.split('-')[0],price,open>0?100*(price/open-1):null,Date.parse(q.time),'stream');
    }
   };
   s.onclose=()=>{if(ws!==s)return;ws=null;failure();};
   s.onerror=()=>s.close();
  }catch{failure();}
 }
 function failure(){attempts++;failed=true;render();snapshot();clearTimeout(retry);if(!document.hidden)retry=setTimeout(connect,Math.min(30_000,1000*2**Math.min(attempts,5)));}
 function stop(){clearInterval(clock);clock=null;clearTimeout(retry);if(ws){const s=ws;ws=null;s.close();}}
 function start(){
  if(document.hidden||clock)return;
  connect();snapshot();
  clock=setInterval(()=>{if(ws&&now()-lastSignal>15000)ws.close();render();snapshot();},1000);
 }
 window.addEventListener('pagehide',stop);window.addEventListener('pageshow',start);
 document.addEventListener('visibilitychange',()=>document.hidden?stop():start());
 function chooseCurrency(next){
  if(next===currency||!['CAD','USD'].includes(next))return;
  stop();currency=next;generation++;lastPoll=0;lastSignal=0;attempts=0;failed=false;prices.clear();
  for(const button of currencyButtons){
   const selected=button.dataset.homeCurrency===currency;
   button.classList.toggle('active',selected);button.setAttribute('aria-pressed',String(selected));
  }
  bar.setAttribute('aria-label','Live spot prices in '+currency);
  bar.querySelector('.ticker-inner').setAttribute('aria-label','Scrollable spot prices in '+currency);
  bar.querySelector('.ticker-pill').title=currency==='CAD'?'CAD · CoinGecko snapshots':'USD · CoinGecko snapshots and Coinbase spot trades';
  for(const cart of carts)cart.href='/features?openCart=1&displayCurrency='+currency;
  render();start();
 }
 for(const button of currencyButtons)button.addEventListener('click',()=>chooseCurrency(button.dataset.homeCurrency));
 render();start();
 if(carts.length){
  const syncBadge=()=>{
   const badges=document.querySelectorAll('.home-cart-badge');
   const setBadge=text=>{for(const badge of badges)badge.textContent=text;};
   import('/store.mjs').then(({computeCartTotals})=>{
    let items=[];
    try{const raw=JSON.parse(localStorage.getItem('lg-digital-store-cart-v1')||'[]');if(Array.isArray(raw))items=raw.filter(item=>item&&typeof item.sku==='string');}catch{}
    setBadge(String(computeCartTotals(items).itemCount));
   }).catch(()=>setBadge('—'));
  };
  syncBadge();window.addEventListener('pageshow',syncBadge);
  window.addEventListener('storage',event=>{if(event.key==='lg-digital-store-cart-v1'||event.key===null)syncBadge();});
 }
})();
