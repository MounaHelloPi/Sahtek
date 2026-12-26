// Écran cuisine « le passe » (FR-20, ADR 0024) : trois colonnes À lancer / En cuisson / En vitrine, mode manuel ou
// assistant, rythme attendu, imprévus à tout moment, annulation de chaque geste, onglet Commandes.
// Maquette validée par Mouna le 23 déc. 2026. Données SIMULÉES. Tout texte venu du serveur passe par textContent.
// Dépend de backoffice.js (h, api, bo, can, pill), chargé après ce fichier : rien n'y est appelé au chargement.
'use strict';

const kc = { step: 'RECEIVED', shop: 'all', data: null, state: null, lastKey: '', qty: {}, col: 'lancer', timer: 0 };
const SYMBOL = { OUT: '■ ', URGENT: '▲ ', SOON: '● ' };
const REASONS = ['Rush', 'Assistant peu fiable', 'Test', 'Autre'];
const FR = (n) => String(n).replace('.', ',');
const clock = (iso) => new Date(iso).toLocaleTimeString('fr-FR', { timeZone: 'Africa/Tunis', hour: '2-digit', minute: '2-digit' });
const say = (t) => { const s = document.getElementById('status'); if (s) s.textContent = t; };

/* ---------- Appels et annulation ---------- */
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

// Notification de 8 s : « Annuler » défait le geste (événement compensatoire côté serveur), et, pour les décisions,
// une raison facultative en une touche. Jamais de raison exigée.
function kcToast(message, eventId, withReason) {
  const host = document.getElementById('toastHost');
  host.replaceChildren();
  const t = h('div', { class: 'toast' }, h('span', {}, message));
  const keep = () => { clearTimeout(kcToast.t); kcToast.t = setTimeout(() => host.replaceChildren(), 8000); };
  if (withReason && eventId) {
    const chips = h('span', { class: 'row' }, h('span', { class: 'hint' }, 'Raison (facultatif) :'));
    for (const r of REASONS) {
      const b = h('button', { class: 'chip', type: 'button', 'aria-pressed': 'false' }, r);
      b.onclick = async () => {
        try {
          await api('POST', '/api/kitchen/events/' + eventId + '/reason', { reason: r });
          chips.querySelectorAll('button').forEach((x) => x.setAttribute('aria-pressed', String(x === b)));
          keep();
        } catch (e) { /* la raison est facultative : on ne bloque rien */ }
      };
      chips.append(b);
    }
    t.append(chips);
  }
  if (eventId) {
    t.append(h('button', { type: 'button', onclick: async () => {
      try {
        await api('POST', '/api/kitchen/undo', { eventId });
        host.replaceChildren();
        say('Geste annulé.');
      } catch (e) {
        if (e.status !== 401) say(e.message || 'Annulation impossible.');
        host.replaceChildren();
      }
      await load(true);
    } }, 'Annuler'));
  }
  host.append(t);
  keep();
}

async function kcAct(method, url, body, message, withReason) {
  const r = await kcCall(method, url, body);
  say(message);
  kcToast(message, r && r.eventId, withReason);
  await load(true);
}

