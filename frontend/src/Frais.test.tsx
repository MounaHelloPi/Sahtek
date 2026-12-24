import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { stubApi } from './test-api';

const frais = {
  aisles: [
    { id: 'poulet', name: 'Poulet' },
    { id: 'soupes', name: 'Soupes' },
  ],
  meals: [
    { id: 'poulet-harissa', aisle: 'poulet', name: 'Poulet mariné harissa-citron', description: 'Marinade', price: 12.5, storage: 'FRAIS', shelfLifeDays: 2, cookMinutes: 35, available: true },
    { id: 'merguez', aisle: 'poulet', name: 'Merguez crues (6)', description: 'Sachet', price: 9, storage: 'SURGELE', shelfLifeDays: 90, cookMinutes: 12, available: true },
    { id: 'hlalem', aisle: 'soupes', name: 'Hlalem', description: 'Pâtes', price: 6, storage: 'FRAIS', shelfLifeDays: 3, cookMinutes: 15, available: false },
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
  stubApi({ catalog: [], readyMeals: frais, order });
  const user = userEvent.setup();
  render(<App start="vitrine" />);
  await user.click(await screen.findByRole('button', { name: 'Repas préparés' }));
  return user;
}

describe('rayon frigo et chariot', () => {
  it('écrit la conservation, marque « Bientôt de retour » et ne montre aucun stock', async () => {
    await ouvrir();
    expect(await screen.findByText('Frais · 2 jours')).toBeInTheDocument();
    expect(screen.getByText('Surgelé · 3 mois')).toBeInTheDocument();
    expect(screen.getByText('Bientôt de retour')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Ajouter au chariot : Hlalem/ })).not.toBeInTheDocument();
    expect(document.body.textContent).not.toMatch(/plus que|en stock|reste \d/i);
  });

  it('un rayon par écran : le bouton nomme le rayon suivant', async () => {
    const user = await ouvrir();
    const next = await screen.findByRole('button', { name: /Rayon suivant : Soupes/ });
    await user.click(next);
    const rayons = within(screen.getByRole('navigation', { name: 'Rayons du frigo' }));
    expect(rayons.getByRole('button', { name: 'Soupes' })).toHaveAttribute('aria-current', 'true');
    expect(rayons.getByRole('button', { name: 'Poulet' })).not.toHaveAttribute('aria-current');
    expect(document.querySelector('.frigo__nav--prev')).toHaveTextContent('Poulet'); // rayon précédent
    expect(screen.queryByRole('button', { name: /Rayon suivant/ })).not.toBeInTheDocument();
  });

  it('le chariot totalise les plats sans emballage, puis la caisse y ajoute la livraison une fois', async () => {
    const order = vi.fn((body: Record<string, unknown>) =>
      json({ orderId: 'abcd1234-0000-0000-0000-000000000000', total: 29.5, mode: body.mode, address: body.address, estimatedMinutes: 30, deliveryFee: 4, boxes: [], cart: { lines: [{ quantity: 2 }] } }, 201),
    );
    const user = await ouvrir(order);
    await user.click(await screen.findByRole('button', { name: /Ajouter au chariot : Poulet mariné/ }));
    await user.click(screen.getByRole('button', { name: /Ajouter au chariot : Merguez/ }));
    const chariot = screen.getByRole('complementary', { name: /Chariot/ });
    expect(within(chariot).getByText('2 articles')).toBeInTheDocument();
    expect(within(chariot).getByText('21,50 DT')).toBeInTheDocument();

    await user.click(within(chariot).getByRole('button', { name: 'Aller à la caisse' }));
    const receipt = await screen.findByLabelText('Reçu');
    expect(within(receipt).getByText('Chariot · prêts à cuire')).toBeInTheDocument();
    expect(within(receipt).getByText('aucun frais')).toBeInTheDocument();
    expect(within(receipt).getByText('Frais de livraison')).toBeInTheDocument(); // portée par le chariot : aucune boîte
    expect(within(receipt).getAllByText('25,50 DT').length).toBeGreaterThan(0);

    await user.type(screen.getByRole('textbox', { name: 'Où livrer ?' }), 'Bureau 3');
    await user.type(screen.getByLabelText(/Ton téléphone/), '20123456');
    await user.click(screen.getByRole('button', { name: 'Payer 25,50 DT (démo)' }));
    expect(await screen.findByRole('heading', { name: 'Merci, c’est parti en cuisine' })).toBeInTheDocument();
    expect(order).toHaveBeenCalledWith({
      mode: 'DELIVERY',
      address: 'Bureau 3',
      boxes: [],
      cart: [{ mealId: 'poulet-harissa', quantity: 1 }, { mealId: 'merguez', quantity: 1 }],
      phone: '20123456',
    });
    await user.click(screen.getByRole('button', { name: 'Nouvelle commande' }));
    expect(screen.getByRole('button', { name: 'Repas préparés' })).toBeInTheDocument();
  });

  it('la position n’est demandée qu’au clic, et un refus laisse écrire l’adresse', async () => {
    const getCurrentPosition = vi.fn((_ok: unknown, ko: (e: { code: number }) => void) => ko({ code: 1 }));
    vi.stubGlobal('navigator', { ...navigator, geolocation: { getCurrentPosition } });
    const user = await ouvrir();
    await user.click(await screen.findByRole('button', { name: /Ajouter au chariot : Poulet mariné/ }));
    await user.click(screen.getByRole('button', { name: 'Aller à la caisse' }));
    await screen.findByLabelText('Reçu');
    expect(getCurrentPosition).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: 'Utiliser ma position' }));
    expect(getCurrentPosition).toHaveBeenCalledTimes(1);
    expect(await screen.findByText(/Position refusée/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Ouvrir une carte/ })).toHaveAttribute('target', '_blank');
  });
});
