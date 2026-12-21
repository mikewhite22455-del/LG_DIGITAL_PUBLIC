'use strict';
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
const drawer=document.getElementById('drawer'),trigger=document.getElementById('menu-trigger');
function showMenu(open){drawer.classList.toggle('open',open);trigger.setAttribute('aria-expanded',String(open));if(open) drawer.querySelector('button[data-close]').focus();else trigger.focus()}
trigger.addEventListener('click',()=>showMenu(true));document.getElementById('mobile-menu').addEventListener('click',()=>showMenu(true));
drawer.addEventListener('click',e=>{if(e.target.closest('[data-close]'))showMenu(false)});
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&drawer.classList.contains('open'))showMenu(false)});

// Strictly synthetic market simulation. Never route orders or use API credentials.
const chart=document.getElementById('chart'),ctx=chart.getContext('2d'),pair=document.getElementById('pair'),tf=document.getElementById('tf');
const values={BTC:63000,ETH:2100,ZEC:430};let candles=[],rsi=[],seed=1,playing=false;
function random(){seed=(seed*1664525+1013904223)>>>0;return seed/4294967296}
function makeCandles(){seed=pair.selectedIndex*200+tf.selectedIndex*71+8731;let price=values[pair.value];candles=[];for(let i=0;i<45;i++){const open=price,change=(random()-.48)*price*.018;price=Math.max(price*.6,open+change);candles.push({o:open,c:price,h:Math.max(open,price)+random()*price*.004,l:Math.min(open,price)-random()*price*.004})}rsi=calcRsi(candles.map(c=>c.c));document.getElementById('pair-label').textContent=pair.value+'/CAD';draw()}
function calcRsi(prices){let x=[];for(let i=0;i<prices.length;i++){if(i<14){x.push(50);continue}let g=0,l=0;for(let j=i-13;j<=i;j++){const diff=prices[j]-prices[j-1];g+=Math.max(0,diff);l+=Math.max(0,-diff)}x.push(l===0?100:100-100/(1+g/l))}return x}
function draw(){const rect=chart.getBoundingClientRect();let width=Math.max(50,rect.width),height=Math.max(100,rect.height);const dpr=Math.min(window.devicePixelRatio||1,2);chart.width=Math.round(width*dpr);chart.height=Math.round(height*dpr);ctx.setTransform(dpr,0,0,dpr,0,0);ctx.clearRect(0,0,width,height);const topH=height*.72,lo=Math.min(...candles.map(c=>c.l)),hi=Math.max(...candles.map(c=>c.h)),span=hi-lo||1;ctx.strokeStyle='rgba(69,244,238,.11)';ctx.lineWidth=1;for(let i=0;i<6;i++){let y=8+i*topH/5;ctx.beginPath();ctx.moveTo(0,y);ctx.lineTo(width,y);ctx.stroke()}for(let i=0;i<8;i++){let x=i*width/7;ctx.beginPath();ctx.moveTo(x,0);ctx.lineTo(x,height);ctx.stroke()}const xstep=width/(candles.length+1);candles.forEach((c,i)=>{let x=xstep*(i+1),y=v=>9+(hi-v)/span*(topH-18),positive=c.c>=c.o;ctx.strokeStyle=positive?'#20ddbe':'#f66c57';ctx.fillStyle=ctx.strokeStyle;ctx.beginPath();ctx.moveTo(x,y(c.h));ctx.lineTo(x,y(c.l));ctx.stroke();ctx.fillRect(x-xstep*.3,Math.min(y(c.o),y(c.c)),xstep*.6,Math.max(2,Math.abs(y(c.c)-y(c.o))))});ctx.strokeStyle='#fed84e';ctx.lineWidth=2;ctx.beginPath();let sma=candles.map((_,i)=>candles.slice(Math.max(0,i-5),i+1).reduce((sum,c)=>sum+c.c,0)/Math.min(6,i+1));sma.forEach((p,i)=>{let x=xstep*(i+1),y=9+(hi-p)/span*(topH-18);if(i===0)ctx.moveTo(x,y);else ctx.lineTo(x,y)});ctx.stroke();ctx.fillStyle='#e6caf4';ctx.font='10px sans-serif';ctx.fillText('RSI (14)',6,topH+10);ctx.strokeStyle='#c46cf5';ctx.lineWidth=1.8;ctx.beginPath();rsi.forEach((v,i)=>{let x=xstep*(i+1),y=topH+15+(100-v)/100*(height-topH-17);if(!i)ctx.moveTo(x,y);else ctx.lineTo(x,y)});ctx.stroke();const p=candles.at(-1).c;document.getElementById('fake-price').textContent='SIM '+p.toLocaleString('en-CA',{maximumFractionDigits:2});document.getElementById('rsi-readout').textContent='RSI(14): '+rsi.at(-1).toFixed(1)}
function stepSim(){if(!candles.length)return;let last=candles.at(-1).c,close=Math.max(1,last*(1+(random()-.49)*.02));candles.shift();candles.push({o:last,c:close,h:Math.max(last,close)*(1+random()*.003),l:Math.min(last,close)*(1-random()*.003)});rsi=calcRsi(candles.map(x=>x.c));draw()}
let timer=null;function stopSim(){playing=false;if(timer)clearInterval(timer);timer=null;document.getElementById('run').textContent='▶ Run Simulation'}
document.getElementById('run').addEventListener('click',()=>{if(playing){stopSim();document.getElementById('sim-status').textContent='Simulation paused — no orders';return}playing=true;document.getElementById('run').textContent='Ⅱ Pause Simulation';document.getElementById('sim-status').textContent='Running synthetic candles — NO ORDERS';stepSim();timer=setInterval(stepSim,1300)});
document.getElementById('reset').addEventListener('click',()=>{stopSim();makeCandles();document.getElementById('sim-status').textContent='Simulation reset — no orders'});
[pair,tf].forEach(el=>el.addEventListener('change',()=>{stopSim();makeCandles()}));window.addEventListener('resize',()=>{if(candles.length)draw()});
makeCandles();

