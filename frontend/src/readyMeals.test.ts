import { describe, expect, it } from 'vitest';
import { normalizePhone } from './checkout';
import { addMeal, cartCount, decrementMeal, emptyCart, priceCart, removeMeal, shelfLabel, type ReadyMeal } from './readyMeals';

const meal = (id: string, price: number): ReadyMeal => ({
  id, aisle: 'a', name: id, description: '', price, storage: 'FRAIS', shelfLifeDays: 2, cookMinutes: 10, available: true,
});
const meals = new Map([meal('poulet', 12.5), meal('chakchouka', 5.5)].map((m) => [m.id, m]));

describe('chariot', () => {
  it('ajoute, retire un, retire la ligne, et compte les articles', () => {
    let cart = addMeal(addMeal(emptyCart(), 'poulet'), 'poulet');
    cart = addMeal(cart, 'chakchouka');
    expect(cartCount(cart)).toBe(3);
    cart = decrementMeal(cart, 'chakchouka');
    expect(cart.lines).toEqual([{ mealId: 'poulet', quantity: 2 }]);
    expect(cartCount(removeMeal(cart, 'poulet'))).toBe(0);
  });

  it('chiffre sans emballage, avec la livraison seulement si le chariot la porte', () => {
    const cart = addMeal(addMeal(addMeal(emptyCart(), 'poulet'), 'chakchouka'), 'chakchouka');
    expect(priceCart(cart, meals)).toMatchObject({ items: 23.5, delivery: 0, subtotal: 23.5 });
    expect(priceCart(cart, meals, 4)).toMatchObject({ items: 23.5, delivery: 4, subtotal: 27.5 });
    expect(priceCart(emptyCart(), meals, 4).subtotal).toBe(0);
  });

  it('écrit toujours la conservation : frais en jours, surgelé en mois', () => {
    expect(shelfLabel('FRAIS', 1)).toBe('Frais · 1 jour');
    expect(shelfLabel('FRAIS', 3)).toBe('Frais · 3 jours');
    expect(shelfLabel('SURGELE', 90)).toBe('Surgelé · 3 mois');
  });
});

describe('téléphone', () => {
  it('accepte 8 chiffres avec ou sans indicatif, refuse le reste', () => {
    expect(normalizePhone('20 123 456')).toBe('20123456');
    expect(normalizePhone('+216 20.123.456')).toBe('20123456');
    expect(normalizePhone('00216 20123456')).toBe('20123456');
    expect(normalizePhone('123')).toBeNull();
    expect(normalizePhone('')).toBeNull();
    expect(normalizePhone('2012345a')).toBeNull();
  });
});
