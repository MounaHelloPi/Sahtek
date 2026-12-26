// Backoffice : connexion, navigation par rôle, paramétrage à chaud, journal, comptes (ADR 0021).
// Les droits sont vérifiés par le serveur à chaque appel ; ici on ne fait que ne pas proposer ce qui serait refusé.
// Données SIMULÉES. Tout le texte venu du serveur passe par textContent, jamais par innerHTML.
'use strict';

const ROLE_RANK = { cuisine: 1, operateur: 2, admin: 3 };
const ROLE_LABEL = { cuisine: 'Cuisine', operateur: 'Opérateur', admin: 'Administrateur' };
const FILE_ONLY = [
  ['Base de données, flux SSE (délai, battement)', 'Technique : redémarrage nécessaire.'],
  ['Fournisseur de langage : type, modèle, budgets, plafond d’appels',
    'Désactivé (NONE). Les clés restent en variables d’environnement, jamais ici (NFR-6).'],
  ['Catalogue : identifiants, catégories, profils horaires, grammages',
    'Structure du produit : modifiée par le code et revue (règle 4).'],
  ['Par portion : prix, grammage, profil horaire, capacité du grill, stock minimal du profil horaire',
    'Fichier. Stock, seuil bas, taille de lot, délai et durée en vitrine se règlent dans « Portions » (ADR 0025).'],
  ['Fuseau horaire', 'Africa/Tunis : changer le fuseau fausserait les profils et l’heure limite.'],
  ['Scénario du simulateur (graine, volumes)',
    'Jamais modifié à chaud : les chiffres doivent rester reproductibles (règle 5).'],
];
const RIGHTS = [
  ['Voir les alertes, lancer, marquer prêt, retirer / jeter', 'Oui', 'Oui', 'Oui'],
  ['Voir le stock (chiffres)', 'Oui', 'Oui', 'Oui'],
  ['Consulter le paramétrage', 'Oui (lecture)', 'Oui', 'Oui'],
  ['Modifier marge, fenêtre, qualité, caisse, téléphone', 'Non', 'Oui', 'Oui'],
  ['Changer la politique du moteur', 'Non', 'Non', 'Oui'],
  ['Journal des changements', 'Non', 'Oui', 'Oui'],
  ['Comptes et rôles', 'Non', 'Non', 'Oui'],
  ['Relire le lexique appris de Sami', 'Non', 'Non', 'Oui'],
  ['Entraînement de Sami (contexte, consommation, mots, essai)', 'Non', 'Non', 'Oui'],
];

const MODE_LABEL = { MANUAL: 'Mode manuel', ASSISTANT: 'Assistant' };
const bo = { me: null, tab: 'cuisine', settings: [], draft: {}, timer: null, names: {} };

const $ = (id) => document.getElementById(id);
function h(tag, attrs, ...children) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v === false || v === null || v === undefined) continue;
    if (k === 'class') e.className = v;
    else if (k.startsWith('on')) e[k] = v;
    else if (v === true) e.setAttribute(k, '');
    else e.setAttribute(k, v);
  }
  for (const c of children.flat()) if (c !== null && c !== undefined && c !== false) e.append(c);
  return e;
}
const can = (role) => ROLE_RANK[bo.me.role] >= ROLE_RANK[role];
const pill = (cls, text) => h('span', { class: 'pill ' + cls }, text);

async function api(method, url, body) {
  const r = await fetch(url, {
    method, headers: body ? { 'Content-Type': 'application/json' } : undefined,
    body: body ? JSON.stringify(body) : undefined,
  });
  let data = null;
  try { data = await r.json(); } catch (e) { /* corps vide */ }
  if (r.status === 401 && url !== '/api/auth/login' && url !== '/api/auth/me') {
    sessionLost();
    throw Object.assign(new Error('session'), { status: 401 });
  }
  if (!r.ok) throw Object.assign(new Error((data && data.message) || 'Erreur'), { status: r.status, data });
  return data;
}

function toast(message, undo) {
  const host = $('toastHost');
  host.replaceChildren();
  const t = h('div', { class: 'toast' }, h('span', {}, message));
  if (undo) {
    t.append(h('button', { onclick: async () => { host.replaceChildren(); await undo(); } }, 'Annuler'));
  }
  host.append(t);
  setTimeout(() => { if (host.contains(t)) host.replaceChildren(); }, 8000);
}

