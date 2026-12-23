/* Sami : entraînement (backoffice, administrateur seulement ; ADR 0019, 0023).
   Utilise h, api, pill, toast et bo de backoffice.js. Les chiffres viennent du journal : compteurs, jamais un texte client. */
const TRAIN_TABS = [['contexte', 'Contexte'], ['conso', 'Consommation'], ['etapes', 'Étapes et outils'],
  ['mots', 'Mots darija'], ['essai', 'Essayer une phrase']];
const NF = (n) => Number(n).toLocaleString('fr-FR');
const OUTCOME_LABEL = { OK: 'Réponse du fournisseur', CACHE: 'Réponse du cache', SESSION_CAP: 'Plafond de session',
  DAILY_CAP: 'Plafond du jour', INPUT_BUDGET: 'Budget d’entrée dépassé', ERROR: 'Erreur du fournisseur' };
const outcomeLabel = (o) => OUTCOME_LABEL[o] || o;

function viewTraining() {
  bo.train = bo.train || 'mots';
  const draw = () => {
    const body = h('div', { id: 'train-body', class: 'stack' });
    $('backoffice').replaceChildren(h('h1', {}, 'Sami : entraînement'),
      h('p', { class: 'muted' }, 'Réservé à l’administrateur. Ici, « entraîner » veut dire enrichir le lexique appris avec ta relecture ; aucun modèle n’est entraîné. Données SIMULÉES, compteurs seulement : aucun texte de client n’est conservé.'),
      h('div', { class: 'row', role: 'tablist', 'aria-label': 'Entraînement de Sami' },
        TRAIN_TABS.map(([id, label]) => h('button', { class: bo.train === id ? '' : 'secondary', role: 'tab',
          'aria-selected': String(bo.train === id), onclick: () => { bo.train = id; draw(); } }, label))),
      body);
    ({ contexte: trainContext, conso: trainConso, etapes: trainSteps, mots: trainWords, essai: trainTry })[bo.train](body);
  };
  draw();
}

async function trainGet(path, body) {
  try { return await api('GET', '/api/admin/sami/training/' + path); } catch (e) {
    if (e.status !== 401) body.replaceChildren(h('div', { class: 'empty' }, e.message || 'Impossible de charger.'));
    return null;
  }
}

async function trainContext(body) {
  const v = await trainGet('context', body);
  if (!v) return;
  const p = v.preview;
  const none = v.providerKind === 'NONE';
  let shown = false;
  const pre = h('pre', { hidden: true, style: 'white-space:pre-wrap;background:#f6f1e6;border:2px solid var(--navy);border-radius:8px;padding:10px;font-size:13px' },
    p.instructions + '\n\n' + p.catalog + '\n' + p.words + '(jusqu’à 3 mots inconnus)');
  const btn = h('button', { class: 'secondary', 'aria-expanded': 'false', onclick: () => {
    shown = !shown; pre.hidden = !shown; btn.setAttribute('aria-expanded', String(shown));
    btn.textContent = shown ? 'Masquer le texte exact' : 'Voir le texte exact'; } }, 'Voir le texte exact');
  const part = (name, what, tokens) => h('tr', {}, h('td', {}, name), h('td', {}, what), h('td', {}, '≈ ' + NF(tokens) + ' tokens'));
  body.replaceChildren(
    h('section', { class: 'card' }, h('h2', {}, 'Ce que Sami envoie au fournisseur, à chaque appel'),
      h('p', { class: 'muted' }, 'Seulement quand les règles et le lexique ne suffisent pas. Jamais la phrase du client, jamais le stock, aucune donnée personnelle.'),
      none ? h('p', {}, pill('urgent', 'Aucun fournisseur branché'), ' Rien n’est envoyé aujourd’hui : voici ce qui le serait.') : null,
      h('table', {}, h('thead', {}, h('tr', {}, ['Partie', 'Contenu', 'Taille estimée'].map((t) => h('th', {}, t)))),
        h('tbody', {},
          part('Consigne', 'Texte fixe, version ' + p.promptVersion + ' du prompt', p.instructionTokens),
          part('Catalogue', '« identifiant = nom » pour chaque portion, sans stock', p.catalogTokens),
          part('Mots inconnus', 'Au plus ' + 3 + ' par appel (taille d’un mot, pas du texte du client)', p.wordsTokens),
          h('tr', {}, h('td', {}, h('strong', {}, 'Total sans mots')), h('td', {}, v.maxInputTokens > 0
            ? 'Plafond d’entrée réglé : ' + NF(v.maxInputTokens) + ' tokens' : 'Aucun plafond d’entrée réglé (pas de fournisseur)'),
            h('td', {}, h('strong', {}, '≈ ' + NF(v.totalTokens) + ' tokens'), ' ',
              v.maxInputTokens > 0 ? (v.totalTokens <= v.maxInputTokens ? pill('ok', 'sous le plafond') : pill('bad', 'au-dessus du plafond')) : null)))),
      h('p', { class: 'muted' }, 'Estimation du serveur : 4 caractères par token. Le nombre réel, rapporté par le fournisseur, est dans « Consommation ».')),
    h('section', { class: 'card' }, h('h2', {}, 'Texte exact (lecture seule)'), btn, pre,
      h('p', { class: 'muted' }, 'Reconstruit à partir de la consigne et du catalogue actuels : le texte réellement envoyé n’est pas conservé, seulement ses compteurs.')));
}

