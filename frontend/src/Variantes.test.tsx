import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { stubApi } from './test-api';
import { describeKey, keyLabel, lineKey, mainVariant, needsChoice, splitKey, type Variant } from './variants';

const v400: Variant = { id: 'v400', label: 'Sachet 400 g', format: '400 g', price: 12, pricePerKg: 30, onDemand: false };
const v800: Variant = { id: 'v800', label: 'Sachet 800 g', format: '800 g', price: 22, pricePerKg: 27.5, onDemand: true };

const frais = {
  aisles: [{ id: 'poulet', name: 'Poulet' }],
  meals: [
    { id: 'brochettes', aisle: 'poulet', name: 'Brochettes marinées', description: '', price: 12, storage: 'FRAIS', shelfLifeDays: 3, cookMinutes: 12, available: true, variants: [v400, v800] },
    { id: 'merguez', aisle: 'poulet', name: 'Merguez crues (6)', description: '', price: 9, storage: 'SURGELE', shelfLifeDays: 90, cookMinutes: 12, available: true, variants: [] },
  ],
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

describe('clés de lignes', () => {
  it('compose et sépare la clé, sans variante la clé est l’identifiant', () => {
    expect(lineKey('escalope')).toBe('escalope');
    expect(lineKey('escalope', 'v1')).toBe('escalope#v1');
    expect(splitKey('escalope#v1')).toEqual({ id: 'escalope', variantId: 'v1' });
    expect(splitKey('escalope')).toEqual({ id: 'escalope' });
  });

  it('la variante principale est la première en vente, sinon la première', () => {
    expect(mainVariant([v800, v400])?.id).toBe('v400');
    expect(mainVariant([v800])?.id).toBe('v800');
    expect(mainVariant([])).toBeUndefined();
  });

  it('demande un choix s’il y a plusieurs variantes ou une seule sur commande', () => {
    expect(needsChoice(undefined)).toBe(false);
    expect(needsChoice([v400])).toBe(false);
    expect(needsChoice([v400, v800])).toBe(true);
    expect(needsChoice([v800])).toBe(true);
  });

  it('donne nom, prix et libellé d’une clé', () => {
    const byId = new Map([['b', { name: 'Brochettes', price: 12, variants: [v400, v800] }]]);
    expect(describeKey(byId, 'b#v800').price).toBe(22);
    expect(describeKey(byId, 'b').price).toBe(12);
    expect(keyLabel(byId, 'b#v800')).toBe('Brochettes (Sachet 800 g)');
    expect(keyLabel(byId, 'b')).toBe('Brochettes');
  });
});

beforeEach(() => {
  vi.stubGlobal('matchMedia', (query: string) => ({ matches: query.includes('reduce'), addEventListener() {}, removeEventListener() {} }));
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('choix de variante', () => {
  it('un format sur commande annonce « prêt demain » avant de valider, et part avec la commande', async () => {
    const order = vi.fn((body: Record<string, unknown>) =>
      json({ orderId: 'abcd1234-0000-0000-0000-000000000000', total: 26, mode: body.mode, address: body.address, estimatedMinutes: 30, deliveryFee: 4, boxes: [], readyTomorrow: true,
        cart: { lines: [{ name: 'Brochettes marinées', variant: 'Sachet 800 g', quantity: 1, total: 22 }], items: 22, delivery: 4, subtotal: 26 } }, 201),
    );
    stubApi({ catalog: [], readyMeals: frais, order });
    const user = userEvent.setup();
    render(<App start="vitrine" />);
    await user.click(await screen.findByRole('button', { name: 'Prêt à cuisiner' }));

    // Plat à variantes : la feuille de choix s'ouvre au lieu d'ajouter tout de suite.
    await user.click(await screen.findByRole('button', { name: /Ajouter au chariot : Brochettes/ }));
    const feuille = await screen.findByRole('dialog', { name: 'Brochettes marinées' });
    expect(within(feuille).getByRole('button', { name: 'Ajouter au chariot · 12,00 DT' })).toBeInTheDocument();
    expect(within(feuille).queryByText(/Sur commande\./)).not.toBeInTheDocument();
    await user.click(within(feuille).getByRole('radio', { name: /Sachet 800 g/ }));
    expect(within(feuille).getByText(/prêt demain/, { selector: 'b' })).toBeInTheDocument();
    await user.click(within(feuille).getByRole('button', { name: 'Commander pour demain · 22,00 DT' }));

    const chariot = screen.getByRole('complementary', { name: /chariot/i });
    expect(within(chariot).getByText('Brochettes marinées · Sachet 800 g')).toBeInTheDocument();
    expect(within(chariot).getByText('Sur commande · prêt demain')).toBeInTheDocument();

    await user.click(within(chariot).getByRole('button', { name: 'Commander ce chariot' }));
    await user.type(await screen.findByRole('textbox', { name: 'Où livrer ?' }), 'Bureau 3');
    await user.type(screen.getByLabelText(/Ton téléphone/), '20123456');
    await user.click(screen.getByRole('button', { name: 'Payer 26,00 DT (démo)' }));
    expect(await screen.findByText(/Bureau 3 · prête demain/)).toBeInTheDocument();
    expect(order).toHaveBeenCalledWith(expect.objectContaining({ cart: [{ mealId: 'brochettes', quantity: 1, variantId: 'v800' }] }));
  });

  it('un plat sans variante s’ajoute directement, sans feuille', async () => {
    stubApi({ catalog: [], readyMeals: frais });
    const user = userEvent.setup();
    render(<App start="vitrine" />);
    await user.click(await screen.findByRole('button', { name: 'Prêt à cuisiner' }));
    await user.click(await screen.findByRole('button', { name: /Ajouter au chariot : Merguez/ }));
    expect(screen.queryByRole('dialog', { name: 'Merguez crues (6)' })).not.toBeInTheDocument();
    expect(within(screen.getByRole('complementary', { name: /chariot/i })).getByText('1 article sur 12 dans ce chariot')).toBeInTheDocument();
  });
});