/* ---------- Session ---------- */
function sessionLost() {
  if (!bo.me) return;
  bo.me = null;
  showLogin('Ta session a expiré. Reconnecte-toi.');
}
window.onSessionLost = sessionLost;

function hideAll() {
  for (const id of ['login', 'cuisine', 'backoffice', 'nav', 'shopnav']) $(id).hidden = true;
  $('who').replaceChildren();
}

function showLogin(message) {
  hideAll();
  clearInterval(bo.timer);
  const status = h('p', { class: 'err', role: 'alert', id: 'loginErr' }, message || '');
  const name = h('input', { id: 'loginName', autocomplete: 'username', required: true, maxlength: '30' });
  const pin = h('input', { id: 'loginPin', type: 'password', inputmode: 'numeric', autocomplete: 'current-password',
    required: true, maxlength: '8', size: '8' });
  const form = h('form', {
    onsubmit: async (ev) => {
      ev.preventDefault();
      status.textContent = '';
      try {
        bo.me = await api('POST', '/api/auth/login', { name: name.value, pin: pin.value });
        pin.value = '';
        bo.tab = 'cuisine';
        showApp();
      } catch (e) {
        pin.value = '';
        status.textContent = e.status === 429 ? e.message : e.status === 401 ? e.message : 'Connexion impossible. Réessaie.';
      }
    },
  },
  h('div', {}, h('label', { for: 'loginName' }, h('strong', {}, 'Prénom')), h('br'), name),
  h('div', {}, h('label', { for: 'loginPin' }, h('strong', {}, 'Code personnel')), h('br'), pin),
  h('div', { class: 'row' }, h('button', { type: 'submit' }, 'Entrer')), status);
  $('login').replaceChildren(h('div', { class: 'card login' },
    h('h1', {}, 'Connexion au backoffice'),
    h('p', { class: 'muted' }, 'Réservé à l’équipe. Le client n’a aucun accès ici et ne voit jamais le stock.'),
    form,
    h('p', { class: 'muted' }, 'Après 5 codes faux de suite, le compte est bloqué 5 minutes. La session expire après 8 h, ou 30 min sans activité.')));
  $('login').hidden = false;
  name.focus();
}

async function logout() {
  try { await api('POST', '/api/auth/logout'); } catch (e) { /* déjà déconnecté */ }
  bo.me = null;
  bo.draft = {};
  showLogin('');
}

/* ---------- Cadre ---------- */
function tabs() {
  const t = [['cuisine', 'Aujourd’hui'], ['commandes', 'Commandes']];
  if (can('operateur')) t.push(['carte', 'Carte']);
  t.push(['params', 'Paramétrage']);
  if (can('operateur')) t.push(['journal', 'Journal des changements']);
  if (can('admin')) t.push(['comptes', 'Comptes et rôles'], ['sami', 'Sami : mots appris'], ['entrainement', 'Sami : entraînement']);
  return t;
}

// Icônes de la barre latérale (traits fins, décoratives : le libellé porte le sens).
const NAV_ICON = {
  cuisine: 'M3 11l9-8 9 8M5 10v10h14V10', commandes: 'M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6',
  carte: 'M4 5h16M4 12h16M4 19h10M18 17v4M16 19h4',
  params: 'M4 7h10M18 7h2M4 17h2M10 17h10M14 5v4M6 15v4', journal: 'M5 4h14v16H5zM9 9h6M9 13h6',
  comptes: 'M16 11a4 4 0 10-8 0 4 4 0 008 0zM4 21c0-4 4-6 8-6s8 2 8 6', sami: 'M4 5h16v11H9l-5 4zM8 9h8',
  entrainement: 'M12 3l2.5 5 5.5.8-4 3.9 1 5.5-5-2.7-5 2.7 1-5.5-4-3.9 5.5-.8z',
};
function navIcon(id) {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', '0 0 24 24'); svg.setAttribute('aria-hidden', 'true');
  const p = document.createElementNS(ns, 'path'); p.setAttribute('d', NAV_ICON[id] || NAV_ICON.cuisine);
  svg.append(p);
  return svg;
}

function toggleMenu(open) {
  const on = open === undefined ? !document.body.classList.contains('menu-open') : open;
  document.body.classList.toggle('menu-open', on);
  const b = $('menuBtn'); if (b) b.setAttribute('aria-expanded', String(on));
}
window.toggleMenu = toggleMenu;

