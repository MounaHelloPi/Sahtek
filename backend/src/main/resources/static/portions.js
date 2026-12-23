// Backoffice : réglages par portion du Paramétrage (ADR 0025). Données SIMULÉES.
// Les droits et les bornes sont vérifiés par le serveur ; ici on ne fait que ne pas proposer ce qui serait refusé.
// Tout le texte venu du serveur passe par textContent (via h), jamais par innerHTML.
'use strict';

const PCATS = { PROTEIN: 'Protéines', STARCH: 'Féculents', VEGETABLE: 'Légumes', SALAD: 'Salades', SAUCE: 'Sauces', BREAD: 'Pains' };
const PFIELDS = [
  { k: 'stock', l: 'Stock en vitrine', u: 'portions', h: 'Recompte le stock réel ; écrit au journal, sans toucher aux ventes.' },
  { k: 'low', l: 'Seuil bas', u: 'portions', h: '« Presque vide » dans la cuisine quand il en reste autant ou moins.' },
  { k: 'lot', l: 'Taille de lot', u: 'portions', h: 'Plafond d’un lot proposé ou lancé.' },
  { k: 'prep', l: 'Délai de production', u: 'min', h: 'Du lancement à la vitrine.' },
  { k: 'life', l: 'Durée max en vitrine', u: 'min', h: 'Vide = réglage général.' },
];
const pp = { list: [], bounds: {}, general: 120, sel: new Set(), q: '', cat: '', todo: false, draft: {}, root: null };

const pOrig = (p, k) => (p[k] === null || p[k] === undefined ? '' : String(p[k]));
const pCur = (p, k) => (p.id in pp.draft && k in pp.draft[p.id] ? pp.draft[p.id][k] : pOrig(p, k));
const pDirty = (p, k) => p.id in pp.draft && k in pp.draft[p.id];
const pCount = () => Object.values(pp.draft).reduce((n, d) => n + Object.keys(d).length, 0);

function pFieldErr(p, k) {
  const raw = String(pCur(p, k)).trim();
  const b = pp.bounds[k];
  if (raw === '') return b.optional ? '' : 'Valeur manquante.';
  if (!/^\d{1,4}$/.test(raw)) return 'Nombre entier attendu.';
  const n = Number(raw);
  return n < b.min || n > b.max ? PFIELDS.find((f) => f.k === k).l + ' : entre ' + b.min + ' et ' + b.max + '.' : '';
}
function pRowErr(p) {
  for (const f of PFIELDS) { const e = pFieldErr(p, f.k); if (e) return e; }
  if (Number(pCur(p, 'low')) > Number(pCur(p, 'lot'))) return 'Le seuil bas ne peut pas dépasser la taille de lot.';
  if (Number(pCur(p, 'lot')) < p.gridCapacity) return 'La taille de lot ne peut pas être sous la capacité du grill (' + p.gridCapacity + ').';
  return '';
}
const pBad = () => pp.list.filter((p) => pRowErr(p)).length;
const pToValidate = () => pp.list.filter((p) => !p.validated && !(p.id in pp.draft)).length;

function pSetDraft(p, k, raw) {
  const v = String(raw).trim();
  if (v === pOrig(p, k)) {
    if (pp.draft[p.id]) { delete pp.draft[p.id][k]; if (!Object.keys(pp.draft[p.id]).length) delete pp.draft[p.id]; }
  } else (pp.draft[p.id] = pp.draft[p.id] || {})[k] = v;
}
function portionsDirty() { return pCount() > 0; }

