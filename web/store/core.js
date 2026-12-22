(function (root, factory) {
  const core = factory();
  if (typeof module === 'object' && module.exports) module.exports = core;
  else root.LGStoreCore = core;
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';
  function makeGroups(items) {
    return [...new Set(items.map(x => x.family))].map((family, index) => ({
      id: String(index), family,
      maker: family === 'Avalon Q' ? 'Canaan · Avalon' : 'Bitmain · Antminer',
      label: family === 'Z15' ? 'Z15 / Z15K' : family === 'S21++' ? 'S21+ / S21++' : family === '21E XP Hyd' ? 'S21e XP Hyd' : family,
      variants: items.filter(x => x.family === family)
    }));
  }
  function filterGroups(groups, selected, filters) {
    const q = (filters.search || '').trim().toLowerCase();
    return groups.filter(g => g.variants.some(v =>
      (filters.coin === 'all' || v.coin === filters.coin) &&
      (filters.cooling === 'all' || v.cooling === filters.cooling) &&
      `${v.name} ${v.hash} ${v.supplierLabel}`.toLowerCase().includes(q)
    )).sort((a, b) => {
      const maker = a.maker.localeCompare(b.maker);
      if (maker) return maker;
      const price = g => (g.variants.find(v => v.id === selected.get(g.id)) || g.variants[0]).priceCents;
      return filters.sort === 'low' ? price(a) - price(b) : filters.sort === 'high' ? price(b) - price(a) : Number(a.id) - Number(b.id);
    });
  }
  function quantity(value) {
    const n = typeof value === 'number' ? value : /^\d+$/.test(String(value)) ? Number(value) : NaN;
    if (!Number.isSafeInteger(n) || n < 1 || n > 99) throw new Error('Choose a whole quantity from 1 to 99.');
    return n;
  }
  function total(items, list) {
    return [...list].reduce((sum, [id, qty]) => {
      const item = items.find(x => x.id === id);
      if (!item || !Number.isSafeInteger(item.priceCents) || item.priceCents < 1) throw new Error('Unknown catalog item.');
      return sum + item.priceCents * quantity(qty);
    }, 0);
  }
  function money(cents) { return new Intl.NumberFormat('en-CA', { style: 'currency', currency: 'CAD' }).format(cents / 100); }
  function priceBasis(item) {
    return item.priceDate === '2026-12-21' ? 'Dec 21, 2026 estimate' : 'Historical estimate · Nov 9, 2026';
  }
  function preferredVariant(group) {
    const dated = group.variants.filter(x => x.priceDate === '2026-12-21');
    return dated.find(x => !x.quoteOnly) || dated[0] || group.variants[0];
  }
  function summary(items, list) {
    const lines = ['LG DIGITAL MINING HARDWARE', 'HARDWARE LIST · NOT AN ORDER OR RESERVATION', 'Machine estimates in CAD. Each line shows the pricing date; confirm current pricing in a written quote.', ''];
    for (const [id, qty] of list) {
      const x = items.find(i => i.id === id);
      if (!x) throw new Error('Unknown catalog item.');
      lines.push(`${quantity(qty)} × ${x.name} — ${x.supplierLabel}`, `${x.hash} | ${x.cooling ? x.cooling + ' cooling' : 'Cooling to confirm'} | ${x.priceDate ? x.delivery : 'Historical supplier timing; confirm availability'}`, `${money(x.priceCents)} CAD each · ${money(x.priceCents * qty)} CAD line estimate`, priceBasis(x), '');
    }
    lines.push(`Estimated machine subtotal: ${money(total(items, list))} CAD`, 'Shipping, import charges and taxes are additional and require confirmation.', 'Confirm the exact model, batch condition, current availability, warranty, returns and complete delivered price before ordering.', 'This hardware list does not reserve stock, place an order or authorize payment.');
    return lines.join('\n');
  }
  return { makeGroups, filterGroups, quantity, total, money, priceBasis, preferredVariant, summary };
});