function showApp() {
  hideAll();
  toggleMenu(false);
  $('who').append(h('span', {}, h('strong', {}, bo.me.name), ' · ' + bo.me.roleLabel),
    h('button', { class: 'secondary', onclick: logout }, 'Se déconnecter'));
  // Pilotage d'abord (Aujourd'hui, Commandes, Paramétrage) ; l'administration dans son propre groupe.
  const main3 = ['cuisine', 'commandes', 'carte', 'params'];
  const items = [h('div', { class: 'grp' }, 'Pilotage')];
  tabs().forEach(([id, label], i, all) => {
    const adm = !main3.includes(id);
    if (adm && (i === 0 || main3.includes(all[i - 1][0]))) items.push(h('div', { class: 'grp' }, 'Administration'));
    items.push(h('button', { 'aria-current': bo.tab === id ? 'page' : false, 'data-tab': id, onclick: () => go(id) },
      navIcon(id), h('span', {}, label), id === 'commandes' ? h('span', { class: 'badge', id: 'ordBadge', hidden: true }) : null));
  });
  $('nav').replaceChildren(...items);
  $('nav').hidden = false;
  if (typeof sideShop === 'function') sideShop();
  clearInterval(bo.timer);
  if (bo.tab === 'cuisine' || bo.tab === 'commandes') {
    $('cuisine').hidden = false;
    load(true);
    bo.timer = setInterval(() => load(false), 5000);
  } else {
    $('backoffice').hidden = false;
    ({ carte: viewCarte, params: viewParams, journal: viewJournal, comptes: viewAccounts, sami: viewSami, entrainement: viewTraining })[bo.tab]();
  }
}

function go(tab) {
  if (bo.tab === 'carte' && tab !== 'carte' && typeof carteDirty === 'function' && carteDirty() &&
      !confirm('Des modifications de la carte ne sont pas enregistrées. Quitter quand même ?')) return;
  if (bo.tab === 'params' && tab !== 'params' && (Object.keys(bo.draft).length || portionsDirty()) &&
      !confirm('Des modifications ne sont pas enregistrées. Quitter quand même ?')) return;
  if (tab !== 'params') { bo.draft = {}; pp.draft = {}; pp.sel.clear(); }
  bo.tab = tab;
  showApp();
}

/* ---------- Paramétrage ---------- */
const current = (s) => (s.key in bo.draft ? bo.draft[s.key] : s.value);

function validate(s, v) {
  if (s.type === 'CHOICE') return s.choices.some((c) => c.value === v) ? '' : 'Choix inconnu.';
  if (s.type === 'TIME') return /^([01]\d|2[0-3]):[0-5]\d$/.test(v) ? '' : 'Format HH:MM.';
  if (s.type === 'PHONE') return /^\+216 \d{2} \d{3} \d{3}$/.test(v) ? '' : 'Format +216 71 000 000.';
  const n = Number(String(v).replace(',', '.'));
  if (String(v).trim() === '' || Number.isNaN(n)) return 'Nombre attendu.';
  if (s.type === 'INT' && !Number.isInteger(n)) return 'Nombre entier attendu.';
  if (n < Number(s.min) || n > Number(s.max)) return 'Entre ' + s.min + ' et ' + s.max + '.';
  return '';
}
const norm = (s, v) => (s.type === 'INT' || s.type === 'DECIMAL' ? String(Number(String(v).replace(',', '.'))) : v);
const hasErrors = () => bo.settings.some((s) => s.key in bo.draft && validate(s, bo.draft[s.key]));

function paramNav() {
  const part = bo.part || 'general';
  const go2 = (p) => {
    if ((Object.keys(bo.draft).length || portionsDirty()) && !confirm('Des modifications ne sont pas enregistrées. Quitter quand même ?')) return;
    bo.draft = {}; pp.draft = {}; bo.part = p; viewParams();
  };
  return h('div', { class: 'row', role: 'group', 'aria-label': 'Parties du paramétrage' },
    h('button', { class: 'secondary', 'data-k': 'part-general', 'aria-pressed': String(part === 'general'), onclick: () => go2('general') }, 'Réglages généraux'),
    h('button', { class: 'secondary', 'data-k': 'part-portions', 'aria-pressed': String(part === 'portions'), onclick: () => go2('portions') }, 'Portions'));
}

