// Mode Focus de la cuisine : une seule action à la fois, le reste replié. Maquette de Mouna (24 déc. 2026).
// Réutilise les cartes de cuisine.js (needCard, cookCard, vitrineRow, orderCard) : aucune logique métier ici,
// seulement l'ordre d'affichage. Données SIMULÉES. Chargé après cuisine.js ; rien n'est appelé au chargement.
// Point d'extension : window.kcFocusTasks = [(data, comp) => [{ key, rank, level, title, card: () => Element }]]
// pour qu'une autre boutique (frigo, commandes mixtes) ajoute ses tâches. rank : 0 rupture, 1 urgent, 2 bientôt, 3 à faire.
'use strict';

const FOCUS_KEY = 'sahtek.kitchen.focus';
kc.focus = (() => { try { return localStorage.getItem(FOCUS_KEY) !== '0'; } catch (e) { return true; } })();
kc.snz = [];      // « Plus tard » : tâches repoussées en fin de liste
kc.pin = null;    // « Faire en premier »

const RANK_LABEL = { 0: 'Rupture', 1: 'Urgent', 2: 'Bientôt', 3: 'À faire' };

function setFocus(on) {
  kc.focus = on;
  try { localStorage.setItem(FOCUS_KEY, on ? '1' : '0'); } catch (e) { /* facultatif */ }
  render();
}

// Boutique : « all » (les deux), « cuites » (portions cuites : boîtes) ou « frigo » (prêt à cuire : chariot).
const orderShop = (o) => (o.boxCount && o.cartCount ? 'both' : o.cartCount ? 'frigo' : 'cuites');
const shopMatches = (shop) => kc.shop === 'all' || shop === 'both' || shop === kc.shop;

// Le choix de boutique vit dans la barre latérale (#shopnav) ; rien à dessiner dans la page.
function shopSwitch() { return document.createDocumentFragment(); }
function sideShop() {
  const box = document.getElementById('shopnav');
  if (!box) return;
  const b = (id, label) => h('button', { type: 'button', 'data-k': 'shop-' + id, 'aria-pressed': String(kc.shop === id),
    onclick: () => { kc.shop = id; kc.pin = null; sideShop(); if (kc.data) render(); } }, label);
  box.replaceChildren(h('b', {}, 'Boutique'), h('div', { class: 'seg3', role: 'group', 'aria-label': 'Boutique' },
    b('all', 'Les deux'), b('cuites', 'Portions cuites'), b('frigo', 'Prêt à cuire')));
  box.hidden = !(bo.tab === 'cuisine' || bo.tab === 'commandes');
}

function viewSwitch() {
  const b = (on, label) => h('button', { type: 'button', 'data-k': 'view-' + (on ? 'focus' : 'full'), 'aria-pressed': String(kc.focus === on),
    onclick: () => setFocus(on) }, label);
  return h('div', { class: 'toolbar' }, h('strong', {}, 'Affichage'),
    h('span', { class: 'view-switch', role: 'group', 'aria-label': 'Affichage de la cuisine' }, b(true, 'Focus'), b(false, 'Vue complète')));
}

function focusTasks(d, comp, alerting, cooking) {
  const T = [];
  const cuites = kc.shop !== 'frigo';
  for (const a of (cuites ? d.alerts : []).filter((x) => alerting.has(x.portionId))) {
    const rank = a.level === 'OUT' ? 0 : a.level === 'URGENT' ? 1 : 2;
    T.push({ key: 'a:' + a.portionId, rank, level: a.levelLabel, title: 'Lancer un lot : ' + a.name, card: () => needCard(a, comp[a.portionId]) });
  }
  for (const c of (cuites ? d.components : []).filter((x) => expiredBac(x))) {
    T.push({ key: 'e:' + c.portionId, rank: 1, level: 'Durée max dépassée', title: 'Retirer le bac : ' + c.name, card: () => vitrineRow(c) });
  }
  for (const o of d.orders.filter((x) => shopMatches(orderShop(x)))) {
    T.push({ key: 'o:' + o.orderId, rank: 2, level: 'Commande', title: 'Commande de ' + clock(o.placedAt) + ' · ' + [o.boxCount ? o.boxCount + (o.boxCount > 1 ? ' boîtes' : ' boîte') : '', o.cartCount ? o.cartCount + ' au chariot' : ''].filter(Boolean).join(' + '), card: () => orderCard(o) });
  }
  for (const b of (cuites ? d.batches : [])) {
    T.push({ key: 'b:' + b.batchId, rank: 3, level: 'En cuisson', title: 'Mettre en vitrine : ' + b.name, card: () => cookCard(b, comp[b.portionId]) });
  }
  for (const fn of window.kcFocusTasks || []) T.push(...fn(d, comp));
  const snz = kc.snz;
  return T.map((t, i) => ({ t, i })).sort((x, y) => {
    const px = x.t.key === kc.pin ? 0 : 1, py = y.t.key === kc.pin ? 0 : 1;
    if (px !== py) return px - py;
    const sx = snz.indexOf(x.t.key), sy = snz.indexOf(y.t.key);
    if ((sx < 0) !== (sy < 0)) return sx < 0 ? -1 : 1;
    if (sx >= 0 && sy >= 0) return sx - sy;
    return x.t.rank - y.t.rank || x.i - y.i;
  }).map((x) => x.t);
}

