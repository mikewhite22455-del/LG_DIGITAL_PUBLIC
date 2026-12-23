(() => {
  'use strict';
  if(document.querySelector('[data-lg-shared-ticker]'))return;
  const bar=document.querySelector('.ticker-bar')||document.createElement('section');
  if(!bar.isConnected)document.body.prepend(bar);
  bar.classList.add('ticker-bar','lg-shared-market-ticker');bar.dataset.lgSharedTicker='1';
  bar.removeAttribute('data-live');
  const inner=document.createElement('div');inner.className='ticker-inner lg-shared-ticker-inner';
  const source=document.createElement('a');source.className='ticker-pill lg-ticker-source';
  source.href='https://www.coingecko.com/en/widgets';source.target='_blank';source.rel='noopener';
  source.title='Public market snapshots by CoinGecko, 24-hour change. Data may be delayed.';
  source.innerHTML='<span class="lg-ticker-dot" aria-hidden="true"></span><span class="lg-ticker-currency">USD · 24H</span>';
  const frame=document.createElement('iframe');frame.title='CoinGecko coin prices and 24-hour price changes';
  frame.setAttribute('sandbox','allow-scripts allow-popups allow-popups-to-escape-sandbox');
  frame.setAttribute('referrerpolicy','no-referrer');frame.className='lg-ticker-frame';
  const pause=document.createElement('button');pause.type='button';pause.className='lg-ticker-pause';pause.setAttribute('aria-label','Pause ticker movement');pause.setAttribute('aria-pressed','false');pause.textContent='Ⅱ';
  const status=document.createElement('span');status.className='lg-ticker-status';status.setAttribute('role','status');status.textContent='Connecting CoinGecko market snapshots';
  inner.append(source,frame,pause,status);bar.replaceChildren(inner);
  let currency='usd',lastLoad=0,paused=matchMedia('(prefers-reduced-motion:reduce)').matches,clock=null,delay=null,timeout=null;
  const interval=300_000;
  const currencyFromPage=()=>{
    const param=new URLSearchParams(location.search).get('displayCurrency');
    if(param==='CAD'||param==='USD')return param.toLowerCase();
    const selected=document.querySelector('[data-home-currency][aria-pressed=true],.curr-btn.active[data-currency]');
    const value=selected?.dataset.homeCurrency||selected?.dataset.currency;
    return value==='CAD'||location.pathname.startsWith('/store/')?'cad':'usd';
  };
  const updateLabel=()=>{source.querySelector('.lg-ticker-currency').textContent=currency.toUpperCase()+' · 24H';
    source.setAttribute('aria-label','CoinGecko '+currency.toUpperCase()+' 24-hour market snapshots');
    bar.setAttribute('aria-label','CoinGecko public spot market snapshots in '+currency.toUpperCase()+', 24-hour price changes');};
  function applyPause(){
    pause.textContent=paused?'▶':'Ⅱ';
    pause.setAttribute('aria-label',paused?'Resume ticker movement':'Pause ticker movement');
    pause.setAttribute('aria-pressed',String(paused));
    frame.contentWindow?.postMessage({type:'lg-ticker-motion',paused},'*');
  }
  function load(force=false){
    if(document.hidden)return;
    if(!force&&Date.now()-lastLoad<interval)return;
    lastLoad=Date.now();source.dataset.status='loading';status.textContent='Loading market snapshots';
    const query=new URLSearchParams({currency,paused:String(paused),refresh:String(lastLoad)});
    frame.src='/site-ticker-widget.html?'+query;
    clearTimeout(timeout);
    timeout=setTimeout(()=>{if(source.dataset.status!=='ready'){source.dataset.status='error';status.textContent='Market feed unavailable';}},20000);
    updateLabel();
  }
  function choose(value){
    if(value==='CAD'||value==='USD')value=value.toLowerCase();
    if(!['cad','usd'].includes(value)||value===currency)return;
    currency=value;updateLabel();clearTimeout(delay);delay=setTimeout(()=>load(true),500);
  }
  currency=currencyFromPage();updateLabel();applyPause();
  pause.addEventListener('click',()=>{paused=!paused;applyPause();});
  frame.addEventListener('load',applyPause);
  window.addEventListener('message',e=>{
    if(e.source!==frame.contentWindow||e.origin!=='null'||!e.data||e.data.type!=='lg-ticker-ready')return;
    if(e.data.currency!==currency||!Number.isInteger(e.data.coins)||e.data.coins<0||e.data.coins>8)return;
    source.dataset.status=e.data.coins>0?'ready':'error';
    status.textContent=e.data.coins>0?e.data.coins+'/8 CoinGecko market snapshots loaded':'Market feed unavailable';
    if(e.data.coins>0)clearTimeout(timeout);
    applyPause();
  });
  document.addEventListener('click',e=>{
    const button=e.target.closest?.('[data-home-currency],[data-currency].curr-btn');
    if(button)choose(button.dataset.homeCurrency||button.dataset.currency);
  },true);
  window.addEventListener('lg-ticker-currency',e=>choose(e.detail));
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)load();});
  window.addEventListener('pageshow',()=>load());
  clock=setInterval(()=>load(),30000);
  window.addEventListener('pagehide',e=>{if(!e.persisted){clearInterval(clock);clearTimeout(timeout);clearTimeout(delay);}});
  load(true);
})();