import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { BELT_MS } from './hooks/useCheckoutFlow';
import { stubApi, type ApiOptions } from './test-api';

const catalog = [
  { id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true },
  { id: 'boulgour', name: 'Boulgour', category: 'STARCH', price: 2.0, available: true },
];

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

const confirmation = (body: Record<string, unknown>) =>
  json(
    {
      orderId: 'abcd1234-0000-0000-0000-000000000000',
      total: 17.6,
      mode: body.mode,
      address: body.address,
      estimatedMinutes: body.mode === 'DELIVERY' ? 30 : 12,
      deliveryFee: body.mode === 'DELIVERY' ? 4 : 0,
      boxes: (body.boxes as { name: string }[]).map((b, i) => ({ name: b.name, subtotal: 8.8 + i })),
    },
    201,
  );

beforeEach(() => {
  // Animations réduites : le tapis ne roule pas, la caisse s'affiche tout de suite.
  vi.stubGlobal('matchMedia', (query: string) => ({ matches: query.includes('reduce'), addEventListener() {}, removeEventListener() {} }));
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

async function toCaisse(order?: ApiOptions['order'], ordersOpen = true) {
  const fetchMock = stubApi({ catalog, order, ordersOpen });
  const user = userEvent.setup();
  render(<App start="vitrine" />);
  await user.click(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ }));
  await user.click(screen.getByRole('button', { name: /Escalope grillée/ }));
  (await screen.findAllByText('13,60 DT'))[0];
  await user.click(screen.getByRole('button', { name: 'Commander ce chariot' }));
  return { user, fetchMock };
}