async function trainConso(body) {
  const days = bo.trainDays || 7;
  const c = await trainGet('consumption?days=' + days, body);
  if (!c) return;
  const kpi = (label, value, note) => h('div', { class: 'kpi' }, label, h('b', {}, value), note ? h('span', { class: 'muted' }, note) : null);
  const sel = h('select', { id: 'train-days', onchange: (e) => { bo.trainDays = Number(e.target.value); trainConso(body); } },
    [[1, 'Aujourd’hui'], [7, '7 derniers jours'], [30, '30 jours (maximum conservé)']].map(([v, l]) => h('option', { value: String(v), selected: v === days }, l)));
  const saved = c.cacheHits;
  body.replaceChildren(
    h('section', { class: 'card' + (c.providerConfigured ? '' : ' none') }, h('h2', {}, 'État du fournisseur'),
      c.providerConfigured
        ? h('p', {}, pill('ok', 'Fournisseur : ' + c.providerKind), ' Plafond du jour : ' + c.callsToday + ' / ' + c.dailyCallCap + ' appels.')
        : h('p', {}, pill('urgent', 'Aucun fournisseur branché'), ' Sami fonctionne par règles seules. Les compteurs restent à 0 : ce n’est pas une économie mesurée.')),
    h('section', { class: 'card' }, h('h2', {}, 'Consommation'),
      h('div', { class: 'row' }, h('label', { for: 'train-days' }, 'Période'), sel),
      h('div', { class: 'grid' },
        kpi('Appels au fournisseur', NF(c.calls)), kpi('Tokens envoyés', NF(c.inputTokens), c.calls ? 'moyenne ' + NF(Math.round(c.inputTokens / c.calls)) + ' par appel' : null),
        kpi('Tokens reçus', NF(c.outputTokens), c.calls ? 'moyenne ' + NF(Math.round(c.outputTokens / c.calls)) + ' par appel' : null),
        kpi('Mots évités par le cache', NF(saved)), kpi('Refusés par un plafond', NF(c.refusedBySession), 'plafond de session'),
        kpi('Erreurs du fournisseur', NF(c.errors))),
      h('h3', {}, 'Par jour (UTC)'),
      h('div', { style: 'overflow:auto' }, h('table', {},
        h('thead', {}, h('tr', {}, ['Jour', 'Phrases lues', 'Appels', 'Envoyés', 'Reçus', 'Cache'].map((t) => h('th', {}, t)))),
        h('tbody', {}, c.perDay.map((d) => h('tr', {}, h('td', {}, d.day), h('td', {}, NF(d.phrases)), h('td', {}, NF(d.calls)),
          h('td', {}, NF(d.inputTokens)), h('td', {}, NF(d.outputTokens)), h('td', {}, NF(d.cacheHits))))))),
      h('h3', {}, 'Issues des appels'),
      Object.keys(c.outcomes).length
        ? h('p', {}, Object.entries(c.outcomes).map(([o, n]) => pill(o === 'OK' || o === 'CACHE' ? 'ok' : 'urgent', outcomeLabel(o) + ' ' + n)))
        : h('p', { class: 'muted' }, 'Aucun appel sur la période.')),
    h('section', { class: 'card' }, h('h2', {}, 'Réglages en lecture'),
      h('table', {}, h('tbody', {},
        [['Appels par session et par 24 h', c.maxCallsPerSession], ['Mots par appel', c.maxWordsPerCall],
          ['Cache', NF(c.cacheSize) + ' mots, durée ' + c.cacheTtl.replace('PT', '').toLowerCase()],
          ['Plafond quotidien d’appels', c.providerConfigured ? NF(c.dailyCallCap) : 'sans objet'],
          ['Tokens d’entrée / de sortie maximum', c.providerConfigured ? NF(c.maxInputTokens) + ' / ' + NF(c.maxOutputTokens) : 'sans objet']]
          .map(([k, v]) => h('tr', {}, h('td', {}, k), h('td', {}, String(v)))))),
      h('p', { class: 'muted' }, 'Ces réglages sont dans la configuration (fournisseur, cache). Les seuils de compréhension se changent dans Paramétrage.')),
    h('section', { class: 'card' }, h('h2', {}, 'Derniers appels'),
      c.recent.length ? h('table', {},
        h('thead', {}, h('tr', {}, ['Heure', 'Mots', 'Cache', 'Fournisseur', 'Entrée', 'Sortie', 'Issue'].map((t) => h('th', {}, t)))),
        h('tbody', {}, c.recent.map((r) => h('tr', {}, h('td', {}, hhmm(r.at)), h('td', {}, r.words), h('td', {}, r.cacheHits),
          h('td', {}, r.provider ? 'Oui' : 'Non'), h('td', {}, NF(r.inputTokens)), h('td', {}, NF(r.outputTokens)), h('td', {}, outcomeLabel(r.outcome))))))
        : h('div', { class: 'empty' }, 'Aucun appel pour l’instant.')));
}

