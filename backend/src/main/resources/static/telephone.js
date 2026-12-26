// Commande par téléphone (ADR 0026) : le client parle, la cuisine dicte ou tape ce qu'il dit, Sami lit la phrase
// (règles et lexique, sans LLM) et propose un brouillon ; la cuisine corrige puis valide. Rien n'est enregistré avant
// la validation, et le serveur contrôle la commande comme celle du site. Données SIMULÉES.
// Tout texte venu du serveur passe par textContent (h() ne met jamais de HTML).
'use strict';

const ph = {
  cat: null, boxes: [], cart: [], mode: '', phone: '', address: '', msgs: [], unresolved: [], questions: [],
  said: '', saidEngine: '', saidAudio: null, listening: null, busy: false,
  engine: 'browser', lang: 'fr-FR', collect: false,
  phrases: null, idx: 0, reading: null, test: { total: 0 },
};
try { ph.collect = localStorage.getItem('sahtek.dictees.on') === '1'; ph.engine = localStorage.getItem('sahtek.stt.engine') || 'browser'; ph.lang = localStorage.getItem('sahtek.stt.lang') || 'fr-FR'; } catch (e) { /* stockage indisponible */ }

const frNum = (n) => String(n).replace('.', ',');
const digits = (s) => String(s || '').replace(/\D/g, '');

/* ---------- Catalogue (public) ---------- */
async function phoneCatalog() {
  if (ph.cat) return ph.cat;
  const [c, r, g] = await Promise.all([api('GET', '/api/catalog'), api('GET', '/api/ready-meals'), api('GET', '/api/gouters')]);
  ph.cat = { box: c, cart: [...r.meals, ...g.meals] };
  return ph.cat;
}
const boxItem = (id) => ph.cat.box.find((p) => p.id === id);
const cartItem = (id) => ph.cat.cart.find((p) => p.id === id);
/** Variante préchoisie : la première « en vente » (celle que le serveur prendrait), sinon la première. */
const defaultVariant = (item) => (item && item.variants && item.variants.length ? (item.variants.find((v) => !v.onDemand) || item.variants[0]).id : '');

function addBoxLine(box, id, quantity) {
  const found = box.items.find((i) => i.id === id);
  if (found) { found.quantity += quantity; return; }
  const p = boxItem(id);
  box.items.push({ id, name: p ? p.name : id, quantity, variantId: defaultVariant(p) });
}
function addCartLine(id, quantity) {
  const found = ph.cart.find((i) => i.id === id);
  if (found) { found.quantity += quantity; return; }
  const p = cartItem(id);
  ph.cart.push({ id, name: p ? p.name : id, quantity, variantId: defaultVariant(p) });
}
const draftEmpty = () => !ph.boxes.some((b) => b.items.length) && !ph.cart.length;

/* ---------- Écran ---------- */
async function viewPhone() {
  const main = $('backoffice');
  try { await phoneCatalog(); } catch (e) { main.replaceChildren(h('p', { class: 'err' }, 'Le catalogue ne répond pas. Réessaie.')); return; }
  main.replaceChildren(
    h('h1', {}, 'Commande par téléphone'),
    h('p', { class: 'hint' }, 'Le client parle : tu dictes ou tu tapes ce qu’il dit. Sami lit la phrase et propose un brouillon. Tu corriges, puis tu valides. Rien n’est enregistré avant ta validation.'),
    h('div', { id: 'ph-say' }), h('div', { id: 'ph-draft' }), h('div', { id: 'ph-train' }));
  renderSay(); renderDraft(); renderTrain();
}