// Quatre indicateurs lus sur les données du jour (simulées) : rien n'est calculé ici qui ne vienne de l'API.
function kpiRow(d, T) {
  const urgent = T.filter((t) => t.rank <= 1).length;
  const k = (n, label, cls) => h('li', { class: cls || '' }, h('b', {}, String(n)), h('span', {}, label));
  return h('ul', { class: 'kpis', 'aria-label': 'Indicateurs du jour' },
    k(urgent, urgent > 1 ? 'urgences' : 'urgence', urgent ? 'alert' : ''),
    k(d.alerts.length, d.alerts.length > 1 ? 'portions à lancer' : 'portion à lancer'),
    k(d.batches.length, d.batches.length > 1 ? 'lots en cuisson' : 'lot en cuisson'),
    k(d.orders.length, d.orders.length > 1 ? 'commandes à préparer' : 'commande à préparer'));
}

// Renvoie les éléments à ajouter sous la barre de service : la prochaine action, « Ensuite », puis le détail replié.
function kcFocusView(d, comp, alerting, cooking, detail) {
  const T = focusTasks(d, comp, alerting, cooking);
  kc.snz = kc.snz.filter((k) => T.some((t) => t.key === k));
  const out = [kpiRow(d, T)];
  if (!T.length) {
    out.push(h('section', { class: 'hero calm', 'aria-label': 'Prochaine action' }, h('h2', {}, 'Rien à faire pour l’instant.'),
      h('p', { class: 'hint' }, 'Tout est à jour. Une action apparaît ici dès qu’elle est utile ; le détail reste plus bas.')));
  } else {
    const [first, ...rest] = T, urgent = first.rank <= 1;
    const hero = h('section', { class: 'hero' + (urgent ? ' urg' : ''), 'aria-label': 'Prochaine action' },
      h('p', { class: 'kick' }, h('span', { class: 'tag ' + (first.rank === 0 ? 'out' : first.rank === 1 ? 'urgent' : 'soon') },
        (first.rank === 0 ? '■ ' : first.rank === 1 ? '▲ ' : '● ') + 'Prochaine action'),
      h('span', { class: 'muted' }, first.level)),
      first.card());
    if (rest.length) {
      hero.append(h('div', { class: 'row' }, h('button', { class: 'secondary', type: 'button', 'data-k': 'later',
        onclick: () => { kc.pin = null; kc.snz = kc.snz.filter((k) => k !== first.key); kc.snz.push(first.key); render(); } }, 'Plus tard'),
      h('span', { class: 'hint' }, 'Encore ' + rest.length + ' après celle-ci.')));
    }
    out.push(hero);
    if (rest.length) {
      out.push(h('section', { 'aria-labelledby': 'nextH' }, h('h2', { class: 'sub', id: 'nextH' }, 'Ensuite'),
        h('ul', { class: 'next' }, rest.slice(0, 3).map((t) => h('li', {}, h('span', { class: 'nt' }, t.title),
          t.rank <= 1 ? h('span', { class: 'tag ' + (t.rank === 0 ? 'out' : 'urgent') }, (t.rank === 0 ? '■ ' : '▲ ') + RANK_LABEL[t.rank]) : null,
          h('button', { class: 'secondary', type: 'button', 'data-k': 'first-' + t.key, onclick: () => { kc.pin = t.key; render(); } }, 'Faire en premier')))),
        rest.length > 3 ? h('p', { class: 'hint' }, 'et ' + (rest.length - 3) + ' autre' + (rest.length > 4 ? 's' : '') + ', dans « Tout le détail ».') : null));
    }
  }
  const det = h('details', { class: 'all', 'data-k': 'all' }, h('summary', {}, 'Tout le détail (colonnes, vitrine)'), h('div', {}, ...detail));
  det.open = !!kc.openAll;
  det.ontoggle = () => { kc.openAll = det.open; };
  out.push(det);
  return out;
}
