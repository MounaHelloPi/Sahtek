// Carte : catégories, éléments et leur ordre, pour chaque boutique (maquette Clair validée). Les changements restent en
// brouillon jusqu'à « Enregistrer » ; le client les voit tout de suite, sans redéploiement. Retirer n'efface rien :
// l'élément quitte la carte, les anciennes commandes et le journal le gardent. Données SIMULÉES.
// Tout texte venu du serveur passe par textContent (h() ne met jamais de HTML).
'use strict';

const CARTE_SHOPS = [['cuites', 'Portions cuites'], ['frigo', 'Prêt à cuire']];
// Libellé client d'un plat prêt à cuire indisponible : un seul endroit à changer (sens « sur commande » à préciser avec Mouna).
const FRIGO_UNAVAILABLE_LABEL = 'Bientôt de retour';
const ca = { shop: 'cuites', saved: null, draft: null, cat: null, busy: false, msg: '', adding: false };

const caDirty = () => !!ca.draft && JSON.stringify(ca.draft) !== JSON.stringify(ca.saved);
window.carteDirty = caDirty;

async function viewCarte() {
  const root = $('backoffice');
  root.replaceChildren(h('p', { class: 'hint' }, 'Chargement de la carte…'));
  try {
    const c = await api('GET', '/api/carte/' + ca.shop);
    ca.saved = JSON.parse(JSON.stringify(c));
    ca.draft = JSON.parse(JSON.stringify(c));
    if (!ca.draft.categories.some((k) => k.id === ca.cat)) ca.cat = ca.draft.categories[0] && ca.draft.categories[0].id;
    ca.msg = '';
    caRender();
  } catch (e) {
    if (e.status !== 401) root.replaceChildren(h('p', { class: 'err', role: 'alert' }, 'Impossible de charger la carte.'));
  }
}

function caSwitchShop(shop) {
  if (shop === ca.shop) return;
  if (caDirty() && !confirm('Des modifications ne sont pas enregistrées. Quitter quand même ?')) return;
  ca.shop = shop; ca.cat = null; ca.adding = false;
  viewCarte();
}

function caMove(list, index, delta) {
  const j = index + delta;
  if (j < 0 || j >= list.length) return;
  [list[index], list[j]] = [list[j], list[index]];
}

// Déplace un élément parmi ceux de sa catégorie (l'ordre global reste une seule liste).
function caMoveItem(item, delta) {
  const all = ca.draft.items;
  const same = all.filter((i) => i.category === item.category);
  const pos = same.indexOf(item), other = same[pos + delta];
  if (!other) return;
  const a = all.indexOf(item), b = all.indexOf(other);
  [all[a], all[b]] = [all[b], all[a]];
  caRender();
}

function caStatus(i, c) {
  if (i.retired) return pill('neutral', '▬ Retiré');
  if (i.hidden || (c && c.hidden)) return pill('neutral', '◌ Masqué pour le client');
  if (ca.shop === 'frigo' && !i.available) return pill('urgent', '▲ ' + FRIGO_UNAVAILABLE_LABEL);
  return pill('ok', '● Visible pour le client');
}