async function trainSteps(body) {
  const s = await trainGet('steps?days=7', body);
  if (!s) return;
  const src = (k) => s.bySource[k] || 0;
  const ans = (k) => s.answers[k] || 0;
  const line = (title, text, off) => h('li', { class: off ? 'off' : '' }, h('strong', {}, title), ' ' + text, off ? [' ', pill('urgent', off)] : null);
  body.replaceChildren(
    h('section', { class: 'card none' }, h('h2', {}, 'Appels d’outils (tool calling)'),
      h('p', {}, pill('urgent', 'N’existe pas aujourd’hui'), ' Sami n’appelle aucun outil : le fournisseur reçoit une demande unique et répond par des lignes « mot = portion ». Il n’a ni outil, ni boucle d’agent.'),
      h('p', {}, 'À la place, voici le parcours d’une phrase. Si un outil est ajouté un jour, il apparaîtra comme une ligne de plus.')),
    h('section', { class: 'card' }, h('h2', {}, 'Parcours des phrases (7 derniers jours)'),
      h('ol', { class: 'steps' },
        line('1. Phrases lues', NF(s.phrases) + ' : ' + NF(s.resolved) + ' mots résolus, ' + NF(s.toConfirm) + ' à confirmer, ' + NF(s.unresolved) + ' non résolus.'),
        line('2. Règles seules', NF(src('RULES')) + ' phrases.'),
        line('3. Lexique appris', NF(src('LEARNED')) + ' phrases où un mot appris a servi (' + NF(s.learnedEntries) + ' mots actifs).'),
        line('4. Questions au client', NF(ans('YES') + ans('NO') + ans('OTHER') + ans('NONE')) + ' réponses : ' + NF(ans('YES')) + ' oui, ' + NF(ans('NO')) + ' non, ' + NF(ans('OTHER')) + ' autre portion, ' + NF(ans('NONE')) + ' aucune.'),
        line('5. Cache exact', NF(s.llmOutcomes.CACHE || 0) + ' passages entièrement servis par le cache.'),
        line('6. Fournisseur (repli)', NF(s.llmOutcomes.OK || 0) + ' appels, ' + NF(s.llmWords) + ' mots résolus par lui, ' + NF(s.llmOutcomes.SESSION_CAP || 0) + ' refusés par un plafond.',
          s.providerConfigured ? null : 'désactivé : aucun fournisseur'),
        line('7. Validation et question', 'La réponse du fournisseur est vérifiée contre le catalogue, puis reste une question au client, jamais une action.'),
        line('Outils', 'Ligne réservée, vide tant qu’il n’y a pas d’outil.', 'aucun'))),
      h('p', { class: 'muted' }, 'La distinction « faute proche » ou « mot exact » n’est pas enregistrée dans le journal (il ne garde aucun texte) : elle se lit dans « Essayer une phrase ».'));
}