function renderSay() {
  const eng = SamiSpeech.engines[ph.engine] || SamiSpeech.engines.browser;
  const text = h('textarea', { id: 'ph-text', rows: '3', maxlength: '600', 'aria-label': 'Ce que dit le client',
    placeholder: 'Par exemple : 2 boîtes avec escalope et omek houria, un poulet mariné. Livraison rue des Jasmins. Numéro 20 123 456',
    style: 'width:100%;font:inherit;padding:10px;min-height:84px' });
  const status = h('p', { class: 'hint', id: 'ph-voice-status', role: 'status', 'aria-live': 'polite' }, eng.supported() ? '' : 'Ce navigateur ne propose pas la reconnaissance vocale : tape la phrase.');
  const mic = h('button', { type: 'button', id: 'ph-mic', 'aria-pressed': 'false', disabled: !eng.supported(),
    onclick: () => toggleMic(text, mic, status) }, '🎤 Parler');
  const sel = (id, label, options, value, onchange) => h('label', { class: 'ph-sel' }, label, h('select', { id, onchange: (e) => onchange(e.target.value) },
    options.map(([v, l]) => h('option', { value: v, selected: v === value }, l))));
  $('ph-say').replaceChildren(h('section', { class: 'card', 'aria-labelledby': 'ph-h1' },
    h('h2', { id: 'ph-h1' }, 'Ce que dit le client'), text,
    h('div', { class: 'row', style: 'margin-top:8px' }, mic,
      h('button', { type: 'button', id: 'ph-read', onclick: () => readSentence(text) }, 'Sami lit la phrase'),
      h('button', { type: 'button', class: 'secondary', onclick: () => { text.value = ''; ph.said = ''; ph.saidAudio = null; } }, 'Effacer')),
    status,
    h('details', {}, h('summary', {}, 'Reconnaissance vocale : choisir le moteur'),
      h('div', { class: 'row', style: 'margin-top:8px' },
        sel('ph-engine', 'Moteur', [['browser', 'Navigateur'], ['local', 'Modèle local (ton ordinateur)']], ph.engine, (v) => { ph.engine = v; try { localStorage.setItem('sahtek.stt.engine', v); } catch (e) { /* ignoré */ } renderSay(); }),
        sel('ph-lang', 'Langue', [['fr-FR', 'Français'], ['ar-TN', 'Arabe tunisien (ar-TN)']], ph.lang, (v) => { ph.lang = v; try { localStorage.setItem('sahtek.stt.lang', v); } catch (e) { /* ignoré */ } })),
      h('p', { class: 'hint' }, eng.where),
      h('p', { class: 'hint' }, 'Dicte les plats ; tape le téléphone et l’adresse du client si tu peux : ils n’ont pas à se retrouver dans un enregistrement.'))));
}

async function toggleMic(text, mic, status) {
  if (ph.listening) { ph.listening.stop(); return; }
  const eng = SamiSpeech.engines[ph.engine];
  const base = text.value.trim();
  mic.setAttribute('aria-pressed', 'true'); mic.textContent = '■ Arrêter';
  status.textContent = 'J’écoute… parle, puis touche « Arrêter ».';
  ph.said = ''; ph.saidAudio = null;
  const stopUi = () => { ph.listening = null; mic.setAttribute('aria-pressed', 'false'); mic.textContent = '🎤 Parler'; };
  try {
    ph.listening = await eng.start({
      lang: ph.lang, wantAudio: ph.collect,
      onText: (t) => { text.value = (base ? base + ' ' : '') + t; },
      onEnd: (t, blob) => { stopUi(); ph.said = t; ph.saidEngine = ph.engine; ph.saidAudio = blob; status.textContent = t ? 'Relis le texte, corrige-le si besoin, puis touche « Sami lit la phrase ».' : 'Rien entendu. Réessaie ou tape la phrase.'; },
      onError: (m) => { stopUi(); status.textContent = m; },
    });
  } catch (e) { stopUi(); status.textContent = 'Le micro n’a pas démarré.'; }
}

