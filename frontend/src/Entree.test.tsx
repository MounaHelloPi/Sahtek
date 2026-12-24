import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { App, WALK_MS } from './App';
import { stubApi } from './test-api';

const catalog = [{ id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true }];
const frais = {
  aisles: [{ id: 'poulet', name: 'Poulet' }],
  meals: [
    { id: 'poulet-harissa', aisle: 'poulet', name: 'Poulet mariné harissa-citron', description: 'Marinade', price: 12.5, storage: 'FRAIS', shelfLifeDays: 2, cookMinutes: 35, available: true },
  ],
};

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('entrée', () => {
  it('ouvre toujours sur le village, avec la promesse et deux maisons', () => {
    stubApi({ catalog });
    render(<App />);
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('L’entrée');
    expect(screen.getByRole('button', { name: 'Entrer : aller à la vitrine' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Repas préparés, prêts à cuire : aller au rayon frais' })).not.toHaveAttribute('aria-disabled');
    expect(screen.getByText('Ici, tu paies ce que tu manges')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Escalope grillée/ })).not.toBeInTheDocument();
  });

  it('avance vers la porte puis montre la vitrine', async () => {
    stubApi({ catalog });
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    render(<App />);
    await user.click(screen.getByRole('button', { name: 'Entrer : aller à la vitrine' }));
    expect(screen.getByRole('button', { name: 'Entrer : aller à la vitrine' })).toHaveAttribute('aria-disabled', 'true');
    await act(async () => {
      await vi.advanceTimersByTimeAsync(WALK_MS + 50);
    });
    expect(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ })).toBeInTheDocument();
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La vitrine');
  });

  it('entre tout de suite si le système demande de réduire les animations', async () => {
    stubApi({ catalog });
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: query.includes('reduce') }));
    const user = userEvent.setup();
    render(<App />);
    await user.click(screen.getByRole('button', { name: 'Entrer : aller à la vitrine' }));
    expect(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ })).toBeInTheDocument();
  });

  it('revient à l’entrée par le sélecteur, et la caisse reste fermée tant que le plateau est vide', async () => {
    stubApi({ catalog });
    const user = userEvent.setup();
    render(<App start="vitrine" />);
    const caisse = screen.getByRole('button', { name: 'Caisse' });
    expect(caisse).toHaveAttribute('aria-disabled', 'true');
    await user.click(screen.getByRole('button', { name: 'Entrée' }));
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('L’entrée');
  });
});

describe('scène : caméra, flèches de bord, ambiance', () => {
  it('glisse de zone en zone, et la flèche de bord ramène à l’entrée', async () => {
    stubApi({ catalog });
    const user = userEvent.setup();
    const { container } = render(<App start="vitrine" />);
    expect(container.querySelector('.camera')).toHaveStyle({ transform: 'translateX(-33.33333333333333%)' });
    expect(screen.queryByRole('button', { name: 'Entrer : aller à la vitrine' })).not.toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Zone précédente : Entrée' }));
    expect(container.querySelector('.camera')).toHaveStyle({ transform: 'translateX(0%)' });
    expect(screen.getByRole('button', { name: 'Entrer : aller à la vitrine' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Zone précédente : Entrée' })).not.toBeInTheDocument();
  });


  it('la maison verte mène au rayon frigo, au clavier aussi, sans toucher à la vitrine des portions cuites', async () => {
    stubApi({ catalog, readyMeals: frais });
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: query.includes('reduce'), addEventListener() {}, removeEventListener() {} }));
    const user = userEvent.setup();
    render(<App />);
    const maison = screen.getByRole('button', { name: 'Repas préparés, prêts à cuire : aller au rayon frais' });
    maison.focus();
    await user.keyboard('{Enter}');
    expect(await screen.findByRole('heading', { name: /Repas préparés/ })).toBeInTheDocument();
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La vitrine');
    expect(screen.getByRole('button', { name: /Ajouter au chariot : Poulet mariné/ })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ })).not.toBeInTheDocument();
  });

  it('l’ambiance sonore est coupée par défaut et se bascule', async () => {
    stubApi({ catalog });
    const user = userEvent.setup();
    render(<App />);
    const toggle = screen.getByRole('button', { name: 'Ambiance sonore : coupée' });
    expect(toggle).toHaveAttribute('aria-pressed', 'false');
    await user.click(toggle);
    expect(screen.getByRole('button', { name: 'Ambiance sonore : activée' })).toHaveAttribute('aria-pressed', 'true');
  });
});

describe('hotspots de la scène (FR-1b)', () => {
  it('la pastille « Caisse » est verrouillée avec sa raison tant que le plateau est vide', async () => {
    stubApi({ catalog });
    const user = userEvent.setup();
    render(<App start="vitrine" />);
    const spot = screen.getByRole('button', { name: 'Aller à la caisse : payer' });
    expect(spot).toHaveAttribute('aria-disabled', 'true');
    expect(spot).toHaveTextContent('Plateau et chariot vides');
    await user.click(spot);
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La vitrine');
  });

  it('mène à la caisse, puis la pastille « La vitrine » revient, au clavier aussi', async () => {
    stubApi({ catalog });
    const user = userEvent.setup();
    render(<App start="vitrine" />);
    await user.click(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ }));
    const toCaisse = screen.getByRole('button', { name: 'Aller à la caisse : payer' });
    expect(toCaisse).not.toHaveAttribute('aria-disabled');
    toCaisse.focus();
    await user.keyboard('{Enter}');
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La caisse');
    await user.click(screen.getByRole('button', { name: 'Aller à la vitrine : compose ton plateau' }));
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La vitrine');
  });
});