describe('caisse', () => {
  it('Sami propose une fois le rayon frais, sans bloquer, et on peut dire non', async () => {
    const { user } = await toCaisse();
    expect(await screen.findByText(/aussi le rayon frais/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Payer/ })).toBeInTheDocument(); // jamais bloquant
    await user.click(screen.getByRole('button', { name: 'Non merci' }));
    expect(screen.queryByText(/aussi le rayon frais/)).not.toBeInTheDocument();
  });

  it('montre le reçu avec emballage, livraison et total, et la livraison par défaut', async () => {
    await toCaisse();

    const receipt = await screen.findByLabelText('Reçu');
    expect(within(receipt).getByText('Escalope grillée')).toBeInTheDocument();
    expect(within(receipt).getByText('Emballage de la boîte')).toBeInTheDocument();
    expect(within(receipt).getByText('0,60 DT')).toBeInTheDocument();
    const recap = screen.getByRole('group', { name: 'Récapitulatif' }); // dans la colonne de droite, sous le contact
    expect(within(recap).getByText('Frais de livraison')).toBeInTheDocument();
    expect(within(recap).getByText('4,00 DT')).toBeInTheDocument();
    expect(within(recap).getByText('17,60 DT')).toBeInTheDocument();
    expect(screen.getByRole('radio', { name: /Livraison/ })).toBeChecked();
  });

  it('bloque le paiement tant que l’adresse de livraison est vide', async () => {
    const { user } = await toCaisse();

    const pay = await screen.findByRole('button', { name: 'Payer 17,60 DT (démo)' });
    expect(pay).toBeDisabled();
    expect(screen.getByText('Indique où livrer (adresse ou position) pour payer.')).toBeInTheDocument();
    expect(screen.getByText(/Indique un numéro à 8 chiffres pour payer/)).toBeInTheDocument();

    await user.type(screen.getByRole('textbox', { name: 'Où livrer ?' }), 'Bureau 3');
    expect(pay).toBeDisabled(); // le téléphone manque encore
    await user.type(screen.getByLabelText(/Ton téléphone/), '20 123 456');
    expect(pay).toBeEnabled();
  });

  it('à emporter : gratuit, plus rapide, sans adresse, le total et le délai suivent', async () => {
    const { user } = await toCaisse();

    await user.click(await screen.findByRole('radio', { name: /À emporter/ }));

    expect(screen.getByRole('button', { name: 'Payer 13,60 DT (démo)' })).toBeEnabled();
    expect(screen.queryByRole('textbox', { name: 'Où livrer ?' })).not.toBeInTheDocument();
    expect(screen.queryByText('Frais de livraison')).not.toBeInTheDocument();
    expect(screen.getByText('Retrait estimé 12 min (exemple)')).toBeInTheDocument();
  });

  it('paie : envoie les boîtes au serveur et affiche la confirmation, puis repart de zéro', async () => {
    const order = vi.fn((body: Record<string, unknown>) => confirmation(body));
    const { user, fetchMock } = await toCaisse(order);

    await user.type(await screen.findByRole('textbox', { name: 'Où livrer ?' }), '  Bureau 3 ');
    await user.type(screen.getByLabelText(/Ton téléphone/), '+216 20 123 456');
    await user.click(screen.getByRole('button', { name: 'Payer 17,60 DT (démo)' }));

    expect(await screen.findByRole('heading', { name: 'Merci, ta commande est bien reçue' })).toBeInTheDocument();
    expect(order).toHaveBeenCalledWith({
      mode: 'DELIVERY',
      address: 'Bureau 3',
      boxes: [{ name: '', items: [{ portionId: 'escalope', quantity: 2 }] }],
      phone: '20123456',
    });
    expect(screen.getByText(/Commande n° ABCD1234 · 2 portions · 17,60 DT/)).toBeInTheDocument();
    expect(screen.getByText(/Livraison à : Bureau 3 · environ 30 min/)).toBeInTheDocument();
    expect(screen.queryByText('Qui paie quoi')).not.toBeInTheDocument(); // une seule boîte
    expect(fetchMock).toHaveBeenCalledWith('/api/orders', expect.objectContaining({ method: 'POST' }));

    await user.click(screen.getByRole('button', { name: 'Nouvelle commande' }));
    expect(screen.getByRole('group', { name: 'Boîte 1, active' })).toHaveTextContent('Clique sur une portion');
    expect(screen.getByRole('button', { name: 'Commander ce chariot' })).toBeDisabled();
  });

  it('affiche « qui paie quoi » avec plusieurs boîtes', async () => {
    const order = vi.fn((body: Record<string, unknown>) => confirmation(body));
    const { user } = await toCaisse(order);
    await user.click(await screen.findByRole('button', { name: '← Modifier mes boîtes' }));
    await user.click(screen.getByRole('button', { name: 'Prendre une boîte vide sur la pile' }));
    await user.type(screen.getByRole('textbox', { name: 'Nom de la boîte 2' }), 'Karim');
    await user.click(screen.getByRole('button', { name: /Boulgour, 2,00 DT, ajouter/ }));
    await user.click(screen.getByRole('button', { name: 'Commander ce chariot' }));

    const receipt = await screen.findByLabelText('Reçu');
    // chaque boîte porte sa part : 4,00 DT en millimes, 2,00 DT chacune
    expect(within(receipt).getAllByText('Livraison · ta part (1/2)')).toHaveLength(2);
    expect(within(screen.getByRole('group', { name: 'Récapitulatif' })).getByText('dont livraison 4,00 DT, comptée une fois et partagée entre 2 boîtes')).toBeInTheDocument();

    await user.click(screen.getByRole('radio', { name: /À emporter/ }));
    await user.click(screen.getByRole('button', { name: /^Payer/ }));
    expect(await screen.findByText('Qui paie quoi')).toBeInTheDocument();
    expect(screen.getByText('Karim (boîte 2)')).toBeInTheDocument();
  });

  it('dit qu’une portion vient de s’épuiser, sans jamais donner de quantité', async () => {
    const { user } = await toCaisse(() => json({ portionId: 'escalope', message: 'Bientôt de retour' }, 409));

    await user.click(await screen.findByRole('radio', { name: /À emporter/ }));
    await user.click(screen.getByRole('button', { name: /^Payer/ }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Je n’ai pas assez de « Escalope grillée » pour cette quantité');
    expect(alert).not.toHaveTextContent(/\d+ (portion|restant)/);
    expect(screen.getByRole('button', { name: /^Payer/ })).toBeEnabled(); // il peut corriger et réessayer
  });

  it('retire une ligne puis la dernière boîte : retour à un plateau vide', async () => {
    const { user } = await toCaisse();

    await user.click(await screen.findByRole('button', { name: 'Retirer Escalope grillée du plateau' }));

    expect(screen.getByText('Ton plateau et ton chariot sont vides. Retourne à la vitrine pour choisir.')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: '← Retour à la vitrine' }));
    expect(screen.getByRole('button', { name: 'Commander ce chariot' })).toBeDisabled();
  });

  it('supprime les boîtes vides en passant en caisse', async () => {
    const stub = stubApi({ catalog });
    const user = userEvent.setup();
    render(<App start="vitrine" />);
    await user.click(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ }));
    await user.click(screen.getByRole('button', { name: 'Prendre une boîte vide sur la pile' }));
    expect(screen.getByRole('group', { name: /^Boîte 2/ })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Commander ce chariot' }));
    await screen.findByLabelText('Reçu');
    expect(stub).toBeDefined();
    expect(screen.queryByText('Livraison · ta part')).not.toBeInTheDocument(); // une seule boîte facturée

    await user.click(screen.getByRole('button', { name: '← Modifier mes boîtes' }));
    await waitFor(() => expect(screen.queryByRole('group', { name: /^Boîte 2/ })).not.toBeInTheDocument());
  });
});

describe('départ du tapis', () => {
  it('le tapis roule avant d’afficher la caisse, puis elle apparaît', async () => {
    vi.stubGlobal('matchMedia', () => ({ matches: false, addEventListener() {}, removeEventListener() {} }));
    vi.useFakeTimers({ shouldAdvanceTime: true });
    stubApi({ catalog });
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    render(<App start="vitrine" />);
    await user.click(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ }));

    await user.click(screen.getByRole('button', { name: 'Commander ce chariot' }));
    expect(screen.getByRole('button', { name: 'Commander ce chariot' })).toBeDisabled(); // déjà parti
    expect(screen.queryByLabelText('Reçu')).not.toBeInTheDocument();

    await vi.advanceTimersByTimeAsync(BELT_MS);
    expect(await screen.findByLabelText('Reçu')).toBeInTheDocument();
  });

  it('laisse payer quand les commandes sont ouvertes, sans pastille d’heure limite (FR-5)', async () => {
    const { user } = await toCaisse();
    await user.click(await screen.findByRole('radio', { name: /À emporter/ }));
    expect(screen.queryByText(/Commande avant|Commandes closes/)).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Payer/ })).toBeEnabled();
  });

  it('bloque le paiement après l’heure limite et le dit', async () => {
    await toCaisse(undefined, false);
    expect(screen.queryByText('Commandes closes depuis 13:30')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Payer/ })).toBeDisabled();
    expect(screen.getByRole('alert')).toHaveTextContent('Les commandes sont closes pour aujourd’hui (heure limite : 13:30)');
  });
});
