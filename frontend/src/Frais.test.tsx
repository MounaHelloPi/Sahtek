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
  await user.click(await screen.findByRole('button', { name: 'Prêt à cuisiner' }));
  return user;
}

vi.mock('./components/MapPickerMap', () => ({
  default: ({ onPick }: { onPick: (p: { latitude: number; longitude: number }) => void }) => (
    <button type="button" onClick={() => onPick({ latitude: 36.8, longitude: 10.1 })}>Point de test</button>
  ),
}));

describe('rayon frigo et chariot', () => {
  it('le menu de l’en-tête mène aux deux vitrines, depuis l’une, depuis l’autre et depuis l’entrée', async () => {
    const user = await ouvrir();
    const menu = within(screen.getByRole('group', { name: 'Zone du resto' }));
    expect(menu.getAllByRole('button').map((b) => b.textContent)).toEqual(['Entrée', 'Portions cuites', 'Prêt à cuisiner', 'Goûters healthy', 'Caisse']);
    expect(menu.getByRole('button', { name: 'Prêt à cuisiner' })).toHaveAttribute('aria-current', 'true');
    expect(menu.getByRole('button', { name: 'Portions cuites' })).not.toHaveAttribute('aria-current');
    await user.click(menu.getByRole('button', { name: 'Portions cuites' }));
    expect(menu.getByRole('button', { name: 'Portions cuites' })).toHaveAttribute('aria-current', 'true');
    await user.click(menu.getByRole('button', { name: 'Entrée' }));
    await user.click(menu.getByRole('button', { name: 'Prêt à cuisiner' }));
    expect(await screen.findByRole('heading', { name: /Prêt à cuisiner/ })).toBeInTheDocument();
    expect(menu.getByRole('button', { name: 'Prêt à cuisiner' })).toHaveAttribute('aria-current', 'true');
  });

  it('écrit la conservation sur la fiche, marque « Bientôt de retour » et ne montre aucun stock', async () => {
    const user = await ouvrir();
    await user.click(await screen.findByRole('button', { name: 'Poulet mariné harissa-citron' }));
    const fiche = await screen.findByRole('dialog', { name: 'Détail du plat' });
    expect(within(fiche).getByText('Frais · 2 jours')).toBeInTheDocument();
    expect(within(fiche).getByText('Cuisson 35 min')).toBeInTheDocument();
    await user.click(within(fiche).getByRole('button', { name: 'Fermer' }));
    await user.click(screen.getByRole('button', { name: 'Merguez crues (6)' }));
    expect(within(await screen.findByRole('dialog', { name: 'Détail du plat' })).getByText('Surgelé · 3 mois')).toBeInTheDocument();
    expect(screen.getByText('Bientôt de retour')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Ajouter au chariot : Hlalem/ })).not.toBeInTheDocument();
    expect(document.body.textContent).not.toMatch(/plus que|en stock|reste \d/i);
  });

  it('deux petits rayons partagent un frigo : les deux noms sont sur l’enseigne, avec la température', async () => {
    await ouvrir();
    const frigo = await screen.findByRole('region', { name: 'Frigo : Poulet · Soupes' });
    expect(within(frigo).getByRole('heading', { name: 'Poulet' })).toBeInTheDocument();
    expect(within(frigo).getByRole('heading', { name: 'Soupes' })).toBeInTheDocument();
    expect(within(frigo).getByLabelText('3 degrés')).toBeInTheDocument();
  });

  it('un rayon trop garni a son propre frigo, et la flèche nomme le frigo suivant', async () => {
    const dense = {
      aisles: [
        { id: 'poulet', name: 'Poulet' },
        { id: 'soupes', name: 'Soupes' },
      ],
      meals: [
        ...Array.from({ length: 4 }, (_, i) => ({ id: `p${i}`, aisle: 'poulet', name: `Poulet ${i}`, description: '', price: 9, storage: 'FRAIS', shelfLifeDays: 2, cookMinutes: 30, available: true })),
        ...Array.from({ length: 4 }, (_, i) => ({ id: `s${i}`, aisle: 'soupes', name: `Soupe ${i}`, description: '', price: 5, storage: 'FRAIS', shelfLifeDays: 2, cookMinutes: 20, available: true })),
      ],
    };
    stubApi({ catalog: [], readyMeals: dense });
    const user = userEvent.setup();
    render(<App start="vitrine" />);
    await user.click(await screen.findByRole('button', { name: 'Prêt à cuisiner' }));
    const next = await screen.findByRole('button', { name: 'Rayon suivant : Soupes' });
    await user.click(next);
    const rayons = within(screen.getByRole('navigation', { name: 'Rayons du frigo' }));
    expect(rayons.getByRole('button', { name: 'Soupes' })).toHaveAttribute('aria-current', 'true');
    expect(rayons.getByRole('button', { name: 'Poulet' })).not.toHaveAttribute('aria-current');
    expect(screen.getByText('Frigo 2 sur 2')).toBeInTheDocument();
  });

  it('le chariot totalise les plats sans emballage, puis la caisse y ajoute la livraison une fois', async () => {
    const order = vi.fn((body: Record<string, unknown>) =>
      json({ orderId: 'abcd1234-0000-0000-0000-000000000000', total: 25.5, mode: body.mode, address: body.address, estimatedMinutes: 30, deliveryFee: 4, boxes: [], cart: { lines: [{ name: 'Poulet mariné', quantity: 1, total: 12.5 }, { name: 'Merguez', quantity: 1, total: 9 }], items: 21.5, delivery: 4, subtotal: 25.5 } }, 201),
    );
    const user = await ouvrir(order);
    await user.click(await screen.findByRole('button', { name: /Ajouter au chariot : Poulet mariné/ }));
    await user.click(screen.getByRole('button', { name: /Ajouter au chariot : Merguez/ }));
    const chariot = screen.getByRole('complementary', { name: /chariot/i });
    expect(within(chariot).getByText('2 articles sur 12 dans ce chariot')).toBeInTheDocument();
    expect(within(chariot).getAllByText('21,50 DT').length).toBeGreaterThan(0);

    await user.click(within(chariot).getByRole('button', { name: 'Commander ce chariot' }));
    const receipt = await screen.findByLabelText('Reçu');
    expect(within(receipt).getByText('Chariot · prêts à cuire')).toBeInTheDocument();
    expect(within(receipt).getByText('aucun frais')).toBeInTheDocument();
    const recap = screen.getByRole('group', { name: 'Récapitulatif' });
    expect(within(recap).getByText('Frais de livraison')).toBeInTheDocument(); // portée par le chariot : aucune boîte
    expect(within(recap).getAllByText('25,50 DT').length).toBeGreaterThan(0);

    await user.type(screen.getByRole('textbox', { name: 'Où livrer ?' }), 'Bureau 3');
    await user.type(screen.getByLabelText(/Ton téléphone/), '20123456');
    await user.click(screen.getByRole('button', { name: 'Payer 25,50 DT (démo)' }));
    expect(await screen.findByRole('heading', { name: 'Merci, ta commande est bien reçue' })).toBeInTheDocument();
    // Frais seulement : plats + livraison = total.
    const detail = screen.getByRole('group', { name: 'Détail du total' });
    expect(detail).toHaveTextContent('Prêt à cuisiner21,50 DTPoulet mariné ×112,50 DTMerguez ×19,00 DTLivraison4,00 DTTotal25,50 DT');
    expect(order).toHaveBeenCalledWith({
      mode: 'DELIVERY',
      address: 'Bureau 3',
      boxes: [],
      cart: [{ mealId: 'poulet-harissa', quantity: 1 }, { mealId: 'merguez', quantity: 1 }],
      phone: '20123456',
    });
    await user.click(screen.getByRole('button', { name: 'Nouvelle commande' }));
    expect(screen.getByRole('button', { name: 'Prêt à cuisiner' })).toBeInTheDocument();
  });

  it('la position n’est demandée qu’au clic, et un refus laisse écrire l’adresse', async () => {
    const getCurrentPosition = vi.fn((_ok: unknown, ko: (e: { code: number }) => void) => ko({ code: 1 }));
    vi.stubGlobal('navigator', { ...navigator, geolocation: { getCurrentPosition } });
    const user = await ouvrir();
    await user.click(await screen.findByRole('button', { name: /Ajouter au chariot : Poulet mariné/ }));
    await user.click(screen.getByRole('button', { name: 'Commander ce chariot' }));
    await screen.findByLabelText('Reçu');
    expect(getCurrentPosition).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: 'Utiliser ma position' }));
    expect(getCurrentPosition).toHaveBeenCalledTimes(1);
    expect(await screen.findByText(/Position refusée/)).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('Position refusée par le navigateur');
    expect(screen.getByRole('button', { name: 'Choisir sur la carte' })).toBeInTheDocument();
  });

  it('la position exacte est écrite dans le champ, sans message explicatif', async () => {
    const getCurrentPosition = vi.fn((ok: (p: { coords: { latitude: number; longitude: number } }) => void) =>
      ok({ coords: { latitude: 36.80651, longitude: 10.18147 } }),
    );
    vi.stubGlobal('navigator', { ...navigator, geolocation: { getCurrentPosition } });
    const user = await ouvrir();
    await user.click(await screen.findByRole('button', { name: /Ajouter au chariot : Poulet mariné/ }));
    await user.click(screen.getByRole('button', { name: 'Commander ce chariot' }));
    await screen.findByLabelText('Reçu');
    await user.click(screen.getByRole('button', { name: 'Utiliser ma position' }));
    expect(await screen.findByRole('textbox', { name: 'Où livrer ?' })).toHaveValue('Ma position : 36.80651, 10.18147');
    expect(screen.queryByText(/arrondie/)).not.toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Retirer ma position' }));
    expect(screen.getByRole('textbox', { name: 'Où livrer ?' })).toHaveValue('');
  });

  it('« Choisir sur la carte » : on touche un point, « Confirmer cette position » remplit le champ', async () => {
    const user = await ouvrir();
    await user.click(await screen.findByRole('button', { name: /Ajouter au chariot : Poulet mariné/ }));
    await user.click(screen.getByRole('button', { name: 'Commander ce chariot' }));
    await screen.findByLabelText('Reçu');
    await user.click(screen.getByRole('button', { name: 'Choisir sur la carte' }));
    const confirmer = await screen.findByRole('button', { name: 'Confirmer cette position' });
    expect(confirmer).toBeDisabled(); // rien n'est choisi tant qu'on n'a pas touché la carte
    await user.click(await screen.findByRole('button', { name: 'Point de test' }));
    await user.click(screen.getByRole('button', { name: 'Confirmer cette position' }));
    expect(screen.getByRole('textbox', { name: 'Où livrer ?' })).toHaveValue('Ma position : 36.80000, 10.10000');
  });

  it('sous « Commander ce chariot », un bouton mène à l’autre vitrine et garde le chariot', async () => {
    const user = await ouvrir();
    await user.click(await screen.findByRole('button', { name: /Ajouter au chariot : Poulet mariné/ }));
    await user.click(screen.getByRole('button', { name: 'Voir Portions cuites' }));
    await user.click(await screen.findByRole('button', { name: 'Voir Prêt à cuisiner' }));
    expect(await screen.findByRole('button', { name: 'Voir Portions cuites' })).toBeInTheDocument();
    expect(screen.getByText('1 article sur 12 dans ce chariot')).toBeInTheDocument();
  });
});
