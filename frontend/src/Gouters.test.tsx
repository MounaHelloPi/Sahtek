import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { stubApi } from './test-api';

const gouters = {
  maxItemsInCart: 2,
  aisles: [{ id: 'buffet', name: 'Buffet' }],
  meals: [
    { id: 'g-donuts', aisle: 'buffet', name: 'Donuts (2)', description: 'Deux donuts moelleux.', price: 3.5, storage: 'FRAIS', shelfLifeDays: 2, cookMinutes: 0, available: true, allergens: ['gluten', 'œufs', 'lait'] },
    { id: 'g-barre-datte-cacao', aisle: 'buffet', name: 'Barre datte, cacao et cacahuète', description: 'En barre.', price: 2.5, storage: 'FRAIS', shelfLifeDays: 10, cookMinutes: 0, available: true, allergens: ['arachide', 'fruits à coque'] },
    { id: 'g-muffin-banane', aisle: 'buffet', name: 'Muffin banane-dattes (2)', description: 'Muffins.', price: 4, storage: 'FRAIS', shelfLifeDays: 3, cookMinutes: 0, available: false, allergens: ['gluten'] },
  ],
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

beforeEach(() => {
  vi.stubGlobal('matchMedia', (query: string) => ({ matches: query.includes('reduce'), addEventListener() {}, removeEventListener() {} }));
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

async function ouvrir(order?: (body: Record<string, unknown>) => Response) {
  stubApi({ catalog: [], gouters, readyMeals: { maxItemsInCart: 2, aisles: [], meals: [] }, order });
  const user = userEvent.setup();
  render(<App start="vitrine" />);
  await user.click(await screen.findByRole('button', { name: 'Goûters healthy' }));
  return user;
}

describe('buffet des goûters healthy', () => {
  it('montre la table, chaque produit, sans allergène affiché, sans rayon ni stock', async () => {
    await ouvrir();
    expect(await screen.findByRole('heading', { name: 'Open buffet' })).toBeInTheDocument();
    expect(screen.getByText(/Toutes nos recettes sont peu sucrées/)).toBeInTheDocument();
    expect(screen.getByText('Barre datte, cacao et cacahuète')).toBeInTheDocument();
    expect(screen.queryByText(/allerg/i)).not.toBeInTheDocument(); // aucune mention d'allergène côté client
    expect(screen.getByText('Bientôt de retour')).toBeInTheDocument(); // jamais de quantité
    expect(screen.queryByRole('group', { name: /Rayon/ })).not.toBeInTheDocument();
  });

  it('toucher un plat le sert : le chariot le compte, le chevalet corrige, « Annuler » le retire', async () => {
    const user = await ouvrir();
    await user.click(await screen.findByRole('button', { name: /Se servir : Donuts/ }));
    const chariot = screen.getByRole('complementary', { name: /chariot/i });
    expect(within(chariot).getByText('1 article sur 2 dans ce chariot')).toBeInTheDocument();
    expect(screen.getByText('1 dans le chariot')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Servir un de plus : Donuts (2)' }));
    expect(within(chariot).getByText('2 articles sur 2 dans ce chariot')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Remettre un : Donuts (2)' }));
    await user.click(screen.getByRole('button', { name: 'Annuler' }));
    expect(within(chariot).getByText(/Chariot vide/)).toBeInTheDocument();
    expect(within(chariot).queryByText('Choisis un plat : il arrive ici, dans le chariot.')).toBeInTheDocument();
  });

  it('un chariot plein refuse un article de plus et le dit', async () => {
    const user = await ouvrir();
    await user.click(await screen.findByRole('button', { name: /Se servir : Donuts/ }));
    await user.click(screen.getByRole('button', { name: /Se servir : Barre datte/ }));
    await user.click(screen.getByRole('button', { name: /Se servir : Donuts/ }));
    expect(screen.getByRole('alert')).toHaveTextContent('Le chariot est plein (2 articles). Retire un article pour en servir un autre.');
    const chariot = screen.getByRole('complementary', { name: /chariot/i });
    expect(within(chariot).getByText('2 articles sur 2 dans ce chariot')).toBeInTheDocument();
  });

  it('la commande envoie l’identifiant du goûter dans le chariot unique', async () => {
    const order = vi.fn((body: Record<string, unknown>) =>
      json({ orderId: 'abcd1234-0000-0000-0000-000000000000', total: 7.5, mode: body.mode, address: body.address, estimatedMinutes: 30, deliveryFee: 4, boxes: [], cart: { lines: [{ name: 'Donuts (2)', quantity: 1, total: 3.5 }], items: 3.5, delivery: 4, subtotal: 7.5 } }, 201),
    );
    const user = await ouvrir(order);
    await user.click(await screen.findByRole('button', { name: /Se servir : Donuts/ }));
    await user.click(screen.getByRole('button', { name: 'Commander ce chariot' }));
    await screen.findByLabelText('Reçu');
    await user.type(screen.getByRole('textbox', { name: 'Où livrer ?' }), 'Bureau 3');
    await user.type(screen.getByLabelText(/Ton téléphone/), '20123456');
    await user.click(screen.getByRole('button', { name: 'Payer 7,50 DT (démo)' }));
    expect(await screen.findByRole('heading', { name: 'Merci, ta commande est bien reçue' })).toBeInTheDocument();
    expect(order).toHaveBeenCalledWith({ mode: 'DELIVERY', address: 'Bureau 3', boxes: [], cart: [{ mealId: 'g-donuts', quantity: 1 }], phone: '20123456' });
  });
});