async function viewPortions(main, partNav) {
  let data;
  try { data = await api('GET', '/api/portion-settings'); } catch (e) { return; }
  pp.list = data.portions; pp.general = data.generalLifeMinutes;
  pp.bounds = Object.fromEntries(data.bounds.map((b) => [b.key, b]));
  pp.sel = new Set([...pp.sel].filter((id) => pp.list.some((p) => p.id === id)));
  const ro = !can('operateur');
  pp.root = main;

  const search = h('input', { id: 'pq', type: 'search', value: pp.q, placeholder: 'Nom de portion', style: 'min-width:160px' });
  search.oninput = () => { pp.q = search.value; drawPortionList(); };
  const cat = h('select', { id: 'pcat' }, h('option', { value: '' }, 'Toutes'),
    Object.entries(PCATS).map(([v, l]) => h('option', { value: v, selected: pp.cat === v }, l)));
  cat.onchange = () => { pp.cat = cat.value; drawPortionList(); };
  const todo = h('button', { class: 'secondary', 'data-k': 'ptodo', 'aria-pressed': String(pp.todo) });
  todo.onclick = () => { pp.todo = !pp.todo; todo.setAttribute('aria-pressed', String(pp.todo)); drawPortionList(); };

  main.replaceChildren(partNav,
    h('h1', {}, 'Portions'),
    h('p', { class: 'muted' }, ro ? 'Lecture seule pour ton rôle. Un opérateur ou l’administrateur peut modifier. ' : '',
      'Une ligne par portion de la carte. Seul le chef voit ces chiffres ; le client voit seulement « + Ajouter » ou « Bientôt de retour ». Les 26 portions ajoutées ont des valeurs par défaut simulées : relis-les, change-les si besoin, puis valide.'),
    h('section', { class: 'card pp-toolbar', 'aria-label': 'Rechercher et filtrer' },
      h('div', { class: 'row' }, h('label', { for: 'pq' }, h('strong', {}, 'Chercher')), search,
        h('label', { for: 'pcat' }, h('strong', {}, 'Catégorie')), cat, todo),
      h('div', { class: 'row', id: 'psummary' })),
    h('p', { class: 'pp-general' }, 'Durée max vide = réglage général : ' + pp.general + ' min. Entrée ou ↓ descend à la ligne suivante, Tab passe au champ suivant. Tu peux aussi coller une colonne copiée depuis un tableur.'),
    h('div', { id: 'pbulk' }),
    h('div', { class: 'pp-head', 'aria-hidden': 'true' }, h('span'), h('span', {}, 'Portion'),
      PFIELDS.map((f) => h('span', {}, f.l, h('small', {}, f.u)))),
    h('div', { id: 'plist' }),
    h('div', { class: 'savebar', id: 'pbar', role: 'region', 'aria-label': 'Enregistrement' }));
  drawPortionList();
}

function drawPortionSummary() {
  const done = pp.list.filter((p) => p.validated).length;
  const box = $('psummary'); if (!box) return;
  box.replaceChildren(h('strong', {}, done + ' portions validées sur ' + pp.list.length),
    h('span', { class: 'gauge', style: 'max-width:260px' }, h('i', { style: 'width:' + Math.round(100 * done / pp.list.length) + '%' })));
  const t = document.querySelector('[data-k="ptodo"]');
  if (t) t.textContent = 'À valider seulement (' + (pp.list.length - done) + ')';
}

function drawPortionBar() {
  const n = pCount(), bad = pBad();
  const cancel = h('button', { class: 'secondary', disabled: !n, 'data-k': 'pcancel', onclick: () => { pp.draft = {}; drawPortionList(); } }, 'Abandonner');
  const save = h('button', { disabled: !n || bad > 0, 'data-k': 'psave', onclick: openPortionSave }, 'Enregistrer…');
  $('pbar').replaceChildren(
    h('span', {}, n ? n + ' valeur' + (n > 1 ? 's' : '') + ' modifiée' + (n > 1 ? 's' : '') + ', non enregistrée' + (n > 1 ? 's' : '') +
      (bad ? ' · ' + bad + ' ligne' + (bad > 1 ? 's' : '') + ' à corriger' : '') : 'Aucun changement'),
    h('div', { class: 'row' }, cancel, save));
}

function drawPortionBulk() {
  const box = $('pbulk'); box.replaceChildren();
  if (!can('operateur') || !pp.sel.size) return;
  const fs = h('select', { id: 'bf' }, PFIELDS.map((f) => h('option', { value: f.k }, f.l)));
  const v = h('input', { id: 'bv', inputmode: 'numeric', size: '6' });
  const err = h('p', { class: 'err', role: 'alert' });
  const n = pp.sel.size;
  box.append(h('section', { class: 'pp-bulk', 'aria-label': 'Appliquer à la sélection' },
    h('p', {}, h('strong', {}, n + ' portion' + (n > 1 ? 's' : '') + ' sélectionnée' + (n > 1 ? 's' : ''))),
    h('div', { class: 'row' },
      h('label', { for: 'bf' }, h('strong', {}, 'Champ')), fs, h('label', { for: 'bv' }, h('strong', {}, 'Valeur')), v,
      h('button', {
        'data-k': 'bapply',
        onclick: () => {
          const b = pp.bounds[fs.value], raw = v.value.trim();
          if (raw === '' && !b.optional) { err.textContent = 'Entre une valeur.'; return; }
          if (raw !== '' && (!/^\d{1,4}$/.test(raw) || Number(raw) < b.min || Number(raw) > b.max)) {
            err.textContent = PFIELDS.find((f) => f.k === fs.value).l + ' : entre ' + b.min + ' et ' + b.max + '.'; return;
          }
          pp.list.filter((p) => pp.sel.has(p.id)).forEach((p) => pSetDraft(p, fs.value, raw));
          drawPortionList();
        },
      }, 'Appliquer'),
      h('button', { class: 'secondary', 'data-k': 'bvalid', onclick: () => validateSelection() }, 'Valider telles quelles'),
      h('button', { class: 'secondary', 'data-k': 'bclear', onclick: () => { pp.sel.clear(); drawPortionList(); } }, 'Tout désélectionner')),
    err));
}

