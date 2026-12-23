(() => {
 'use strict';
 // Sandbox sessionStorage is inaccessible: use isolated memory only, never access app storage.
 try{void sessionStorage.length}catch{
  const cache=new Map();
  Object.defineProperty(window,'sessionStorage',{value:{get length(){return cache.size},getItem:k=>cache.get(String(k))??null,setItem:(k,v)=>cache.set(String(k),String(v)),removeItem:k=>cache.delete(String(k)),clear:()=>cache.clear(),key:i=>Array.from(cache.keys())[i]??null}});
 }
 const q=new URLSearchParams(location.search),currency=q.get('currency')==='cad'?'cad':'usd';
 let paused=q.get('paused')==='true'||matchMedia('(prefers-reduced-motion:reduce)').matches;
 const widget=document.querySelector('gecko-coin-price-marquee-widget');
 widget.setAttribute('initial-currency',currency);
 const status=document.querySelector('.fg-status'),begin=Date.now();
 let last=-1;
 const contents=()=>widget.shadowRoot||widget;
 function updateMotion(){
  const root=contents();
  if(!root.querySelector('.gecko-marquee'))return;
  let style=root.querySelector('style[data-lg-motion]');
  if(!style){style=document.createElement('style');style.dataset.lgMotion='1';root.append(style);}
  style.textContent=paused?'.gecko-marquee *, .gecko-marquee { animation-play-state:paused!important; }':'';
 }
 window.addEventListener('message',e=>{
  if(e.source!==parent||!e.data||e.data.type!=='lg-ticker-motion'||typeof e.data.paused!=='boolean')return;
  paused=e.data.paused;updateMotion();
 });
 function report(){
  const root=contents();
  const coins=new Set(Array.from(root.querySelectorAll('.gecko-marquee-item img[alt]')).map(n=>n.alt)).size;
  const priceCount=root.querySelectorAll('.gecko-marquee-item .gecko-price').length;
  if(coins>0&&priceCount>=coins){status.hidden=true;updateMotion();if(last!==coins){last=coins;parent.postMessage({type:'lg-ticker-ready',currency,coins:Math.min(8,coins)},'*');}}
  else if(Date.now()-begin>15000){status.hidden=false;status.textContent='Market snapshots unavailable';if(last!==0){last=0;parent.postMessage({type:'lg-ticker-ready',currency,coins:0},'*');}}
 }
 const timer=setInterval(report,500);setTimeout(()=>{report();clearInterval(timer)},25000);
 report();
})();