async function trainWords(body) {
  const d = await trainGet('dictionary', body);
  if (!d) return;
  let names = {};
  try { const cat = await api('GET', '/api/catalog'); for (const p of (cat.portions || cat)) names[p.id] = p.name; } catch (e) { /* noms absents */ }
  const state = { q: '', src: '' };
  const list = h('tbody', {});
  const rows = () => [
    ...d.learned.map((l) => ({ word: l.word, meaning: l.portionName, source: 'Appris (relu)', learned: l })),
    ...d.base.map((b) => ({ word: b.word, meaning: b.portionNames.join(' ou '), source: 'Base (code)' }))];
  const draw = () => {
    const f = rows().filter((r) => (!state.q || r.word.includes(state.q)) && (!state.src || r.source === state.src));
    list.replaceChildren(...(f.length ? f.map(row) : [h('tr', {}, h('td', { colspan: '4' }, 'Aucun mot.'))]));
  };
  const act = async (fn, msg) => { try { await fn(); toast(msg); } catch (e) { if (e.status !== 401) toast(e.message); } trainWords(body); };
  const correct = (l) => {
    const sel = h('select', { 'aria-label': 'Nouvelle portion pour ' + l.word },
      Object.entries(names).filter(([id]) => id !== l.portionId).map(([id, n]) => h('option', { value: id }, n)));
    const dlg = h('dialog', {}, h('h2', {}, 'Corriger « ' + l.word + ' »'),
      h('p', {}, 'Aujourd’hui : ' + l.portionName + '. Choisis la bonne portion :'), sel,
      h('p', { class: 'muted' }, 'L’ancien sens est retiré et le nouveau posé ; les deux gestes sont dans le journal.'),
      h('div', { class: 'row' },
        h('button', { onclick: () => { dlg.close(); act(() => api('POST', '/api/admin/sami/training/correct',
          { word: l.word, oldPortionId: l.portionId, newPortionId: sel.value }), 'Mot corrigé : « ' + l.word + ' »'); } }, 'Corriger'),
        h('button', { class: 'secondary', onclick: () => dlg.close() }, 'Annuler')));
    document.body.append(dlg); dlg.addEventListener('close', () => dlg.remove()); dlg.showModal();
  };
  const row = (r) => h('tr', {}, h('td', {}, r.word), h('td', {}, r.meaning),
    h('td', {}, pill(r.learned ? 'ok' : 'neutral', r.source)),
    h('td', {}, r.learned ? h('div', { class: 'row' },
      h('button', { class: 'secondary', onclick: () => correct(r.learned) }, 'Corriger'),
      h('button', { class: 'danger', onclick: () => act(() => api('POST', '/api/admin/sami/lexicon/revoke',
        { word: r.learned.word, portionId: r.learned.portionId }), 'Mot retiré : « ' + r.learned.word + ' »') }, 'Retirer'))
      : h('span', { class: 'muted' }, 'Lecture seule')));
  body.replaceChildren(h('section', { class: 'card' }, h('h2', {}, 'Dictionnaire de Sami'),
    h('div', { class: 'row' },
      h('label', { for: 'train-q' }, 'Chercher un mot'), h('input', { id: 'train-q', type: 'search', oninput: (e) => { state.q = e.target.value.trim().toLowerCase(); draw(); } }),
      h('label', { for: 'train-src' }, 'Source'),
      h('select', { id: 'train-src', onchange: (e) => { state.src = e.target.value; draw(); } },
        [['', 'Toutes'], ['Base (code)', 'Base (code)'], ['Appris (relu)', 'Appris (relu)']].map(([v, l]) => h('option', { value: v }, l)))),
    h('div', { style: 'overflow:auto' }, h('table', {},
      h('thead', {}, h('tr', {}, ['Mot du client', 'Portion ou sens', 'Source', 'Action'].map((t) => h('th', {}, t)))), list)),
    h('p', { class: 'muted' }, 'Lettres latines seulement, orthographe déjà en place. La base vit dans le code : elle se lit ici, elle ne se change pas ici. Les nouveaux mots arrivent par la relecture (onglet « Sami : mots appris »).')));
  draw();
}

