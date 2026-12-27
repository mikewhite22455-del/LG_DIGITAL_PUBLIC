(()=>{'use strict';
if(document.getElementById('lg61-site'))return;
const here=location.pathname.replace(/\.html$/,'').replace(/\/$/,'')||'/';
const studio='https://app.lg-digital.ca/studio-v5.html';
const groups=[
 {id:'home',label:'Home',href:'/',paths:['/','/command'],sub:[['Welcome','/'],['Start Here','/how-it-works'],['Current Studio',studio+'#start']]},
 {id:'miner',label:'Adaptive Miner',href:'/hashrate-lab',paths:['/hashrate-lab'],sub:[['Live HashLab','#hashlab-payouts'],['Strategy Lab','hl-strategy-lab'],['Virtual Studio','hl-virtual-studio'],['Pool Movers','hl-movers'],['ASICs & Fleet','hl-asics']]},
 {id:'trader',label:'Adaptive Trader',href:studio+'#trader',paths:['/trading-desk'],sub:[['Adaptive Trader',studio+'#trader'],['Profit Optimizer',studio+'#optimizer'],['Paper Desk',studio+'#paper-desk'],['Public Trading Desk','/trading-desk']]},
 {id:'tools',label:'Tools & Analytics',href:'/tools',paths:['/tools','/hashcade'],sub:[['Risk Calculator','position-size'],['Canadian Tax','canadian-tax'],['Exchange Fees','exchange-fees'],['Portfolio Analytics',studio+'#analytics'],['AI Advisor',studio+'#advisor'],['HASHCADE','/hashcade']]},
 {id:'store',label:'Miner Store',href:'/store/',paths:['/miner-store','/store','/store/index'],sub:[['Shop Miners','/store/'],['Hardware ROI','/hashrate-lab#hl-asics'],['Guided Setup','/concierge'],['Store Questions','/faq']]},
 {id:'learn',label:'Learn & Account',href:'/how-it-works',paths:['/features','/how-it-works','/videos','/faq','/memberships','/concierge','/links','/share','/download','/partners','/enterprise','/privacy','/terms','/delete-account','/owner'],sub:[['Beginner Guide','/how-it-works'],['Videos','/videos'],['Memberships','/memberships'],['FAQs','/faq'],['Official Links','/links'],['Partners','/partners']]}
];
const active=groups.find(g=>g.paths.includes(here))||groups[0];
const esc=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const localSub=id=>!id.startsWith('/')&&!id.startsWith('http')&&!id.startsWith('#')&&((here==='/hashrate-lab'&&active.id==='miner')||(here==='/tools'&&active.id==='tools'));
const linkTo=(part,group=active)=>localSub(part[1])?'#'+part[1]:(part[1].startsWith('http')||part[1].startsWith('/')||part[1].startsWith('#')?part[1]:group.href+'#'+part[1]);
const nav=document.createElement('div');nav.id='lg61-site';
const mainMarkup=groups.map((g,i)=>'<a class="lg61-site-main" href="'+esc(g.href)+'" '+(g.id===active.id?'aria-current="page"':'')+'><span class="lg61-site-num">'+String(i+1).padStart(2,'0')+'</span>'+esc(g.label)+'</a>').join('');
const subMarkup=active.sub.map((s,i)=>localSub(s[1])?'<button class="lg61-site-subbtn" role="tab" type="button" aria-selected="'+(i===active.sub.findIndex(s=>localSub(s[1]))?'true':'false')+'" data-site-panel="'+esc(s[1])+'"><span class="lg61-site-num">'+String(i+1).padStart(2,'0')+'</span>'+esc(s[0])+'</button>':'<a class="lg61-site-sub" href="'+esc(linkTo(s))+'">'+esc(s[0])+'</a>').join('');
const iconSvg=(name)=>{
 const parts={
  home:'<path d="m3 9 9-7 9 7v11a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z"/>',
  miner:'<rect width="16" height="16" x="4" y="4" rx="2"/><rect width="6" height="6" x="9" y="9"/><path d="M9 1v3m6-3v3M9 20v3m6-3v3M20 9h3m-3 5h3M1 9h3m-3 5h3"/>',
  trader:'<path d="M3 3v18h18"/><path d="m7 16 4-5 3 3 6-8"/>',
  tools:'<rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/>',
  portfolio:'<path d="M3 3v18h18M8 16v-5m4 5V7m4 9v-3m4 3V5"/>',
  advisor:'<path d="m12 3 2.6 6.4L21 12l-6.4 2.6L12 21l-2.6-6.4L3 12l6.4-2.6z"/><path d="M20 2v4m-2-2h4"/>',
  more:'<path d="M4 6h16M4 12h16M4 18h16"/>',
  close:'<path d="M18 6 6 18M6 6l12 12"/>'
 };
 return '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'+(parts[name]||parts.more)+'</svg>';
};
const mobileTabs=[
 {id:'home',label:'Start',href:'/',active:active.id==='home'},
 {id:'trader',label:'Trade',href:studio+'#trader',active:active.id==='trader'},
 {id:'miner',label:'Miner',href:'/hashrate-lab',active:active.id==='miner'},
 {id:'portfolio',label:'Portfolio',href:studio+'#analytics',active:false},
 {id:'advisor',label:'AI',href:studio+'#advisor',active:false}
];
nav.innerHTML='<div class="lg61-site-rail"><div class="lg61-site-right"><button type="button" data-site-open="guide" aria-label="Open beginner guide">Start Here</button><button type="button" data-site-open="search" aria-label="Find a feature">Find</button><button type="button" data-site-open="menu" aria-label="Open menu">'+iconSvg('more')+'</button></div></div><nav class="lg61-site-track" aria-label="Six main navigation groups">'+mainMarkup+'</nav>'+(active.id==='home'?'':'<nav class="lg61-site-subtrack" aria-label="'+esc(active.label)+' sub-tabs">'+subMarkup+'</nav>')+'<nav class="lg61-site-bottom" aria-label="Mobile navigation">'+mobileTabs.map(g=>'<a href="'+esc(g.href)+'" '+(g.active?'aria-current="page"':'')+'><span aria-hidden="true">'+iconSvg(g.id)+'</span><small>'+esc(g.label)+'</small></a>').join('')+'</nav><div class="lg61-site-shade" hidden><section class="lg61-site-panel" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="lg61-site-title"><header><div><small>LG DIGITAL | CURRENT VERSION</small><h2 id="lg61-site-title">Explore</h2></div><button type="button" aria-label="Close overlay" data-site-close>'+iconSvg('close')+'</button></header><div id="lg61-site-body"></div></section></div>';
function placeNav(){
 const shouldMobile=window.matchMedia('(max-width:980px)').matches;
 const mobileHead=document.querySelector('.mobile-head');
 const desktopHead=document.querySelector('body > header')||document.querySelector('header.topbar');
 if(shouldMobile && mobileHead){mobileHead.insertAdjacentElement('afterend',nav);}
 else if(desktopHead){desktopHead.insertAdjacentElement('afterend',nav);}
 else{document.body.insertBefore(nav,document.body.firstChild);}
}
placeNav();
window.matchMedia('(max-width:980px)').addEventListener('change',placeNav);
document.body.classList.add('lg61-site-active');
const shade=nav.querySelector('.lg61-site-shade'),panel=nav.querySelector('.lg61-site-panel'),body=nav.querySelector('#lg61-site-body'),title=nav.querySelector('#lg61-site-title');
let previousFocus=null;let oldOverflow='';
const routes=[
 ['Start Here','Current guided walkthrough',studio+'#start'],['Adaptive Miner','Live HashLab monitoring and pool comparison','/hashrate-lab'],
 ['Adaptive Trader','Current portfolio, scanner and paper desk',studio+'#trader'],['Analytics & Backtest','Charts, scanner and portfolio',studio+'#analytics'],
 ['AI Advisor','Market research and guidance',studio+'#advisor'],['Free Calculators','Position sizing, taxes and fees','/tools'],
 ['Mining Lab','Current website pool and hardware calculators','/hashrate-lab'],['Miner Store','Current website hardware listings','/store/'],
 ['Learn & Account','Memberships, guides and official links','/how-it-works'],['Memberships','Current plans','/memberships'],
 ['HASHCADE','Free-play mining games','/hashcade'],['Official Links','Company social profiles','/links'],['Help & Support','Frequently asked questions','/faq']
];
const cards=list=>'<div class="lg61-site-cards">'+list.map(p=>'<a href="'+esc(p[2])+'"><strong>'+esc(p[0])+' &#8599;</strong><small>'+esc(p[1])+'</small></a>').join('')+'</div>';
function open(kind,opener){
 previousFocus=opener||document.activeElement;oldOverflow=document.body.style.overflow;
 title.textContent=kind==='guide'?'Choose Your Starting Point':kind==='search'?'Find LG Digital Features':'All LG Digital Sections';
 body.innerHTML=kind==='guide'?'<p>Choose a guided path to the current LG Digital tools. The existing feature engines and account safeguards remain unchanged.</p>'+cards(routes.slice(0,5)):
 kind==='search'?'<label for="lg61-site-query">Search tools and features</label><input id="lg61-site-query" type="search" placeholder="Search miner, trading, taxes..." autocomplete="off"><div id="lg61-site-results">'+cards(routes)+'</div>':
 '<p>Six main groups organize LG Digital. The current browser trading, portfolio and advisor workspaces retain their separate secure entry point.</p>'+cards(routes);
 shade.hidden=false;document.body.style.overflow='hidden';panel.focus({preventScroll:true});
 if(kind==='search')body.querySelector('input')?.focus({preventScroll:true});
}
function close(){if(shade.hidden)return;shade.hidden=true;document.body.style.overflow=oldOverflow;previousFocus?.focus?.({preventScroll:true});}
nav.querySelectorAll('[data-site-open]').forEach(x=>x.addEventListener('click',()=>open(x.dataset.siteOpen,x)));
nav.querySelector('[data-site-close]').addEventListener('click',close);
shade.addEventListener('click',e=>{if(e.target===shade)close()});
shade.addEventListener('keydown',e=>{
 if(e.key==='Escape'){e.preventDefault();close();return;}
 if(e.key==='Tab'){const items=[...panel.querySelectorAll('a[href],button,input')];if(!items.length)return;const first=items[0],last=items.at(-1);
 if(e.shiftKey&&(document.activeElement===first||document.activeElement===panel)){e.preventDefault();last.focus()}
 else if(!e.shiftKey&&document.activeElement===last){e.preventDefault();first.focus()}}
});
body.addEventListener('input',e=>{
 if(e.target.id!=='lg61-site-query')return;
 const query=e.target.value.toLowerCase().trim();const rows=routes.filter(x=>x.join(' ').toLowerCase().includes(query));
 body.querySelector('#lg61-site-results').innerHTML=rows.length?cards(rows):'<p>No results. Try a shorter search term.</p>'
});
const regions=here==='/hashrate-lab'?{'hl-strategy-lab':'hl-strategy-lab','hl-reality':'hl-strategy-lab','hl-howto':'hl-strategy-lab','hl-book-rank':'hl-strategy-lab','hl-rules':'hl-strategy-lab','hl-virtual-studio':'hl-virtual-studio','hl-movers':'hl-movers','hl-top-pools':'hl-movers','hl-pool-compare':'hl-movers','hl-asics':'hl-asics'}:here==='/tools'?{'position-size':'position-size','canadian-tax':'canadian-tax','exchange-fees':'exchange-fees','screen-recorder':'exchange-fees'}:null;
if(regions){
 const tabs=[...nav.querySelectorAll('[data-site-panel]')];
 const show=id=>{const selected=Object.values(regions).includes(id)?id:tabs[0]?.dataset.sitePanel;
 for(const [node,group] of Object.entries(regions)){const el=document.getElementById(node);if(el){el.hidden=group!==selected;el.classList.toggle('lg61-site-hidden',group!==selected)}}
 tabs.forEach(t=>t.setAttribute('aria-selected',String(t.dataset.sitePanel===selected)));
 };
 tabs.forEach(t=>t.addEventListener('click',()=>{show(t.dataset.sitePanel);history.replaceState(null,'','#'+t.dataset.sitePanel)}));
 const hash=location.hash.slice(1);show(regions[hash]||hash||tabs[0]?.dataset.sitePanel);
 window.addEventListener('hashchange',()=>{const v=location.hash.slice(1);if(regions[v])show(regions[v]);});
}
})();