/* ---------- Sami lit la phrase ---------- */
async function readSentence(text) {
  const said = text.value.trim();
  if (!said || ph.busy) { toast('Dis ou tape d’abord une phrase.'); return; }
  if (!draftEmpty() && !confirm('Remplacer le brouillon actuel par ce que Sami lit dans cette phrase ?')) return;
  ph.busy = true;
  try {
    const d = await api('POST', '/api/phone-orders/interpret', { text: said });
    ph.boxes = []; ph.cart = [];
    d.boxes.forEach((b) => { const box = { items: [] }; b.items.forEach((i) => addBoxLine(box, i.id, i.quantity)); ph.boxes.push(box); });
    d.cart.forEach((i) => addCartLine(i.id, i.quantity));
    ph.mode = d.mode || ph.mode; ph.phone = d.phone || ''; ph.address = d.address || '';
    ph.unresolved = d.unresolved; ph.questions = d.questions; ph.msgs = d.messages;
    if (!ph.msgs.length && draftEmpty()) ph.msgs = ['Sami n’a trouvé aucun plat dans cette phrase.'];
    await keepExample(said, d);
    renderDraft();
    $('ph-draft').scrollIntoView({ behavior: 'smooth', block: 'start' });
  } catch (e) {
    if (e.message !== 'session') toast(e.status === 403 ? 'Ton rôle ne permet pas cette action.' : 'Sami ne répond pas. Réessaie.');
  } finally { ph.busy = false; }
}

/** Collecte facultative : la phrase corrigée (sans numéro ni adresse) et l'audio, seulement sur cet appareil. */
async function keepExample(said, draft) {
  if (!ph.collect || !ph.said) return;
  let kept = said;
  if (draft.phone) kept = kept.replace(/\d[\d\s.\-+]{6,}\d/g, '[numéro]');
  if (draft.address) kept = kept.split(draft.address).join('[adresse]');
  try {
    await DicteeStore.add({ kind: 'dictee', split: 'train', engine: ph.saidEngine, lang: ph.lang, said: ph.said, text: kept, audio: ph.saidAudio, wer: WER_OF(kept, ph.said) });
    renderTrain();
  } catch (e) { /* stockage plein ou refusé : la commande continue */ }
}
const WER_OF = (ref, hyp) => (hyp && ref !== hyp ? wordErrorRate(ref, hyp) : hyp ? 0 : null);

/* ---------- Brouillon ---------- */
function stepper(line, after) {
  const out = h('output', { 'aria-live': 'polite' }, String(line.quantity));
  return h('span', { class: 'stepper' },
    h('button', { type: 'button', class: 'secondary', 'aria-label': 'Un de moins : ' + line.name, onclick: () => { if (line.quantity > 1) { line.quantity--; out.textContent = String(line.quantity); } } }, '−'),
    out,
    h('button', { type: 'button', class: 'secondary', 'aria-label': 'Un de plus : ' + line.name, onclick: () => { if (line.quantity < 50) { line.quantity++; out.textContent = String(line.quantity); } } }, '+'));
}

function variantSelect(item, line) {
  if (!item || !item.variants || !item.variants.length) return null;
  return h('select', { 'aria-label': 'Variante : ' + line.name, onchange: (e) => { line.variantId = e.target.value; } },
    item.variants.map((v) => h('option', { value: v.id, selected: v.id === line.variantId }, v.label + (v.price ? ' · ' + frNum(v.price) + ' DT' : '') + (v.onDemand ? ' · sur commande, prête demain' : ''))));
}

function lineRow(line, item, onRemove) {
  return h('div', { class: 'ph-line' },
    h('div', { class: 'ph-n' }, h('strong', {}, line.name), item && item.available === false ? h('span', { class: 'tag urgent' }, ' Bientôt de retour') : null),
    h('button', { type: 'button', class: 'danger ph-r', 'aria-label': 'Retirer ' + line.name, onclick: onRemove }, 'Retirer'),
    variantSelect(item, line), stepper(line));
}

