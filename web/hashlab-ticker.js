(() => {
  'use strict';
  if(document.querySelector('[data-lg-shared-ticker]'))return;
  const bar=document.createElement('section');bar.className='ticker-bar lg-shared-market-ticker';bar.dataset.lgSharedTicker='1';
  document.body.prepend(bar);
  const inner=document.createElement('div');inner.className='ticker-inner lg-shared-ticker-inner';
  const source=document.createElement('a');source.className='ticker-pill lg-ticker-source';source.href='https://www.coingecko.com/en/widgets';source.target='_blank';source.rel='noopener noreferrer';
  const dot=document.createElement('span');dot.className='lg-ticker-dot';dot.setAttribute('aria-hidden','true');
  const label=document.createElement('span');label.className='lg-ticker-currency';source.append(dot,label);
  const frame=document.createElement('iframe');frame.title='CoinGecko public prices and 24-hour changes';frame.className='lg-ticker-frame';frame.setAttribute('sandbox','allow-scripts');frame.setAttribute('referrerpolicy','no-referrer');
  const pause=document.createElement('button');pause.type='button';pause.className='lg-ticker-pause';
  const status=document.createElement('span');status.className='lg-ticker-status';status.setAttribute('role','status');
  inner.append(source,frame,pause,status);bar.append(inner);
  let currency=document.querySelector('[data-hl-currency][aria-pressed=true]')?.dataset.hlCurrency==='USD'?'usd':'cad';
  let paused=matchMedia('(prefers-reduced-motion:reduce)').matches,watchdog,reported=false,retries=0;
  const post=()=>frame.contentWindow?.postMessage({type:'lg-hashlab-ticker-settings',currency,paused},'*');
  const setLabel=()=>{label.textContent=currency.toUpperCase()+' · 24H';source.setAttribute('aria-label','CoinGecko '+currency.toUpperCase()+' 24-hour market snapshots');bar.setAttribute('aria-label','CoinGecko market snapshots in '+currency.toUpperCase());};
  const motion=()=>{pause.textContent=paused?'▶':'⏸';pause.setAttribute('aria-pressed',String(paused));pause.setAttribute('aria-label',paused?'Resume ticker movement':'Pause ticker movement');post();};
  const pick=value=>{value=String(value).toLowerCase();if(!['usd','cad'].includes(value)||value===currency)return;currency=value;setLabel();source.dataset.status='loading';status.textContent='Loading '+currency.toUpperCase()+' market snapshots';post();};
  document.addEventListener('click',e=>{const button=e.target.closest?.('[data-hl-currency]');if(button)pick(button.dataset.hlCurrency);});
  window.addEventListener('lg-ticker-currency',e=>pick(e.detail));
  pause.addEventListener('click',()=>{paused=!paused;motion();});
  frame.addEventListener('load',post);
  window.addEventListener('message',e=>{
    if(e.source!==frame.contentWindow||e.origin!=='null'||e.data?.type!=='lg-hashlab-ticker-status'||e.data.currency!==currency)return;
    const {coins,stale}=e.data;if(!Number.isInteger(coins)||coins<0||coins>8||typeof stale!=='boolean')return;
    reported=true;clearTimeout(watchdog);source.dataset.status=coins>0&&!stale?'ready':coins>0?'stale':'error';
    status.textContent=coins>0?coins+'/8 CoinGecko market snapshots'+(stale?' (stale)':' loaded'):'Market feed temporarily unavailable; retrying';
  });
  setLabel();source.dataset.status='loading';status.textContent='Connecting CoinGecko market snapshots';motion();
  function loadFrame(){reported=false;frame.src='/hashlab-ticker-widget.html?currency='+currency+'&paused='+paused+'&attempt='+retries;clearTimeout(watchdog);watchdog=setTimeout(()=>{if(reported)return;if(retries++<1){loadFrame();return;}source.dataset.status='error';status.textContent='Market ticker could not connect. Reload Hashrate Lab to retry.';},22000);}
  loadFrame();
})();
