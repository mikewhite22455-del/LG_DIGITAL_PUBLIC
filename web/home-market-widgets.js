(() => {
  'use strict';
  const panel=document.querySelector('[data-gecko-market-widgets]');
  if(!panel)return;
  const frame=panel.querySelector('#market-widget-frame');
  const status=panel.querySelector('#market-status'),button=panel.querySelector('#refresh');
  const readOnly=panel.hasAttribute('data-market-read-only');
  const publicPicker=readOnly&&panel.hasAttribute('data-market-public-picker');
  const cadence=300_000, minManual=120_000, maxWait=25_000;
  let lastLoad=0,inView=false,chartCount=0,selectedCoin="bitcoin",timeout=null,buttonClock=null;
  const now=()=>Date.now();
  const buttonState=()=>{if(button)button.disabled=lastLoad>0&&now()-lastLoad<minManual;};
  function load(force=false){
    if(document.hidden||(!force&&!inView))return;
    if(lastLoad&&now()-lastLoad<(force?minManual:cadence))return;
    lastLoad=now();chartCount=0;buttonState();
    status.textContent='Loading selected CAD chart…';
    clearTimeout(timeout);
    frame.src=frame.dataset.src+'?refresh='+lastLoad+'&coin='+encodeURIComponent(selectedCoin)+(publicPicker?'&view=public-picker':readOnly?'&view=readonly':'');
    timeout=setTimeout(()=>{
      status.textContent=chartCount===1?'CoinGecko chart loaded · Auto-refresh every 5 minutes':'Selected chart unavailable · Open market or retry shortly';
    },maxWait);
  }
  window.addEventListener('message',event=>{
    if(event.source!==frame.contentWindow||event.origin!=='null'||!event.data||event.data.type!=='lg-market-widgets')return;
    const {count,height,coin}=event.data;
    if(!Number.isInteger(count)||count<0||count>1||!Number.isFinite(height)||height<0||height>2500)return;
    if(typeof coin!=='string'||!/^[-a-z0-9]{1,100}$/.test(coin))return;
    selectedCoin=coin;chartCount=count;
    if(height>200)frame.style.height=Math.ceil(height)+'px';
    if(count===1){clearTimeout(timeout);status.textContent='CoinGecko chart loaded · Auto-refresh every 5 minutes';}else{status.textContent='Loading selected CAD chart…';clearTimeout(timeout);timeout=setTimeout(()=>{if(!chartCount)status.textContent='Selected chart unavailable · Open market or retry shortly';},maxWait);}
  });
  const observe=new IntersectionObserver(entries=>{inView=entries.some(x=>x.isIntersecting);if(inView)load();},{rootMargin:'250px'});
  observe.observe(panel);
  if(button&&!readOnly)button.addEventListener('click',()=>load(true));
  buttonClock=setInterval(()=>{buttonState();load();},1000);
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)load();});
  window.addEventListener('pagehide',event=>{if(!event.persisted){clearInterval(buttonClock);clearTimeout(timeout);observe.disconnect();}});
})();