function renderDraft() {
  const root = $('ph-draft');
  if (!root) return;
  const cards = [];
  const notes = [];
  ph.msgs.forEach((m) => notes.push(h('p', { class: 'ph-msg' }, 'Sami : ' + m)));
  ph.unresolved.forEach((w) => notes.push(h('div', { class: 'ph-unres row' }, pill('urgent', '▲ Mot non compris'), h('span', {}, '« ' + w + ' » : choisis le plat dans la liste ci-dessous.'),
    h('button', { type: 'button', class: 'secondary', onclick: () => { ph.unresolved = ph.unresolved.filter((x) => x !== w); renderDraft(); } }, 'Ignorer'))));
  ph.questions.forEach((q) => notes.push(h('div', { class: 'ph-q' }, h('p', { class: 'strong' }, pill('soon', '● Question'), ' « ' + q.word + ' » : tu veux dire…'),
    h('div', { class: 'row' }, q.options.map((o, i) => h('button', { type: 'button', class: 'secondary', onclick: () => answerQuestion(q, o, i) }, o.name)),
      h('button', { type: 'button', class: 'secondary', onclick: () => answerQuestion(q, null, -1) }, 'Aucun')))));
  if (notes.length) cards.push(h('section', { class: 'card', 'aria-label': 'Ce que Sami n’a pas compris' }, h('h2', {}, 'Sami te signale'), ...notes));

  const boxSection = h('section', { class: 'card', 'aria-labelledby': 'ph-h2' }, h('h2', { id: 'ph-h2' }, 'Boîtes · portions cuites'));
  if (!ph.boxes.length) boxSection.append(h('p', { class: 'hint' }, 'Aucune boîte.'));
  ph.boxes.forEach((box, bi) => {
    const add = h('select', { 'aria-label': 'Ajouter une portion à la boîte ' + (bi + 1), onchange: (e) => { if (e.target.value) { addBoxLine(box, e.target.value, 1); renderDraft(); } } },
      h('option', { value: '' }, '＋ Ajouter une portion…'), ph.cat.box.map((p) => h('option', { value: p.id }, p.name + (p.available === false ? ' (bientôt de retour)' : ''))));
    boxSection.append(h('div', { class: 'ph-box' },
      h('div', { class: 'row', style: 'justify-content:space-between' }, h('h3', {}, 'Boîte ' + (bi + 1)),
        h('button', { type: 'button', class: 'danger', onclick: () => { ph.boxes.splice(bi, 1); renderDraft(); } }, 'Retirer la boîte')),
      box.items.length ? box.items.map((l, li) => lineRow(l, boxItem(l.id), () => { box.items.splice(li, 1); renderDraft(); })) : h('p', { class: 'hint' }, 'Boîte vide : elle ne sera pas comptée.'),
      add));
  });
  boxSection.append(h('button', { type: 'button', class: 'secondary', onclick: () => { ph.boxes.push({ items: [] }); renderDraft(); } }, '＋ Boîte'));
  cards.push(boxSection);

  const cartAdd = h('select', { 'aria-label': 'Ajouter un plat au chariot', onchange: (e) => { if (e.target.value) { addCartLine(e.target.value, 1); renderDraft(); } } },
    h('option', { value: '' }, '＋ Ajouter un plat…'), ph.cat.cart.map((p) => h('option', { value: p.id }, p.name + (p.available === false ? ' (sur commande)' : ''))));
  cards.push(h('section', { class: 'card', 'aria-labelledby': 'ph-h3' }, h('h2', { id: 'ph-h3' }, 'Chariot · prêt à cuisiner et goûters'),
    ph.cart.length ? ph.cart.map((l, li) => lineRow(l, cartItem(l.id), () => { ph.cart.splice(li, 1); renderDraft(); })) : h('p', { class: 'hint' }, 'Aucun plat.'), cartAdd));

  const phone = h('input', { id: 'ph-phone', inputmode: 'tel', autocomplete: 'off', value: ph.phone, maxlength: '24', 'aria-describedby': 'ph-phone-h',
    oninput: (e) => { ph.phone = e.target.value; } });
  const address = h('input', { id: 'ph-address', value: ph.address, maxlength: '80', autocomplete: 'off', oninput: (e) => { ph.address = e.target.value; }, style: 'width:100%' });
  const modeBtn = (m, label) => h('button', { type: 'button', class: 'secondary', 'aria-pressed': String(ph.mode === m), onclick: () => { ph.mode = m; renderDraft(); } }, label);
  cards.push(h('section', { class: 'card', 'aria-labelledby': 'ph-h4' }, h('h2', { id: 'ph-h4' }, 'Le client'),
    h('div', { class: 'row', role: 'group', 'aria-label': 'Mode' }, modeBtn('PICKUP', 'À emporter'), modeBtn('DELIVERY', 'Livraison')),
    ph.mode ? null : h('p', { class: 'hint' }, 'Mode non dit : choisis-le.'),
    h('p', {}, h('label', { for: 'ph-phone' }, h('strong', {}, 'Téléphone')), h('br'), phone),
    h('p', { class: 'hint', id: 'ph-phone-h' }, '8 chiffres. Obligatoire en livraison : le livreur appelle à l’arrivée. Journalisé masqué.'),
    ph.mode === 'DELIVERY' ? h('p', {}, h('label', { for: 'ph-address' }, h('strong', {}, 'Adresse')), h('br'), address) : null));

  const filled = ph.boxes.some((b) => b.items.length) || ph.cart.length;
  cards.push(h('div', { class: 'savebar' }, h('span', {}, filled ? 'Sami propose, tu valides. Le serveur contrôle comme pour le site.' : 'Le brouillon est vide.'),
    h('span', { class: 'row' },
      h('button', { type: 'button', class: 'secondary', onclick: () => clearDraft() }, 'Tout effacer'),
      h('button', { type: 'button', id: 'ph-submit', disabled: !filled || !ph.mode, onclick: submitDraft }, 'Valider la commande'))));
  root.replaceChildren(...cards);
}

