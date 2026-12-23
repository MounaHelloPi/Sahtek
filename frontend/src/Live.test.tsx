import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { applyAvailability, STREAM_URL } from './hooks/useCatalog';
import { stubApi } from './test-api';

const catalog = [
  { id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true },
  { id: 'boulgour', name: 'Boulgour', category: 'STARCH', price: 2.0, available: true },
];

/** EventSource factice : jsdom n'en a pas, et le test pousse lui-même les messages du serveur. */
class FakeEventSource {
  static instances: FakeEventSource[] = [];
  closed = false;
  private listeners = new Map<string, ((e: MessageEvent<string>) => void)[]>();
  url: string;
  constructor(url: string) {
    this.url = url;
    FakeEventSource.instances.push(this);
  }
  addEventListener(type: string, listener: (e: MessageEvent<string>) => void) {
    this.listeners.set(type, [...(this.listeners.get(type) ?? []), listener]);
  }
  close() {
    this.closed = true;
  }
  push(type: string, data: unknown) {
    const event = new MessageEvent(type, { data: JSON.stringify(data) });
    act(() => this.listeners.get(type)?.forEach((l) => l(event)));
  }
}

beforeEach(() => {
  FakeEventSource.instances = [];
  vi.stubGlobal('EventSource', FakeEventSource);
  stubApi({ catalog });
});

afterEach(() => {
  vi.unstubAllGlobals();
});

const availability = (boulgour: boolean) => ({
  portions: [
    { id: 'escalope', available: true },
    { id: 'boulgour', available: boulgour },
  ],
});

describe('vitrine en direct', () => {
  it('s’abonne au flux une fois le catalogue chargé', async () => {
    render(<App start="vitrine" />);
    await screen.findByRole('button', { name: /Boulgour, 2,00 DT, ajouter/ });
    // L'abonnement part dans un effet, juste après le premier affichage du catalogue.
    await waitFor(() => expect(FakeEventSource.instances.map((s) => s.url)).toEqual([STREAM_URL]));
  });

  it('passe une portion à « Bientôt de retour » puis la remet, sans recharger', async () => {
    render(<App start="vitrine" />);
    await screen.findByRole('button', { name: /Boulgour, 2,00 DT, ajouter/ });
    // L'abonnement part dans un effet : on l'attend plutôt que de supposer qu'il est déjà là.
    await waitFor(() => expect(FakeEventSource.instances).toHaveLength(1));
    const stream = FakeEventSource.instances[0];

    stream.push('availability', availability(false));
    expect(screen.getByRole('button', { name: /Boulgour, 2,00 DT, bientôt de retour/ })).toHaveAttribute('aria-disabled', 'true');

    stream.push('availability', availability(true));
    expect(screen.getByRole('button', { name: /Boulgour, 2,00 DT, ajouter/ })).not.toHaveAttribute('aria-disabled');
  });

  it('désactive le + du gros plan quand une portion du plateau s’épuise', async () => {
    const user = userEvent.setup();
    render(<App start="vitrine" />);
    await user.click(await screen.findByRole('button', { name: /Boulgour, 2,00 DT, ajouter/ }));
    await user.click(screen.getByRole('button', { name: 'Voir et modifier le contenu de Boîte 1' }));

    FakeEventSource.instances[0].push('availability', availability(false));

    const dialog = screen.getByRole('dialog', { name: 'Boîte 1' });
    expect(within(dialog).getByRole('button', { name: 'Une portion de plus : Boulgour' })).toBeDisabled();
    expect(within(dialog).getByText('Boulgour')).toBeInTheDocument();
  });

  it('annonce un lot prêt au retour d’une portion, jamais une rupture', async () => {
    render(<App start="vitrine" />);
    await screen.findByRole('button', { name: /Boulgour, 2,00 DT, ajouter/ });
    // L'abonnement part dans un effet : on l'attend plutôt que de supposer qu'il est déjà là.
    await waitFor(() => expect(FakeEventSource.instances).toHaveLength(1));
    const stream = FakeEventSource.instances[0];
    const banner = document.querySelector('.activity') as HTMLElement;

    // Épuisement : rien dans le bandeau (décision : un produit hors stock ne s'affiche pas).
    stream.push('availability', availability(false));
    expect(banner).toBeEmptyDOMElement();

    // Retour en vitrine : le bandeau annonce le lot prêt, sans chiffre.
    stream.push('availability', availability(true));
    expect(screen.getByText('Lot prêt : Boulgour est de retour en vitrine.')).toBeInTheDocument();
  });

  it('ferme le flux quand la page s’en va', async () => {
    const { unmount } = render(<App start="vitrine" />);
    await screen.findByRole('button', { name: /Boulgour/ });
    unmount();
    expect(FakeEventSource.instances[0].closed).toBe(true);
  });
});

describe('applyAvailability', () => {
  it('garde le même tableau si rien ne change et ignore les portions inconnues', () => {
    const portions = catalog.map((p) => ({ ...p }));
    expect(applyAvailability(portions, { portions: [{ id: 'escalope', available: true }, { id: 'x', available: false }] })).toBe(
      portions,
    );
    expect(applyAvailability(portions, availability(false))[1].available).toBe(false);
  });
});
