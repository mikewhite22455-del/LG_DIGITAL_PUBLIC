/**
 * LG Digital — Free 7-Point Crypto Research & API Security Checklist
 * Hydrates any [data-lead-funnel] container across lg-digital.ca and /links.
 */

const CHECKLIST_ITEMS = [
  {
    step: "01",
    title: "Run 7+ Days in Paper Mode First",
    detail: "Verify your position sizing, RSI entries, and daily volatility comfort on live quotes before connecting a single API key.",
  },
  {
    step: "02",
    title: "Use Read-Only Access for Optional Balance Checks",
    detail: "For Kraken, Coinbase or Ndax account checks, leave trading, withdrawals and transfers off. Paper Mode needs no exchange keys.",
  },
  {
    step: "03",
    title: "Enforce Hardware AES-256 Vault + Biometric Lock",
    detail: "Store exchange keys inside LG Digital's AndroidKeyStore AES-256-GCM vault and enable fingerprint/face unlock on your device.",
  },
  {
    step: "04",
    title: "Practice Conservative Position Sizing",
    detail: "Practice with conservative sizes and review simulated fees and slippage.",
  },
  {
    step: "05",
    title: "Practice Exit-Only Drawdown & Spread Checks",
    detail: "Try drawdown and spread checks in a simulated portfolio, without sending live orders.",
  },
  {
    step: "06",
    title: "Export Monthly CSV Ledgers for Clean Taxes",
    detail: "Use 1-tap CSV export in LG Digital Vault and import straight into Koinly, CoinTracker, or Awaken Tax for CRA/IRS reporting.",
  },
  {
    step: "07",
    title: "Review Self-Custody Security",
    detail: "Learn the risks of exchange custody and wallet security before transferring funds. Never share recovery phrases.",
  },
];

function buildChecklistTxt() {
  const lines = [
    "LG DIGITAL — 7-POINT CRYPTO RISK & API CHECKLIST",
    "Official Desk: https://lg-digital.ca | Links: https://lg-digital.ca/links",
    "Non-custodial software only — not financial, tax, or investment advice.",
    "=".repeat(68),
    "",
  ];
  CHECKLIST_ITEMS.forEach(item => {
    lines.push(`[ ] ${item.step}. ${item.title}`);
    lines.push(`    ${item.detail}`);
    lines.push("");
  });
  lines.push("=".repeat(68));
  lines.push("Need help? Request a setup session at https://lg-digital.ca/concierge");
  lines.push("Compare browser membership options at https://lg-digital.ca/memberships");
  return lines.join("\n");
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}
function triggerChecklistDownload() {
  const url = URL.createObjectURL(new Blob([buildChecklistTxt()], {type:'text/plain;charset=utf-8'}));
  const a=document.createElement('a'); a.href=url; a.download='LG-Digital-Crypto-Risk-Checklist.txt';
  document.body.appendChild(a); a.click(); a.remove(); setTimeout(()=>URL.revokeObjectURL(url),1000);
}
function mountFunnel(container) {
  const compact=container.getAttribute('data-lead-funnel')==='compact';
  const card=el('div',compact?'lead-funnel-card compact':'lead-funnel-card');
  const copy=el('div','lead-funnel-copy');
  copy.append(el('p','eyebrow','FREE OPERATOR PLAYBOOK · NO SIGNUP'),el(compact?'h3':'h2','','Free crypto risk & API security checklist'),el('p','lead-funnel-sub','Download seven practical security and research tips. No email, exchange keys or payment required.'));
  const list=el('ul','lead-perks'); for(const item of CHECKLIST_ITEMS)list.append(el('li','',item.title));copy.append(list);
  const actions=el('div','lead-unlock-actions');const download=el('button','btn btn-gold btn-block','Download Free Checklist (.txt)');download.type='button';download.addEventListener('click',triggerChecklistDownload);
  const lab=el('a','btn btn-teal btn-sm','Open Free Mining Lab');lab.href='/hashrate-lab';
  actions.append(download,lab);card.append(copy,actions);container.replaceChildren(card);
}
function initLeadFunnels(){document.querySelectorAll('[data-lead-funnel]').forEach(mountFunnel);}
if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',initLeadFunnels);else initLeadFunnels();
