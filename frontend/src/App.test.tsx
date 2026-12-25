import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { UNDO_MS } from './hooks/useTray';
import { stubApi } from './test-api';

const catalog = [
  { id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true },
  { id: 'boulgour', name: 'Boulgour', category: 'STARCH', price: 2.0, available: false },
  { id: 'mechouia', name: 'Salade méchouia', category: 'SALAD', price: 3.0, available: true },
];

function serve(body: unknown, status = 200) {
  stubApi({ catalog: body, catalogStatus: status });
}

async function ready() {
  serve(catalog);
  const user = userEvent.setup();
  render(<App start="vitrine" />);
  await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ });
  return user;
}

const card = (name: RegExp) => screen.getByRole('button', { name });
const box = (label: string) => screen.getByRole('group', { name: new RegExp(`^${label}`) });

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('vitrine', () => {
  it('affiche les portions sans jamais montrer de quantité de stock', async () => {
    await ready();
    expect(card(/Boulgour, 2,00 DT, bientôt de retour/)).toHaveAttribute('aria-disabled', 'true');
    expect(screen.queryByText(/plus que|en stock|restant/i)).not.toBeInTheDocument();
  });

  it('filtre par catégorie et par recherche', async () => {
    const user = await ready();
    await user.click(screen.getByRole('button', { name: 'Féculents 1' }));
    expect(screen.queryByRole('button', { name: /Escalope grillée, 6,50/ })).not.toBeInTheDocument();

    await user.type(screen.getByRole('searchbox', { name: 'Chercher une portion' }), 'escalope');
    expect(card(/Escalope grillée, 6,50/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Boulgour, 2,00/ })).not.toBeInTheDocument();
  });

  it('propose de réessayer si le backend ne répond pas', async () => {
    serve({}, 503);
    render(<App start="vitrine" />);
    expect(await screen.findByRole('alert')).toHaveTextContent('La vitrine ne répond pas');
    expect(screen.getByRole('button', { name: 'Réessayer' })).toBeInTheDocument();
  });
});