function caRender() {
  const root = $('backoffice'), d = ca.draft;
  const cat = d.categories.find((k) => k.id === ca.cat) || d.categories[0];
  const shopTabs = h('div', { class: 'view-switch', role: 'group', 'aria-label': 'Boutique de la carte' },
    CARTE_SHOPS.map(([id, label]) => h('button', { type: 'button', 'aria-pressed': String(ca.shop === id), onclick: () => caSwitchShop(id) }, label)));

  // --- catégories
  const catList = h('ul', { class: 'carte-list', 'aria-label': 'Catégories' });
  d.categories.forEach((k, idx) => {
    const n = d.items.filter((i) => i.category === k.id && !i.retired).length;
    catList.append(h('li', { class: 'carte-row' + (cat && k.id === cat.id ? ' sel' : '') },
      h('button', { type: 'button', class: 'carte-pick secondary', 'aria-pressed': String(!!cat && k.id === cat.id), onclick: () => { ca.cat = k.id; ca.adding = false; caRender(); } },
        h('strong', {}, k.name), h('span', { class: 'hint' }, n + (n > 1 ? ' éléments' : ' élément') + (k.hidden ? ' · masquée' : ''))),
      h('span', { class: 'carte-acts' },
        h('button', { type: 'button', class: 'secondary', 'aria-label': 'Monter ' + k.name, disabled: idx === 0, onclick: () => { caMove(d.categories, idx, -1); caRender(); } }, '↑'),
        h('button', { type: 'button', class: 'secondary', 'aria-label': 'Descendre ' + k.name, disabled: idx === d.categories.length - 1, onclick: () => { caMove(d.categories, idx, 1); caRender(); } }, '↓'))));
  });
  const newCat = h('input', { id: 'newCat', maxlength: '60', 'aria-label': 'Nom de la nouvelle catégorie', placeholder: 'Nouvelle catégorie' });
  const addCat = () => {
    const name = newCat.value.trim();
    if (!name) { ca.msg = 'Donne un nom à la catégorie.'; return caRender(); }
    if (d.categories.some((k) => k.name.toLowerCase() === name.toLowerCase())) { ca.msg = 'Cette catégorie existe déjà.'; return caRender(); }
    const id = 'new-' + Date.now();
    d.categories.push({ id, name, hidden: false, custom: true });
    ca.cat = id; ca.msg = ''; caRender();
  };
  newCat.onkeydown = (e) => { if (e.key === 'Enter') { e.preventDefault(); addCat(); } };

  const left = h('section', { class: 'card', 'aria-labelledby': 'catH' }, h('h2', { id: 'catH' }, 'Catégories'),
    h('p', { class: 'hint' }, 'L’ordre ici est celui que le client voit.'), catList,
    h('div', { class: 'row', style: 'margin-top:10px' }, newCat, h('button', { type: 'button', class: 'secondary', onclick: addCat }, '+ Ajouter')));

  // --- éléments de la catégorie choisie
  const items = cat ? d.items.filter((i) => i.category === cat.id) : [];
  const right = h('section', { class: 'card', 'aria-labelledby': 'itH' });
  if (!cat) {
    right.append(h('h2', { id: 'itH' }, 'Éléments'), h('p', { class: 'empty' }, 'Aucune catégorie.'));
  } else {
    const catName = h('input', { value: cat.name, maxlength: '60', 'aria-label': 'Nom de la catégorie', onchange: (e) => { cat.name = e.target.value.trim() || cat.name; caRender(); } });
    const catHide = h('button', { type: 'button', class: 'secondary', 'aria-pressed': String(cat.hidden), onclick: () => { cat.hidden = !cat.hidden; caRender(); } },
      cat.hidden ? 'Catégorie masquée · Afficher' : 'Masquer la catégorie');
    right.append(h('div', { class: 'row', style: 'justify-content:space-between' }, h('h2', { id: 'itH' }, 'Éléments · ' + cat.name), h('span', { class: 'row' }, catName, catHide)));
    if (!items.length) right.append(h('p', { class: 'empty' }, 'Aucun élément dans cette catégorie.'));
    const visible = items.filter((i) => !i.retired), retired = items.filter((i) => i.retired);
    const list = h('ul', { class: 'carte-list', 'aria-label': 'Éléments de ' + cat.name });
    visible.forEach((i) => list.append(caItemRow(i, cat, items)));
    right.append(list);
    if (retired.length) {
      const det = h('details', { class: 'all' }, h('summary', {}, 'Retirés (' + retired.length + ') · gardés dans l’historique'),
        h('div', {}, h('ul', { class: 'carte-list' }, retired.map((i) => caItemRow(i, cat, items)))));
      right.append(det);
    }
    right.append(caAddItem(cat));
  }

  // --- vue du client
  const clientView = h('details', { class: 'all' }, h('summary', {}, 'Voir la vue du client'),
    h('div', {}, d.categories.filter((k) => !k.hidden).map((k) => {
      const shown = d.items.filter((i) => i.category === k.id && !i.hidden && !i.retired);
      return shown.length ? h('div', {}, h('h3', {}, k.name), h('p', {}, shown.map((i) => i.name + (ca.shop === 'frigo' && !i.available ? ' (' + FRIGO_UNAVAILABLE_LABEL + ')' : '')).join(' · '))) : null;
    })));

  const dirty = caDirty();
  const bar = h('div', { class: 'savebar', role: 'region', 'aria-label': 'Enregistrement de la carte' },
    h('span', { 'aria-live': 'polite' }, ca.msg ? h('span', { class: 'err' }, ca.msg) : dirty ? '● Modifications non enregistrées' : 'Aucune modification'),
    h('span', { class: 'row' },
      h('button', { type: 'button', class: 'secondary', disabled: !dirty || ca.busy, onclick: () => { ca.draft = JSON.parse(JSON.stringify(ca.saved)); ca.msg = ''; caRender(); } }, 'Annuler tout'),
      h('button', { type: 'button', disabled: !dirty || ca.busy, onclick: caSave }, 'Enregistrer')));

  root.replaceChildren(h('div', { class: 'row', style: 'justify-content:space-between' }, h('h1', {}, 'Carte'), shopTabs),
    h('p', { class: 'hint' }, 'Données simulées. Ce que tu enregistres ici est visible tout de suite côté client, sans redéploiement. Retirer un élément ne l’efface pas : les anciennes commandes le gardent.'),
    h('div', { class: 'carte-grid' }, left, right), clientView, bar);
}

