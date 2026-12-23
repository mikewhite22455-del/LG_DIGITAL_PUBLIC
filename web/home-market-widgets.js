(() => {
  'use strict';
  const panel=document.querySelector('[data-gecko-market-widgets]');
  if(!panel)return;
  const frame=panel.querySelector('#market-widget-frame');
  const status=panel.querySelector('#market-status'),button=panel.querySelector('#refresh');
  const cadence=300_000, minManual=120_000, maxWait=25_000;
  let lastLoad=0,inView=false,chartCount=0,timeout=null,buttonClock=null;
  const now=()=>Date.now();
  const buttonState=()=>{button.disabled=lastLoad>0&&now()-lastLoad<minManual;};
  function load(force=false){
    if(document.hidden||(!force&&!inView))return;
    if(lastLoad&&now()-lastLoad<(force?minManual:cadence))return;
    lastLoad=now();chartCount=0;buttonState();
    status.textContent='Loading CoinGecko CAD charts…';
    clearTimeout(timeout);
    frame.src=frame.dataset.src+'?refresh='+lastLoad;
    timeout=setTimeout(()=>{
      status.textContent=chartCount===3?'CoinGecko snapshots loaded · Auto-refresh every 5 minutes':
      chartCount?chartCount+'/3 charts loaded · Some data unavailable; retry in 5 minutes':
      'CoinGecko charts unavailable · Open the market links below; retry in 5 minutes';
    },maxWait);
  }
  window.addEventListener('message',event=>{
    if(event.source!==frame.contentWindow||event.origin!=='null'||!event.data||event.data.type!=='lg-market-widgets')return;
    const {count,height}=event.data;
    if(!Number.isInteger(count)||count<0||count>3||!Number.isFinite(height)||height<0||height>2500)return;
    chartCount=count;
    if(height>200)frame.style.height=Math.ceil(height)+'px';
    if(count===3){clearTimeout(timeout);status.textContent='CoinGecko snapshots loaded · Auto-refresh every 5 minutes';}
  });
  const observe=new IntersectionObserver(entries=>{inView=entries.some(x=>x.isIntersecting);if(inView)load();},{rootMargin:'250px'});
  observe.observe(panel);
  button.addEventListener('click',()=>load(true));
  buttonClock=setInterval(()=>{buttonState();load();},1000);
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)load();});
  window.addEventListener('pagehide',event=>{if(!event.persisted){clearInterval(buttonClock);clearTimeout(timeout);observe.disconnect();}});
})();