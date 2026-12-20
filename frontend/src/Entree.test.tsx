import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { App, WALK_MS } from './App';
import { stubApi } from './test-api';

const catalog = [{ id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true }];

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('entrée', () => {
  it('ouvre toujours sur l’entrée, avec la promesse et deux chemins vers la vitrine', () => {
    stubApi({ catalog });
    render(<App />);
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('L’entrée');
    expect(screen.getByRole('button', { name: 'Entrer : aller à la vitrine' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Entrer et composer ton plateau' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Escalope grillée/ })).not.toBeInTheDocument();
  });

  it('avance vers la porte puis montre la vitrine', async () => {
    stubApi({ catalog });
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    render(<App />);
    await user.click(screen.getByRole('button', { name: 'Entrer et composer ton plateau' }));
    expect(screen.getByRole('button', { name: 'Entrer : aller à la vitrine' })).toBeDisabled();
    await act(async () => {
      await vi.advanceTimersByTimeAsync(WALK_MS + 50);
    });
    expect(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ })).toBeInTheDocument();
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La vitrine');
  });

  it('la commande rapide ouvre la vitrine tout de suite, sans avancer vers la porte', async () => {
    stubApi({ catalog });
    const user = userEvent.setup();
    render(<App />);
    await user.click(screen.getByRole('button', { name: /Commande rapide/ }));
    expect(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ })).toBeInTheDocument();
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La vitrine');
    expect(screen.queryByRole('button', { name: /Commande rapide/ })).not.toBeInTheDocument();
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

  it('la flèche vers la caisse reste grisée tant que le plateau est vide', () => {
    stubApi({ catalog });
    render(<App start="vitrine" />);
    const next = screen.getByRole('button', { name: 'Zone suivante : Caisse' });
    expect(next).toHaveAttribute('aria-disabled', 'true');
    expect(next).toHaveAttribute('title', 'Ajoute une portion pour continuer');
  });

  it('affiche l’étiquette de la porte comme dans le SPEC (FR-38)', () => {
    stubApi({ catalog });
    render(<App />);
    expect(screen.getByText('· compose ton plateau ↑')).toBeInTheDocument();
  });

  it('le hotspot « Caisse · paie » est grisé avec sa raison tant que le plateau est vide (FR-1b)', () => {
    stubApi({ catalog });
    render(<App />);
    const caisse = screen.getByRole('button', { name: 'Caisse : Ajoute une portion pour continuer' });
    expect(caisse).toHaveAttribute('aria-disabled', 'true');
    expect(caisse).toHaveTextContent('Caisse· Ajoute une portion pour continuer');
  });

  it('le hotspot « Caisse · paie » fait glisser la caméra vers la caisse quand le plateau n’est pas vide', async () => {
    stubApi({ catalog });
    const user = userEvent.setup();
    const { container } = render(<App />);
    await user.click(screen.getByRole('button', { name: /Commande rapide/ }));
    await user.click(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ }));
    await user.click(screen.getByRole('button', { name: 'Zone précédente : Entrée' }));
    await user.click(screen.getByRole('button', { name: 'Aller à la caisse : payer' }));
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La caisse');
    expect(container.querySelector('.camera')).toHaveStyle({ transform: 'translateX(-66.66666666666667%)' });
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
