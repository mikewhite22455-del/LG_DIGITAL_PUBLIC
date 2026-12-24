(() => {
  'use strict';
  if (document.querySelector('[data-lg-shared-ticker]')) return;
  const bar = document.querySelector('.ticker-bar') || document.createElement('section');
  if (!bar.isConnected) document.body.prepend(bar);
  bar.classList.add('ticker-bar','lg-shared-market-ticker');
  bar.dataset.lgSharedTicker='1'; bar.removeAttribute('data-live');
  const inner = document.createElement('div'); inner.className='ticker-inner lg-shared-ticker-inner';
  const source = document.createElement('a'); source.className='ticker-pill lg-ticker-source';
  source.href='https://www.coingecko.com/en/widgets'; source.target='_blank'; source.rel='noopener noreferrer';
  const dot=document.createElement('span'); dot.className='lg-ticker-dot'; dot.setAttribute('aria-hidden','true');
  const label=document.createElement('span'); label.className='lg-ticker-currency'; source.append(dot,label);
  const frame=document.createElement('iframe'); frame.title='CoinGecko coin prices and 24-hour price changes';
  frame.className='lg-ticker-frame'; frame.setAttribute('sandbox','allow-scripts'); frame.setAttribute('referrerpolicy','no-referrer');
  const pause=document.createElement('button'); pause.type='button'; pause.className='lg-ticker-pause';
  const status=document.createElement('span'); status.className='lg-ticker-status'; status.setAttribute('role','status');
  inner.append(source,frame,pause,status); bar.replaceChildren(inner);

  const validCurrency=v=>v==='cad'||v==='usd';
  const currencyControls='[data-home-currency][aria-pressed=true],.curr-btn.active[data-currency],[data-hl-currency][aria-pressed=true]';
  function currencyFromPage(){
    const selected=document.querySelector(currencyControls);
    const query=new URLSearchParams(location.search).get('displayCurrency')?.toLowerCase();
    if(validCurrency(query))return query;
    const value=(selected?.dataset.homeCurrency||selected?.dataset.currency||selected?.dataset.hlCurrency||'').toLowerCase();
    if(validCurrency(value))return value;
    return /^\/(store|hashrate-lab)(\/|\.html|$)/.test(location.pathname)?'cad':'usd';
  }
  let currency=currencyFromPage(),paused=matchMedia('(prefers-reduced-motion:reduce)').matches,reported=false,tries=0,watchdog;
  const names=new Set(['BTC','ETH','SOL','KAS','LTC','DOGE','ADA','XRP']);
  const cacheKey=c=>'lg-public-market-ticker-v2:'+c;
  // Only sanitized public snapshot fields enter a namespaced session cache. No auth, wallet, or trading data crosses the frame.
  function sanitizeSnapshot(s){
    if(!s||!Number.isFinite(s.at)||Date.now()-s.at< -120000||Date.now()-s.at>=1800000||!Array.isArray(s.coins)||s.coins.length<1||s.coins.length>8)return null;
    const seen=new Set(),coins=[];
    for(const c of s.coins){
      if(!c||!names.has(c.symbol)||seen.has(c.symbol)||!Number.isFinite(c.price)||c.price<=0||c.price>1e12||!Number.isFinite(c.ts)||Date.now()-c.ts< -120000||Date.now()-c.ts>=1800000)return null;
      if(c.change!==null&&(!Number.isFinite(c.change)||c.change< -100||c.change>=1e8))return null;
      let image='';try{const u=new URL(c.image);if(u.protocol==='https:'&&['coin-images.coingecko.com','assets.coingecko.com'].includes(u.hostname)&&!u.username&&!u.password&&!u.port&&!u.hash&&u.pathname.startsWith('/coins/images/')&&u.href.length<1024)image=u.href;}catch{}
      seen.add(c.symbol);coins.push({symbol:c.symbol,price:c.price,change:c.change,image,ts:c.ts});
    }
    return {at:s.at,coins};
  }
  function getCache(c){try{return sanitizeSnapshot(JSON.parse(sessionStorage.getItem(cacheKey(c))||'null'));}catch{return null;}}
  function saveCache(c,s){const safe=sanitizeSnapshot(s);if(!safe)return;try{sessionStorage.setItem(cacheKey(c),JSON.stringify(safe));}catch{}}
  function post(){frame.contentWindow?.postMessage({type:'lg-shared-ticker-settings',currency,paused,snapshot:getCache(currency)},'*');}
  function updateLabel(){label.textContent=currency.toUpperCase()+' · 24H'; source.setAttribute('aria-label','CoinGecko '+currency.toUpperCase()+' 24-hour market snapshots');bar.setAttribute('aria-label','CoinGecko public spot prices in '+currency.toUpperCase()+', 24-hour price changes');}
  function motion(){pause.textContent=paused?'▶':'Ⅱ';pause.setAttribute('aria-pressed',String(paused));pause.setAttribute('aria-label',paused?'Resume ticker movement':'Pause ticker movement');post();}
  function choose(v){v=String(v).toLowerCase();if(!validCurrency(v)||v===currency)return;currency=v;updateLabel();source.dataset.status='loading';status.textContent='Loading '+currency.toUpperCase()+' CoinGecko market snapshots';post();}
  function loadFrame(){reported=false;source.dataset.status='loading';status.textContent='Connecting CoinGecko market snapshots';frame.src='/site-ticker-widget.html?currency='+currency+'&paused='+paused+'&v=20261224-unified-1&attempt='+tries;clearTimeout(watchdog);watchdog=setTimeout(()=>{if(reported)return;if(tries++<1){loadFrame();return;}source.dataset.status='error';status.textContent='Ticker could not connect; reload to retry';},22000);}
  frame.addEventListener('load',post);
  pause.addEventListener('click',()=>{paused=!paused;motion();});
  document.addEventListener('click',e=>{const b=e.target.closest?.('[data-home-currency],.curr-btn[data-currency],[data-hl-currency]');if(b)choose(b.dataset.homeCurrency||b.dataset.currency||b.dataset.hlCurrency);},true);
  window.addEventListener('lg-ticker-currency',e=>choose(e.detail));
  // Trading Desk restores its chosen currency after initial render; mirror only currency UI state.
  const observer=new MutationObserver(()=>{const b=document.querySelector(currencyControls);if(b)choose(b.dataset.homeCurrency||b.dataset.currency||b.dataset.hlCurrency);});
  document.querySelectorAll('[data-home-currency],.curr-btn[data-currency],[data-hl-currency]').forEach(b=>observer.observe(b,{attributes:true,attributeFilter:['class','aria-pressed']}));
  window.addEventListener('message',e=>{
    if(e.source!==frame.contentWindow||e.origin!=='null'||!e.data)return;
    if(e.data.type==='lg-shared-ticker-init'){post();return;}
    if(e.data.type!=='lg-shared-ticker-status'||e.data.currency!==currency)return;
    const {coins,stale,snapshot}=e.data;
    if(!Number.isInteger(coins)||coins<0||coins>8||typeof stale!=='boolean')return;
    reported=true;clearTimeout(watchdog);
    if(snapshot&&coins>0)saveCache(currency,snapshot);
    source.dataset.status=coins>0&&!stale?'ready':coins>0?'stale':'error';
    status.textContent=coins>0?coins+'/8 CoinGecko market snapshots'+(stale?' (stale)':' loaded'):'Market feed temporarily unavailable; retrying';
  });
  updateLabel();motion();loadFrame();
})();
