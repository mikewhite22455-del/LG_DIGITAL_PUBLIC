(() => {
  'use strict';
  const partnerUrl = 'https://www.ellipal.com/products/ellipal-x-card?rfsn=9478464.74c303';
  const coinsUrl = 'https://www.ellipal.com/pages/coin-list';
  const assets = '/assets/';
  const guideUrl = 'https://www.ellipal.com/pages/x-card-setup-guide';
  const krakenGuide = 'https://support.kraken.com/articles/6551972073364-how-to-withdraw-cryptocurrencies-from-your-kraken-account';
  const content = {
    mining: {label:'ADAPTIVE MINER · PAYOUT GUIDE', headline:'Mine smart. Own your rewards.', sub:'Check the coin your pool pays out. It can differ from the coin you mine.',
      steps:[['Match the network','In the ELLIPAL app, select the payout coin and network. Open Receive and check the address format.'],['Set your pool payout','Compare the full address in both apps before saving it. Check the pool’s minimum and payout schedule.'],['Verify the first payout','Match the transaction ID in your pool history with the one in your wallet. Check the amount received.']],
      note:'If the network or address format differs, stop. Never share your recovery phrase.'},
    trading: {label:'ADAPTIVE TRADER · COLD STORAGE GUIDE', headline:'Trade with a plan. Store on your terms.', sub:'Keep crypto you are not trading in a wallet you control.',
      steps:[['Check available funds','Pause automation, reconcile open orders and check your withdrawable balance.'],['Match the receive address','Choose the asset and network in ELLIPAL and verify the full address.'],['Confirm your own transfer','Check fees and limits in Kraken Pro. Send a small test amount and confirm receipt before sending more.']],
      note:'You confirm withdrawals in your exchange. LG Digital cannot move funds from your X Card.'}
  };
  const el=(tag, cls, text)=>{const n=document.createElement(tag);if(cls)n.className=cls;if(text)n.textContent=text;return n;};
  const img=(name,cls,alt)=>{const n=el('img',cls);n.src=assets+name;n.alt=alt;n.loading='lazy';return n;};
  const link=(url,text,cls,affiliate=false)=>{const n=el('a',cls,text);n.href=url;n.target='_blank';n.rel=affiliate?'sponsored noopener noreferrer':'noopener noreferrer';n.referrerPolicy='no-referrer';return n;};
  function guide(kind) {
    const c=content[kind], section=el('section','lg-ellipal__guide');section.id='ellipal-'+kind;
    section.append(el('p','lg-ellipal__eyebrow',c.label),el('h3','lg-ellipal__heading',kind==='mining'?'Get mining rewards into your wallet':'Transfer settled crypto to your wallet'),el('p','lg-ellipal__sub',c.sub));
    if (kind === 'mining') {
      const check = el('div', 'lg-ellipal__check');
      const intro = el('div');
      intro.append(el('strong', '', 'Before you set a payout address'),
        el('p', '', 'Check X Card support for the exact coin and network your pool uses.'));
      const lookup = link(coinsUrl, 'Check supported coins & networks', 'lg-ellipal__lookup');
      lookup.setAttribute('aria-label', 'Check supported coins & networks on ELLIPAL (opens in a new tab)');
      check.append(intro, lookup);
      section.append(check);
    }
    const list=el('ol','lg-ellipal__steps');
    c.steps.forEach(([title,note],i)=>{const li=el('li','lg-ellipal__step');const row=el('div','lg-ellipal__step-title');row.append(el('span','lg-ellipal__number',String(i+1)),el('strong','',title));li.append(row,el('p','',note));list.append(li)});
    const more=el('p','lg-ellipal__note',c.note+' ');more.append(link(guideUrl,'X Card setup guide',''));if(kind==='trading'){more.append(document.createTextNode(' · '),link(krakenGuide,'Kraken Pro withdrawal guide',''));}
    section.append(list,more);return section;
  }
  function card(kind, compact) {
    const wrapper=el(compact?'details':'section','lg-ellipal'+(compact?' lg-ellipal--compact':''));wrapper.dataset.lgEllipalMounted=kind;
    if(compact){const summary=el('summary','lg-ellipal__summary');summary.append(img('ellipal-xcard.webp','lg-ellipal__thumb','ELLIPAL X Card'),el('span','',kind==='mining'?'ELLIPAL · Mining payout guide':'ELLIPAL · Trading cold storage'),el('small','','Affiliate partner · Learn more'));wrapper.append(summary);}
    const body=el('div','lg-ellipal__body');
    const hero=el('div','lg-ellipal__hero');
    const art = img('ellipal-xcard.webp','lg-ellipal__art','ELLIPAL X Card held beside a Bitcoin token');
    art.width = 1910;
    art.height = 1000;
    hero.append(art);
    const right=el('div','lg-ellipal__right');right.append(el('p','lg-ellipal__eyebrow','LG DIGITAL PICKS · AFFILIATE PARTNER'),el('h2','lg-ellipal__heading',kind==='both'?'Own your keys. Own your crypto.':content[kind].headline),el('p','lg-ellipal__sub','ELLIPAL X Card · NFC hardware wallet'));
    const actions = el('div', 'lg-ellipal__actions');
    const qr = img('ellipal-referral.png?v=xcard2', 'lg-ellipal__qr', 'Shopping QR code for the ELLIPAL X Card affiliate link');
    const group = el('div', 'lg-ellipal__purchase');
    const shop = link(partnerUrl, 'Shop X Card', 'lg-ellipal__shop', true);
    shop.setAttribute('aria-label','Shop X Card at ELLIPAL (affiliate link, opens in a new tab)');
    const logo = img('ellipal-logo.webp', 'lg-ellipal__logo', '');
    logo.width = 175;
    logo.height = 57;
    shop.prepend(logo);
    group.append(shop, el('p', 'lg-ellipal__qr-note', 'Shopping QR only. Never use it for a transfer.'));
    actions.append(qr, group);
    right.append(actions, el('p', 'lg-ellipal__disclosure', 'LG Digital may earn a commission on purchases through this link or QR code. ELLIPAL handles sales and support.'));
    hero.append(right);body.append(hero);
    for(const k of kind==='both'?['mining','trading']:[kind])body.append(guide(k));
    wrapper.append(body);return wrapper;
  }
  function mountPublic(){
    document.querySelectorAll('[data-lg-ellipal-slot]').forEach(slot=>{const kind=slot.dataset.lgEllipalSlot;if(!['mining','trading','both'].includes(kind)||slot.querySelector('[data-lg-ellipal-mounted]'))return;slot.replaceChildren(card(kind,false));});
  }
  // A strictly presentational addition to the existing, already-authenticated React shell.
  // No fetch, storage, orders, account info, permissions, external scripts or wallet state.
  let scheduled=false;
  function mountApp(){
    scheduled=false;
    const account=document.querySelector('#member-control[aria-label="Membership / Account"]');
    const memberSidebar=document.getElementById('lg-mobile-member-sidebar');
    const masthead=account&&memberSidebar&&(document.querySelector('.lg-studio-trader-masthead')||document.querySelector('#miner-top .lg-miner-masthead'));
    const kind=masthead?.classList.contains('lg-studio-trader-masthead')?'trading':masthead?'mining':null;
    document.querySelectorAll('#lg-ellipal-member-card').forEach(n=>{if(!kind||n.dataset.lgEllipalMounted!==kind||n.previousElementSibling!==masthead)n.remove()});
    if(!kind||document.getElementById('lg-ellipal-member-card'))return;
    const node=card(kind,true);node.id='lg-ellipal-member-card';masthead.insertAdjacentElement('afterend',node);
  }
  mountPublic();
  // The floating calculator can obscure the guide. Keep the calculation alive
  // and restore it on leaving the guide, unless the user already dismissed it.
  const slot = document.querySelector('[data-lg-ellipal-slot="mining"]');
  const hud = document.getElementById('hl-hud');
  if (slot && hud && 'IntersectionObserver' in window) {
    new IntersectionObserver(([entry]) => {
      hud.classList.toggle('lg-ellipal-reading', entry.isIntersecting);
    }).observe(slot);
  }

  // Tables above these public anchors finish loading asynchronously. Realign
  // briefly, then hand scrolling back immediately on any user interaction.
  const anchor = location.hash.slice(1);
  if (['ellipal-trading', 'ellipal-mining', 'hl-asics'].includes(anchor)
      && document.querySelector('[data-lg-ellipal-slot]') && 'ResizeObserver' in window) {
    const target = document.getElementById(anchor);
    if (target) {
      const controller = new AbortController();
      const align = () => target.scrollIntoView({block:'start', behavior:'instant'});
      const observer = new ResizeObserver(align);
      const stop = () => {observer.disconnect(); controller.abort();};
      for (const event of ['keydown', 'pointerdown', 'wheel', 'touchstart', 'hashchange', 'pagehide']) {
        window.addEventListener(event, stop, {passive:true,signal:controller.signal});
      }
      window.addEventListener('load', align, {once:true,signal:controller.signal});
      observer.observe(document.body);
      setTimeout(stop, 8000);
    }
  }
  if(document.getElementById('root')&&location.pathname==='/studio-v5.html'){
    const schedule=()=>{if(!scheduled){scheduled=true;queueMicrotask(mountApp)}};
    new MutationObserver(schedule).observe(document.getElementById('root'),{subtree:true,childList:true,attributes:true,attributeFilter:['aria-label','class']});
    addEventListener('hashchange',schedule);addEventListener('pageshow',schedule);schedule();
  }
})();
