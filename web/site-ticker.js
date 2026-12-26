(() => {
  'use strict';
  if (document.querySelector('[data-lg-shared-ticker]')) return;
  // Hashcade retains an opaque sandbox and frame-src 'none'. Its explicit mode
  // shares the same rendering but reads only the fixed public quote endpoint.
  const isolated=document.body.hasAttribute('data-lg-ticker-isolated');
  const bar = document.querySelector('.ticker-bar') || document.createElement('section');
  if (!bar.isConnected) document.body.prepend(bar);
  bar.classList.add('ticker-bar','lg-shared-market-ticker');
  bar.dataset.lgSharedTicker='1'; bar.removeAttribute('data-live');
  const inner = document.createElement('div'); inner.className='ticker-inner lg-shared-ticker-inner';
  const source = document.createElement(isolated?'span':'a'); source.className='ticker-pill lg-ticker-source';
  if(!isolated){source.href='https://www.coingecko.com/en/widgets'; source.target='_blank'; source.rel='noopener noreferrer';}
  const dot=document.createElement('span'); dot.className='lg-ticker-dot'; dot.setAttribute('aria-hidden','true');
  const label=document.createElement('span'); label.className='lg-ticker-currency'; source.append(dot,label);
  const frame=document.createElement('iframe'); frame.title='CoinGecko coin prices and 24-hour price changes';
  frame.className='lg-ticker-frame'; frame.hidden=true;frame.setAttribute('aria-hidden','true');frame.tabIndex=-1;frame.setAttribute('sandbox','allow-scripts'); frame.setAttribute('referrerpolicy','no-referrer');
  // The isolated iframe supplies validated public data only. It is never painted.
  // Draw the single ticker in the dark parent document, including loading/errors.
  const viewport=document.createElement('div');viewport.className='lg-ticker-viewport';viewport.tabIndex=0;viewport.setAttribute('aria-label','Scrollable public market quotes');
  const track=document.createElement('div');track.className='lg-ticker-marquee';
  const visibleNote=document.createElement('span');visibleNote.className='lg-ticker-note';
  const ageBadge=document.createElement('span');ageBadge.className='lg-ticker-age';ageBadge.textContent='STALE';ageBadge.hidden=true;
  viewport.append(track,visibleNote,ageBadge);
  const pause=document.createElement('button'); pause.type='button'; pause.className='lg-ticker-pause';
  const status=document.createElement('span'); status.className='lg-ticker-status'; status.setAttribute('role','status');
  inner.append(source,viewport,pause,status);if(!isolated)inner.append(frame);bar.replaceChildren(inner);

  const validCurrency=v=>v==='cad'||v==='usd';
  // Ticker currency is a display preference, not a catalog price or mining calculation.
  // Use one homepage-default currency and reuse the sanitized quote cache on navigation.
  const preferenceKey='lg-public-ticker-display-currency-v1';
  function currencyFromPage(){
    const query=new URLSearchParams(location.search).get('displayCurrency')?.toLowerCase();
    if(validCurrency(query))return query;
    if(!isolated){try{const saved=sessionStorage.getItem(preferenceKey);if(validCurrency(saved))return saved;}catch{}}
    return 'usd';
  }
  let currency=currencyFromPage(),paused=matchMedia('(prefers-reduced-motion:reduce)').matches,reported=false,tries=0,watchdog;
  const names=new Set(['BTC','ETH','SOL','KAS','LTC','DOGE','ADA','XRP']);
  const cacheKey=c=>'lg-public-market-ticker-v2:'+c;
  const isolatedCache=new Map();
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
  function getCache(c){if(isolated)return sanitizeSnapshot(isolatedCache.get(c));try{return sanitizeSnapshot(JSON.parse(sessionStorage.getItem(cacheKey(c))||'null'));}catch{return null;}}
  function saveCache(c,s){const safe=sanitizeSnapshot(s);if(!safe)return;if(isolated){isolatedCache.set(c,safe);return;}try{sessionStorage.setItem(cacheKey(c),JSON.stringify(safe));}catch{}}
  const icons={BTC:'coin_btc.png',ETH:'coin_eth.png',SOL:'coin_sol.png',KAS:'coin_kas.svg',LTC:'coin_ltc.png',DOGE:'coin_doge.png',ADA:'coin_ada.png',XRP:'coin_xrp.png'};
  const num=(v,d)=>v.toLocaleString('en-CA',{minimumFractionDigits:d,maximumFractionDigits:d});
  function note(message){track.replaceChildren();track.dataset.signature='';visibleNote.textContent=message;visibleNote.hidden=false;ageBadge.hidden=true;}
  function render(s,stale){
    const signature=currency+'|'+s.coins.map(c=>[c.symbol,c.price,c.change].join(':')).join('|');
    if(track.dataset.signature!==signature){
      track.dataset.signature=signature;track.replaceChildren();
      for(let rep=0;rep<2;rep++){
        const group=document.createElement('div');group.className='lg-ticker-group';if(rep)group.setAttribute('aria-hidden','true');
        for(const c of s.coins){
          const item=document.createElement('span');item.className='lg-ticker-quote';
          const img=document.createElement('img');img.src='/assets/coins/'+icons[c.symbol];img.alt='';img.width=23;img.height=23;img.addEventListener('error',()=>img.remove(),{once:true});
          const sym=document.createElement('strong');sym.textContent=c.symbol;
          const price=document.createElement('span');price.className='lg-ticker-quote-price';price.textContent='$'+num(c.price,c.price<.1?5:c.price<1?4:2);
          const change=document.createElement('span');change.className=c.change===null?'':c.change>=0?'lg-ticker-up':'lg-ticker-down';change.textContent=c.change===null?'N/A':(c.change>=0?'▲ +':'▼ ')+num(c.change,2)+'%';
          item.append(img,sym,price,change);group.append(item);
        }track.append(group);
      }
      track.style.animation='none';void track.offsetWidth;track.style.removeProperty('animation');track.style.setProperty('--duration',Math.max(28,track.scrollWidth/2/43)+'s');
    }visibleNote.hidden=true;ageBadge.hidden=!stale;
  }
  function post(){if(isolated)return;frame.contentWindow?.postMessage({type:'lg-shared-ticker-settings',currency,paused,snapshot:getCache(currency)},'*');}
  function updateLabel(){label.textContent=currency.toUpperCase()+' · 24H'; source.setAttribute('aria-label','CoinGecko '+currency.toUpperCase()+' 24-hour market snapshots');bar.setAttribute('aria-label','CoinGecko public spot prices in '+currency.toUpperCase()+', 24-hour price changes');}
  function motion(){bar.dataset.paused=String(paused);pause.textContent='';pause.setAttribute('aria-pressed',String(paused));pause.setAttribute('aria-label',paused?'Resume ticker movement':'Pause ticker movement');post();}
  function choose(v){v=String(v).toLowerCase();if(!validCurrency(v))return;if(!isolated){try{sessionStorage.setItem(preferenceKey,v);}catch{}}if(v===currency)return;currency=v;updateLabel();source.dataset.status='loading';status.textContent='Loading '+currency.toUpperCase()+' CoinGecko market snapshots';note(status.textContent);if(isolated)refreshIsolated();else post();}
  function loadFrame(){reported=false;source.dataset.status='loading';status.textContent='Connecting CoinGecko market snapshots';note(status.textContent);frame.src='/site-ticker-widget?currency='+currency+'&paused='+paused+'&v=20261224-dark-1&attempt='+tries;clearTimeout(watchdog);watchdog=setTimeout(()=>{if(reported)return;if(tries++<1){loadFrame();return;}source.dataset.status='error';status.textContent='Ticker could not connect; reload to retry';note(status.textContent);},22000);}

  // Same eight CoinGecko spot markets as the hidden widget, but no frame,
  // external script, storage, account data or arbitrary URL in isolated arcade.
  const directIds=[['bitcoin','BTC'],['ethereum','ETH'],['solana','SOL'],['kaspa','KAS'],['litecoin','LTC'],['dogecoin','DOGE'],['cardano','ADA'],['ripple','XRP']];
  let directTimer,directAbort,directSequence=0;
  function renderIsolated(snapshot,stale){
    const safe=sanitizeSnapshot(snapshot);if(!safe)return false;
    render(safe,stale);source.dataset.status=stale?'stale':'ready';
    status.textContent=safe.coins.length+'/8 CoinGecko market snapshots'+(stale?' (stale)':' loaded');
    return true;
  }
  async function refreshIsolated(){
    clearTimeout(directTimer);
    if(document.hidden){directTimer=setTimeout(refreshIsolated,60000);return;}
    directAbort?.abort();directAbort=new AbortController();const controller=directAbort,request=++directSequence,current=currency;
    const timeout=setTimeout(()=>controller.abort(),12000);let delay=300000;
    try{
      const params=new URLSearchParams({vs_currency:current,ids:directIds.map(c=>c[0]).join(','),per_page:'8',sparkline:'false',price_change_percentage:'24h'});
      const response=await fetch('https://api.coingecko.com/api/v3/coins/markets?'+params,{method:'GET',credentials:'omit',cache:'no-store',redirect:'error',referrerPolicy:'no-referrer',signal:controller.signal});
      if(!response.ok)throw Error('feed');const text=await response.text();if(text.length>200000)throw Error('oversized feed');const rows=JSON.parse(text);
      if(request!==directSequence||current!==currency)return;if(!Array.isArray(rows)||rows.length>16)throw Error('data');
      const coins=directIds.flatMap(([id,symbol])=>{
        const r=rows.find(item=>item?.id===id&&typeof item.symbol==='string'&&item.symbol.toUpperCase()===symbol);
        if(!r||!Number.isFinite(r.current_price)||r.current_price<=0||r.current_price>1e12)return [];
        const ts=Date.parse(r.last_updated);if(!Number.isFinite(ts)||Date.now()-ts< -120000||Date.now()-ts>=1800000)return [];
        const v=r.price_change_percentage_24h,change=Number.isFinite(v)&&v>=-100&&v<1e8?v:null;
        return [{symbol,price:r.current_price,change,image:'',ts}];
      });
      const safe=sanitizeSnapshot({at:Date.now(),coins});if(!safe)throw Error('data');
      saveCache(current,safe);renderIsolated(safe,Math.max(...safe.coins.map(c=>Date.now()-c.ts))>420000);
      if(coins.length<8)delay=60000;
    }catch{
      if(request!==directSequence||current!==currency)return;delay=60000;
      if(!renderIsolated(getCache(current),true)){source.dataset.status='error';status.textContent='Market feed temporarily unavailable; retrying';note(status.textContent);}
    }finally{clearTimeout(timeout);if(request===directSequence&&current===currency)directTimer=setTimeout(refreshIsolated,delay);}
  }
  function startIsolated(){
    source.dataset.status='loading';status.textContent='Connecting CoinGecko market snapshots';note(status.textContent);
    document.addEventListener('visibilitychange',()=>{if(!document.hidden){const cached=getCache(currency);if(!cached||Date.now()-cached.at>=300000)refreshIsolated();}});
    refreshIsolated();
  }

  if(!isolated)frame.addEventListener('load',post);
  pause.addEventListener('click',()=>{paused=!paused;motion();});
  document.addEventListener('click',e=>{const b=e.target.closest?.('[data-home-currency],.curr-btn[data-currency],[data-hl-currency]');if(b)choose(b.dataset.homeCurrency||b.dataset.currency||b.dataset.hlCurrency);},true);
  window.addEventListener('lg-ticker-currency',e=>choose(e.detail));
  // Only explicit display choices update the shared preference. A page's initial
  // CAD calculator state or an asynchronous redraw must not silently switch it.
  if(!isolated)window.addEventListener('message',e=>{
    if(e.source!==frame.contentWindow||e.origin!=='null'||!e.data)return;
    if(e.data.type==='lg-shared-ticker-init'){post();return;}
    if(e.data.type!=='lg-shared-ticker-status'||e.data.currency!==currency)return;
    const {coins,stale,snapshot}=e.data;
    if(!Number.isInteger(coins)||coins<0||coins>8||typeof stale!=='boolean')return;
    reported=true;clearTimeout(watchdog);
    const safe=coins>0?sanitizeSnapshot(snapshot):null;
    if(safe&&safe.coins.length===coins){
      saveCache(currency,safe);render(safe,stale);
      source.dataset.status=stale?'stale':'ready';
      status.textContent=coins+'/8 CoinGecko market snapshots'+(stale?' (stale)':' loaded');
    }else{source.dataset.status='error';status.textContent='Market feed temporarily unavailable; retrying';note(status.textContent);}

  });
  updateLabel();motion();if(isolated)startIsolated();else loadFrame();
})();