function caItemRow(i, cat, siblings) {
  const d = ca.draft;
  const pos = siblings.filter((x) => !x.retired).indexOf(i), last = siblings.filter((x) => !x.retired).length - 1;
  const name = h('input', { value: i.name, maxlength: '60', 'aria-label': 'Nom de l’élément', onchange: (e) => { i.name = e.target.value.trim() || i.name; caRender(); } });
  const move = h('select', { 'aria-label': 'Catégorie de ' + i.name, onchange: (e) => { i.category = e.target.value; ca.cat = i.category; caRender(); } },
    d.categories.map((k) => h('option', { value: k.id, selected: k.id === i.category }, k.name)));
  const row = h('li', { class: 'carte-item' + (i.retired ? ' off' : '') },
    h('div', { class: 'carte-main' }, name, caStatus(i, cat)),
    h('div', { class: 'carte-acts' },
      i.retired ? null : [
        h('button', { type: 'button', class: 'secondary', 'aria-label': 'Monter ' + i.name, disabled: pos <= 0, onclick: () => caMoveItem(i, -1) }, '↑'),
        h('button', { type: 'button', class: 'secondary', 'aria-label': 'Descendre ' + i.name, disabled: pos >= last, onclick: () => caMoveItem(i, 1) }, '↓'),
        h('button', { type: 'button', class: 'secondary', 'aria-pressed': String(i.hidden), onclick: () => { i.hidden = !i.hidden; caRender(); } }, i.hidden ? 'Afficher' : 'Masquer'),
        ca.shop === 'frigo' ? h('button', { type: 'button', class: 'secondary', 'aria-pressed': String(!i.available), onclick: () => { i.available = !i.available; caRender(); } },
          i.available ? 'Passer en « ' + FRIGO_UNAVAILABLE_LABEL + ' »' : 'Remettre disponible') : null,
        move],
      h('button', { type: 'button', class: i.retired ? 'secondary' : 'danger', onclick: () => { i.retired = !i.retired; caRender(); } }, i.retired ? 'Restaurer' : 'Retirer')));
  if (ca.shop === 'frigo' && !i.retired) {
    const price = h('input', { type: 'number', step: '0.1', min: '0', value: String(i.price), 'aria-label': 'Prix de ' + i.name + ' (DT)', style: 'width:90px',
      onchange: (e) => { const v = parseFloat(e.target.value); if (v > 0) i.price = v; caRender(); } });
    row.append(h('div', { class: 'carte-sub hint' }, 'Prix (DT, simulé) ', price, ' · ' + (i.storage === 'SURGELE' ? 'Surgelé' : 'Frais') + ' · ' + i.shelfLifeDays + ' j'));
  }
  return row;
}