// Read-only public CoinGecko market data; never display synthetic quote values as live.
let nextMarketAllowed=0;const status=document.getElementById('market-status');const refresh=document.getElementById('refresh');
const cad=new Intl.NumberFormat('en-CA',{style:'currency',currency:'CAD',maximumFractionDigits:2,minimumFractionDigits:2});
function sparkline(values){if(!Array.isArray(values)||values.length<2)return '';const a=values.filter(Number.isFinite);if(a.length<2)return '';const lo=Math.min(...a),hi=Math.max(...a),span=hi-lo||1;return a.map((n,i)=>(i?'L':'M')+(i/(a.length-1)*180).toFixed(2)+' '+(65-(n-lo)/span*56).toFixed(2)).join(' ')}
async function loadMarket(){if(Date.now()<nextMarketAllowed)return;nextMarketAllowed=Date.now()+30000;refresh.disabled=true;status.textContent='Fetching public CAD prices…';const ctrl=new AbortController();const timeout=setTimeout(()=>ctrl.abort(),12000);try{const url='https://api.coingecko.com/api/v3/coins/markets?vs_currency=cad&ids=bitcoin%2Cethereum%2Czcash&order=market_cap_desc&per_page=3&page=1&sparkline=true&price_change_percentage=24h';const r=await fetch(url,{signal:ctrl.signal,cache:'no-store',headers:{Accept:'application/json'}});if(!r.ok)throw new Error('market service unavailable');const data=await r.json();if(!Array.isArray(data)||!data.length)throw new Error('no data');let updated=0;for(const q of data){const el=document.querySelector('[data-coin="'+q.id+'"]');if(!el||!Number.isFinite(Number(q.current_price)))continue;updated++;el.querySelector('.price').textContent=cad.format(Number(q.current_price));const pct=Number(q.price_change_percentage_24h);const change=el.querySelector('.change');if(Number.isFinite(pct)){change.textContent=(pct>=0?'+':'')+pct.toFixed(2)+'% / 24h';change.className='change '+(pct>=0?'positive':'negative')}else{change.textContent='24h change unavailable';change.className='change'}const path=sparkline(q.sparkline_in_7d?.price);el.querySelector('svg path').setAttribute('d',path)}if(!updated)throw new Error('no valid prices');status.textContent='Public snapshot · '+new Date().toLocaleTimeString('en-CA',{hour:'numeric',minute:'2-digit'})+' · Not execution quotes'}catch(e){status.textContent='Public prices unavailable; retry after 30 seconds';for(const el of document.querySelectorAll('.coin')){if(el.querySelector('.price').textContent==='—')el.querySelector('.change').textContent='Unavailable'}}finally{clearTimeout(timeout);refresh.disabled=false}}
refresh.addEventListener('click',loadMarket);loadMarket();
