(() => {
  'use strict';
  const ids=[['bitcoin','BTC'],['ethereum','ETH'],['solana','SOL'],['kaspa','KAS'],['litecoin','LTC'],['dogecoin','DOGE'],['cardano','ADA'],['ripple','XRP']];
  const q=new URLSearchParams(location.search),by=id=>document.getElementById(id);
  let currency=q.get('currency')==='cad'?'cad':'usd',paused=q.get('paused')==='true'||matchMedia('(prefers-reduced-motion:reduce)').matches;
  let seq=0,timer,controller,started=false;const cache=new Map();
  const report=(coins,stale,snapshot=null)=>parent.postMessage({type:'lg-shared-ticker-status',currency,coins,stale,snapshot},'*');
  function imageURL(value){try{const u=new URL(value);return u.protocol==='https:'&&['coin-images.coingecko.com','assets.coingecko.com'].includes(u.hostname)&&!u.username&&!u.password&&!u.port&&!u.hash&&u.pathname.startsWith('/coins/images/')&&u.href.length<1024?u.href:'';}catch{return '';}}
  const validTime=t=>Number.isFinite(t)&&Date.now()-t>=-120000&&Date.now()-t<1800000;
  const validPrice=p=>Number.isFinite(p)&&p>0&&p<=1e12;
  const changeValue=c=>Number.isFinite(c)&&c>=-100&&c<1e8?c:null;
  function cachedSnapshot(s){if(!s||!validTime(s.at)||!Array.isArray(s.coins)||s.coins.length<1||s.coins.length>8)return null;const coins=ids.flatMap(([,symbol])=>{const c=s.coins.find(item=>item?.symbol===symbol);if(!c||!validPrice(c.price)||!validTime(c.ts))return [];return [{symbol,price:c.price,change:changeValue(c.change),image:imageURL(c.image),ts:c.ts}];});return coins.length?{at:s.at,coins}:null;}
  function normalize(rows){if(!Array.isArray(rows)||rows.length>16)return [];return ids.flatMap(([id,symbol])=>{const r=rows.find(item=>item?.id===id&&String(item.symbol).toUpperCase()===symbol);if(!r||!validPrice(r.current_price))return [];const ts=Date.parse(r.last_updated);if(!validTime(ts))return [];return [{symbol,price:r.current_price,change:changeValue(r.price_change_percentage_24h),image:imageURL(r.image),ts}];});}
  const num=(v,d)=>v.toLocaleString('en-CA',{minimumFractionDigits:d,maximumFractionDigits:d});
  function render(s,stale=false){
    const track=by('track'),signature=currency+'|'+s.coins.map(c=>[c.symbol,c.price,c.change,c.image].join(':')).join('|');
    if(track.dataset.signature!==signature){
      track.dataset.signature=signature;track.replaceChildren();
      for(let rep=0;rep<2;rep++){
        const group=document.createElement('div');group.className='group';if(rep)group.setAttribute('aria-hidden','true');
        for(const c of s.coins){
          const item=document.createElement('div');item.className='quote';
          if(c.image){const image=document.createElement('img');image.src=c.image;image.alt='';image.referrerPolicy='no-referrer';image.addEventListener('error',()=>image.remove(),{once:true});item.append(image);}
          const symbol=document.createElement('span');symbol.className='symbol';symbol.textContent=c.symbol;
          const price=document.createElement('span');price.className='price';price.textContent='$'+num(c.price,c.price<0.1?5:c.price<1?4:2);
          const change=document.createElement('span');change.className=c.change===null?'':c.change>=0?'up':'down';change.textContent=c.change===null?'N/A':(c.change>=0?'▲ +':'▼ ')+num(c.change,2)+'%';
          item.append(symbol,price,change);group.append(item);
        }
        track.append(group);
      }
      track.style.animation='none';void track.offsetWidth;track.style.removeProperty('animation');track.style.setProperty('--duration',Math.max(28,track.scrollWidth/2/43)+'s');
    }
    const age=Math.max(...s.coins.map(c=>(Date.now()-c.ts)/1000));stale=stale||age>420;by('note').hidden=true;by('age').hidden=!stale;report(s.coins.length,stale,s);
  }
  function displayCache(failed=false){const s=cachedSnapshot(cache.get(currency));if(s){render(s,failed);return true;}return false;}
  function showUnavailable(){by('track').replaceChildren();by('track').dataset.signature='';by('age').hidden=true;by('note').hidden=false;by('note').textContent='Market quotes temporarily unavailable · retrying';report(0,false);}
  async function refresh(){
    clearTimeout(timer);if(document.hidden){timer=setTimeout(refresh,60000);return;}
    controller?.abort();controller=new AbortController();const activeController=controller,signal=activeController.signal,current=currency,request=++seq;
    let delay=300000;const timeout=setTimeout(()=>activeController.abort(),12000);
    try{
      const params=new URLSearchParams({vs_currency:current,ids:ids.map(c=>c[0]).join(','),per_page:'8',sparkline:'false',price_change_percentage:'24h'});
      const r=await fetch('https://api.coingecko.com/api/v3/coins/markets?'+params,{credentials:'omit',referrerPolicy:'no-referrer',signal});
      if(!r.ok)throw Error('feed');const coins=normalize(await r.json());if(request!==seq||current!==currency)return;if(!coins.length)throw Error('data');
      const snapshot={at:Date.now(),coins};cache.set(current,snapshot);render(snapshot);if(coins.length<8)delay=60000;
    }catch{if(request!==seq||current!==currency)return;delay=60000;if(!displayCache(true))showUnavailable();}
    finally{clearTimeout(timeout);if(request===seq&&current===currency)timer=setTimeout(refresh,delay);}
  }
  function startOrRestore(snapshot){
    const s=cachedSnapshot(snapshot);
    if(s&&(!cache.get(currency)||cache.get(currency).at<s.at))cache.set(currency,s);
    const shown=displayCache(),local=cachedSnapshot(cache.get(currency));
    // Across pages, reuse public quotes for up to five minutes and never reuse a different currency.
    const age=local?Date.now()-local.at:Infinity,marketAge=local?Math.max(...local.coins.map(c=>Date.now()-c.ts)):Infinity;
    if(shown&&local.coins.length===8&&age<300000&&marketAge<=420000)timer=setTimeout(refresh,Math.max(1000,300000-age));
    else refresh();
  }
  function settings(c,p,s){
    paused=p;document.body.classList.toggle('paused',paused);
    if(started&&c===currency)return;
    started=true;clearTimeout(timer);controller?.abort();seq++;currency=c;
    by('track').replaceChildren();by('track').dataset.signature='';by('age').hidden=true;by('note').hidden=false;by('note').textContent='Loading '+currency.toUpperCase()+' market snapshots…';startOrRestore(s);
  }
  window.addEventListener('message',e=>{if(e.source!==parent||e.data?.type!=='lg-shared-ticker-settings'||!['cad','usd'].includes(e.data.currency)||typeof e.data.paused!=='boolean')return;settings(e.data.currency,e.data.paused,e.data.snapshot);});
  document.addEventListener('visibilitychange',()=>{if(!document.hidden&&started){const s=cachedSnapshot(cache.get(currency));if(!s||Date.now()-s.at>=300000)refresh();}});
  document.body.classList.toggle('paused',paused);
  parent.postMessage({type:'lg-shared-ticker-init'},'*');
  setTimeout(()=>{if(!started)settings(currency,paused,null);},800);
})();
