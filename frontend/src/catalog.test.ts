import { describe, expect, it } from 'vitest';
import { ALL, formatPrice, tabs, visiblePortions, type Portion } from './catalog';

const portions: Portion[] = [
  { id: 'mechouia', name: 'Salade méchouia', category: 'SALAD', price: 3, available: true },
  { id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true },
  { id: 'boulgour', name: 'Boulgour', category: 'STARCH', price: 2, available: false },
];

describe('tabs', () => {
  it('commence par Tout puis suit l’ordre des catégories de la maquette', () => {
    expect(tabs(portions).map((t) => `${t.label} ${t.count}`)).toEqual([
      'Tout 3',
      'Protéines 1',
      'Salades 1',
      'Féculents 1',
    ]);
  });
});

describe('visiblePortions', () => {
  it('trie « Tout » par catégorie', () => {
    expect(visiblePortions(portions, ALL, '').map((p) => p.id)).toEqual(['escalope', 'mechouia', 'boulgour']);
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
