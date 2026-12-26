// Reconnaissance vocale REMPLAÇABLE et collecte facultative de dictées (ADR 0026). Aucun service payant.
// Deux moteurs derrière la même interface : « navigateur » (reconnaissance intégrée au navigateur) et « local »
// (un petit programme sur l'ordinateur de la cuisine, tools/stt-local). Un moteur affiné à la voix de Mouna se
// branche en ajoutant une entrée à SamiSpeech.engines, sans toucher à l'écran.
// Rien d'audio n'est envoyé au serveur Sahtek. Les exemples gardés restent dans ce navigateur (IndexedDB).
'use strict';

const SamiSpeech = (() => {
  const LOCAL_KEY = 'sahtek.stt.local';
  const ERRORS = {
    'not-allowed': 'Le micro est refusé. Autorise-le dans les réglages du navigateur.',
    'service-not-allowed': 'Le micro est refusé. Autorise-le dans les réglages du navigateur.',
    'no-speech': 'Je n’ai rien entendu. Réessaie en parlant plus près.',
    'audio-capture': 'Aucun micro trouvé.',
    network: 'La reconnaissance du navigateur a besoin d’Internet.',
    'language-not-supported': 'Cette langue n’est pas prise en charge par ce navigateur.',
  };
  const store = (k, v) => { try { if (v === undefined) return localStorage.getItem(k); localStorage.setItem(k, v); } catch (e) { return null; } return v; };
  const localUrl = () => (store(LOCAL_KEY) || 'http://localhost:8765').replace(/\/$/, '');

  /** Enregistre le micro (pour garder un exemple). Renvoie null si le navigateur ne le permet pas. */
  async function capture() {
    if (!(navigator.mediaDevices && window.MediaRecorder)) return null;
    let stream;
    try { stream = await navigator.mediaDevices.getUserMedia({ audio: true }); } catch (e) { return null; }
    const rec = new MediaRecorder(stream), chunks = [];
    rec.ondataavailable = (e) => { if (e.data && e.data.size) chunks.push(e.data); };
    const done = new Promise((res) => { rec.onstop = () => { stream.getTracks().forEach((t) => t.stop()); res(new Blob(chunks, { type: rec.mimeType || 'audio/webm' })); }; });
    rec.start();
    return { stop() { if (rec.state !== 'inactive') rec.stop(); return done; } };
  }

  const browser = {
    id: 'browser',
    label: 'Navigateur',
    supported: () => !!(window.SpeechRecognition || window.webkitSpeechRecognition),
    where: 'L’audio part vers le service de reconnaissance de ton navigateur (Chrome : Google ; Edge : Microsoft). Il ne part pas vers le serveur Sahtek.',
    /** start({lang, wantAudio, onText(text), onEnd(text, blob|null), onError(msg)}) → { stop() } */
    async start({ lang, wantAudio, onText, onEnd, onError }) {
      const R = window.SpeechRecognition || window.webkitSpeechRecognition;
      const rec = new R();
      rec.lang = lang; rec.continuous = true; rec.interimResults = true;
      let finals = '', interim = '', ended = false;
      const audio = wantAudio ? await capture() : null;
      rec.onresult = (e) => {
        interim = '';
        for (let i = e.resultIndex; i < e.results.length; i++) {
          const r = e.results[i];
          if (r.isFinal) finals += r[0].transcript + ' '; else interim += r[0].transcript;
        }
        onText((finals + interim).trim());
      };
      rec.onerror = (e) => onError(ERRORS[e.error] || ('Micro : ' + e.error));
      rec.onend = async () => {
        if (ended) return;
        ended = true;
        const blob = audio ? await audio.stop() : null;
        onEnd((finals + interim).trim(), blob);
      };
      rec.start();
      return { stop() { try { rec.stop(); } catch (e) { /* déjà arrêté */ } } };
    },
  };

  const local = {
    id: 'local',
    label: 'Modèle local (ton ordinateur)',
    supported: () => !!(navigator.mediaDevices && window.MediaRecorder),
    get where() { return 'L’audio part vers ton propre ordinateur (' + localUrl() + '), jamais vers Internet ni vers le serveur Sahtek.'; },
    async start({ lang, onText, onEnd, onError }) {
      const cap = await capture();
      if (!cap) { onError('Aucun micro disponible.'); return { stop() {} }; }
      let stopped = false;
      return {
        async stop() {
          if (stopped) return; stopped = true;
          const blob = await cap.stop();
          onText('Transcription en cours…');
          try {
            const r = await fetch(localUrl() + '/transcribe?lang=' + encodeURIComponent(lang.slice(0, 2)), { method: 'POST', body: blob, headers: { 'Content-Type': blob.type || 'audio/webm' } });
            if (!r.ok) throw new Error('HTTP ' + r.status);
            const text = ((await r.json()).text || '').trim();
            onText(text);
            onEnd(text, blob);
          } catch (e) {
            onError('Le modèle local ne répond pas (' + localUrl() + '). Lance tools/stt-local sur cet ordinateur.');
            onEnd('', blob);
          }
        },
      };
    },
  };

  return { engines: { browser, local }, capture, localUrl, setLocalUrl: (u) => store(LOCAL_KEY, u) };
})();

/* ---------- Erreur de mots ---------- */
const WORD_NORM = (s) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/[^a-z0-9\u0600-\u06FF]+/g, ' ').trim().split(' ').filter(Boolean);

