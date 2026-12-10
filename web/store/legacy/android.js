const menuButton=document.querySelector('.menu-toggle');
const mainNav=document.querySelector('.nav');
function closeMenu(){if(!menuButton||!mainNav)return;menuButton.setAttribute('aria-expanded','false');mainNav.classList.remove('open');}
menuButton?.addEventListener('click',()=>{const open=menuButton.getAttribute('aria-expanded')!=='true';menuButton.setAttribute('aria-expanded',String(open));mainNav.classList.toggle('open',open);});
mainNav?.querySelectorAll('a').forEach(link=>link.addEventListener('click',closeMenu));
document.addEventListener('keydown',event=>{if(event.key==='Escape')closeMenu();});
document.querySelectorAll('[data-tab-group]').forEach(group=>{
  const tabs=[...group.querySelectorAll('[role=tab]')];
  const panels=[...group.querySelectorAll('[role=tabpanel]')];
  function activate(tab,focus=false){tabs.forEach(item=>{const selected=item===tab;item.setAttribute('aria-selected',String(selected));item.tabIndex=selected?0:-1;});panels.forEach(panel=>panel.hidden=panel.id!==tab.getAttribute('aria-controls'));if(focus)tab.focus();group.dispatchEvent(new CustomEvent('tabchange',{detail:{index:tabs.indexOf(tab)}}));}
  tabs.forEach((tab,index)=>{tab.addEventListener('click',()=>activate(tab));tab.addEventListener('keydown',event=>{let next=index;if(event.key==='ArrowRight'||event.key==='ArrowDown')next=(index+1)%tabs.length;else if(event.key==='ArrowLeft'||event.key==='ArrowUp')next=(index-1+tabs.length)%tabs.length;else if(event.key==='Home')next=0;else if(event.key==='End')next=tabs.length-1;else return;event.preventDefault();activate(tabs[next],true);});});
  if(group.hasAttribute('data-tour')){
    let current=0;const previous=document.querySelector('[data-tour-prev]');const next=document.querySelector('[data-tour-next]');const progress=document.querySelector('[data-tour-progress]');
    function update(index){current=index;previous.disabled=current===0;next.disabled=current===tabs.length-1;progress.textContent=`${current+1} of ${tabs.length}`;}
    group.addEventListener('tabchange',event=>update(event.detail.index));
    previous?.addEventListener('click',()=>{if(current>0)activate(tabs[current-1]);});
    next?.addEventListener('click',()=>{if(current<tabs.length-1)activate(tabs[current+1]);});
    update(0);
  }
});
// Preserve links shared from the previous site while using normal page anchors.
const anchorAliases={platform:'features',membership:'download','get-app':'download',help:'faq',research:'features',markets:'features',advisor:'features',mining:'labs','adaptive-trader':'features',home:'top'};
function resolveLegacyAnchor(){const key=location.hash.slice(1);if(key==='store'){location.replace('/store/');return;}if(key==='membership'||key==='plans'){location.replace('/membership.html');return;}const target=anchorAliases[key];if(target){history.replaceState(null,'','#'+target);document.getElementById(target)?.scrollIntoView();}}
window.addEventListener('hashchange',resolveLegacyAnchor);
resolveLegacyAnchor();
