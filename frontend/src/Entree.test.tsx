import { act, render, screen, within } from '@testing-library/react';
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

/** Les boutons de lieu, sous la scène du panorama (le menu de l'en-tête porte les mêmes noms). */
const lieux = () => within(screen.getByRole('group', { name: 'Aller à' }));
const reduire = () => vi.stubGlobal('matchMedia', (query: string) => ({ matches: query.includes('reduce'), addEventListener() {}, removeEventListener() {} }));

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('entrée', () => {
  it('ouvre toujours sur la place du panorama, avec la promesse et les lieux', () => {
    stubApi({ catalog });
    render(<App />);
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('L’entrée');
    expect(screen.getByText('Marhba ! Suis le chemin, ou glisse l’écran')).toBeInTheDocument();
    for (const lieu of ['La place', 'Goûters healthy', 'Portions cuites', 'Prêt à cuisiner']) {
      expect(lieux().getByRole('button', { name: lieu })).toBeEnabled();
    }
    expect(screen.queryByRole('button', { name: /^Entrer :/ })).not.toBeInTheDocument();
    expect(screen.getByText('Ici, tu paies ce que tu manges')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Escalope grillée/ })).not.toBeInTheDocument();
  });

  it('avance vers la porte puis montre la vitrine', async () => {
    stubApi({ catalog });
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    render(<App />);
    await user.click(lieux().getByRole('button', { name: 'Portions cuites' }));
    await act(async () => {
      await vi.advanceTimersByTimeAsync(2500);
    });
    await user.click(screen.getByRole('button', { name: 'Entrer : Portions cuites ›' }));
    expect(screen.getByRole('button', { name: 'Entrer : Portions cuites ›' })).toBeDisabled();
    await act(async () => {
      await vi.advanceTimersByTimeAsync(WALK_MS + 50);
    });
    expect(await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ })).toBeInTheDocument();
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La vitrine');
  });

  it('entre tout de suite si le système demande de réduire les animations', async () => {
    stubApi({ catalog });
    reduire();
    const user = userEvent.setup();
    render(<App />);
    await user.click(lieux().getByRole('button', { name: 'Portions cuites' }));
    await user.click(screen.getByRole('button', { name: 'Entrer : Portions cuites ›' }));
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
    await user.click(screen.getByRole('button', { name: 'Zone précédente : Entrée' }));
    expect(container.querySelector('.camera')).toHaveStyle({ transform: 'translateX(0%)' });
    expect(screen.getByText('Marhba ! Suis le chemin, ou glisse l’écran')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Zone précédente : Entrée' })).not.toBeInTheDocument();
  });


  it('le lieu « Prêt à cuisiner » mène au rayon frigo, au clavier aussi, sans toucher à la vitrine des portions cuites', async () => {
    stubApi({ catalog, readyMeals: frais });
    reduire();
    const user = userEvent.setup();
    render(<App />);
    await user.click(lieux().getByRole('button', { name: 'Prêt à cuisiner' }));
    const entrer = screen.getByRole('button', { name: 'Entrer : Prêt à cuisiner ›' });
    entrer.focus();
    await user.keyboard('{Enter}');
    expect(await screen.findByRole('heading', { name: /Prêt à cuisiner/ })).toBeInTheDocument();
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La vitrine');
    expect(screen.getByRole('button', { name: /Ajouter au chariot : Poulet mariné/ })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ })).not.toBeInTheDocument();
  });

  it('le lieu « Goûters healthy » mène au buffet', async () => {
    stubApi({ catalog, gouters: { maxItemsInCart: 12, aisles: [{ id: 'buffet', name: 'Buffet' }], meals: [] } });
    reduire();
    const user = userEvent.setup();
    render(<App />);
    await user.click(lieux().getByRole('button', { name: 'Goûters healthy' }));
    await user.click(await screen.findByRole('button', { name: 'Entrer : Goûters healthy ›' }));
    expect(await screen.findByRole('heading', { name: 'Open buffet' })).toBeInTheDocument();
    expect(screen.getByText('Tu regardes :', { exact: false })).toHaveTextContent('La vitrine des goûters healthy');
  });

  it('les flèches avancent d’un lieu, dans l’ordre goûters, portions cuites, prêt à cuisiner', async () => {
    stubApi({ catalog });
    reduire();
    const user = userEvent.setup();
    render(<App />);
    await user.click(screen.getByRole('button', { name: 'Lieu suivant : Goûters healthy' }));
    await user.click(screen.getByRole('button', { name: 'Lieu suivant : Portions cuites' }));
    await user.click(screen.getByRole('button', { name: 'Lieu suivant : Prêt à cuisiner' }));
    expect(screen.getByText('Tu es arrivé·e : Prêt à cuisiner')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Lieu suivant' })).toBeDisabled();
    await user.click(screen.getByRole('button', { name: 'Lieu précédent : Portions cuites' }));
    expect(screen.getByText('Tu es arrivé·e : Portions cuites')).toBeInTheDocument();
  });

  it('un glissement avance d’un lieu dans son sens, un petit geste revient au lieu le plus proche', async () => {
    stubApi({ catalog });
    reduire();
    const { container } = render(<App />);
    const stage = container.querySelector('.pano__stage') as HTMLElement;
    Object.defineProperty(stage, 'clientHeight', { value: 600 }); // 1 px = 1 unité du monde
    const scene = container.querySelector('.pano__drag') as HTMLElement;
    // jsdom n'a pas PointerEvent : un MouseEvent de type « pointer… » porte les coordonnées.
    const glisser = (de: number, vers: number) => {
      for (const [type, x] of [['pointerdown', de], ['pointermove', vers], ['pointerup', vers]] as const) {
        act(() => {
          scene.dispatchEvent(new MouseEvent(type, { bubbles: true, clientX: x, clientY: 300 }));
        });
      }
    };
    glisser(300, 240); // 60 unités vers la gauche : trop court, on reste sur la place
    expect(screen.getByText('Marhba ! Suis le chemin, ou glisse l’écran')).toBeInTheDocument();
    glisser(300, 200); // 100 unités : on avance aux goûters
    expect(screen.getByText('Tu es arrivé·e : Goûters healthy')).toBeInTheDocument();
    glisser(300, 200); // encore : aux portions cuites
    expect(screen.getByText('Tu es arrivé·e : Portions cuites')).toBeInTheDocument();
    glisser(200, 300); // dans l'autre sens : on revient aux goûters
    expect(screen.getByText('Tu es arrivé·e : Goûters healthy')).toBeInTheDocument();
  });

  it('un simple toucher sur la boutique où l’on est arrivé l’ouvre, un glissement non', async () => {
    stubApi({ catalog });
    reduire();
    const { container } = render(<App />);
    const stage = container.querySelector('.pano__stage') as HTMLElement;
    Object.defineProperty(stage, 'clientHeight', { value: 600 });
    const scene = container.querySelector('.pano__drag') as HTMLElement;
    const geste = (de: number, vers: number) => {
      for (const [type, x] of [['pointerdown', de], ['pointermove', vers], ['pointerup', vers]] as const) {
        act(() => {
          scene.dispatchEvent(new MouseEvent(type, { bubbles: true, clientX: x, clientY: 300 }));
        });
      }
    };
    geste(300, 200); // aux goûters
    geste(300, 200); // aux portions cuites
    expect(screen.queryByRole('button', { name: /Escalope grillée/ })).not.toBeInTheDocument();
    geste(300, 300); // un toucher, sans bouger : la vitrine des portions cuites s'ouvre
    expect(await screen.findByRole('button', { name: /Escalope grillée/ })).toBeInTheDocument();
  });

  it('le défilement du pavé tactile ou de la molette avance d’un lieu dans son sens', () => {
    stubApi({ catalog });
    reduire();
    const { container } = render(<App />);
    const stage = container.querySelector('.pano__stage') as HTMLElement;
    const defiler = (deltaY: number) =>
      act(() => {
        stage.dispatchEvent(new WheelEvent('wheel', { bubbles: true, cancelable: true, deltaY }));
      });
    defiler(120); // vers le bas : aux goûters
    expect(screen.getByText('Tu es arrivé·e : Goûters healthy')).toBeInTheDocument();
    defiler(30); // dans la pause qui suit : inertie ignorée
    expect(screen.getByText('Tu es arrivé·e : Goûters healthy')).toBeInTheDocument();
  });

  it('n’a plus de bouton d’ambiance sonore ni de mention « nom provisoire »', () => {
    stubApi({ catalog });
    render(<App />);
    expect(screen.queryByRole('button', { name: /Ambiance sonore|Son :/ })).not.toBeInTheDocument();
    expect(screen.queryByText(/nom provisoire/)).not.toBeInTheDocument();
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
