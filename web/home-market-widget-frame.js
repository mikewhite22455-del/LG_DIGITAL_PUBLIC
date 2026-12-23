(() => {
  'use strict';
  // The opaque sandbox can't read any real sessionStorage. This isolated in-memory cache is
  // intentionally private to its document, solely to satisfy the official widget's cache interface.
  try { void sessionStorage.length; } catch {
    const memory = new Map();
    Object.defineProperty(window, 'sessionStorage', {value: {
      get length(){return memory.size;}, getItem:k=>memory.get(String(k))??null,
      setItem:(k,v)=>memory.set(String(k),String(v)), removeItem:k=>memory.delete(String(k)),
      clear:()=>memory.clear(), key:i=>Array.from(memory.keys())[i]??null
    }});
  }
  const start=Date.now();
  let prev='';
  function report(){
    let count=0;
    document.querySelectorAll('.gecko-tile').forEach(tile=>{
      const widget=tile.querySelector('gecko-coin-price-chart-widget');
      const ready=!!(widget.shadowRoot||widget).querySelector('svg.highcharts-root path.highcharts-graph');
      const waiting=tile.querySelector('.waiting');
      if(ready){count++;waiting.hidden=true;}
      else if(Date.now()-start>20_000){
        waiting.hidden=false;
        if(waiting.firstChild.nodeValue!=='Chart unavailable. ') waiting.firstChild.nodeValue='Chart unavailable. ';
      }
    });
    const height=Math.ceil(document.body.getBoundingClientRect().height)+1;
    const key=count+':'+height;
    if(key!==prev){prev=key;parent.postMessage({type:'lg-market-widgets',count,height},'*');}
  }
  const observer=new ResizeObserver(report);
  observer.observe(document.body);
  const timer=setInterval(report,1000);
  setTimeout(()=>{report();clearInterval(timer);},30000);
  window.addEventListener('resize',report);
  report();
})();