/** Taux d'erreur de mots (distance d'édition sur les mots / mots de la référence). Accents et ponctuation ignorés. */
function wordErrorRate(ref, hyp) {
  const a = WORD_NORM(ref), b = WORD_NORM(hyp);
  if (!a.length) return null;
  let prev = Array.from({ length: b.length + 1 }, (_, j) => j);
  for (let i = 1; i <= a.length; i++) {
    const cur = [i];
    for (let j = 1; j <= b.length; j++) cur[j] = Math.min(prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1), prev[j] + 1, cur[j - 1] + 1);
    prev = cur;
  }
  return prev[b.length] / a.length;
}

/* ---------- Exemples gardés sur cet appareil ---------- */
const DicteeStore = (() => {
  const open = () => new Promise((res, rej) => {
    const r = indexedDB.open('sahtek-dictees', 1);
    r.onupgradeneeded = () => r.result.createObjectStore('examples', { keyPath: 'id', autoIncrement: true });
    r.onsuccess = () => res(r.result);
    r.onerror = () => rej(r.error);
  });
  const run = async (mode, fn) => {
    const db = await open();
    return new Promise((res, rej) => {
      const tx = db.transaction('examples', mode), s = tx.objectStore('examples'), req = fn(s);
      tx.oncomplete = () => { db.close(); res(req && req.result); };
      tx.onerror = () => { db.close(); rej(tx.error); };
    });
  };
  return {
    add: (rec) => run('readwrite', (s) => s.add({ ...rec, at: new Date().toISOString() })),
    all: () => run('readonly', (s) => s.getAll()),
    clear: () => run('readwrite', (s) => s.clear()),
    remove: (id) => run('readwrite', (s) => s.delete(id)),
  };
})();

/* ---------- Export : un petit ZIP sans compression (aucune bibliothèque) ---------- */
const CRC_TABLE = (() => { const t = []; for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } return t; })();
const crc32 = (u8) => { let c = 0xFFFFFFFF; for (let i = 0; i < u8.length; i++) c = CRC_TABLE[(c ^ u8[i]) & 0xFF] ^ (c >>> 8); return (c ^ 0xFFFFFFFF) >>> 0; };

/** @param files [{name, data: Uint8Array}] @returns Blob (zip, méthode « stockée »). */
function zipStore(files) {
  const enc = new TextEncoder(), parts = [], central = [];
  let offset = 0;
  const u16 = (n) => [n & 255, (n >>> 8) & 255], u32 = (n) => [n & 255, (n >>> 8) & 255, (n >>> 16) & 255, (n >>> 24) & 255];
  for (const f of files) {
    const name = enc.encode(f.name), crc = crc32(f.data), size = f.data.length;
    const head = new Uint8Array([...u32(0x04034b50), ...u16(20), ...u16(0x0800), ...u16(0), ...u16(0), ...u16(0x21), ...u32(crc), ...u32(size), ...u32(size), ...u16(name.length), ...u16(0)]);
    parts.push(head, name, f.data);
    central.push(new Uint8Array([...u32(0x02014b50), ...u16(20), ...u16(20), ...u16(0x0800), ...u16(0), ...u16(0), ...u16(0x21), ...u32(crc), ...u32(size), ...u32(size), ...u16(name.length), ...u16(0), ...u16(0), ...u16(0), ...u16(0), ...u32(0), ...u32(offset)]), name);
    offset += head.length + name.length + size;
  }
  const cdSize = central.reduce((n, p) => n + p.length, 0);
  const end = new Uint8Array([...u32(0x06054b50), ...u16(0), ...u16(0), ...u16(files.length), ...u16(files.length), ...u32(cdSize), ...u32(offset), ...u16(0)]);
  return new Blob([...parts, ...central, end], { type: 'application/zip' });
}

/** Exemples → ZIP : audio/NNNN.ext + exemples.csv (id ; fichier ; type ; partition ; moteur ; langue ; dit ; texte juste ; erreur de mots). */
async function exportExamples(list) {
  const csvCell = (v) => '"' + String(v === null || v === undefined ? '' : v).replace(/"/g, '""') + '"';
  const files = [];
  const rows = [['id', 'fichier', 'type', 'partition', 'moteur', 'langue', 'dit', 'texte_juste', 'erreur_de_mots'].map(csvCell).join(';')];
  for (const e of list) {
    let file = '';
    if (e.audio) {
      const ext = /ogg/.test(e.audio.type) ? 'ogg' : /mp4|m4a/.test(e.audio.type) ? 'm4a' : 'webm';
      file = 'audio/' + String(e.id).padStart(4, '0') + '.' + ext;
      files.push({ name: file, data: new Uint8Array(await e.audio.arrayBuffer()) });
    }
    rows.push([e.id, file, e.kind, e.split || '', e.engine || '', e.lang || '', e.said || '', e.text || '', e.wer === null || e.wer === undefined ? '' : e.wer.toFixed(3)].map(csvCell).join(';'));
  }
  files.push({ name: 'exemples.csv', data: new TextEncoder().encode('\uFEFF' + rows.join('\n') + '\n') });
  const blob = zipStore(files), a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = 'sahtek-exemples-voix.zip';
  document.body.append(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 4000);
}
