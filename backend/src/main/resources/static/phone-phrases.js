// Phrases à lire pour entraîner la reconnaissance vocale : les vrais plats du catalogue, en français et en tunisien
// (lettres latines, les mots que Sami connaît déjà : nheb, zid, w, wahda, zouz…). Liste reproductible (graine fixe) ;
// 20 phrases sont mises de côté pour mesurer : elles ne servent JAMAIS à entraîner. Données SIMULÉES.
'use strict';

function mulberry32(seed) {
  let a = seed;
  return () => {
    a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const shortDish = (name) => name.split(/[(,]/)[0].trim().replace(/^./, (c) => c.toLowerCase());

/** @param cat { box: [{name}], cart: [{name}] } @returns [{ text, lang: 'fr' | 'tn', split: 'train' | 'test' }] */
function buildPhrases(cat) {
  const rnd = mulberry32(2026);
  const box = cat.box.map((p) => shortDish(p.name)), cart = cat.cart.map((p) => shortDish(p.name));
  const pick = (arr) => arr[Math.floor(rnd() * arr.length)];
  const out = [];
  const add = (text, lang) => out.push({ text, lang });
  box.forEach((p) => { add('Une boîte avec ' + p + '.', 'fr'); add('Nheb ' + p + '.', 'tn'); });
  cart.forEach((c) => { add(c.charAt(0).toUpperCase() + c.slice(1) + ', s’il vous plaît.', 'fr'); add('Zid ' + c + '.', 'tn'); });
  for (let i = 0; i < 12; i++) {
    add('Deux boîtes avec ' + pick(box) + ', ' + pick(box) + ' et ' + pick(box) + '.', 'fr');
    add('Zouz boîtes, ' + pick(box) + ' w ' + pick(box) + ' w ' + pick(box) + '.', 'tn');
  }
  for (let i = 0; i < 6; i++) {
    add('Je voudrais ' + pick(cart) + ' et ' + pick(cart) + ', à emporter.', 'fr');
    add('Nheb boîte wahda avec ' + pick(box) + ', et ' + pick(cart) + '.', 'tn');
  }
  [['Livraison, rue des Jasmins, Sidi Bou Saïd.', 'fr'], ['Mon numéro, c’est le 20 123 456.', 'fr'], ['À emporter, je passe ce soir.', 'fr'],
    ['Livraison à l’avenue Habib Bourguiba, Bizerte.', 'fr'], ['Numéro de téléphone, 98 765 432.', 'fr'],
    ['Nheb livraison, rue de Marseille, Bizerte.', 'tn'], ['Numéro, 55 123 456.', 'tn'], ['Nheb boîte wahda, à emporter.', 'tn'],
    ['Tletha boîtes w arb3a merguez.', 'tn'], ['Khamsa boîtes, livraison.', 'tn']].forEach(([t, l]) => add(t, l));
  // Partition : 20 phrases de test, tirées une fois pour toutes (graine fixe), jamais utilisées pour entraîner.
  const order = out.map((_, i) => i);
  for (let i = order.length - 1; i > 0; i--) { const j = Math.floor(rnd() * (i + 1)); [order[i], order[j]] = [order[j], order[i]]; }
  const test = new Set(order.slice(0, 20));
  return out.map((p, i) => ({ ...p, split: test.has(i) ? 'test' : 'train' }));
}