/* ---------- Bandeau de service : mode et rythme ---------- */
function modeBar() {
  const st = kc.state, manual = st.mode === 'MANUAL', op = can('operateur');
  const first = h('div', { class: 'row' },
    pill(manual ? 'neutral' : 'ok', manual ? 'Mode manuel' : 'Propositions du moteur'),
    h('span', { class: 'muted' }, manual ? 'Les alertes viennent du moteur de rythme ; tu décides des lots.' : 'Il propose, le moteur contrôle.'));
  if (op) {
    first.append(h('button', { class: 'secondary', 'data-k': 'mode', onclick: () => kcAct('PUT', '/api/kitchen/mode',
      { mode: manual ? 'ASSISTANT' : 'MANUAL' }, manual ? 'Assistant de retour.' : 'Mode manuel activé.', true) },
    manual ? 'Reprendre avec l’assistant' : 'Passer en mode manuel'));
  } else first.append(h('span', { class: 'hint' }, 'Le mode se change avec le rôle Opérateur.'));

  const d = st.demand, second = h('div', { class: 'row' }, h('strong', {}, 'Rythme attendu :'));
  const active = d.multiplier !== 1 && d.until;
  second.append(pill(active ? 'soon' : 'neutral', active ? '×' + FR(d.multiplier) + ' jusqu’à ' + clock(d.until) : 'Normal ×1'));
  if (manual && op) {
    if (active) {
      second.append(h('button', { class: 'secondary', 'data-k': 'demand-reset', onclick: () => kcAct('PUT', '/api/kitchen/demand',
        { multiplier: 1, minutes: 0 }, 'Rythme normal rétabli.', true) }, 'Revenir à ×1'));
    } else {
      const minutes = h('select', { id: 'demandMinutes', 'aria-label': 'Durée de la correction' });
      for (const m of [30, 60, 120].filter((x) => x <= st.bounds.demandMaxMinutes)) {
        minutes.append(h('option', { value: m, selected: m === 60 }, 'pendant ' + (m < 60 ? m + ' min' : m / 60 + ' h')));
      }
      const wrap = h('span', { class: 'row' });
      for (const [v, l] of [[0.7, 'Calme'], [1.5, 'Rush'], [2, 'Très fort']].filter(([v]) => v >= st.bounds.demandMin && v <= st.bounds.demandMax)) {
        wrap.append(h('button', { class: 'secondary', 'data-k': 'demand-' + v, onclick: () => kcAct('PUT', '/api/kitchen/demand',
          { multiplier: v, minutes: Number(minutes.value) }, 'Rythme ×' + FR(v) + ' appliqué.', true) }, l + ' ×' + FR(v)));
      }
      wrap.append(minutes);
      second.append(wrap);
    }
  } else if (manual && !op) second.append(h('span', { class: 'hint' }, 'Réglé par un Opérateur.'));
  return h('section', { class: 'modebar' + (manual ? ' manual' : ''), 'aria-label': 'Service : mode et rythme' }, first, second);
}

/* ---------- Colonnes ---------- */
function lotControl(a, comp) {
  const manual = kc.state.mode === 'MANUAL', max = comp ? comp.maxBatch : a.suggestedBatch;
  const launch = (n) => kcAct('POST', '/api/kitchen/batches', { portionId: a.portionId, quantity: n },
    n + ' portions de ' + a.name + ' lancées.', n !== a.suggestedBatch);
  if (!manual) {
    return h('div', { class: 'stack' },
      h('button', { class: 'big', 'data-k': 'go-' + a.portionId, onclick: () => launch(a.suggestedBatch) }, 'Lancer ' + a.suggestedBatch + ' portions'),
      h('p', { class: 'hint' }, 'Proposé par l’assistant, contrôlé par le moteur.'));
  }
  const n = Math.min(Math.max(kc.qty[a.portionId] || a.suggestedBatch, 1), max);
  const set = (v) => { kc.qty[a.portionId] = v; render(); };
  const row = h('div', { class: 'row' }, h('span', { class: 'stepper' },
    h('button', { class: 'secondary', 'data-k': 'm-' + a.portionId, 'aria-label': 'Une portion de moins dans le lot', disabled: n <= 1, onclick: () => set(n - 1) }, '−'),
    h('output', { 'aria-label': 'Taille du lot' }, String(n)),
    h('button', { class: 'secondary', 'data-k': 'p-' + a.portionId, 'aria-label': 'Une portion de plus dans le lot', disabled: n >= max, onclick: () => set(n + 1) }, '+')));
  if (n !== a.suggestedBatch) row.append(h('button', { class: 'secondary', 'data-k': 'r-' + a.portionId, onclick: () => set(a.suggestedBatch) }, 'Reprendre ' + a.suggestedBatch));
  return h('div', { class: 'stack' }, row,
    h('button', { class: 'big', 'data-k': 'go-' + a.portionId, onclick: () => launch(n) }, 'Lancer ' + n + ' portions'),
    h('p', { class: 'hint' }, 'Le moteur suggère ' + a.suggestedBatch + ' (lot maximal : ' + max + ')' + (n !== a.suggestedBatch ? '. Ton écart est noté au journal.' : '.')));
}

const otherButton = (c) => h('button', { class: 'secondary', 'data-k': 'x-' + c.portionId, 'aria-label': 'Imprévu sur ' + c.name, onclick: () => openException(c) }, 'Autre…');
const expiredBac = (c) => c.bacs.find((b) => b.freshness === 'EXPIRED');
const freshnessLine = (c) => (expiredBac(c) ? h('p', { class: 'expired-note' }, '▲ Un bac a dépassé sa durée max : voir « En vitrine ».') : null);

