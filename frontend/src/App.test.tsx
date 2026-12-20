import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { Vitrine } from './Vitrine';

const catalog = [
  { id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true },
  { id: 'boulgour', name: 'Boulgour', category: 'STARCH', price: 2.0, available: false },
];

function serve(body: unknown, status = 200) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })),
  );
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Vitrine', () => {
  it('affiche les portions sans jamais montrer de quantité de stock', async () => {
    serve(catalog);
    render(<Vitrine />);

    expect(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Boulgour, 2,00 DT, bientôt de retour/ })).toHaveAttribute('aria-disabled', 'true');
    expect(screen.queryByText(/plus que|en stock|restant/i)).not.toBeInTheDocument();
  });

  it('ajoute au plateau et ignore une portion épuisée', async () => {
    serve(catalog);
    const user = userEvent.setup();
    render(<Vitrine />);

    await user.click(await screen.findByRole('button', { name: /Escalope grillée/ }));
    await user.click(screen.getByRole('button', { name: /Escalope grillée/ }));
    await user.click(screen.getByRole('button', { name: /Boulgour/ }));

    expect(screen.getByText('×2')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /déjà 2 dans ton plateau/ })).toBeInTheDocument();
    expect(screen.getByText('Escalope grillée ajouté au plateau (2).')).toBeInTheDocument();
    expect(screen.queryByText('×1')).not.toBeInTheDocument();
  });

  it('filtre par catégorie et par recherche', async () => {
    serve(catalog);
    const user = userEvent.setup();
    render(<Vitrine />);

    await user.click(await screen.findByRole('button', { name: /Féculents/ }));
    expect(screen.queryByRole('button', { name: /Escalope/ })).not.toBeInTheDocument();

    await user.type(screen.getByRole('searchbox', { name: 'Chercher une portion' }), 'escalope');
    expect(screen.getByRole('button', { name: /Escalope/ })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Boulgour, 2,00/ })).not.toBeInTheDocument();
  });

  it('propose de réessayer si le backend ne répond pas', async () => {
    serve({}, 503);
    render(<Vitrine />);

    expect(await screen.findByRole('alert')).toHaveTextContent('La vitrine ne répond pas');
    expect(screen.getByRole('button', { name: 'Réessayer' })).toBeInTheDocument();
  });
});