function caAddItem(cat) {
  if (ca.shop !== 'frigo') {
    return h('p', { class: 'hint' }, 'Ajouter une portion cuite demande un stock et un profil horaire : pas encore possible ici. Tu peux renommer, ordonner, masquer ou retirer.');
  }
  if (!ca.adding) return h('p', {}, h('button', { type: 'button', class: 'secondary', onclick: () => { ca.adding = true; caRender(); } }, '+ Ajouter un plat dans « ' + cat.name + ' »'));
  const f = {
    name: h('input', { id: 'nName', maxlength: '60', 'aria-label': 'Nom du plat' }),
    price: h('input', { id: 'nPrice', type: 'number', step: '0.1', min: '0', 'aria-label': 'Prix en DT' }),
    storage: h('select', { 'aria-label': 'Conservation' }, h('option', { value: 'FRAIS' }, 'Frais'), h('option', { value: 'SURGELE' }, 'Surgelé')),
    life: h('input', { type: 'number', min: '1', max: '365', value: '3', 'aria-label': 'Conservation en jours' }),
    cook: h('input', { type: 'number', min: '0', max: '240', value: '10', 'aria-label': 'Cuisson en minutes' }),
    desc: h('input', { maxlength: '120', 'aria-label': 'Description' }),
  };
  const ok = () => {
    const price = parseFloat(f.price.value);
    if (!f.name.value.trim() || !(price > 0)) { ca.msg = 'Nom et prix du plat à renseigner.'; return caRender(); }
    ca.draft.items.push({ id: 'new-' + Date.now(), category: cat.id, name: f.name.value.trim(), hidden: false, retired: false, price,
      available: true, description: f.desc.value.trim(), storage: f.storage.value, shelfLifeDays: parseInt(f.life.value, 10) || 3,
      cookMinutes: parseInt(f.cook.value, 10) || 0, custom: true });
    ca.adding = false; ca.msg = ''; caRender();
  };
  return h('div', { class: 'card', style: 'background:var(--bg)' }, h('h3', {}, 'Nouveau plat prêt à cuire'),
    h('div', { class: 'carte-form' }, h('label', {}, 'Nom', f.name), h('label', {}, 'Prix (DT, simulé)', f.price), h('label', {}, 'Conservation', f.storage),
      h('label', {}, 'Jours', f.life), h('label', {}, 'Cuisson (min)', f.cook), h('label', {}, 'Description', f.desc)),
    h('div', { class: 'row' }, h('button', { type: 'button', onclick: ok }, 'Ajouter au brouillon'),
      h('button', { type: 'button', class: 'secondary', onclick: () => { ca.adding = false; caRender(); } }, 'Annuler')));
}

async function caSave() {
  ca.busy = true; caRender();
  try {
    const saved = await api('PUT', '/api/carte/' + ca.shop, { carte: ca.draft });
    ca.saved = JSON.parse(JSON.stringify(saved)); ca.draft = JSON.parse(JSON.stringify(saved));
    if (!ca.draft.categories.some((k) => k.id === ca.cat)) ca.cat = ca.draft.categories[0].id;
    ca.msg = ''; ca.busy = false; caRender();
    if (typeof toast === 'function') toast('Carte enregistrée : visible côté client.');
  } catch (e) {
    ca.busy = false; ca.msg = (e && e.message && e.message !== 'session' && e.message) || 'Enregistrement impossible.'; caRender();
  }
}