async function validateSelection() {
  const ids = pp.list.filter((p) => pp.sel.has(p.id) && !(p.id in pp.draft)).map((p) => p.id);
  if (!ids.length) { toast('Rien à valider : les portions choisies ont déjà des modifications à enregistrer.'); return; }
  try { await api('PUT', '/api/portion-settings', { validate: ids, reason: '' }); } catch (e) { toast('Impossible : ' + e.message); return; }
  pp.sel.clear();
  toast(ids.length + ' portion' + (ids.length > 1 ? 's' : '') + ' validée' + (ids.length > 1 ? 's' : '') + ' telle' + (ids.length > 1 ? 's' : '') + ' quelle' + (ids.length > 1 ? 's' : '') + '.');
  go('params');
}

function pStatus(p, box) {
  const e = pRowErr(p);
  box.replaceChildren(e ? pill('bad', '■ À corriger') : p.validated || p.id in pp.draft ? pill('ok', '✓ Validée') : pill('soon', '▲ Par défaut, à valider'));
}

function drawPortionList() {
  const list = $('plist'); list.replaceChildren();
  drawPortionSummary(); drawPortionBulk(); drawPortionBar();
  const ro = !can('operateur');
  const vis = pp.list.filter((p) => (!pp.q || p.name.toLowerCase().includes(pp.q.toLowerCase())) &&
    (!pp.cat || p.category === pp.cat) && (!pp.todo || !p.validated));
  if (!vis.length) { list.append(h('p', { class: 'empty' }, pp.todo ? 'Toutes les portions affichées sont validées.' : 'Aucune portion ne correspond.')); return; }
  let last = null;
  vis.forEach((p, idx) => {
    if (p.category !== last) {
      last = p.category;
      const ids = vis.filter((x) => x.category === p.category);
      const all = ids.every((x) => pp.sel.has(x.id));
      list.append(h('h3', { class: 'pp-cat' }, h('span', {}, (PCATS[p.category] || p.category) + ' (' + ids.length + ')'),
        ro ? null : h('button', {
          class: 'secondary', 'data-k': 'pcs' + p.category,
          'aria-label': (all ? 'Désélectionner ' : 'Sélectionner ') + (PCATS[p.category] || p.category),
          onclick: () => { ids.forEach((x) => (all ? pp.sel.delete(x.id) : pp.sel.add(x.id))); drawPortionList(); },
        }, all ? 'Désélectionner la catégorie' : 'Sélectionner la catégorie')));
    }
    const status = h('div', { class: 'row' }); pStatus(p, status);
    const err = h('p', { class: 'err pp-err', role: 'alert' }, pRowErr(p));
    const ck = h('input', { type: 'checkbox', class: 'pp-chk', disabled: ro, 'aria-label': 'Sélectionner ' + p.name });
    ck.checked = pp.sel.has(p.id);
    const row = h('article', { class: 'pp-row' + (pp.sel.has(p.id) ? ' sel' : ''), 'aria-label': p.name }, ck,
      h('div', { class: 'pp-name' }, h('strong', {}, p.name), status));
    ck.onchange = () => { if (ck.checked) pp.sel.add(p.id); else pp.sel.delete(p.id); row.classList.toggle('sel', ck.checked); drawPortionBulk(); };
    const fields = h('div', { class: 'pp-fields' });
    PFIELDS.forEach((f) => {
      const id = 'pi-' + p.id + '-' + f.k;
      const input = h('input', { id, class: 'pp-cell' + (pDirty(p, f.k) ? ' dirty' : ''), type: 'text', inputmode: 'numeric', disabled: ro,
        'data-col': f.k, 'data-row': String(idx), placeholder: f.k === 'life' ? 'général' : '—',
        'aria-label': f.l + ' de ' + p.name + ' (' + f.u + ')', 'aria-invalid': String(!!pFieldErr(p, f.k)) });
      input.value = pCur(p, f.k);
      const refresh = () => {
        pStatus(p, status); err.textContent = pRowErr(p);
        input.classList.toggle('dirty', pDirty(p, f.k)); input.setAttribute('aria-invalid', String(!!pFieldErr(p, f.k)));
        drawPortionSummary(); drawPortionBar();
      };
      input.oninput = () => { pSetDraft(p, f.k, input.value); refresh(); };
      input.onkeydown = (ev) => {
        const go1 = (d) => {
          const t = list.querySelector('input.pp-cell[data-col="' + f.k + '"][data-row="' + (idx + d) + '"]');
          if (t) { ev.preventDefault(); t.focus(); t.select(); }
        };
        if (ev.key === 'Enter' || ev.key === 'ArrowDown') go1(1); else if (ev.key === 'ArrowUp') go1(-1);
      };
      input.onpaste = (ev) => {
        const txt = (ev.clipboardData || window.clipboardData).getData('text');
        const lines = txt.split(/\r?\n/).map((s) => s.trim()).filter((s, i, a) => s !== '' || i < a.length - 1);
        if (lines.length < 2) return;
        ev.preventDefault();
        lines.forEach((val, i) => { const q = vis[idx + i]; if (q) pSetDraft(q, f.k, val.replace(/\s+/g, '')); });
        const n = Math.min(lines.length, vis.length - idx);
        drawPortionList();
        toast(n + ' valeur' + (n > 1 ? 's' : '') + ' collée' + (n > 1 ? 's' : '') + ' dans « ' + f.l + ' ». Rien n’est enregistré avant « Enregistrer ».');
      };
      fields.append(h('div', { class: 'pp-fld' }, h('label', { class: 'pp-fl', for: id }, f.l + ' (' + f.u + ')'), input));
    });
    row.append(fields, err);
    list.append(row);
  });
}

