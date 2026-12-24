import { describe, expect, it } from 'vitest';
import { otherShopSuggestion } from './suggest';

describe('suggestion de Sami à la caisse', () => {
  it('propose le rayon frais quand il n’y a que des boîtes, et inversement', () => {
    expect(otherShopSuggestion(2, 0)).toBe('frais');
    expect(otherShopSuggestion(0, 3)).toBe('cuites');
  });
  it('ne propose rien si les deux sont déjà dans le chariot, ou s’il est vide', () => {
    expect(otherShopSuggestion(1, 1)).toBeNull();
    expect(otherShopSuggestion(0, 0)).toBeNull();
  });
});