function clearDraft() {
  ph.boxes = []; ph.cart = []; ph.mode = ''; ph.phone = ''; ph.address = ''; ph.msgs = []; ph.unresolved = []; ph.questions = [];
  const t = $('ph-text'); if (t) t.value = '';
  renderDraft();
}

async function answerQuestion(q, option, index) {
  ph.questions = ph.questions.filter((x) => x !== q);
  if (option) {
    if (option.kind === 'CART') addCartLine(option.id, 1);
    else { if (!ph.boxes.length) ph.boxes.push({ items: [] }); addBoxLine(ph.boxes[ph.boxes.length - 1], option.id, 1); }
  }
  renderDraft();
  // Sa réponse est un vote sur le lexique de Sami (ADR 0019) : jamais une écriture directe. Seulement pour les portions cuites.
  const boxOptions = q.options.filter((o) => o.kind === 'BOX');
  if (!boxOptions.length) return;
  const first = boxOptions[0];
  const body = { word: q.word, portionId: first.id, offered: boxOptions.map((o) => o.id), boxNames: [],
    answer: !option ? 'NONE' : option.kind !== 'BOX' ? 'NONE' : index === 0 ? 'YES' : 'OTHER', chosenPortionId: option && option.kind === 'BOX' && index !== 0 ? option.id : undefined };
  try { await api('POST', '/api/assistant/answer', body); } catch (e) { /* le vote est facultatif */ }
}

