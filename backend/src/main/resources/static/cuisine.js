// Commandes à préparer : contenu exact (boîtes, chariot, variantes) et quatre étapes. Données SIMULÉES.
// Tout texte venu du serveur passe par textContent (h() ne met jamais de HTML). Plus de lots ni de stock.
'use strict';

const kc = { step: 'RECEIVED', shop: 'all', data: null, lastKey: '', timer: 0 };
const FR = (n) => String(n).replace('.', ',');
const clock = (iso) => new Date(iso).toLocaleTimeString('fr-FR', { timeZone: 'Africa/Tunis', hour: '2-digit', minute: '2-digit' });
const say = (t) => { const s = document.getElementById('status'); if (s) s.textContent = t; };

async function kcCall(method, url, body) {
  say('');
  try {
    return await api(method, url, body);
  } catch (e) {
    if (e.status === 401) throw e;
    say(e.status === 403 ? 'Ton rôle ne permet pas cette action.'
      : e.status === 404 ? 'Déjà traité par la cuisine. La liste est mise à jour.'
      : e.message || 'Action refusée. Réessaie.');
    await load(true);
    throw e;
  }
}

const STEP_CLASS = { RECEIVED: 'soon', PREPARING: 'urgent', READY: 'ok', HANDED: 'neutral' };
const STEP_SYMBOL = { RECEIVED: '● ', PREPARING: '▲ ', READY: '✓ ', HANDED: '' };
const STEPS = [['RECEIVED', 'Reçues'], ['PREPARING', 'En préparation'], ['READY', 'Prêtes'], ['HANDED', 'Remises aujourd’hui']];

function orderCard(o) {
  const c = h('article', { class: 'card' });
  const parts = [];
  if (o.boxCount) parts.push(o.boxCount + (o.boxCount > 1 ? ' boîtes' : ' boîte') + ' · ' + o.portionCount + (o.portionCount > 1 ? ' portions' : ' portion') + ' à emballer');
  if (o.cartCount) parts.push(o.cartCount + (o.cartCount > 1 ? ' articles' : ' article') + ' du chariot');
  c.append(h('div', { class: 'row' }, h('strong', {}, clock(o.placedAt)), pill(STEP_CLASS[o.step] || 'neutral', (STEP_SYMBOL[o.step] || '') + o.stepLabel), pill('neutral', o.modeLabel), pill(o.source === 'PHONE' ? 'soon' : 'neutral', o.source === 'PHONE' ? '☎ Téléphone' : '🌐 Site'),
    o.readyTomorrow ? pill('urgent', '⏱ Prête demain') : null,
    o.boxCount && o.cartCount ? pill('neutral', 'Mixte') : o.cartCount ? pill('neutral', 'Chariot seul') : null,
    h('span', { class: 'muted' }, 'n° ' + o.orderId.slice(0, 8).toUpperCase())),
  h('p', { class: 'muted' }, parts.join(' + ')));
  if (o.mode === 'DELIVERY') {
    c.append(h('p', {}, 'Lieu : ' + (o.address || 'non précisé') + (o.position || o.areaPosition ? ' · position partagée' : '')));
    if (o.position) {
      c.append(h('p', {}, h('a', { href: 'https://www.openstreetmap.org/?mlat=' + o.position.split(',')[0] + '&mlon=' + o.position.split(',')[1] + '#map=18/' + o.position.split(',')[0] + '/' + o.position.split(',')[1], target: '_blank', rel: 'noopener noreferrer' }, 'Voir la position exacte sur la carte (' + o.position + ')')));
    }
  }
  if (o.phoneMasked) c.append(h('p', { class: 'hint' }, 'Téléphone : ' + o.phoneMasked));
  if (o.boxCount) {
    const bl = h('div', { class: 'part' }, h('p', { class: 'strong' }, '▣ Boîtes · à emballer en cuisine'));
    for (const box of o.boxes) {
      bl.append(h('p', { class: 'strong' }, box.name), h('ul', { class: 'lines' }, box.items.map((it) => h('li', {}, it.quantity + ' × ' + it.name + (it.variant ? ' · ' + it.variant : '')))));
    }
    c.append(bl);
  }
  if (o.cartCount) {
    c.append(h('div', { class: 'part chariot' }, h('p', { class: 'strong' }, '🛒 Chariot · à sortir du frigo'),
      h('ul', { class: 'lines' }, o.cart.map((l) => h('li', {}, l.quantity + ' × ' + l.name + (l.variant ? ' · ' + l.variant : '') + ' ',
        l.onDemand ? h('span', { class: 'tag urgent' }, 'Sur commande') : null,
        h('span', { class: 'tag neutral' }, l.storage === 'SURGELE' ? 'Surgelé' : 'Frais')))),
      null));
  }
  // Une action par étape : reçue → commencer ; en préparation → prête ; prête → remise ; remise → rien.
  const NEXT = { RECEIVED: ['start', 'Commencer la préparation', 'Préparation commencée.'],
    PREPARING: ['ready', o.action, 'Commande prête : ' + o.action.replace('Prête · ', '') + '.'],
    READY: ['handed', o.mode === 'DELIVERY' ? 'Remise au livreur' : 'Remise au client', 'Commande remise.'] };
  const nx = NEXT[o.step];
  if (nx) {
    c.append(h('button', { 'data-k': 'order-' + o.orderId, onclick: async () => {
      try {
        await kcCall('POST', '/api/kitchen/orders/' + o.orderId + '/' + nx[0], null);
        say(nx[2]);
        await load(true);
      } catch (e) { /* message déjà affiché */ }
    } }, nx[1]));
  }
  return c;
}

/* ---------- Page ---------- */
function render() {
  const d = kc.data, root = document.getElementById('content');
  if (!d) return;
  root.replaceChildren();
  const all = (d.allOrders || d.orders).filter((o) => shopMatches(orderShop(o)));
  const by = (k) => all.filter((o) => o.step === k);
  const bar = h('div', { class: 'row', role: 'group', 'aria-label': 'Étape des commandes', style: 'margin:8px 0 12px' },
    STEPS.map(([k, label]) => h('button', { type: 'button', class: 'secondary', 'data-k': 'step-' + k, 'aria-pressed': String(kc.step === k),
      onclick: () => { kc.step = k; render(); } }, label + ' ' + by(k).length)));
  const shown = by(kc.step);
  root.append(h('h1', {}, 'Commandes à préparer'),
    h('p', { class: 'hint' }, 'Quatre étapes : reçue, en préparation, prête, remise. Cocher ou annoter n’est jamais obligatoire.'), bar,
    shown.length ? h('div', { class: 'list' }, shown.map(orderCard)) : h('div', { class: 'empty' }, 'Aucune commande à cette étape.'));
  const badge = document.getElementById('ordBadge');
  if (badge) { badge.textContent = String(d.orders.length); badge.hidden = !d.orders.length; badge.setAttribute('aria-label', d.orders.length + ' commandes à préparer'); }
}

async function load(force) {
  try {
    const [orders, allOrders] = await Promise.all([api('GET', '/api/kitchen/orders'), api('GET', '/api/kitchen/orders?scope=all')]);
    const key = JSON.stringify([orders, allOrders, bo.tab]);
    if (!force && key === kc.lastKey) return;   // rien n’a changé : pas de redessin
    kc.lastKey = key;
    kc.data = { orders, allOrders };
    render();
  } catch (e) {
    if (e.message !== 'session') say('Connexion au serveur interrompue. Nouvelle tentative…');
  }
}