function needCard(a, comp) {
  const lv = a.level.toLowerCase();
  const c = h('article', { class: 'card ' + lv + (a.escalated ? ' escalated' : '') });
  const head = h('div', { class: 'row' }, h('strong', {}, a.name), h('span', { class: 'tag ' + lv }, SYMBOL[a.level] + a.levelLabel));
  if (a.escalated) head.append(h('span', { class: 'tag out' }, 'Escalade'));
  const why = a.level === 'OUT' ? 'Plus rien en vitrine.'
    : 'Il en reste ' + a.remaining + (a.minutesUntilRupture === null ? '.' : ' : environ ' + a.minutesUntilRupture + ' min.');
  c.append(head, h('p', { class: 'muted' }, why));
  if (a.escalated) c.append(h('p', { class: 'expired-note' }, 'Pas de réponse depuis ' + a.unconfirmedMinutes + ' min : à signaler à l’opérateur.'));
  else if (a.unconfirmedMinutes > 0) c.append(h('p', { class: 'hint' }, 'Aucun lot lancé depuis ' + a.unconfirmedMinutes + ' min.'));
  const fl = comp && freshnessLine(comp);
  if (fl) c.append(fl);
  c.append(lotControl(a, comp));
  if (comp) c.append(otherButton(comp));
  return c;
}

function cookCard(b, comp) {
  const c = h('article', { class: 'card' });
  c.append(h('div', { class: 'row' }, h('strong', {}, b.name), pill('neutral', 'En cuisson')),
    h('p', { class: 'muted' }, b.quantity + ' portions, prêtes vers ' + clock(b.expectedReadyAt) + '.'));
  const fl = comp && freshnessLine(comp);
  if (fl) c.append(fl);
  c.append(h('button', { class: 'big', 'data-k': 'ready-' + b.batchId, onclick: () => kcAct('POST', '/api/kitchen/batches/' + b.batchId + '/ready', null,
    b.name + ' : ' + b.quantity + ' portions en vitrine.', false) }, 'Prête · ' + b.quantity + ' portions en vitrine'));
  if (comp) c.append(otherButton(comp));
  return c;
}

function vitrineRow(c) {
  const exp = expiredBac(c);
  const calm = !c.closed && !exp && c.ready > 0 && !c.bacs.some((b) => b.freshness === 'ADVANCED');
  const r = h('article', { class: 'vrow' + (c.closed ? ' closed' : exp ? ' expired' : calm ? ' plain' : '') });
  const head = h('div', { class: 'row' }, h('strong', {}, c.name), calm ? h('span', { class: 'muted' }, c.ready + ' prêtes') : null);
  if (c.closed) head.append(h('span', { class: 'tag closed' }, '✕ Fermée au client'));
  if (c.ready === 0 && !c.closed) head.append(h('span', { class: 'tag out' }, '■ Épuisée'));
  if (exp) head.append(h('span', { class: 'tag urgent' }, '▲ Durée max dépassée'));
  else if (c.bacs.some((b) => b.freshness === 'ADVANCED')) head.append(h('span', { class: 'tag soon' }, '● Fraîcheur avancée'));
  r.append(head);
  if (calm) { r.append(otherButton(c)); return r; }
  const gauge = h('div', { class: 'gauge', 'aria-hidden': 'true' }, h('i', { style: 'width:' + Math.min(100, Math.round(100 * c.ready / c.maxBatch)) + '%' }));
  r.append(h('div', { class: 'row' }, h('strong', {}, c.ready + ' prêtes'), gauge));
  if (c.substituteName) r.append(h('p', { class: 'hint' }, 'Remplacée par ' + c.substituteName + ' côté client.'));
  const actions = h('div', { class: 'row' });
  if (c.closed && can('operateur')) {
    actions.append(h('button', { 'data-k': 'open-' + c.portionId, 'aria-label': 'Rouvrir ' + c.name, onclick: () => kcAct('POST',
      '/api/kitchen/portions/' + c.portionId + '/reopen', null, c.name + ' rouverte.', false) }, 'Rouvrir'));
  } else if (exp) {
    actions.append(h('button', { 'data-k': 'bac-' + exp.bacId, 'aria-label': 'Retirer le bac de ' + c.name, onclick: () => kcAct('POST',
      '/api/kitchen/bacs/' + exp.bacId + '/discard', null, 'Bac de ' + c.name + ' retiré (' + exp.remaining + ' portions).', true) }, 'Retirer le bac'));
  }
  actions.append(otherButton(c));
  r.append(actions);
  return r;
}

