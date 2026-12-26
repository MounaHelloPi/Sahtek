// Choix de la boutique (Les deux, Portions cuites, Prêt à cuisiner, Goûters) dans la barre latérale ; filtre des commandes.
'use strict';

// Boutique : « all » (les deux), « cuites » (portions cuites : boîtes) « frigo » (prêt à cuisiner) ou « gouters » (goûters healthy) : les deux dernières passent par le chariot.
const orderShop = (o) => {
  const lines = o.cart || [], gout = lines.filter((l) => l.mealId.startsWith('g-')).length;
  const kinds = [o.boxCount ? 'cuites' : null, lines.length - gout ? 'frigo' : null, gout ? 'gouters' : null].filter(Boolean);
  return kinds.length > 1 ? 'both' : kinds[0] || 'cuites';
};
const shopMatches = (shop) => kc.shop === 'all' || shop === 'both' || shop === kc.shop;

// Le choix de boutique vit dans la barre latérale (#shopnav) ; rien à dessiner dans la page.
function shopSwitch() { return document.createDocumentFragment(); }
function sideShop() {
  const box = document.getElementById('shopnav');
  if (!box) return;
  const b = (id, label) => h('button', { type: 'button', 'data-k': 'shop-' + id, 'aria-pressed': String(kc.shop === id),
    onclick: () => { kc.shop = id; sideShop(); if (kc.data) render(); } }, label);
  box.replaceChildren(h('b', {}, 'Boutique'), h('div', { class: 'seg3', role: 'group', 'aria-label': 'Boutique' },
    b('all', 'Les deux'), b('cuites', 'Portions cuites'), b('frigo', 'Prêt à cuisiner'), b('gouters', 'Goûters healthy')));
  box.hidden = !(bo.tab === 'commandes');
}