function trainTry(body) {
  const ta = h('textarea', { id: 'train-phrase', rows: '2', maxlength: '300', style: 'display:block;width:100%;margin:6px 0' });
  ta.value = 'ahla, 2 boites avec escalope et boulgor, behi';
  const out = h('div', {});
  const run = async () => {
    try {
      const r = await api('POST', '/api/admin/sami/training/explain', { text: ta.value });
      out.replaceChildren(h('section', { class: 'card' }, h('h2', {}, 'Ce que Sami a compris'),
        h('p', { style: 'font-weight:700' }, (r.boxes || '?') + ' boîte(s) · ' + r.recognized + ' portion(s) reconnue(s) · ' + r.toConfirm + ' à confirmer · ' + r.unresolved + ' non résolu(s)'),
        h('div', { style: 'overflow:auto' }, h('table', {},
          h('thead', {}, h('tr', {}, ['Mot', 'Rôle', 'Compris comme (français)', 'Pourquoi'].map((t) => h('th', {}, t)))),
          h('tbody', {}, r.words.map((w) => h('tr', {}, h('td', {}, w.word), h('td', {}, w.role), h('td', {}, w.meaning), h('td', {}, w.why)))))),
        h('p', { class: 'muted' }, 'Explication mot par mot de ce que les règles et le lexique reconnaissent. Ce n’est pas une traduction libre : une phrase entière demanderait un fournisseur de langage, qui n’est pas branché.')));
    } catch (e) { if (e.status !== 401) toast(e.message); }
  };
  const ex = (t) => h('button', { class: 'secondary', onclick: () => { ta.value = t; run(); } }, t);
  body.replaceChildren(h('section', { class: 'card' }, h('h2', {}, 'Essayer une phrase'),
    h('p', { class: 'muted' }, 'Sami analyse à blanc : rien n’est enregistré, aucun vote, aucun appel au fournisseur, aucun plateau modifié. La phrase tapée ici n’est pas conservée.'),
    h("label", { for: "train-phrase" }, "Phrase du client"), ta,
    h('div', { class: 'row' }, h('button', { onclick: run }, 'Expliquer'), h('span', { class: 'muted' }, 'Exemples :'),
      ex('ahla, 2 boites avec escalope et boulgor, behi'), ex('1 boite avec kosksi et mechouia'))), out);
  run();
}