async function viewParams() {
  const main = $('backoffice');
  if (bo.part === 'portions') { await viewPortions(main, paramNav()); return; }
  try { bo.settings = await api('GET', '/api/settings'); } catch (e) { return; }
  const readOnly = !can('operateur');
  const out = [paramNav(), h('h1', {}, 'Paramétrage de l’application'),
    h('p', { class: 'muted' }, readOnly
      ? 'Lecture seule pour ton rôle. Un opérateur ou l’administrateur peut modifier.'
      : 'Tu modifies à chaud ce que ton rôle permet ; chaque changement est enregistré dans le journal, avec sa raison si tu en donnes une.'),
    h('div', { class: 'row' }, pill('ok', 'À chaud'), h('span', { class: 'muted' }, 'appliqué dès l’enregistrement, borné, journalisé, rétablissable'),
      pill('neutral', 'Fichier'), h('span', { class: 'muted' }, 'reste dans application.yml'))];
  const groups = [...new Set(bo.settings.map((s) => s.group))];
  for (const g of groups) {
    const card = h('section', { class: 'card', 'aria-labelledby': 'g-' + groups.indexOf(g) }, h('h2', { id: 'g-' + groups.indexOf(g) }, g));
    bo.settings.filter((s) => s.group === g).forEach((s, i) => card.append(fieldRow(s, i === 0)));
    out.push(card);
  }
  out.push(h('section', { class: 'card' }, h('h2', {}, 'Reste dans le fichier de configuration'),
    h('table', {}, h('tbody', {}, FILE_ONLY.map(([a, b]) => h('tr', {}, h('td', {}, pill('neutral', 'Fichier'), ' ' + a), h('td', {}, b)))))));
  if (!readOnly) out.push(saveBar());
  main.replaceChildren(...out);
}

function fieldRow(s, first) {
  const id = 'f-' + s.key.replace(/\W/g, '_');
  const v = current(s);
  const changed = s.key in bo.draft;
  const err = changed ? validate(s, v) : '';
  let input;
  if (s.type === 'CHOICE') {
    input = h('select', { id, disabled: !s.editable }, s.choices.map((c) => h('option', { value: c.value, selected: c.value === v }, c.label)));
  } else {
    input = h('span', { class: 'row' },
      h('input', { id, value: s.type === 'DECIMAL' ? String(v).replace('.', ',') : v, readonly: !s.editable, size: s.type === 'PHONE' ? '16' : '7',
        inputmode: s.type === 'INT' || s.type === 'DECIMAL' ? 'decimal' : false, 'aria-describedby': id + '-h' }),
      s.unit ? h('span', {}, s.unit) : null);
  }
  const control = input.tagName === 'SELECT' ? input : input.querySelector('input');
  // Dès la frappe, la barre d'enregistrement suit : un clic direct sur « Enregistrer… » ne tombe plus sur un bouton grisé.
  control.addEventListener('input', () => {
    const value = norm(s, control.value);
    if (value === s.value) delete bo.draft[s.key]; else bo.draft[s.key] = value;
    const bar = document.querySelector('.savebar');
    if (bar) bar.replaceWith(saveBar());
  });
  // À la sortie du champ, seule la ligne est redessinée (pastille « Modifié », message d'erreur) : la barre
  // d'enregistrement reste en place, donc un clic dessus n'est pas perdu, et le focus suit le clavier (Tab).
  control.addEventListener('change', () => {
    const value = norm(s, control.value);
    if (value === s.value) delete bo.draft[s.key]; else bo.draft[s.key] = value;
    const hadFocus = document.activeElement === control;
    row.replaceWith(fieldRow(s, first));
    if (hadFocus) { const again = $(id); if (again) again.focus(); }
  });
  const state = [pill('ok', 'À chaud')];
  if (!s.editable) state.push(pill('neutral', 'Réservé : ' + s.minRoleLabel));
  if (changed) state.push(pill('soon', 'Modifié, pas enregistré'));
  if (s.editable && s.differsFromFile && !changed) {
    state.push(pill('neutral', '≠ fichier (' + s.fileValue + ')'),
      h('button', { class: 'secondary', onclick: () => { bo.draft[s.key] = s.fileValue; viewParams(); } }, 'Rétablir'));
  }
  const row = h('div', { class: 'field' + (first ? ' first' : '') + (changed ? ' changed' : '') },
    h('div', {}, h('label', { for: id }, s.label), h('div', { class: 'hint', id: id + '-h' }, s.hint || '')),
    h('div', {}, input, err ? h('div', { class: 'err', role: 'alert' }, err) : null),
    h('div', { class: 'row' }, state));
  return row;
}