function openPortionSave() {
  const dlg = $('dlg');
  const changed = pp.list.filter((p) => pp.draft[p.id]);
  const n = pCount();
  const why = h('input', { id: 'why', style: 'width:100%', placeholder: 'Une phrase si tu veux, sinon laisse vide', maxlength: '200' });
  const errLine = h('p', { class: 'err', role: 'alert' });
  const lifeLabel = (v) => (v === '' ? 'général' : v);
  const ok = h('button', { type: 'button', 'data-k': 'psok' }, 'Enregistrer');
  ok.onclick = async () => {
    const changes = Object.fromEntries(changed.map((p) => [p.id, { ...pp.draft[p.id] }]));
    const before = Object.fromEntries(changed.map((p) => [p.id, Object.fromEntries(Object.keys(pp.draft[p.id]).map((k) => [k, pOrig(p, k)]))]));
    const validate = pp.list.filter((p) => pp.sel.has(p.id) && !(p.id in pp.draft)).map((p) => p.id);
    try {
      await api('PUT', '/api/portion-settings', { changes, validate, reason: why.value.trim() });
    } catch (e) {
      errLine.textContent = e.data && e.data.errors ? Object.entries(e.data.errors).map(([k, m]) => k + ' : ' + m).join(' ') : e.message;
      return;
    }
    pp.draft = {}; pp.sel.clear();
    dlg.close();
    go('params');
    toast(n + ' valeur' + (n > 1 ? 's' : '') + ' enregistrée' + (n > 1 ? 's' : '') + ' et journalisée' + (n > 1 ? 's' : ''), async () => {
      try { await api('PUT', '/api/portion-settings', { changes: before, reason: 'Annulation' }); } catch (e) { toast('Annulation impossible : ' + e.message); return; }
      go('params');
    });
  };
  dlg.replaceChildren(h('h2', {}, 'Enregistrer les réglages des portions ?'),
    h('p', { class: 'hint' }, n + ' valeur' + (n > 1 ? 's' : '') + ' sur ' + changed.length + ' portion' + (changed.length > 1 ? 's' : '') + '. Effet tout de suite, sans redémarrage ; les portions modifiées comptent comme validées.'),
    h('ul', { class: 'pp-diff' }, changed.map((p) => h('li', {}, p.name + ' : ' +
      Object.keys(pp.draft[p.id]).map((k) => PFIELDS.find((f) => f.k === k).l + ' ' + (k === 'life' ? lifeLabel(pOrig(p, k)) : pOrig(p, k)) + ' → ' +
        (k === 'life' ? lifeLabel(pp.draft[p.id][k]) : pp.draft[p.id][k])).join(' ; ')))),
    h('p', {}, h('label', { for: 'why' }, h('strong', {}, 'Raison'), ' (facultatif, gardée dans le journal)'), h('br'), why),
    errLine,
    h('div', { class: 'row', style: 'justify-content:flex-end' }, h('button', { class: 'secondary', type: 'button', onclick: () => dlg.close() }, 'Retour'), ok));
  dlg.showModal();
  why.focus();
}
