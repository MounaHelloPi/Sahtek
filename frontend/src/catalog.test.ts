import { describe, expect, it } from 'vitest';
import {
  ALL,
  BEST_SELLERS,
  bestSellers,
  formatPrice,
  glycemicLabel,
  glycemicLevel,
  proteinLabel,
  quantityLabel,
  tabs,
  visiblePortions,
  type Portion,
} from './catalog';

const portions: Portion[] = [
  { id: 'mechouia', name: 'Salade méchouia', category: 'SALAD', price: 3, available: true },
  { id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true },
  { id: 'boulgour', name: 'Boulgour', category: 'STARCH', price: 2, available: false },
];

describe('tabs', () => {
  it('commence par Tout puis suit l’ordre des catégories envoyé par le serveur (la Carte)', () => {
    expect(tabs(portions).map((t) => `${t.label} ${t.count}`)).toEqual([
      'Tout 3',
      'Salades 1',
      'Protéines 1',
      'Féculents 1',
    ]);
  });
});

describe('Les plus vendus (FR-30)', () => {
  const ranked: Portion[] = [
    { ...portions[0], bestSellerRank: 2 },
    { ...portions[1], bestSellerRank: 1 },
    { ...portions[2], bestSellerRank: null },
  ];

  it('n’ajoute pas d’onglet sans classement', () => {
    expect(tabs(portions).some((t) => t.key === BEST_SELLERS)).toBe(false);
  });

  it('place « Les plus vendus » en tête, avec le nombre de portions classées', () => {
    const first = tabs(ranked)[0];
    expect(first).toEqual({ key: BEST_SELLERS, label: 'Les plus vendus', count: 2 });
  });

  it('trie par rang et exclut les portions sans rang', () => {
    expect(bestSellers(ranked).map((p) => p.id)).toEqual(['escalope', 'mechouia']);
    expect(visiblePortions(ranked, BEST_SELLERS, '').map((p) => p.id)).toEqual(['escalope', 'mechouia']);
  });
});

describe('visiblePortions', () => {
  it('« Tout » suit l’ordre des catégories du serveur, éléments groupés par catégorie', () => {
    const mixed = [portions[0], portions[1], { ...portions[0], id: 'autre' }];
    expect(visiblePortions(mixed, ALL, '').map((p) => p.id)).toEqual(['mechouia', 'autre', 'escalope']);
  });

  it('filtre par onglet', () => {
    expect(visiblePortions(portions, 'STARCH', '').map((p) => p.id)).toEqual(['boulgour']);
  });

  it('cherche sans accents, dans toutes les catégories, quel que soit l’onglet', () => {
    expect(visiblePortions(portions, 'STARCH', 'MECHOUIA').map((p) => p.id)).toEqual(['mechouia']);
    expect(visiblePortions(portions, ALL, 'feculents').map((p) => p.id)).toEqual(['boulgour']);
  });

  it('exige chaque mot de la recherche', () => {
    expect(visiblePortions(portions, ALL, 'salade escalope')).toEqual([]);
  });
});

describe('formatPrice', () => {
  it('affiche deux décimales, trois s’il reste des millimes', () => {
    expect(formatPrice(6.5)).toBe('6,50 DT');
    expect(formatPrice(2)).toBe('2,00 DT');
    expect(formatPrice(0.825)).toBe('0,825 DT');
  });
});

describe('quantités, protéines et IG (FR-25 à FR-27)', () => {
  const base = { id: 'x', name: 'X', price: 1, available: true };

  it('affiche le grammage ou le nombre de pièces', () => {
    expect(quantityLabel({ ...base, category: 'PROTEIN', unit: 'GRAM', quantity: 120 })).toBe('120 g');
    expect(quantityLabel({ ...base, category: 'SAUCE', unit: 'PIECE', quantity: 3 })).toBe('3 pièces');
    expect(quantityLabel({ ...base, category: 'SAUCE', unit: 'PIECE', quantity: 1 })).toBe('1 pièce');
    expect(quantityLabel({ ...base, category: 'SAUCE' })).toBeNull();
  });

  it('n’affiche les protéines que pour la catégorie Protéines', () => {
    expect(proteinLabel({ ...base, category: 'PROTEIN', proteinGrams: 37 })).toBe('≈ 37 g de protéines');
    expect(proteinLabel({ ...base, category: 'SALAD', proteinGrams: 5 })).toBeNull();
    expect(proteinLabel({ ...base, category: 'PROTEIN', proteinGrams: null })).toBeNull();
  });

  it('classe l’IG en bas, moyen, élevé, seulement pour féculents et pains', () => {
    expect(glycemicLevel(55)).toBe('bas');
    expect(glycemicLevel(56)).toBe('moyen');
    expect(glycemicLevel(69)).toBe('moyen');
    expect(glycemicLevel(70)).toBe('élevé');
    expect(glycemicLabel({ ...base, category: 'STARCH', glycemicIndex: 53 })).toBe('IG ≈ 53 · bas');
    expect(glycemicLabel({ ...base, category: 'BREAD', glycemicIndex: 60 })).toBe('IG ≈ 60 · moyen');
    expect(glycemicLabel({ ...base, category: 'SALAD', glycemicIndex: 30 })).toBeNull();
    expect(glycemicLabel({ ...base, category: 'STARCH', glycemicIndex: null })).toBeNull();
  });
});