function saveBar() {
  const n = Object.keys(bo.draft).length;
  return h('div', { class: 'savebar' },
    h('span', {}, n ? n + ' modification(s) non enregistrée(s)' : 'Aucune modification'),
    h('div', { class: 'row' },
      h('button', { class: 'secondary', disabled: !n, onclick: () => { bo.draft = {}; viewParams(); } }, 'Abandonner'),
      h('button', { disabled: !n || hasErrors(), onclick: openSave }, 'Enregistrer…')));
}

function openSave() {
  const keys = Object.keys(bo.draft);
  const items = keys.map((k) => bo.settings.find((s) => s.key === k));
  const dlg = $('dlg');
  const why = h('input', { id: 'why', style: 'width:100%', placeholder: 'Une phrase si tu veux, sinon laisse vide', maxlength: '200' });
  const errLine = h('p', { class: 'err', role: 'alert' });
  const ok = h('button', { type: 'button' }, 'Enregistrer');
  ok.onclick = async () => {
    const before = Object.fromEntries(items.map((s) => [s.key, s.value]));
    try {
      await api('PUT', '/api/settings', { changes: { ...bo.draft }, reason: why.value.trim() });
    } catch (e) {
      errLine.textContent = e.data && e.data.errors ? Object.values(e.data.errors).join(' ') : e.message;
      return;
    }
    bo.draft = {};
    dlg.close();
    await viewParams();
    toast(items.length + ' changement(s) enregistré(s) et journalisé(s)', async () => {
      try {
        await api('PUT', '/api/settings', { changes: before, reason: 'Annulation' });
      } catch (e) { toast('Annulation impossible : ' + e.message); return; }
      viewParams();
    });
  };
  const warns = items.filter((s) => s.warning).map((s) => h('p', { class: 'err' }, '⚠ ' + s.label + ' : ' + s.warning));
  dlg.replaceChildren(h('h2', {}, 'Enregistrer ' + items.length + ' changement(s)'),
    h('table', {}, h('tbody', {}, items.map((s) => h('tr', {}, h('td', {}, s.label),
      h('td', {}, s.value + ' → ', h('strong', {}, bo.draft[s.key]), ' ' + (s.unit || '')))))),
    ...warns,
    h('p', {}, h('label', { for: 'why' }, h('strong', {}, 'Raison'), ' (facultatif, gardée dans le journal)'), h('br'), why),
    h('p', { class: 'muted' }, 'Effet immédiat sur les prochains calculs et alertes. Les simulations et leurs chiffres n’utilisent jamais ces valeurs : ils lisent le fichier.'),
    errLine,
    h('div', { class: 'row', style: 'justify-content:flex-end' }, h('button', { class: 'secondary', type: 'button', onclick: () => dlg.close() }, 'Retour'), ok));
  dlg.showModal();
  why.focus();
}

/* ---------- Journal ---------- */
const cap = (t) => (t ? t.charAt(0).toUpperCase() + t.slice(1) : t);
const hhmm = (iso) => new Date(iso).toLocaleString('fr-FR', { timeZone: 'Africa/Tunis', day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });

function logRow(e) {
  const d = e.details;
  let who = d.account || d.actor || '—', what = '', from = '—', to = '—', why = '—';
  if (e.type === 'SETTING_CHANGED') {
    const s = bo.settings.find((x) => x.key === d.key);
    what = s ? s.label : d.key; from = d.from; to = d.to; why = d.reason || '—'; who = d.account + ' (' + (ROLE_LABEL[d.role] || d.role) + ')';
  } else if (e.type === 'ACCOUNT_CHANGED') {
    who = d.actor; what = 'Compte ' + d.account + ' : ' + d.change; from = d.from; to = d.to;
  } else if (e.type === 'LOGIN_SUCCEEDED') {
    what = 'Connexion réussie';
  } else if (e.type === 'LOGIN_FAILED') {
    who = d.name || '—'; what = 'Connexion refusée'; why = d.reason;
  } else {
    // Décisions de cuisine (FR-20) : qui a fait quoi, avec la raison facultative ajoutée après coup.
    const portion = bo.names[d.portionId] || d.portionId;
    who = d.account + ' (' + (ROLE_LABEL[d.role] || d.role) + ')';
    if (e.type === 'KITCHEN_MODE_CHANGED') {
      what = 'Mode de la cuisine'; from = MODE_LABEL[d.previous] || d.previous; to = MODE_LABEL[d.mode] || d.mode;
    } else if (e.type === 'DEMAND_ADJUSTED') {
      what = 'Rythme attendu'; from = '×' + String(Number(d.previousMultiplier)).replace('.', ',');
      to = Number(d.multiplier) === 1 ? '×1' : '×' + String(Number(d.multiplier)).replace('.', ',') + ' jusqu’à ' + hhmm(d.until);
    } else if (e.type === 'PORTION_CLOSED') {
      what = 'Portion fermée : ' + portion; to = d.substituteId ? 'remplacée par ' + (bo.names[d.substituteId] || d.substituteId) : 'fermée';
    } else if (e.type === 'PORTION_REOPENED') {
      what = 'Portion rouverte : ' + portion; to = 'rouverte';
    } else if (e.type === 'STOCK_DISCARDED') {
      what = 'Retrait : ' + portion; to = d.quantity + ' portion(s)' + (d.bacId ? ' (bac entier)' : '');
    } else if (e.type === 'BATCH_STARTED') {
      what = 'Lot lancé : ' + portion; from = 'proposé : ' + d.suggested; to = d.quantity;
    } else if (e.type === 'PORTION_SETTING_CHANGED') {
      const f = ({ low: 'Seuil bas', lot: 'Taille de lot', prep: 'Délai de production', life: 'Durée max en vitrine' })[d.field] || d.field;
      what = f + ' : ' + portion; from = d.from || 'général'; to = d.to || 'général'; why = d.reason || '—';
    } else if (e.type === 'STOCK_ADJUSTED') {
      what = 'Stock recompté : ' + portion; from = d.from; to = d.to; why = d.reason || '—';
    } else if (e.type === 'PORTION_VALIDATED') {
      what = 'Valeurs relues : ' + portion; to = 'validées telles quelles'; why = d.reason || '—';
    } else if (e.type === 'CARTE_SAVED') {
      what = 'Carte enregistrée : ' + (d.shop === 'frigo' ? 'prêt à cuire' : 'portions cuites'); to = 'catégories, éléments et ordre'; why = d.reason || '—';
      who = d.account + ' (' + (ROLE_LABEL[d.role] || d.role) + ')';
    } else if (e.type === 'DECISION_REASON_ADDED') {
      what = 'Raison ajoutée au geste n° ' + d.eventId; why = d.reason;
    }
  }
  return h('tr', {}, h('td', {}, hhmm(e.at)), h('td', {}, cap(who)), h('td', {}, what), h('td', {}, from), h('td', {}, h('strong', {}, to)), h('td', {}, why));
}

async function viewJournal() {
  let entries;
  try {
    entries = await api('GET', '/api/admin/journal');
    if (!bo.settings.length) bo.settings = await api('GET', '/api/settings');
    const catalog = await api('GET', '/api/catalog');
    for (const p of (catalog.portions || catalog)) bo.names[p.id] = p.name;
  } catch (e) { return; }
  $('backoffice').replaceChildren(h('h1', {}, 'Journal des changements'),
    h('p', { class: 'muted' }, 'Table PostgreSQL en ajout seul (ADR 0002) : rien ne s’efface ni ne se modifie. Réglages, comptes, connexions et décisions de cuisine, les 200 plus récents. Heures de Tunis.'),
    entries.length
      ? h('div', { class: 'card', style: 'overflow:auto' }, h('table', {},
        h('thead', {}, h('tr', {}, ['Heure', 'Qui', 'Quoi', 'Avant', 'Après', 'Pourquoi'].map((t) => h('th', {}, t)))),
        h('tbody', {}, entries.map(logRow))))
      : h('div', { class: 'empty' }, 'Aucun changement pour l’instant.'));
}