async function submitDraft() {
  const boxes = ph.boxes.filter((b) => b.items.length).map((b) => ({ name: '', items: b.items.map((i) => ({ portionId: i.id, quantity: i.quantity, variantId: i.variantId || undefined })) }));
  const cart = ph.cart.map((i) => ({ mealId: i.id, quantity: i.quantity, variantId: i.variantId || undefined }));
  const phone = digits(ph.phone).length ? ph.phone : undefined;
  const body = { mode: ph.mode, address: ph.mode === 'DELIVERY' ? ph.address.trim() : undefined, phone, boxes: boxes.length ? boxes : undefined, cart: cart.length ? cart : undefined };
  const btn = $('ph-submit'); if (btn) btn.disabled = true;
  try {
    const c = await api('POST', '/api/phone-orders', body);
    toast('Commande ☎ enregistrée · n° ' + c.orderId.slice(0, 8).toUpperCase() + ' · ' + frNum(c.total) + ' DT' + (c.readyTomorrow ? ' · prête demain' : '') + '.');
    clearDraft();
  } catch (e) {
    if (e.message === 'session') return;
    toast(e.message || 'Commande refusée.');
    if (btn) btn.disabled = false;
  }
}

/* ---------- Entraîner Sami à ma voix : collecte facultative, lecture guidée, mesure ---------- */
async function renderTrain() {
  const root = $('ph-train');
  if (!root) return;
  let list = [];
  try { list = await DicteeStore.all(); } catch (e) { /* IndexedDB indisponible */ }
  const dictees = list.filter((e) => e.kind === 'dictee').length, lectures = list.filter((e) => e.kind === 'lecture');
  const toggle = h('input', { type: 'checkbox', id: 'ph-collect', checked: ph.collect, onchange: (e) => { ph.collect = e.target.checked; try { localStorage.setItem('sahtek.dictees.on', ph.collect ? '1' : '0'); } catch (x) { /* ignoré */ } renderTrain(); } });
  const meas = (engine) => {
    const rows = lectures.filter((e) => e.split === 'test' && e.engine === engine && typeof e.wer === 'number');
    return rows.length ? { n: rows.length, wer: rows.reduce((s, e) => s + e.wer, 0) / rows.length } : null;
  };
  const row = (engine, label) => { const m = meas(engine); return h('tr', {}, h('td', {}, label), h('td', {}, m ? String(m.n) + ' / 20' : '0 / 20'), h('td', {}, m ? Math.round(m.wer * 100) + ' %' : 'pas mesuré')); };
  root.replaceChildren(h('section', { class: 'card', 'aria-labelledby': 'ph-t1' }, h('h2', { id: 'ph-t1' }, 'Entraîner Sami à ma voix'),
    h('p', { class: 'hint' }, 'Facultatif. Tes exemples (ta voix et le texte juste) restent dans ce navigateur, sur cet appareil : jamais envoyés au serveur. N’enregistre pas la voix d’un client.'),
    h('label', { class: 'choice', for: 'ph-collect' }, toggle, h('span', {}, 'Garder mes dictées corrigées comme exemples d’entraînement (le numéro et l’adresse sont retirés du texte, pas de l’audio).')),
    h('p', {}, h('strong', {}, String(dictees)), ' dictée(s) gardée(s) · ', h('strong', {}, String(lectures.length)), ' phrase(s) lue(s)'),
    h('div', { class: 'row' },
      h('button', { type: 'button', onclick: () => startReading() }, 'Lecture guidée (≈ 150 phrases)'),
      h('button', { type: 'button', class: 'secondary', disabled: !list.length, onclick: () => exportExamples(list) }, 'Exporter (ZIP)'),
      h('button', { type: 'button', class: 'danger', disabled: !list.length, onclick: async () => { if (confirm('Effacer tous les exemples gardés sur cet appareil ? C’est définitif.')) { await DicteeStore.clear(); renderTrain(); toast('Tous les exemples sont effacés.'); } } }, 'Tout effacer')),
    h('h3', { style: 'margin-top:14px' }, 'Mesure sur 20 phrases de test'),
    h('p', { class: 'hint' }, 'Ces 20 phrases ne servent jamais à entraîner. Aucun taux d’erreur n’est annoncé tant que tu n’as pas lu les phrases de test avec chaque moteur.'),
    h('table', {}, h('thead', {}, h('tr', {}, h('th', {}, 'Moteur'), h('th', {}, 'Phrases de test'), h('th', {}, 'Erreur de mots'))),
      h('tbody', {}, row('browser', 'Navigateur'), row('local', 'Modèle local'))),
    h('div', { id: 'ph-reading' })));
}

