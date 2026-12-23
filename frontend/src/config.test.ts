import { describe, expect, it } from 'vitest';
import { phoneFrom, resolvePhone, restaurantPhone } from './config';

describe('numéro de téléphone du resto', () => {
  it('est un numéro d’exemple fictif tant que rien n’est réglé', () => {
    expect(restaurantPhone).toEqual({
      display: '+216 71 000 000',
      href: 'tel:+21671000000',
      isExample: true,
    });
  });

  it('prend le numéro réglé à la construction, sans espaces dans le lien', () => {
    expect(phoneFrom(' +216 71 123 456 ')).toEqual({
      display: '+216 71 123 456',
      href: 'tel:+21671123456',
      isExample: false,
    });
  });

  it('retombe sur l’exemple si le réglage est vide', () => {
    expect(phoneFrom('  ').isExample).toBe(true);
  });

  it('préfère le réglage du backend, puis retombe sur le repli', () => {
    expect(resolvePhone('+216 71 555 555').display).toBe('+216 71 555 555');
    expect(resolvePhone(undefined)).toEqual(restaurantPhone);
    expect(resolvePhone(' ')).toEqual(restaurantPhone);
  });
});
