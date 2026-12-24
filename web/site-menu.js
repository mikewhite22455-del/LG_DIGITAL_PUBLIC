/* Shared LG Digital public navigation. The markup below is the single list. */
const menuMarkup = `<div id="drawer" class="drawer" role="dialog" aria-modal="true" hidden aria-label="LG Digital full site menu"><div class="drawer-shade" data-close="1"></div><div class="drawer-panel"><div class="drawer-head"><strong>LG DIGITAL · FULL SITE MENU</strong><button type="button" data-close="1" aria-label="Close site menu">✕</button></div><p>Explore NiceHash mining tools and Gemini briefings under App Features.</p><div class="drawer-links" id="menu-links"><nav aria-label="Main pages"><a href="/">Home</a>
<a href="/trading-desk">Trading Desk</a>
<a href="/trading-desk">Arbitrage</a>
<a href="/tools">Tools &amp; Calculators</a>
<a href="/features">App Features</a>
<a href="/videos">Video Guides</a>
<a href="/memberships">Memberships</a>
<a href="/concierge">1-on-1 Setup</a>
<a href="/miner-store">Miner Store</a>
<a href="/hashcade">HASHCADE Arcade</a>
<a href="/enterprise">Enterprise &amp; Teams</a>
<a href="/partners">Partners</a>
<a href="/how-it-works">Quick Start</a>
<a href="/faq">FAQ &amp; Support</a>
<a href="/download">Android availability</a>
<a href="/privacy">Privacy</a>
<a href="/terms">Terms &amp; Risks</a>
<a href="/delete-account">Delete Account</a>
<a href="/links">Official links</a>
<a href="/share">Share LG Digital</a></nav>
<nav aria-label="Shortcuts"><a href="/#mining">Mining Lab</a>
<a href="/trading-desk#volatility-heatmap-panel">Market Analysis</a>
<a href="/hashcade">HASHCADE Free-Play</a>
<a href="https://play.google.com/store/apps/details?id=com.aistudio.lgdigital.kxrmqp" target="_blank" rel="noopener">View on Google Play</a>
<a href="/hashrate-lab#hl-asics">Mining fleet ROI</a></nav></div></div></div>`;
const triggers = [...document.querySelectorAll('[data-site-menu]')];
// Store link is separate from checkout cart.
for (const trigger of triggers) {
  if (!trigger.parentElement || trigger.parentElement.querySelector(".header-store-link")) continue;
  const shop = document.createElement("a");
  shop.href = "/store/";
  shop.className = "header-store-link";
  shop.setAttribute("aria-label", "Open Miner Store");
  shop.innerHTML = "<svg width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\"><path d=\"M2 3h3l2.3 12h12.6L22 6H6\"/><circle cx=\"9\" cy=\"20\" r=\"1.4\"/><circle cx=\"18\" cy=\"20\" r=\"1.4\"/></svg><span>Store</span>";
  trigger.before(shop);
}

if (triggers.length && !document.getElementById('drawer')) {
  document.body.insertAdjacentHTML('beforeend', menuMarkup);
  const drawer = document.getElementById('drawer');
  const panel = drawer.querySelector('.drawer-panel');
  const closeButton = panel.querySelector('button');
  const links = [...panel.querySelectorAll('a')];
  const bar = document.querySelector('.ticker-bar');
  const desktop = matchMedia('(min-width:801px), (hover:hover) and (pointer:fine)');
  let opener;
  let currentMarked = false;
  const current = location.pathname.replace(/\.html$/, '').replace(/\/$/, '') || '/';
  for (const link of links) {
    const url = new URL(link.href);
    if (!currentMarked && !url.hash && url.origin === location.origin && url.pathname === current) {
      link.setAttribute('aria-current', 'page');
      currentMarked = true;
    }
    const label = document.createElement('span');
    label.className = 'menu-title';
    const words = link.textContent.trim().split(/\s+/);
    const accent = document.createElement('span');
    accent.className = 'menu-accent';
    accent.textContent = words.pop();
    label.append(words.length ? words.join(' ') + ' ' : '', accent);
    link.replaceChildren(label);
  }
  function positionPanel() {
    const bottom = desktop.matches && bar ? Math.max(0, bar.getBoundingClientRect().bottom) : 0;
    drawer.style.setProperty('--menu-start', (bottom > 0 ? Math.ceil(bottom) + 6 : 0) + 'px');
  }
  function closeMenu(restoreFocus = true) {
    if (drawer.hidden) return;
    drawer.hidden = true;
    opener?.setAttribute('aria-expanded', 'false');
    if (restoreFocus) opener?.focus({preventScroll:true});
    opener = undefined;
  }
  for (const trigger of triggers) {
    trigger.addEventListener('click', () => {
      positionPanel();
      drawer.hidden = false;
      opener = trigger;
      trigger.setAttribute('aria-expanded', 'true');
      panel.scrollTop = 0;
      closeButton.focus({preventScroll:true});
    });
  }
  drawer.addEventListener('click', event => {
    if (event.target.closest('[data-close]')) closeMenu();
    else if (event.target.closest('a')) closeMenu();
  });
  document.addEventListener('keydown', event => {
    if (drawer.hidden) return;
    if (event.key === 'Escape') {
      event.preventDefault();
      closeMenu();
    } else if (event.key === 'Tab') {
      if (event.shiftKey && document.activeElement === closeButton) {
        event.preventDefault();
        links.at(-1).focus();
      } else if (!event.shiftKey && document.activeElement === links.at(-1)) {
        event.preventDefault();
        closeButton.focus();
      }
    }
  });
  for (const event of ['resize', 'scroll']) {
    window.addEventListener(event, () => { if (!drawer.hidden) positionPanel(); }, { passive:true });
  }
}