describe('boîtes et tapis', () => {
  it('commence avec une boîte vide et active, et un plateau vide', async () => {
    await ready();
    expect(box('Boîte 1, active')).toHaveTextContent('Clique sur une portion pour la mettre ici');
    expect(screen.getByRole('button', { name: 'Commander ce chariot' })).toBeDisabled();
    expect(await screen.findByText('livraison estimée 30 min (exemple)', { exact: false })).toBeInTheDocument();
  });

  it('remplit la boîte active, ignore une portion épuisée et met le total à jour', async () => {
    const user = await ready();
    await user.click(card(/Escalope grillée, 6,50/));
    await user.click(card(/Escalope grillée, 6,50/));
    await user.click(card(/Boulgour, 2,00/));

    expect(within(box('Boîte 1')).getByText('Escalope grillée ×2')).toBeInTheDocument();
    expect(card(/déjà 2 dans ton plateau/)).toBeInTheDocument();
    // 2 escalopes (13,00) + emballage (0,60)
    expect((await screen.findAllByText('13,60 DT'))[0]).toBeInTheDocument();
    expect(screen.queryByText(/Total, emballage/)).not.toBeInTheDocument(); // plus de bloc total sur le tapis
    expect(screen.getByRole('complementary')).toHaveTextContent('Boîte 1 · 2 portions · encore sur le tapis');
    expect(screen.queryByText(/Boulgour ×/)).not.toBeInTheDocument();
  });

  it('met une boîte terminée au chariot sans ajouter de boîte vide, puis on en commence une autre', async () => {
    const user = await ready();
    await user.click(card(/Escalope grillée, 6,50/));
    await user.click(screen.getByRole('button', { name: 'Mettre Boîte 1 au chariot' }));

    expect(screen.queryByRole('group', { name: /^Boîte \d/ })).not.toBeInTheDocument(); // le tapis est vide
    expect(screen.getByRole('button', { name: 'Ouvrir Boîte 1' })).toHaveTextContent('1 portion');
    expect(screen.getByRole('complementary')).not.toHaveTextContent('encore sur le tapis');

    // Le premier ajout prend une boîte ; la boîte du chariot n'est pas touchée.
    await user.click(card(/Salade méchouia, 3,00/));
    expect(within(box('Boîte 2, active')).getByText('Salade méchouia ×1')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Ouvrir Boîte 1' })).toHaveTextContent('1 portion');
  });

  it('ouvre une boîte du chariot, la renomme, puis la remet sur le tapis', async () => {
    const user = await ready();
    await user.click(card(/Escalope grillée, 6,50/));
    await user.click(screen.getByRole('button', { name: 'Mettre Boîte 1 au chariot' }));
    await user.click(screen.getByRole('button', { name: 'Ouvrir Boîte 1' }));
    await user.type(within(screen.getByRole('complementary')).getByRole('textbox'), 'Sonia');
    await user.click(screen.getByRole('button', { name: 'Remettre sur le tapis' }));

    expect(within(box('Sonia \\(boîte 1\\), active')).getByText('Escalope grillée ×1')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Ouvrir Sonia' })).not.toBeInTheDocument();
  });

  it('« Modifier le contenu » ramène la boîte et ouvre son gros plan', async () => {
    const user = await ready();
    await user.click(card(/Escalope grillée, 6,50/));
    await user.click(screen.getByRole('button', { name: 'Mettre Boîte 1 au chariot' }));
    await user.click(screen.getByRole('button', { name: 'Ouvrir Boîte 1' }));
    await user.click(screen.getByRole('button', { name: 'Modifier le contenu' }));

    expect(await screen.findByRole('dialog', { name: 'Boîte 1' })).toBeInTheDocument();
    expect(box('Boîte 1, active')).toBeInTheDocument();
  });

  it('prend une boîte sur la pile, la nomme et la remplit', async () => {
    const user = await ready();
    await user.click(screen.getByRole('button', { name: 'Prendre une boîte vide sur la pile' }));
    await user.type(screen.getByRole('textbox', { name: 'Nom de la boîte 2' }), 'Sonia');
    await user.click(card(/Salade méchouia, 3,00/));

    expect(within(box('Sonia \\(boîte 2\\), active')).getByText('Salade méchouia ×1')).toBeInTheDocument();
    expect(within(box('Boîte 1')).queryByText(/×\d/)).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Remplir Boîte 1' }));
    expect(box('Boîte 1, active')).toBeInTheDocument();
  });

  it('modifie une boîte dans le gros plan et rend le focus à la boîte', async () => {
    const user = await ready();
    await user.click(screen.getByRole('button', { name: 'Prendre une boîte vide sur la pile' }));
    await user.click(screen.getByRole('button', { name: 'Remplir Boîte 1' }));
    await user.click(card(/Escalope grillée, 6,50/));
    await user.click(card(/Escalope grillée, 6,50/));

    const opener = screen.getByRole('button', { name: 'Voir et modifier le contenu de Boîte 1' });
    await user.click(opener);
    const dialog = screen.getByRole('dialog', { name: 'Boîte 1' });
    expect(dialog).toHaveFocus();
    expect(within(dialog).getByText('2 portions · 13,00 DT hors emballage et livraison')).toBeInTheDocument();
    expect(within(dialog).queryByText(/\d+ g/)).not.toBeInTheDocument();

    await user.selectOptions(
      within(dialog).getByRole('combobox', { name: /Déplacer une portion de Escalope grillée/ }),
      'vers Boîte 2',
    );
    expect(within(box('Boîte 2')).getByText('Escalope grillée ×1')).toBeInTheDocument();
    expect(screen.getByText('Déplacé vers Boîte 2 : Escalope grillée')).toBeInTheDocument();

    await user.click(within(dialog).getByRole('button', { name: 'Une portion de moins : Escalope grillée' }));
    expect(within(dialog).getByText('La boîte est vide. Clique sur une portion de la vitrine pour la remplir.')).toBeInTheDocument();

    await user.keyboard('{Escape}');
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    await vi.waitFor(() => expect(screen.getByRole('button', { name: 'Choisir Boîte 1' })).toHaveFocus());
  });

  it('annule la suppression d’une boîte', async () => {
    const user = await ready();
    await user.click(card(/Escalope grillée, 6,50/));
    await user.click(screen.getByRole('button', { name: 'Supprimer Boîte 1' }));

    expect(screen.queryByRole('group', { name: /Boîte 1/ })).not.toBeInTheDocument();
    expect(screen.getByText('Boîte 1 supprimée')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Annuler' }));
    expect(within(box('Boîte 1')).getByText('Escalope grillée ×1')).toBeInTheDocument();
    expect(screen.queryByText('Boîte 1 supprimée')).not.toBeInTheDocument();
  });

  it('retire le bandeau Annuler au bout de 8 s', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    serve(catalog);
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    render(<App start="vitrine" />);
    await screen.findByRole('button', { name: /Escalope grillée, 6,50/ });

    await user.click(screen.getByRole('button', { name: 'Supprimer Boîte 1' }));
    expect(screen.getByRole('button', { name: 'Annuler' })).toBeInTheDocument();
    act(() => {
      vi.advanceTimersByTime(UNDO_MS);
    });
    expect(screen.queryByRole('button', { name: 'Annuler' })).not.toBeInTheDocument();
  });

  it('prend une nouvelle boîte si on ajoute alors que le tapis est vide', async () => {
    const user = await ready();
    await user.click(screen.getByRole('button', { name: 'Supprimer Boîte 1' }));
    await user.click(card(/Salade méchouia, 3,00/));
    expect(within(box('Boîte 1, active')).getByText('Salade méchouia ×1')).toBeInTheDocument();
  });
});