/* ---------- Comptes et rôles ---------- */
async function viewAccounts() {
  let accounts;
  try { accounts = await api('GET', '/api/admin/accounts'); } catch (e) { return; }
  const update = async (id, body, okMessage) => {
    try { await api('PUT', '/api/admin/accounts/' + encodeURIComponent(id), body); toast(okMessage); } catch (e) { if (e.status !== 401) toast(e.message); }
    viewAccounts();
  };
  const rows = accounts.map((a) => {
    const self = a.id === bo.me.id;
    const select = h('select', { id: 'r-' + a.id, disabled: self, onchange: (ev) => update(a.id, { role: ev.target.value }, 'Rôle de ' + a.name + ' changé') },
      Object.entries(ROLE_LABEL).map(([v, l]) => h('option', { value: v, selected: v === a.role }, l)));
    return h('div', { class: 'row', style: 'justify-content:space-between;border-top:1px solid #c9c2b0;padding:8px 0' },
      h('div', {}, h('strong', {}, a.name), ' ', pill('neutral', a.roleLabel), ' ', a.active ? pill('ok', 'Actif') : pill('bad', 'Désactivé'), self ? pill('neutral', 'Toi') : null),
      h('div', { class: 'row' }, h('label', { class: 'muted', for: 'r-' + a.id }, 'Rôle'), select,
        h('button', { class: 'secondary', onclick: () => newPin(a) }, 'Nouveau code…'),
        h('button', { class: 'secondary', disabled: self, onclick: () => update(a.id, { active: !a.active }, a.active ? a.name + ' désactivé' : a.name + ' réactivé') }, a.active ? 'Désactiver' : 'Réactiver')));
  });
  $('backoffice').replaceChildren(h('h1', {}, 'Comptes et rôles'),
    h('section', { class: 'card' }, h('h2', {}, 'Droits par rôle'),
      h('div', { style: 'overflow:auto' }, h('table', {},
        h('thead', {}, h('tr', {}, ['Action', 'Cuisine', 'Opérateur', 'Administrateur'].map((t) => h('th', {}, t)))),
        h('tbody', {}, RIGHTS.map((r) => h('tr', {}, r.map((c, i) => h('td', {}, i && c === 'Non' ? h('span', { class: 'muted' }, '— non') : i ? h('strong', {}, c) : c))))))),
      h('p', { class: 'muted' }, 'Le client n’a aucun compte ici. Les droits sont vérifiés côté serveur sur chaque appel, pas seulement en cachant des boutons.')),
    h('section', { class: 'card' }, h('h2', {}, 'Comptes'), ...rows,
      h('p', { class: 'muted' }, 'On ne peut pas changer son propre rôle ni se désactiver : il reste toujours un administrateur.'),
      h('button', { onclick: addAccount }, 'Ajouter un compte…')));
}

function pinDialog(title, extra, onSubmit) {
  const dlg = $('dlg');
  const pin = h('input', { id: 'np', type: 'password', inputmode: 'numeric', maxlength: '8', size: '8', autocomplete: 'new-password' });
  const err = h('p', { class: 'err', role: 'alert' });
  const go = h('button', { type: 'button' }, 'Enregistrer');
  go.onclick = async () => {
    try { await onSubmit(pin.value); dlg.close(); viewAccounts(); } catch (e) { err.textContent = e.message; }
  };
  dlg.replaceChildren(h('h2', {}, title), ...extra.map((x) => x.node),
    h('p', {}, h('label', { for: 'np' }, h('strong', {}, 'Code personnel'), ' (4 à 8 chiffres)'), h('br'), pin), err,
    h('div', { class: 'row', style: 'justify-content:flex-end' }, h('button', { class: 'secondary', type: 'button', onclick: () => dlg.close() }, 'Retour'), go));
  dlg.showModal();
  (extra[0] ? extra[0].focus : pin).focus();
}

function newPin(a) {
  pinDialog('Nouveau code pour ' + a.name, [], async (pin) => {
    await api('PUT', '/api/admin/accounts/' + encodeURIComponent(a.id), { pin });
    toast('Nouveau code enregistré pour ' + a.name);
  });
}

function addAccount() {
  const name = h('input', { id: 'nn', maxlength: '30' });
  const role = h('select', { id: 'nr' }, Object.entries(ROLE_LABEL).map(([v, l]) => h('option', { value: v }, l)));
  pinDialog('Ajouter un compte', [
    { node: h('p', {}, h('label', { for: 'nn' }, h('strong', {}, 'Prénom')), h('br'), name), focus: name },
    { node: h('p', {}, h('label', { for: 'nr' }, h('strong', {}, 'Rôle')), h('br'), role) },
  ], async (pin) => {
    await api('POST', '/api/admin/accounts', { name: name.value, role: role.value, pin });
    toast(name.value.trim() + ' ajouté');
  });
}

/* ---------- Sami : relecture du lexique appris (ADR 0019) ---------- */
const PCT = (x) => Math.round(x * 100) + ' %';
const SAMI_ACTION_DONE = { accept: 'Mot accepté', ambiguous: 'Mot accepté pour plusieurs portions', reject: 'Mot refusé', revoke: 'Mot retiré du lexique' };

