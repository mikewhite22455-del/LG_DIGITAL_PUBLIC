'use strict';
const items = window.LG_STORE_CATALOG;
const core = window.LGStoreCore;
const specifications = window.LG_STORE_SPECS;
const $ = id => document.getElementById(id);
const esc = text => String(text).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const groups = core.makeGroups(items);
const selected = new Map(groups.map(g => [g.id, core.preferredVariant(g).id]));
const shortlist = new Map();
const storageKey = 'lg-digital-miner-list-v1';
let storageAvailable = true;
try {
  const saved = JSON.parse(localStorage.getItem(storageKey) || '[]');
  if (Array.isArray(saved)) for (const entry of saved.slice(0, items.length)) {
    if (!Array.isArray(entry) || entry.length !== 2) continue;
    const [id, qty] = entry;
    if (typeof id === 'string' && items.some(item => item.id === id)) {
      try { shortlist.set(id, core.quantity(qty)); } catch { /* Ignore invalid saved quantities. */ }
    }
  }
} catch { storageAvailable = false; }
const quoteEmail = String(window.LG_STORE_SALES?.quoteEmail || '').trim();
const quoteReady = /^[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Z0-9](?:[A-Z0-9.-]*[A-Z0-9])?\.[A-Z]{2,}$/i.test(quoteEmail);
const current = g => g.variants.find(v => v.id === selected.get(g.id)) || g.variants[0];
let lastButton;
function technicalDetails(x) {
  if (x.quoteOnly) return '<p class="warning">Confirm the exact configuration, power requirements and condition in a written quote.</p>';
  const info = specifications[x.family];
  if (!info) return '<p class="warning">Detailed technical specifications require confirmation.</p>';
  const same = info.matchingIds.includes(x.id);
  return `<section class="technical"><h3>Supplier technical reference</h3><p>${esc(info.referenceModel)}</p><p class="technical-scope">${same ? 'Published reference for this nominal model / hashrate; exact batch still needs verification.' : 'Reference only. These figures are not verified specifications for the selected variation.'}</p><dl>${info.rows.map(([label,value]) => `<dt>${esc(label)}</dt><dd>${esc(value)}</dd>`).join('')}</dl>${info.caution ? `<p class="warning">${esc(info.caution)}</p>` : ''}<p class="image-source"><a href="${esc(info.sourceUrl || x.supplierUrl)}" target="_blank" rel="noopener noreferrer">Read the supplier technical source</a>. Reviewed November 10, 2026 from available published material, including indexed copies. Confirm a current model-specific datasheet before installation.</p></section>`;
}
function productPhoto(x) {
  if (!x.image) return '<div class="product-art product-art-placeholder"><p>Model photo not verified</p></div>';
  const representative = x.imageLabel.startsWith("Representative photo:");
  const alt = representative ? x.imageLabel + " for listed " + x.name + " " + x.hash : x.imageLabel + " model reference photograph";
  return '<div class="product-art"><img loading="lazy" src="' + esc(x.image) + '" alt="' + esc(alt) + '"></div>' + (representative ? '<p class="photo-reference">' + esc(x.imageLabel) + '</p>' : '');
}
function render() {
  const query = $('search').value.trim().toLowerCase();
  if (query) for (const g of groups) {
    const matches = v => `${v.name} ${v.hash} ${v.supplierLabel}`.toLowerCase().includes(query);
    if (!matches(current(g))) { const hit = g.variants.find(matches); if (hit) selected.set(g.id, hit.id); }
  }
  const result = core.filterGroups(groups, selected, { search: $('search').value, coin: $('category').value, cooling: $('cooling').value, sort: $('sort').value });
  $('count').textContent = `${result.length} model ${result.length === 1 ? 'family' : 'families'} · ${result.reduce((n, g) => n + g.variants.length, 0)} variations`;
  $('empty').hidden = result.length > 0;
  let previousMaker = '';
  $('products').innerHTML = result.map(g => {
    const x = current(g);
    const header = g.maker !== previousMaker ? `<div class="maker-heading"><h3>${esc(g.maker)}</h3><p>Choose a model, then its hashrate and supplier timing.</p></div>` : '';
    previousMaker = g.maker;
    return `${header}<article class="card"><div class="badges"><span>${esc(x.coin)}</span><span class="delivery">${esc(x.priceDate ? x.delivery : "Historical variant · availability unconfirmed")}</span></div>${productPhoto(x)}${x.note ? `<p class="photo-note">${esc(x.note)}</p>` : ''}<h3>${esc(x.name)}</h3><label class="variant-label" for="variant-${g.id}">Hashrate / supplier delivery<select id="variant-${g.id}" data-group="${g.id}">${g.variants.map(v => `<option value="${v.id}" ${v.id === x.id ? 'selected' : ''}>${esc(v.supplierLabel)}</option>`).join('')}</select></label><div class="spec"><span>${esc(x.hash)}</span><span>${x.cooling ? esc(x.cooling) + " cooling" : "Cooling to confirm"}</span></div><p class="price">${core.money(x.priceCents)}<small>CAD</small></p><p class="estimate">${esc(core.priceBasis(x))} · extras not included</p><div class="card-actions"><button data-id="${x.id}" aria-label="View ${esc(x.name)} ${esc(x.hash)} details">View details</button><button data-add="${x.id}" aria-label="Add ${esc(x.supplierLabel)} to hardware list">Add to list</button></div></article>`;
  }).join('');
}
function renderShortlist() {
  if (storageAvailable) try { localStorage.setItem(storageKey, JSON.stringify([...shortlist])); } catch { storageAvailable = false; }
  const localNote = document.querySelector('.list-local-note');
  if (localNote) localNote.textContent = storageAvailable ? 'Your list is saved in this browser. It does not reserve stock.' : 'Your list stays in this tab. Save a copy before closing it.';
  const count = [...shortlist.values()].reduce((a, b) => a + b, 0);
  $('shortlist-link-count').textContent = String(count);
  $('shortlist-count').textContent = `${count} machine${count === 1 ? '' : 's'}`;
  $('shortlist-items').innerHTML = shortlist.size ? [...shortlist].map(([id, qty]) => {
    const x = items.find(i => i.id === id);
    return `<article class="shortlist-row"><div><h3>${esc(x.name)}</h3><p>${esc(x.supplierLabel)}</p><small>${core.money(x.priceCents)} CAD each · ${esc(core.priceBasis(x))}</small></div><label for="qty-${id}">Quantity<input id="qty-${id}" data-qty="${id}" type="number" min="1" max="99" step="1" value="${qty}" inputmode="numeric"></label><strong>${core.money(x.priceCents * qty)} CAD</strong><button data-remove="${id}" aria-label="Remove ${esc(x.supplierLabel)}">Remove</button></article>`;
  }).join('') : '<p class="shortlist-empty">Your equipment list is empty. Choose “Add to list” on a model above.</p>';
  $('shortlist-total').textContent = `Machine subtotal: ${core.money(core.total(items, shortlist))} CAD`;
  $('download-list').disabled = !shortlist.size;
  $('clear-list').disabled = !shortlist.size;
  $('request-quote').disabled = !shortlist.size || !quoteReady;
}
$('products').addEventListener('change', e => {
  if (!e.target.matches('select[data-group]')) return;
  const id = e.target.id;
  selected.set(e.target.dataset.group, e.target.value);
  render(); $(id)?.focus();
});
$('products').addEventListener('click', e => {
  const add = e.target.closest('button[data-add]');
  if (add) {
    const id = add.dataset.add;
    const qty = shortlist.get(id) || 0;
    if (qty >= 99) { $('selection-feedback').textContent = 'Maximum 99 machines per variation.'; return; }
    shortlist.set(id, qty + 1); renderShortlist();
    $('selection-feedback').textContent = `${items.find(x => x.id === id).supplierLabel} added to your hardware list.`;
    return;
  }
  const button = e.target.closest('button[data-id]');
  if (!button) return;
  lastButton = button;
  const x = items.find(i => i.id === button.dataset.id);
  $('detail-body').innerHTML = `<p class="eyebrow">${esc(x.coin)} MINER</p><h2 id="detail-title">${esc(x.name)}</h2>${productPhoto(x)}<p class="price">${core.money(x.priceCents)} CAD</p><p class="estimate">${esc(core.priceBasis(x))}</p><dl><dt>Selected variation</dt><dd>${esc(x.supplierLabel)}</dd><dt>Hashrate</dt><dd>${esc(x.hash)}</dd><dt>Cooling</dt><dd>${esc(x.cooling || "Confirm with supplier")}</dd><dt>Supplier timing</dt><dd>${esc(x.priceDate ? x.delivery : "Historical supplier reference: " + x.delivery + ". Current availability unconfirmed.")}</dd></dl>${x.note ? `<p class="warning">${esc(x.note)}</p>` : ''}${technicalDetails(x)}${x.supplierUrl && x.image ? `<p class="image-source">Supplier model reference photo. <a href="${esc(x.supplierUrl)}" target="_blank" rel="noopener noreferrer">View the supplier reference</a>.</p>` : ""}<p class="warning">Catalog estimates require a current quote. Confirm the exact model, batch condition, power and cooling requirements, stock, warranty and return terms before ordering. Shipping, import charges and taxes are additional. Supplier timing labels do not reserve inventory.</p>`;
  $('detail').showModal();
});
$('shortlist-items').addEventListener('change', e => {
  if (!e.target.matches('input[data-qty]')) return;
  const id = e.target.dataset.qty;
  try { shortlist.set(id, core.quantity(e.target.value)); e.target.setCustomValidity(''); }
  catch (error) { e.target.setCustomValidity(error.message); e.target.reportValidity(); e.target.value = shortlist.get(id); return; }
  renderShortlist(); $(`qty-${id}`)?.focus();
});
$('shortlist-items').addEventListener('click', e => {
  const remove = e.target.closest('button[data-remove]');
  if (!remove) return;
  shortlist.delete(remove.dataset.remove); renderShortlist();
  $('selection-feedback').textContent = 'Machine removed from your hardware list.';
  $('clear-list').disabled ? $('search').focus() : $('clear-list').focus();
});
$('clear-list').addEventListener('click', () => { shortlist.clear(); renderShortlist(); $('selection-feedback').textContent = 'Hardware list cleared.'; $('search').focus(); });
$('download-list').addEventListener('click', () => {
  if (!shortlist.size) return;
  const url = URL.createObjectURL(new Blob([core.summary(items, shortlist)], { type: 'text/plain;charset=utf-8' }));
  const link = document.createElement('a'); link.href = url; link.download = 'LG-DIGITAL-Hardware-List.txt'; document.body.append(link); link.click(); link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
  $('quote-feedback').textContent = 'Hardware list saved to your device. No order was submitted.';
});
$('request-quote').addEventListener('click', () => {
  if (!quoteReady || !shortlist.size) return;
  const body = core.summary(items, shortlist) + '\n\nDelivery country and postal code:\n\nQuestions:\n\nPlease confirm current availability and the complete delivered quote.';
  const destination = 'mailto:' + encodeURIComponent(quoteEmail) + '?subject=' + encodeURIComponent('LG DIGITAL hardware quote request') + '&body=' + encodeURIComponent(body);
  window.location.href = destination;
  $('quote-feedback').textContent = 'Review and send the request in your email app. Your list is not an order or reservation.';
});
if (quoteReady) {
  $('sales-status').textContent = 'Request a current quote by email. Your email app opens with your hardware list, ready for you to review and send. No payment is taken here.';
}
function updateCoinButtons() {
  document.querySelectorAll('[data-coin]').forEach(button => button.setAttribute('aria-pressed', String(button.dataset.coin === $('category').value)));
}
document.querySelectorAll('[data-coin]').forEach(button => button.addEventListener('click', () => {
  const value = button.dataset.coin;
  const radio = [...document.querySelectorAll('input[name=coin]')].find(input => input.value === value);
  if (!radio) return;
  radio.checked = true;
  $('category').value = value;
  $('coin-choice').textContent = radio.closest('label').textContent.trim();
  updateCoinButtons(); render();
}));
function closeDetail() { $('detail').close(); }
$('done').addEventListener('click', closeDetail);
document.querySelector('.close').addEventListener('click', closeDetail);
$('detail').addEventListener('close', () => lastButton?.focus());
for (const id of ['search', 'category', 'cooling', 'sort']) $(id).addEventListener('input', render);
$('coin-menu').addEventListener('change', e => {
  if (e.target.name !== 'coin') return;
  $('category').value = e.target.value;
  $('coin-choice').textContent = e.target.closest('label').textContent.trim();
  updateCoinButtons();
  $('coin-menu').open = false; render(); $('coin-menu').querySelector('summary').focus();
});
$('coin-menu').addEventListener('keydown', e => {
  if (e.key === 'Escape') { $('coin-menu').open = false; $('coin-menu').querySelector('summary').focus(); }
});
// Preserve links from the retired store catalog; this is only a display filter.
const oldCategory = new URLSearchParams(location.search).get('cat');
const mapped = ({sha256:'BTC',kheavyhash:'KAS',scrypt:'LTC'})[oldCategory];
if (mapped) document.querySelector(`[data-coin="${mapped}"]`)?.click();
render(); renderShortlist();
