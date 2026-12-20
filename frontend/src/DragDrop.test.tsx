import { act, fireEvent, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';

const catalog = [
  { id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true },
  { id: 'boulgour', name: 'Boulgour', category: 'STARCH', price: 2.0, available: false },
];

/** jsdom ne calcule pas de mise en page : on dit nous-mêmes ce qui est sous le pointeur. */
let under: Element | null = null;

beforeEach(() => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => new Response(JSON.stringify(catalog), { status: 200, headers: { 'Content-Type': 'application/json' } })),
  );
  under = null;
  document.elementFromPoint = () => under;
});

afterEach(() => {
  vi.unstubAllGlobals();
});

const box = (label: string) => screen.getByRole('group', { name: new RegExp(`^${label}`) });
const escalope = () => screen.getByRole('button', { name: /Escalope grillée, 6,50/ });

async function nextFrame() {
  await act(() => new Promise((resolve) => requestAnimationFrame(() => resolve(undefined))));
}

/** Appui sur la carte, déplacement au-dessus de `target`, puis lâcher. */
async function dragTo(card: HTMLElement, target: Element | null, pointerType = 'mouse') {
  fireEvent.pointerDown(card, { button: 0, pointerType, clientX: 10, clientY: 10 });
  under = target;
  fireEvent.pointerMove(window, { clientX: 200, clientY: 300, pointerType });
  await nextFrame();
  fireEvent.pointerUp(window, { clientX: 200, clientY: 300, pointerType });
}

describe('glisser-déposer', () => {
  it('montre la portion en main et les boîtes qui l’attendent', async () => {
    render(<App />);
    await screen.findByRole('button', { name: /Escalope grillée/ });

    fireEvent.pointerDown(escalope(), { button: 0, pointerType: 'mouse', clientX: 10, clientY: 10 });
    under = box('Boîte 1');
    fireEvent.pointerMove(window, { clientX: 200, clientY: 300, pointerType: 'mouse' });
    await nextFrame();

    expect(within(escalope()).getByText('En main…')).toBeInTheDocument();
    expect(within(box('Boîte 1')).getByText('Lâche, elle arrive !')).toBeInTheDocument();
    expect(screen.getByText('Dépose ici : nouvelle boîte')).toBeInTheDocument();
    fireEvent.pointerUp(window, { clientX: 200, clientY: 300, pointerType: 'mouse' });
  });

  it('pose la portion dans la boîte visée, qui devient active, sans l’ajouter deux fois', async () => {
    const user = userEvent.setup();
    render(<App />);
    await screen.findByRole('button', { name: /Escalope grillée/ });
    await user.click(screen.getByRole('button', { name: 'Prendre une boîte vide sur la pile' }));

    await dragTo(escalope(), within(box('Boîte 1')).getByRole('button', { name: 'Choisir Boîte 1' }));
    fireEvent.click(escalope());

    expect(within(box('Boîte 1, active')).getByText('Escalope grillée ×1')).toBeInTheDocument();
    expect(within(box('Boîte 2')).queryByText(/×\d/)).not.toBeInTheDocument();
  });

  it('crée une boîte quand la portion est lâchée sur la pile', async () => {
    render(<App />);
    await screen.findByRole('button', { name: /Escalope grillée/ });

    await dragTo(escalope(), screen.getByRole('button', { name: 'Prendre une boîte vide sur la pile' }));

    expect(within(box('Boîte 2, active')).getByText('Escalope grillée ×1')).toBeInTheDocument();
  });

  it('renvoie la portion en vitrine si elle tombe à côté', async () => {
    render(<App />);
    await screen.findByRole('button', { name: /Escalope grillée/ });

    await dragTo(escalope(), document.body);

    expect(screen.getByText('Raté, la portion retourne en vitrine. Vise une boîte !')).toBeInTheDocument();
    expect(screen.queryByText(/Escalope grillée ×/)).not.toBeInTheDocument();
  });

  it('ne démarre rien au doigt ni sur une portion épuisée', async () => {
    render(<App />);
    await screen.findByRole('button', { name: /Escalope grillée/ });

    await dragTo(escalope(), box('Boîte 1'), 'touch');
    await dragTo(screen.getByRole('button', { name: /Boulgour/ }), box('Boîte 1'));

    expect(screen.queryByText(/×\d/)).not.toBeInTheDocument();
    expect(screen.queryByText(/Raté/)).not.toBeInTheDocument();
  });
});