async function startReading() {
  ph.phrases = buildPhrases(ph.cat);
  let done = [];
  try { done = (await DicteeStore.all()).filter((e) => e.kind === 'lecture'); } catch (e) { /* vide */ }
  const doneTexts = new Set(done.map((e) => e.ref));
  ph.idx = Math.max(0, ph.phrases.findIndex((p) => !doneTexts.has(p.text)));
  renderReading();
}

function renderReading() {
  const root = $('ph-reading');
  if (!root) return;
  const p = ph.phrases[ph.idx];
  if (!p) { root.replaceChildren(h('p', { class: 'strong' }, 'Lecture terminée. Merci !')); renderTrain(); return; }
  const eng = SamiSpeech.engines[ph.engine];
  const text = h('input', { id: 'ph-ref', value: p.text, 'aria-label': 'Phrase à lire', style: 'width:100%;font-size:18px' });
  const heard = h('p', { id: 'ph-heard', class: 'hint', role: 'status', 'aria-live': 'polite' }, '');
  let rec = null, blob = null, said = '';
  const mic = h('button', { type: 'button', 'aria-pressed': 'false', onclick: async () => {
    if (rec) { rec.stop(); return; }
    mic.setAttribute('aria-pressed', 'true'); mic.textContent = '■ Arrêter'; said = ''; blob = null; heard.textContent = '';
    rec = await eng.start({ lang: p.lang === 'tn' && ph.engine === 'browser' ? ph.lang : ph.lang, wantAudio: true,
      onText: (t) => { heard.textContent = 'Reconnu : ' + t; }, onError: (m) => { heard.textContent = m; },
      onEnd: (t, b) => { rec = null; said = t; blob = b; mic.setAttribute('aria-pressed', 'false'); mic.textContent = '● Enregistrer'; keep.disabled = !blob && !said; const w = WER_OF(text.value, t); heard.textContent = (t ? 'Reconnu : ' + t : 'Rien reconnu') + (w === null ? '' : ' · erreur de mots : ' + Math.round(w * 100) + ' %'); } });
  } }, '● Enregistrer');
  const keep = h('button', { type: 'button', disabled: true, onclick: async () => {
    try { await DicteeStore.add({ kind: 'lecture', split: p.split, engine: ph.engine, lang: ph.lang, ref: p.text, said, text: text.value, audio: blob, wer: said ? wordErrorRate(text.value, said) : null }); } catch (e) { toast('Impossible de garder cet exemple.'); return; }
    ph.idx++; renderTrain().then(renderReading);
  } }, 'Garder et suivante');
  root.replaceChildren(h('div', { class: 'ph-reading' },
    h('p', {}, pill(p.split === 'test' ? 'urgent' : 'neutral', p.split === 'test' ? '▲ Phrase de test (ne sert jamais à entraîner)' : 'Entraînement'), ' ', h('span', { class: 'hint' }, 'Phrase ' + (ph.idx + 1) + ' / ' + ph.phrases.length + ' · ' + (p.lang === 'tn' ? 'tunisien' : 'français') + ' · moteur : ' + eng.label)),
    h('p', { class: 'hint' }, 'Lis comme tu parles. Si la phrase n’est pas naturelle pour toi, dis-la à ta façon et corrige le texte ci-dessous avant de garder.'),
    text, h('div', { class: 'row', style: 'margin-top:8px' }, mic, keep,
      h('button', { type: 'button', class: 'secondary', onclick: () => { ph.idx++; renderReading(); } }, 'Passer'),
      h('button', { type: 'button', class: 'secondary', onclick: () => { ph.phrases = null; root.replaceChildren(); } }, 'Fermer')),
    heard));
}