const STEP_CLASS = { RECEIVED: 'soon', PREPARING: 'urgent', READY: 'ok', HANDED: 'neutral' };
const STEP_SYMBOL = { RECEIVED: '● ', PREPARING: '▲ ', READY: '✓ ', HANDED: '' };
const STEPS = [['RECEIVED', 'Reçues'], ['PREPARING', 'En préparation'], ['READY', 'Prêtes'], ['HANDED', 'Remises aujourd’hui']];

function orderCard(o) {
  const c = h('article', { class: 'card' });
  const parts = [];
  if (o.boxCount) parts.push(o.boxCount + (o.boxCount > 1 ? ' boîtes' : ' boîte') + ' · ' + o.portionCount + (o.portionCount > 1 ? ' portions' : ' portion') + ' à emballer');
  if (o.cartCount) parts.push(o.cartCount + (o.cartCount > 1 ? ' articles' : ' article') + ' du chariot');
  c.append(h('div', { class: 'row' }, h('strong', {}, clock(o.placedAt)), pill(STEP_CLASS[o.step] || 'neutral', (STEP_SYMBOL[o.step] || '') + o.stepLabel), pill('neutral', o.modeLabel),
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
      bl.append(h('p', { class: 'strong' }, box.name), h('ul', { class: 'lines' }, box.items.map((it) => h('li', {}, it.quantity + ' × ' + it.name))));
    }
    c.append(bl);
  }
  if (o.cartCount) {
    c.append(h('div', { class: 'part chariot' }, h('p', { class: 'strong' }, '🛒 Chariot · à sortir du frigo'),
      h('ul', { class: 'lines' }, o.cart.map((l) => h('li', {}, l.quantity + ' × ' + l.name + ' ',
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

/* ---------- Imprévu : « Autre… » sur chaque portion ---------- */
function openException(c) {
  const dlg = document.getElementById('dlg'), op = can('operateur');
  const subs = kc.data.components.filter((x) => x.portionId !== c.portionId && !x.closed && x.ready > 0);
  let pick = c.closed ? 'reopen' : 'retire';
  const choices = c.closed
    ? [['reopen', 'Rouvrir', 'La portion revient en vitrine pour le client.', op]]
    : [['retire', 'Retirer', 'Jeter des portions ou un bac. La portion reste en vente s’il reste du stock de qualité.', c.ready > 0],
      ['substitue', 'Substituer', 'Fermer cette portion et en recommander une autre aux clients.', op && subs.length > 0],
      ['ferme', 'Fermer dans la vitrine', 'Le client voit « Bientôt de retour ». Rien n’est jeté.', op]];
  if (!choices.find((x) => x[0] === pick && x[3])) pick = (choices.find((x) => x[3]) || [])[0];
  const extra = h('div', { class: 'stack' });
  const err = h('p', { class: 'err', role: 'alert' });
  const draw = () => {
    extra.replaceChildren();
    if (pick === 'retire') {
      const what = h('select', { id: 'xWhat' }, h('option', { value: 'qty' }, 'Des portions'),
        c.bacs.map((b) => h('option', { value: b.bacId }, 'Le bac de ' + b.remaining + (b.ageMinutes === null ? '' : ' (âge ' + b.ageMinutes + ' min)'))));
      const n = h('input', { id: 'xQty', type: 'number', min: '1', max: String(c.ready), value: String(Math.min(c.ready, 6)) });
      const qtyRow = h('p', {}, h('label', { for: 'xQty' }, h('strong', {}, 'Combien de portions jeter ?')), h('br'), n);
      what.onchange = () => { qtyRow.hidden = what.value !== 'qty'; };
      extra.append(h('p', {}, h('label', { for: 'xWhat' }, h('strong', {}, 'Quoi retirer ?')), h('br'), what), qtyRow);
    }
    if (pick === 'substitue') {
      extra.append(h('p', {}, h('label', { for: 'xSub' }, h('strong', {}, 'Remplacer par')), h('br'),
        h('select', { id: 'xSub' }, subs.map((s) => h('option', { value: s.portionId }, s.name)))),
      h('p', { class: 'hint' }, 'Le client voit seulement « Bientôt de retour » sur celle-ci, jamais de chiffre.'));
    }
  };
  const fs = h('fieldset', {}, h('legend', {}, 'Décision'));
  for (const [v, t, hint, ok] of choices) {
    fs.append(h('label', { class: 'choice' },
      h('input', { type: 'radio', name: 'dec', value: v, checked: v === pick, disabled: !ok, onchange: () => { pick = v; err.textContent = ''; draw(); } }),
      h('span', {}, h('strong', {}, t), h('br'), h('span', { class: 'hint' }, ok ? hint : (op ? 'Rien à faire ici pour l’instant.' : 'Réservé aux Opérateurs.')))));
  }
  const confirm = h('button', { type: 'button', 'data-k': 'x-confirm', onclick: async () => {
    if (!pick) return;
    try {
      if (pick === 'retire') {
        const what = document.getElementById('xWhat').value;
        if (what === 'qty') {
          const q = Math.floor(Number(document.getElementById('xQty').value));
          if (!(q >= 1 && q <= c.ready)) { err.textContent = 'Entre 1 et ' + c.ready + ' portions.'; return; }
          dlg.close();
          await kcAct('POST', '/api/kitchen/stock/discard', { portionId: c.portionId, quantity: q }, q + ' portion(s) de ' + c.name + ' retirée(s).', true);
        } else {
          const bac = c.bacs.find((b) => b.bacId === what);
          dlg.close();
          await kcAct('POST', '/api/kitchen/bacs/' + encodeURIComponent(what) + '/discard', null, 'Bac de ' + c.name + ' retiré (' + bac.remaining + ' portions).', true);
        }
      } else if (pick === 'ferme' || pick === 'substitue') {
        const sub = pick === 'substitue' ? document.getElementById('xSub').value : undefined;
        dlg.close();
        await kcAct('POST', '/api/kitchen/portions/' + c.portionId + '/close', sub ? { substituteId: sub } : null,
          sub ? c.name + ' remplacée par ' + subs.find((s) => s.portionId === sub).name + '.' : c.name + ' fermée au client.', true);
      } else if (pick === 'reopen') {
        dlg.close();
        await kcAct('POST', '/api/kitchen/portions/' + c.portionId + '/reopen', null, c.name + ' rouverte.', false);
      }
    } catch (e) { /* message déjà affiché ; la fenêtre est fermée */ }
  } }, 'Confirmer');
  dlg.replaceChildren(h('h2', {}, 'Imprévu : ' + c.name),
    h('p', { class: 'hint' }, 'Qualité, ingrédient manquant, panne. Aucune raison n’est demandée ; le geste s’annule pendant 8 secondes.'),
    fs, extra, err,
    h('div', { class: 'row', style: 'justify-content:flex-end' }, h('button', { class: 'secondary', type: 'button', onclick: () => dlg.close() }, 'Annuler'), confirm));
  draw();
  dlg.showModal();
}

/* ---------- Page ---------- */
function render() {
  const d = kc.data, root = document.getElementById('content');
  if (!d || !kc.state) return;
  const focus = document.activeElement && document.activeElement.dataset ? document.activeElement.dataset.k : null;
  root.replaceChildren();
  if (bo.tab === 'commandes') {
    const all = (d.allOrders || d.orders).filter((o) => shopMatches(orderShop(o)));
    const by = (k) => all.filter((o) => o.step === k);
    const bar = h('div', { class: 'row', role: 'group', 'aria-label': 'Étape des commandes', style: 'margin:8px 0 12px' },
      STEPS.map(([k, label]) => h('button', { type: 'button', class: 'secondary', 'data-k': 'step-' + k, 'aria-pressed': String(kc.step === k),
        onclick: () => { kc.step = k; render(); } }, label + ' ' + by(k).length)));
    const shown = by(kc.step);
    root.append(h('h1', {}, 'Commandes à préparer'),
      h('p', { class: 'hint' }, 'Quatre étapes : reçue, en préparation, prête, remise. Cocher ou annoter n’est jamais obligatoire.'), bar,
      shown.length ? h('div', { class: 'list' }, shown.map(orderCard)) : h('div', { class: 'empty' }, 'Aucune commande à cette étape.'));
  } else {
    const comp = Object.fromEntries(d.components.map((c) => [c.portionId, c]));
    const alerting = new Set(d.alerts.filter((a) => !comp[a.portionId] || !comp[a.portionId].closed).map((a) => a.portionId));
    const cooking = new Set(d.batches.map((b) => b.portionId));
    const cols = {
      lancer: ['À lancer', d.alerts.filter((a) => alerting.has(a.portionId)).map((a) => needCard(a, comp[a.portionId])), 'Rien à lancer pour l’instant.'],
      cuisson: ['En cuisson', d.batches.map((b) => cookCard(b, comp[b.portionId])), 'Aucun lot en cuisson.'],
      // Un bac périmé reste visible ici (ligne bordée, « Retirer le bac ») même si la portion est aussi à lancer ou en cuisson.
      vitrine: ['En vitrine', d.components.filter((c) => expiredBac(c) || (!alerting.has(c.portionId) && !cooking.has(c.portionId)))
        .sort((a, b) => (b.closed ? 0 : 1) - (a.closed ? 0 : 1) || a.priority - b.priority || a.name.localeCompare(b.name, 'fr'))
        .map(vitrineRow), 'Aucune portion ici.'],
    };
    root.append(h('h1', { class: 'sr-only' }, 'Cuisine'), modeBar());
    const seg = h('div', { class: 'seg', role: 'group', 'aria-label': 'Colonnes' });
    for (const k of Object.keys(cols)) {
      seg.append(h('button', { class: 'secondary', 'data-k': 'seg-' + k, 'aria-pressed': String(kc.col === k),
        onclick: () => { kc.col = k; render(); } }, cols[k][0] + ' ' + cols[k][1].length));
    }
    const grid = h('div', { class: 'cols' });
    for (const [k, [title, cards, empty]] of Object.entries(cols)) {
      grid.append(h('section', { class: 'col', 'aria-label': title, 'data-hidden': String(kc.col !== k) },
        h('h2', {}, title + ' (' + cards.length + ')'), cards.length ? cards : h('p', { class: 'empty' }, empty)));
    }
    const detail = kc.shop === 'frigo'
      ? [h('div', { class: 'card' }, h('p', { class: 'strong' }, '🛒 Prêt à cuire : pas de stock à lancer'),
        h('p', { class: 'muted' }, 'Les repas prêts à cuire n’ont ni lot ni vitrine : chaque commande de chariot est à sortir du frigo, dans « Commandes ».'))]
      : [seg, grid];
    if (kc.focus && typeof kcFocusView === 'function') {
      root.append(shopSwitch(), viewSwitch(), ...kcFocusView(d, comp, alerting, cooking, detail));   // focus.js
    } else {
      root.append(shopSwitch(), viewSwitch(), ...detail);
    }
  }
  const badge = document.getElementById('ordBadge');
  if (badge) { badge.textContent = String(d.orders.length); badge.hidden = !d.orders.length; badge.setAttribute('aria-label', d.orders.length + ' commandes à préparer'); }
  if (focus) {
    const n = root.querySelector('[data-k="' + focus + '"]');
    if (n) n.focus({ preventScroll: true });
  }
}

async function load(force) {
  try {
    const [alerts, batches, components, orders, state, allOrders] = await Promise.all([
      api('GET', '/api/kitchen/alerts'), api('GET', '/api/kitchen/batches'), api('GET', '/api/kitchen/components'),
      api('GET', '/api/kitchen/orders'), api('GET', '/api/kitchen/state'), api('GET', '/api/kitchen/orders?scope=all')]);
    const key = JSON.stringify([alerts, batches, components, orders, state, allOrders, bo.tab]);
    if (!force && key === kc.lastKey) return;   // rien n’a changé : pas de redessin, le focus reste
    kc.lastKey = key;
    kc.data = { alerts, batches, components, orders, allOrders };
    kc.state = state;
    render();
  } catch (e) {
    if (e.message !== 'session') say('Connexion au serveur interrompue. Nouvelle tentative…');
  }
}
