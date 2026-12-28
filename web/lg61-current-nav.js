(()=>{'use strict';
if(document.getElementById('lg61-site'))return;
const here=location.pathname.replace(/\.html$/,'').replace(/\/$/,'')||'/';
const studio='https://app.lg-digital.ca/studio-v5.html';
const play='https://play.google.com/store/apps/details?id=com.aistudio.lgdigital.kxrmqp';
const groups=[
 {id:'overview',label:'Website & Company',links:[['Home','/'],['App Features','/features'],['Partners','/partners'],['Official Links','/links'],['Share','/share'],['Enterprise','/enterprise']]},
 {id:'research',label:'Free Public Research',links:[['Free Mining Lab','/hashrate-lab'],['Tools & Calculators','/tools'],['Public Trading Desk','/trading-desk'],['Hashcade Preview','/hashcade']]},
 {id:'shop',label:'Store & Memberships',links:[['Miner Store','/store/'],['Mining Hardware','/miner-store'],['Memberships','/memberships'],['Get Android','/download']]},
 {id:'guide',label:'Guides & Support',links:[['Quick Start Guide','/how-it-works'],['Video Guides','/videos'],['Guided Setup','/concierge'],['FAQ & Support','/faq']]},
 {id:'legal',label:'Policies & Account Help',links:[['Privacy Policy','/privacy'],['Terms','/terms'],['Delete Account','/delete-account']]}
];
const esc=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const svg=(body)=>'<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'+body+'</svg>';
const menuSvg=svg('<path d="M4 6h16M4 12h16M4 18h16"/>');
const cartSvg=svg('<path d="M3 3h2l2.5 12h12l2-8H7"/><circle cx="10" cy="20" r="1"/><circle cx="19" cy="20" r="1"/>');
const closeSvg=svg('<path d="M18 6 6 18M6 6l12 12"/>');
const searchSvg=svg('<circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 5 5"/>');
const flag=c=>c==='CAD'?'<svg viewBox="0 0 60 30" aria-hidden="true"><rect width="60" height="30" fill="#fff"/><path fill="#e32636" d="M0 0h15v30H0zM45 0h15v30H45z"/><path fill="#e32636" d="m30 4 2.8 7 3.4-1.6-.7 4.4 3.5.1-4.7 4.1 1 2.2-4.6-1-.2 5h-1l-.3-5-4.5 1 .9-2.2-4.6-4.1 3.5-.1-.7-4.4 3.4 1.6z"/></svg>':'<svg viewBox="0 0 60 30" aria-hidden="true"><rect width="60" height="30" fill="#fff"/><path stroke="#b22234" stroke-width="2.3" d="M0 1.15h60M0 5.75h60M0 10.35h60M0 14.95h60M0 19.55h60M0 24.15h60M0 28.75h60"/><path fill="#234577" d="M0 0h26v16H0z"/><path stroke="#fff" stroke-width="1.5" stroke-dasharray="1 3" d="M3 3h21M5 6h20M3 9h21M5 12h20"/></svg>';
function current(href){return href.replace(/\/$/,'')===here.replace(/\/$/,'');}
function linkMarkup([label,href]){const parts=label.split(' '),last=parts.pop();return '<a href="'+esc(href)+'" '+(current(href)?'aria-current="page"':'')+'><span class="menu-title">'+esc(parts.join(' '))+(parts.length?' ':'')+'<span class="menu-accent">'+esc(last)+'</span></span><span class="public-chevron" aria-hidden="true">›</span></a>'}
const nav=document.createElement('header');nav.id='lg61-site';nav.setAttribute('aria-label','Public website header');
nav.innerHTML='<div class="public-site-row"><a href="/" class="public-title" aria-label="LG Digital home"><img src="/assets/android/lg_digital_emblem.png" alt="" width="44" height="44" class="brand-emblem"><span class="public-brand-text"><strong>LG DIGITAL</strong><small>ANDROID COMMAND</small></span></a><div class="public-site-actions"><a class="public-play" href="'+play+'" target="_blank" rel="noopener noreferrer" aria-label="Get LG Digital on Google Play"><img src="/assets/google-play-badge-en.png?v=f72611e2df8e8820" alt="Get it on Google Play" width="112" height="43"></a><a class="public-store" href="/store/" aria-label="Open Miner Store">'+cartSvg+'<span>Store</span></a><div class="public-currencies" role="group" aria-label="Display currency">'+['CAD','USD'].map(c=>'<button type="button" data-public-currency="'+c+'" aria-label="'+c+' display currency" aria-pressed="false">'+flag(c)+'<span>'+c+'</span></button>').join('')+'</div><a class="public-login" href="'+studio+'" aria-label="Log in to LG Digital app">Log In</a><button type="button" class="public-menu-trigger" aria-label="Full Site Menu" aria-controls="public-nav-menu" aria-expanded="false">'+menuSvg+'<span>Menu</span></button></div></div><div class="public-menu-shade" hidden></div><section class="public-menu-panel" id="public-nav-menu" aria-label="LG Digital public website menu" hidden><div class="drawer-head"><strong>LG DIGITAL · FULL SITE MENU</strong><button type="button" data-public-close aria-label="Close site menu">'+closeSvg+'</button></div><label class="public-search">'+searchSvg+'<input type="search" id="public-menu-query" aria-label="Find public pages" placeholder="Find a public page…" autocomplete="off"></label><div class="public-dropdown-groups">'+groups.map(g=>'<details class="public-menu-group" data-group="'+g.id+'"><summary><span>'+esc(g.label)+'</span><span aria-hidden="true">⌄</span></summary><nav aria-label="'+esc(g.label)+'">'+g.links.map(linkMarkup).join('')+'</nav></details>').join('')+'</div><div class="public-search-results" hidden></div></section>';
// Shared ticker remains independent. Insert one compact row directly under it.
const ticker=document.querySelector('.ticker-bar');
if(ticker)ticker.insertAdjacentElement('afterend',nav);else document.body.prepend(nav);
const legacyHeaders=[...document.querySelectorAll('body>.home-desktop-topbar,.shell>.mobile-head,header.topbar,header.site-header')];
// Preserve cart access without duplicating identity links or exposing member tools.
const uniqueCart=legacyHeaders.flatMap(h=>[...h.querySelectorAll('button#open-cart-btn')])[0];
if(uniqueCart){const group=nav.querySelector('[data-group="shop"] nav');const proxy=document.createElement('button');proxy.type='button';proxy.className='public-cart-proxy';proxy.textContent='Open shopping cart';proxy.addEventListener('click',()=>{close(false);uniqueCart.click();});group.append(proxy);}
document.body.classList.add('lg61-site-active','public-site-separated');
const panel=nav.querySelector('.public-menu-panel'),shade=nav.querySelector('.public-menu-shade'),trigger=nav.querySelector('.public-menu-trigger'),query=nav.querySelector('#public-menu-query'),searchResults=nav.querySelector('.public-search-results'),groupBox=nav.querySelector('.public-dropdown-groups');
let previousFocus=null;
function open(){previousFocus=document.activeElement;panel.hidden=false;shade.hidden=false;trigger.setAttribute('aria-expanded','true');query.value='';filter();for(const d of groupBox.querySelectorAll('details'))d.open=false;query.focus({preventScroll:true});}
function close(returnFocus=true){panel.hidden=true;shade.hidden=true;trigger.setAttribute('aria-expanded','false');if(returnFocus)previousFocus?.focus?.({preventScroll:true});}
trigger.addEventListener('click',()=>panel.hidden?open():close());
nav.querySelector('[data-public-close]').addEventListener('click',()=>close());
shade.addEventListener('click',()=>close());
document.addEventListener('keydown',e=>{if(!panel.hidden&&e.key==='Escape'){e.preventDefault();close();}});
panel.addEventListener('click',e=>{if(e.target.closest('a[href]'))close(false);});
function filter(){const q=query.value.trim().toLowerCase();if(!q){groupBox.hidden=false;searchResults.hidden=true;return;}groupBox.hidden=true;searchResults.hidden=false;const results=groups.flatMap(g=>g.links.filter(l=>g.label.toLowerCase().includes(q)||l[0].toLowerCase().includes(q)));searchResults.innerHTML=results.length?results.map(linkMarkup).join(''):'<p>No matching public pages. Try a shorter search.</p>'}
query.addEventListener('input',filter);
// Keep the established public display-currency event and native page controls.
const switches=[...nav.querySelectorAll('[data-public-currency]')];
function reflect(c){switches.forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.publicCurrency===c)));}
let preferred='USD';try{const c=new URLSearchParams(location.search).get('displayCurrency')||sessionStorage.getItem('lg-public-ticker-display-currency-v1');if(['cad','usd'].includes(c?.toLowerCase()))preferred=c.toUpperCase();}catch{}
reflect(preferred);
switches.forEach(b=>b.addEventListener('click',()=>{const c=b.dataset.publicCurrency;const native=[...document.querySelectorAll('[data-home-currency],[data-hl-currency],.curr-btn[data-currency]')].find(x=>(x.dataset.homeCurrency||x.dataset.hlCurrency||x.dataset.currency)===c);if(native)native.click();window.dispatchEvent(new CustomEvent('lg-ticker-currency',{detail:c}));reflect(c);}));
window.addEventListener('lg-ticker-currency',e=>reflect(String(e.detail).toUpperCase()));
document.addEventListener('click',e=>{const b=e.target.closest?.('[data-home-currency],[data-hl-currency],.curr-btn[data-currency]');if(b)reflect(b.dataset.homeCurrency||b.dataset.hlCurrency||b.dataset.currency);},true);
// Mobile public footer: use existing verified social destinations first, and keep
// account/legal/support routes visible. Original desktop content/disclosures are untouched.
if(typeof matchMedia==='function'){
const mobileFooterQuery=matchMedia('(max-width:800px)');
const originalFooter=document.querySelector('footer.site-footer,footer.links-footer');
const homeSocial=document.querySelector('.home-community-shell');
const homeSocialAnchor=homeSocial&&document.createComment('Home social original position');
if(homeSocialAnchor)homeSocial.before(homeSocialAnchor);
const footer=originalFooter||document.createElement('footer');
if(!originalFooter){footer.className='site-footer public-mobile-footer-only';footer.hidden=true;document.body.append(footer);}
const mobileFooter=document.createElement('div');mobileFooter.className='public-mobile-footer';mobileFooter.hidden=true;
const socialDestinations=[['TikTok','tiktok','https://www.tiktok.com/@lg.digitalca'],['Facebook','facebook','https://www.facebook.com/LGDigitalCA/'],['X','x','https://x.com/LGDigitalCAD'],['YouTube','youtube','https://www.youtube.com/@LGDigitalApp'],['Telegram','telegram','https://t.me/LGDigitalCA']];
const essential=[['Partners','/partners'],['Memberships & Billing','/memberships'],['Privacy Policy','/privacy'],['Terms & Risk','/terms'],['Delete Account','/delete-account'],['Contact / Support / Order Desk','mailto:lyle.gough@lg-digital.ca']];
// Reuse the existing Home disclosure verbatim only where the original footer lacks it.
const footerText=footer.textContent||'';
const operatorText=footerText.includes('Seal It')?'':'© LG Digital (Operated by Seal It Inc.) · lg-digital.ca';
const riskText=footer.querySelector('.links-disclosure,.footer-risk')||footerText.includes('Not investment advice.')?'':'Not investment advice. Market data and mining estimates are informational and subject to network conditions.';
const missingDisclosure=[operatorText,riskText].filter(Boolean).map(esc).join('<br>');
mobileFooter.innerHTML=(!homeSocial?'<nav class="public-mobile-social" aria-label="Connect with LG Digital"><strong>Connect with LG Digital</strong><div>'+socialDestinations.map(([label,icon,href])=>'<a href="'+href+'" target="_blank" rel="noopener noreferrer" aria-label="'+label+'"><img src="/assets/social/'+icon+'.svg" alt="" width="24" height="24"></a>').join('')+'</div></nav>':'')+'<nav class="public-mobile-legal" aria-label="Legal and account support">'+essential.map(([label,href])=>'<a href="'+href+'">'+esc(label)+'</a>').join('')+'</nav>'+(missingDisclosure?'<div class="public-mobile-disclosure">'+missingDisclosure+'</div>':'');
const footerContainer=footer.querySelector(':scope > .container,:scope > .wrap')||footer;
footerContainer.prepend(mobileFooter);
function refreshMobileFooter(){
  const mobile=mobileFooterQuery.matches;
  mobileFooter.hidden=!mobile;
  footer.classList.toggle('public-footer-mobile-active',mobile);
  if(!originalFooter)footer.hidden=!mobile;
  if(homeSocial){if(mobile)footer.before(homeSocial);else homeSocialAnchor.after(homeSocial);}
}
refreshMobileFooter();
mobileFooterQuery.addEventListener('change',refreshMobileFooter);
}
// Public research pages retain all their original content and anchor/jump links.
// No authenticated-app tabs or account-specific module links are rendered here.
})();
