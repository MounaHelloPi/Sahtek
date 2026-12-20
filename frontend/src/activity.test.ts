import { describe, expect, it } from 'vitest';
import type { Portion } from './catalog';
import { restockBanner, restockedPortions } from './activity';

const portion = (id: string, name: string, available: boolean): Portion => ({
  id,
  name,
  category: 'STARCH',
  price: 2,
  available,
});

describe('restockedPortions', () => {
  it('ne retient que les portions qui reviennent en vitrine', () => {
    const before = [portion('a', 'Boulgour', false), portion('b', 'Riz', true), portion('c', 'Quinoa', true)];
    const after = [portion('a', 'Boulgour', true), portion('b', 'Riz', false), portion('c', 'Quinoa', true)];
    expect(restockedPortions(before, after).map((p) => p.id)).toEqual(['a']);
  });

  it('ignore une portion épuisée et une portion inconnue de l’état précédent', () => {
    const before = [portion('a', 'Boulgour', true)];
    const after = [portion('a', 'Boulgour', false), portion('z', 'Nouveau', true)];
    expect(restockedPortions(before, after)).toEqual([]);
  });
});

describe('restockBanner', () => {
  it('annonce un lot prêt sans aucun chiffre ni mot de rupture', () => {
    expect(restockBanner([portion('a', 'Boulgour', true)])).toBe('Lot prêt : Boulgour est de retour en vitrine.');
    const text = restockBanner([portion('a', 'Boulgour', true), portion('b', 'Riz', true)]);
    expect(text).toBe('Lot prêt : Boulgour et Riz sont de retour en vitrine.');
    expect(text).not.toMatch(/\d|épuis|bas|plus que/i);
  });

  it('ne dit rien s’il n’y a pas de retour', () => {
    expect(restockBanner([])).toBeNull();
  });
});