async function viewSami() {
  let view, names = {};
  try {
    view = await api('GET', '/api/admin/sami/lexicon');
    const catalog = await api('GET', '/api/catalog');
    for (const p of (catalog.portions || catalog)) names[p.id] = p.name;
  } catch (e) { if (!view) return; }
  const label = (id) => (names[id] ? names[id] + ' (' + id + ')' : id);
  const act = async (action, c) => {
    try {
      await api('POST', '/api/admin/sami/lexicon/' + action, { word: c.word, portionId: c.portionId });
      toast(SAMI_ACTION_DONE[action] + ' : « ' + c.word + ' »');
    } catch (e) { if (e.status !== 401) toast(e.message); }
    viewSami();
  };
  const ready = view.candidates.filter((c) => c.status === 'READY_FOR_REVIEW');
  const waiting = view.candidates.filter((c) => c.status !== 'READY_FOR_REVIEW');
  const figures = (c) => c.distinctClients + ' client(s) distinct(s) · accord ' + PCT(c.agreement) +
    ' (' + c.votesFor + ' pour, ' + c.votesAgainst + ' contre) · premier vote ' + hhmm(c.firstSeen);
  const card = (c) => h('section', { class: 'card', 'aria-label': 'Mot ' + c.word },
    h('div', { class: 'row', style: 'justify-content:space-between' },
      h('div', {}, h('h2', {}, '« ' + c.word + ' » → ' + label(c.portionId)), h('p', { class: 'muted' }, figures(c)),
        c.conflict ? h('p', {}, pill('bad', 'Conflit'), ' Une autre portion reçoit aussi des votes pour ce mot : ' + c.rivals.map(label).join(', ') + '.') : null),
      h('div', { class: 'row' },
        h('button', { onclick: () => act('accept', c) }, c.conflict ? 'Accepter : une seule portion' : 'Accepter'),
        c.conflict ? h('button', { class: 'secondary', onclick: () => act('ambiguous', c) }, 'Mot ambigu : Sami demandera lequel') : null,
        h('button', { class: 'danger', onclick: () => act('reject', c) }, 'Refuser'))));
  $('backoffice').replaceChildren(h('h1', {}, 'Sami : mots appris'),
    h('p', { class: 'muted' }, 'Quand des clients confirment le même sens pour un mot, il arrive ici. Rien n’entre dans le lexique sans ton accord. Lettres latines seulement ; l’arabe n’est jamais appris. Données SIMULÉES, mots conservés 30 jours au plus tant qu’ils ne sont pas acceptés.'),
    h('h2', {}, 'À relire (' + ready.length + ')'),
    ready.length ? ready.map(card) : h('div', { class: 'empty' }, 'Rien à relire pour l’instant.'),
    h('section', { class: 'card' }, h('h2', {}, 'En observation (' + waiting.length + ')'),
      h('p', { class: 'muted' }, 'Pas encore assez de clients, d’accord ou de temps : rien à faire.'),
      waiting.length ? h('div', { style: 'overflow:auto' }, h('table', {},
        h('thead', {}, h('tr', {}, ['Mot', 'Portion', 'Clients', 'Accord', 'Premier vote', ''].map((t) => h('th', {}, t)))),
        h('tbody', {}, waiting.map((c) => h('tr', {}, h('td', {}, c.word), h('td', {}, label(c.portionId)), h('td', {}, String(c.distinctClients)),
          h('td', {}, PCT(c.agreement)), h('td', {}, hhmm(c.firstSeen)), h('td', {}, h('button', { class: 'secondary', onclick: () => act('reject', c) }, 'Refuser'))))))) : null),
    h('section', { class: 'card' }, h('h2', {}, 'Lexique appris actif (' + view.entries.length + ')'),
      view.entries.length ? h('div', { style: 'overflow:auto' }, h('table', {},
        h('thead', {}, h('tr', {}, ['Mot', 'Portion', 'Relu par', 'Le', ''].map((t) => h('th', {}, t)))),
        h('tbody', {}, view.entries.map((e) => h('tr', {}, h('td', {}, e.word), h('td', {}, label(e.portionId)), h('td', {}, e.reviewer), h('td', {}, hhmm(e.reviewedAt)),
          h('td', {}, h('button', { class: 'danger', onclick: () => act('revoke', { word: e.word, portionId: e.portionId }) }, 'Retirer'))))))) : h('div', { class: 'empty' }, 'Aucun mot appris pour l’instant.')));
}

/* ---------- Démarrage ---------- */
(async function boot() {
  try {
    bo.me = await api('GET', '/api/auth/me');
    showApp();
  } catch (e) {
    showLogin('');
  }
})();
