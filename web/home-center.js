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
// Strictly synthetic market simulation. Never route orders or use API credentials.
const chart=document.getElementById('chart'),ctx=chart.getContext('2d'),pair=document.getElementById('pair'),tf=document.getElementById('tf');
const values={BTC:63000,ETH:2100,ZEC:430};let candles=[],rsi=[],seed=1,playing=false;
function random(){seed=(seed*1664525+1013904223)>>>0;return seed/4294967296}
function makeCandles(){seed=pair.selectedIndex*200+tf.selectedIndex*71+8731;let price=values[pair.value];candles=[];for(let i=0;i<45;i++){const open=price,change=(random()-.48)*price*.018;price=Math.max(price*.6,open+change);candles.push({o:open,c:price,h:Math.max(open,price)+random()*price*.004,l:Math.min(open,price)-random()*price*.004})}rsi=calcRsi(candles.map(c=>c.c));document.getElementById('pair-label').textContent=pair.value+'/CAD'; document.getElementById('sandbox-pair-icon').src=homeCoinIcon(pair.value);draw()}
function calcRsi(prices){let x=[];for(let i=0;i<prices.length;i++){if(i<14){x.push(50);continue}let g=0,l=0;for(let j=i-13;j<=i;j++){const diff=prices[j]-prices[j-1];g+=Math.max(0,diff);l+=Math.max(0,-diff)}x.push(l===0?100:100-100/(1+g/l))}return x}
function draw(){
 const rect=chart.getBoundingClientRect(),width=Math.max(50,rect.width),height=Math.max(100,rect.height),dpr=Math.min(window.devicePixelRatio||1,2);
 chart.width=Math.round(width*dpr);chart.height=Math.round(height*dpr);ctx.setTransform(dpr,0,0,dpr,0,0);ctx.clearRect(0,0,width,height);
 // Match Studio's selected backtest candles: teal up, coral down, thin wicks, dark panel.
 const left=Math.max(10,width*20/560),right=width-left,topH=height*.74,top=12,bottom=topH-6;
 const lo=Math.min(...candles.map(c=>c.l)),hi=Math.max(...candles.map(c=>c.h)),span=hi-lo||1;
 const y=v=>top+(hi-v)/span*(bottom-top),xstep=(right-left)/Math.max(1,candles.length-1);
 const body=Math.max(1.5,Math.min(5,xstep*.48));
 ctx.strokeStyle='#173945';ctx.lineWidth=.7;
 for(let i=1;i<=3;i++){let gy=top+i*(bottom-top)/4;ctx.beginPath();ctx.moveTo(left,gy);ctx.lineTo(right,gy);ctx.stroke()}
 candles.forEach((c,i)=>{const x=left+xstep*i,color=c.c>=c.o?'#60e2d4':'#ff8b85';ctx.strokeStyle=color;ctx.fillStyle=color;ctx.lineWidth=1;ctx.beginPath();ctx.moveTo(x,y(c.h));ctx.lineTo(x,y(c.l));ctx.stroke();ctx.fillRect(x-body/2,Math.min(y(c.o),y(c.c)),body,Math.max(1,Math.abs(y(c.c)-y(c.o))))});
 // Retain the existing synthetic SMA and RSI telemetry without changing any calculations.
 ctx.strokeStyle='#f2d47c';ctx.lineWidth=1.2;ctx.beginPath();
 let sma=candles.map((_,i)=>candles.slice(Math.max(0,i-5),i+1).reduce((sum,c)=>sum+c.c,0)/Math.min(6,i+1));
 sma.forEach((v,i)=>{const x=left+xstep*i;if(i===0)ctx.moveTo(x,y(v));else ctx.lineTo(x,y(v))});ctx.stroke();
 ctx.strokeStyle='#2a777d';ctx.lineWidth=.8;ctx.beginPath();ctx.moveTo(left,topH);ctx.lineTo(right,topH);ctx.stroke();
 ctx.fillStyle='#98bcc4';ctx.font='10px sans-serif';ctx.fillText('RSI (14)',left,topH+11);
 ctx.strokeStyle='#c46cf5';ctx.lineWidth=1.3;ctx.beginPath();
 rsi.forEach((v,i)=>{let x=left+xstep*i,ry=topH+15+(100-v)/100*Math.max(1,height-topH-18);if(i===0)ctx.moveTo(x,ry);else ctx.lineTo(x,ry)});ctx.stroke();
 const price=candles.at(-1).c;document.getElementById('fake-price').textContent='SIM '+price.toLocaleString('en-CA',{maximumFractionDigits:2});document.getElementById('rsi-readout').textContent='RSI(14): '+rsi.at(-1).toFixed(1)
}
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
// The official embedded CoinGecko widget on Home owns this panel; never make duplicate CAD API requests.
if(!document.querySelector('[data-gecko-market-widgets]')){
 refresh.addEventListener('click',()=>loadMarket(true));loadMarket();
 setInterval(()=>loadMarket(),60000);
 document.addEventListener('visibilitychange',()=>{if(!document.hidden)loadMarket();});
}

(() => {
 const bar=document.querySelector('.ticker-bar');
 const currencyButtons=[...document.querySelectorAll('[data-home-currency]')];
 const carts=[...document.querySelectorAll('.home-cart-btn')];
 let currency='USD';
 function chooseCurrency(next){
  if(next===currency||!['CAD','USD'].includes(next))return;
  currency=next;
  for(const button of currencyButtons){
   const selected=button.dataset.homeCurrency===currency;
   button.classList.toggle('active',selected);button.setAttribute('aria-pressed',String(selected));
  }
  for(const cart of carts)cart.href='/features?openCart=1&displayCurrency='+currency;
  window.dispatchEvent(new CustomEvent('lg-ticker-currency',{detail:currency}));
 }
 for(const button of currencyButtons)button.addEventListener('click',()=>chooseCurrency(button.dataset.homeCurrency));
 try{const preferred=sessionStorage.getItem('lg-public-ticker-display-currency-v1');if(preferred==='cad')chooseCurrency('CAD');}catch{}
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
