(() => {
  'use strict';
  const partnerUrl = 'https://www.ellipal.com/?rfsn=9478464.74c303';
  const assets = '/assets/';
  const guideUrl = 'https://www.ellipal.com/pages/x-card-setup-guide';
  const krakenGuide = 'https://support.kraken.com/articles/6551972073364-how-to-withdraw-cryptocurrencies-from-your-kraken-account';
  const content = {
    mining: {label:'ADAPTIVE MINER · PAYOUT GUIDE', headline:'Mine smart. Own your rewards.', sub:'Send supported pool payouts to an address you control.',
      steps:[['Get a receive address','Choose the supported asset and network in ELLIPAL.'],['Set your pool payout','Verify the full address, compatible network and pool threshold.'],['Verify your first payout','Check the receipt before relying on that address.']],
      note:'Confirm pool and wallet compatibility first. Never share your recovery phrase.'},
    trading: {label:'ADAPTIVE TRADER · COLD STORAGE GUIDE', headline:'Trade with a plan. Store on your terms.', sub:'Keep crypto you are not trading in a wallet you control.',
      steps:[['Check available funds','Pause automation, reconcile open orders and check your withdrawable balance.'],['Match the receive address','Choose the asset and network in ELLIPAL and verify the full address.'],['Confirm your own transfer','Review fees and limits in Kraken Pro; confirm a small test and check receipt.']],
      note:'Educational guide only. Transfers are user-confirmed in the exchange. No automatic withdrawals or direct-from-card Autopilot.'}
  };
  const el=(tag, cls, text)=>{const n=document.createElement(tag);if(cls)n.className=cls;if(text)n.textContent=text;return n;};
  const img=(name,cls,alt)=>{const n=el('img',cls);n.src=assets+name;n.alt=alt;n.loading='lazy';return n;};
  const link=(url,text,cls,affiliate=false)=>{const n=el('a',cls,text);n.href=url;n.target='_blank';n.rel=affiliate?'sponsored noopener noreferrer':'noopener noreferrer';n.referrerPolicy='no-referrer';return n;};
  function guide(kind) {
    const c=content[kind], section=el('section','lg-ellipal__guide');section.id='ellipal-'+kind;
    section.append(el('p','lg-ellipal__eyebrow',c.label),el('h3','lg-ellipal__heading',kind==='mining'?'Get mining rewards into your wallet':'Transfer settled crypto to your wallet'),el('p','lg-ellipal__sub',c.sub));
    const list=el('ol','lg-ellipal__steps');
    c.steps.forEach(([title,note],i)=>{const li=el('li','lg-ellipal__step');const row=el('div','lg-ellipal__step-title');row.append(el('span','lg-ellipal__number',String(i+1)),el('strong','',title));li.append(row,el('p','',note));list.append(li)});
    const more=el('p','lg-ellipal__note',c.note+' ');more.append(link(guideUrl,'X Card setup guide',''));if(kind==='trading'){more.append(document.createTextNode(' · '),link(krakenGuide,'Kraken Pro withdrawal guide',''));}
    section.append(list,more);return section;
  }
  function card(kind, compact) {
    const wrapper=el(compact?'details':'section','lg-ellipal'+(compact?' lg-ellipal--compact':''));wrapper.dataset.lgEllipalMounted=kind;
    if(compact){const summary=el('summary','lg-ellipal__summary');summary.append(img('ellipal-xcard.webp','lg-ellipal__thumb','ELLIPAL X Card'),el('span','',kind==='mining'?'ELLIPAL · Mining payout guide':'ELLIPAL · Trading cold storage'),el('small','','Affiliate partner · Learn more'));wrapper.append(summary);}
    const body=el('div','lg-ellipal__body');
    const hero=el('div','lg-ellipal__hero');hero.append(img('ellipal-xcard.webp','lg-ellipal__art','ELLIPAL X Card official wallet artwork'));
    const right=el('div','lg-ellipal__right');right.append(el('p','lg-ellipal__eyebrow','LG DIGITAL PICKS · AFFILIATE PARTNER'),el('h2','lg-ellipal__heading',kind==='both'?'Own your keys. Own your crypto.':content[kind].headline),el('p','lg-ellipal__sub','ELLIPAL X Card · NFC hardware wallet'));
    const actions=el('div','lg-ellipal__actions');const qr=img('ellipal-referral.png','lg-ellipal__qr','Scan to visit LG Digital’s ELLIPAL affiliate shop');const shop=link(partnerUrl,'SHOP','lg-ellipal__shop',true);shop.setAttribute('aria-label','Shop ELLIPAL (affiliate link)');shop.append(img('ellipal-logo.webp','lg-ellipal__logo','ELLIPAL'));actions.append(qr,shop);
    right.append(actions,el('p','lg-ellipal__disclosure','Affiliate link: LG Digital may earn a commission on qualifying purchases. ELLIPAL handles sales and support.'));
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
  if(document.getElementById('root')&&location.pathname==='/studio-v5.html'){
    const schedule=()=>{if(!scheduled){scheduled=true;queueMicrotask(mountApp)}};
    new MutationObserver(schedule).observe(document.getElementById('root'),{subtree:true,childList:true,attributes:true,attributeFilter:['aria-label','class']});
    addEventListener('hashchange',schedule);addEventListener('pageshow',schedule);schedule();
  }
})();
