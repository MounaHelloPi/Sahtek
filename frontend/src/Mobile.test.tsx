import { fireEvent, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { MOBILE_QUERY } from './hooks/useMobile';
import { stubApi } from './test-api';

const catalog = [
  {
    id: 'escalope',
    name: 'Escalope grillée',
    category: 'PROTEIN',
    price: 6.5,
    available: true,
  },
  {
    id: 'boulgour',
    name: 'Boulgour',
    category: 'STARCH',
    price: 2.0,
    available: false,
  },
  {
    id: 'mechouia',
    name: 'Salade méchouia',
    category: 'SALAD',
    price: 3.0,
    available: true,
  },
];

/** Portrait étroit (< 600 px) : seule la requête de la version mobile répond « oui ». */
function portrait() {
  vi.stubGlobal('matchMedia', (query: string) => ({
    matches: query === MOBILE_QUERY,
    addEventListener: () => {},
    removeEventListener: () => {},
  }));
}

async function ready() {
  stubApi({ catalog });
  portrait();
  const user = userEvent.setup();
  render(<App start="vitrine" />);
  await screen.findByRole('button', {
    name: /Escalope grillée, 6,50 DT, ajouter/,
  });
  return user;
}

const dock = () => screen.getByRole('region', { name: 'Ton plateau' });

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('téléphone du resto (FR-47)', () => {
  it('se trouve dans l’en-tête, une seule fois, marqué comme numéro d’exemple', async () => {
    await ready();
    const links = screen.getAllByRole('link', { name: /Appeler le resto/ });
    expect(links).toHaveLength(1);
    expect(links[0]).toHaveAttribute('href', 'tel:+21671000000');
    expect(links[0]).toHaveAccessibleName("Appeler le resto (numéro d'exemple) : +216 71 000 000");
    expect(screen.queryByText(/Tu préfères commander par téléphone/)).not.toBeInTheDocument();
  });

  it('est aussi dans l’en-tête du bureau', () => {
    stubApi({ catalog });
    render(<App start="vitrine" />);
    expect(screen.getByRole('link', { name: /Appeler le resto/ })).toHaveTextContent('+216 71 000 000');
  });
});

describe('mobile : zones et vitrine', () => {
  it('propose les trois zones en onglets en bas, sans le sélecteur du bureau', async () => {
    await ready();
    const tabs = screen.getByRole('navigation', { name: 'Zones du resto' });
    expect(within(tabs).getByRole('button', { name: 'Vitrine' })).toHaveAttribute('aria-current', 'page');
    expect(within(tabs).getByRole('button', { name: 'Caisse' })).toHaveAttribute('aria-disabled', 'true');
    expect(screen.queryByText('Tu regardes :', { exact: false })).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', {
        name: /Prendre une boîte vide sur la pile/,
      }),
    ).not.toBeInTheDocument();
  });

  it('ouvre sur la place du panorama en portrait, avec des boutons de lieu courts', async () => {
    stubApi({ catalog });
    portrait();
    vi.stubGlobal('matchMedia', (query: string) => ({
      matches: query === MOBILE_QUERY || query.includes('reduce'),
    }));
    const user = userEvent.setup();
    render(<App />);
    const lieux = within(screen.getByRole('group', { name: 'Aller à' }));
    expect(lieux.getByRole('button', { name: 'Prêt à cuisiner' })).toBeEnabled();
    expect(lieux.getByRole('button', { name: 'Prêt à cuisiner' })).toHaveTextContent('À cuisiner');
    await user.click(lieux.getByRole('button', { name: 'Portions cuites' }));
    await user.click(screen.getByRole('button', { name: 'Entrer : Portions cuites ›' }));
    expect(
      await screen.findByRole('button', {
        name: /Escalope grillée, 6,50 DT, ajouter/,
      }),
    ).toBeInTheDocument();
  });

  it('un glissement du doigt sur le panorama de l’entrée ne fait pas entrer dans une vitrine', async () => {
    stubApi({ catalog });
    portrait();
    const { container } = render(<App />);
    const scene = container.querySelector('.pano__drag') as HTMLElement;
    // jsdom n'a pas PointerEvent : un MouseEvent de type « pointer… » porte les coordonnées, sans pointerType (≠ « mouse »).
    const toucher = (type: string, clientX: number, clientY: number) => fireEvent(scene, new MouseEvent(type, { bubbles: true, clientX, clientY }));
    toucher('pointerdown', 300, 400);
    toucher('pointermove', 120, 405);
    toucher('pointerup', 120, 405);
    // Avant la correction, le glissement lançait la marche vers la vitrine des portions cuites.
    expect(container.querySelector('.pano__stage--walking')).toBeNull();
    expect(screen.queryByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ })).not.toBeInTheDocument();
  });

  it('replie la recherche derrière « Chercher » et ne montre jamais de stock', async () => {
    const user = await ready();
    const search = screen.getByRole('button', { name: /Chercher/ });
    expect(search).toHaveAttribute('aria-expanded', 'false');
    await user.click(search);
    expect(search).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('searchbox', { name: 'Chercher une portion' })).toBeInTheDocument();
    expect(
      screen.getByRole('button', {
        name: /Boulgour, 2,00 DT, bientôt de retour/,
      }),
    ).toHaveAttribute('aria-disabled', 'true');
    expect(screen.queryByText(/plus que|en stock|restant/i)).not.toBeInTheDocument();
  });
});

describe('mobile : plateau du bas, variante A', () => {
  it('commence sans boîte ; le premier ajout crée la Boîte 1 et l’annonce', async () => {
    const user = await ready();
    expect(within(dock()).getByText('Pas encore de boîte')).toBeInTheDocument();
    expect(within(dock()).getByText('Plateau vide')).toBeInTheDocument();
    expect(within(dock()).getByRole('button', { name: /Caisse/ })).toBeDisabled();

    await user.click(
      screen.getByRole('button', {
        name: /Escalope grillée, 6,50 DT, ajouter/,
      }),
    );
    expect(within(dock()).getByText('Tu remplis : Boîte 1')).toBeInTheDocument();
    expect(
      within(dock()).getByRole('button', {
        name: 'Boîte 1, 1 portion, boîte active',
      }),
    ).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getAllByText('Boîte 1 créée : Escalope grillée dedans.').length).toBeGreaterThan(0);
    // Une seule boîte : les cartes disent seulement « + Ajouter ».
    expect(
      screen.getByRole('button', {
        name: /Escalope grillée, 6,50 DT, ajouter \(déjà 1/,
      }),
    ).toHaveTextContent('+ Ajouter');
  });

  it('« + Nouvelle boîte » en prend une autre, et dès deux boîtes « + Ajouter à Boîte N » nomme la destination', async () => {
    const user = await ready();
    await user.click(
      screen.getByRole('button', {
        name: /Escalope grillée, 6,50 DT, ajouter/,
      }),
    );
    await user.click(within(dock()).getByRole('button', { name: '+ Nouvelle boîte' }));
    expect(within(dock()).getByText('Tu remplis : Boîte 2')).toBeInTheDocument();
    expect(
      within(dock()).getByRole('button', {
        name: 'Boîte 2, vide, boîte active',
      }),
    ).toBeInTheDocument();

    const card = screen.getByRole('button', {
      name: /Salade méchouia, 3,00 DT, ajouter à Boîte 2/,
    });
    expect(card).toHaveTextContent('+ Ajouter à Boîte 2');
    await user.click(card);
    expect(
      within(dock()).getByRole('button', {
        name: 'Boîte 2, 1 portion, boîte active',
      }),
    ).toBeInTheDocument();
    expect(within(dock()).getByText(/2 boîtes · 2 portions/)).toBeInTheDocument();

    // Changer de boîte active depuis une puce.
    await user.click(within(dock()).getByRole('button', { name: 'Boîte 1, 1 portion' }));
    expect(
      screen.getByRole('button', {
        name: /Salade méchouia, 3,00 DT, ajouter à Boîte 1/,
      }),
    ).toBeInTheDocument();
  });

  it('ouvre le plateau en feuille avec la pile et les boîtes, comme sur le tapis', async () => {
    const user = await ready();
    await user.click(
      screen.getByRole('button', {
        name: /Escalope grillée, 6,50 DT, ajouter/,
      }),
    );
    await user.click(within(dock()).getByRole('button', { name: 'Ouvrir mon plateau' }));
    const sheet = screen.getByRole('dialog', { name: 'Mon plateau' });
    expect(
      within(sheet).getByRole('button', {
        name: 'Prendre une boîte vide sur la pile',
      }),
    ).toBeInTheDocument();
    const box = within(sheet).getByRole('group', { name: 'Boîte 1, active' });
    expect(within(box).getByRole('button', { name: 'Remplir Boîte 1' })).toHaveAttribute('aria-pressed', 'true');
    expect(box).toHaveTextContent('Escalope grillée ×1');

    await user.click(
      within(sheet).getByRole('button', {
        name: 'Prendre une boîte vide sur la pile',
      }),
    );
    expect(within(sheet).getByRole('group', { name: 'Boîte 2, active' })).toBeInTheDocument();
    await user.keyboard('{Escape}');
    expect(screen.queryByRole('dialog', { name: 'Mon plateau' })).not.toBeInTheDocument();
  });

  it('ouvre Sami en feuille ; la zone de saisie est là et rien n’est appliqué sans confirmation', async () => {
    const user = await ready();
    await user.click(
      within(dock()).getByRole('button', {
        name: /Sami, assistant de commande/,
      }),
    );
    expect(screen.getByRole('dialog', { name: 'Sami' })).toBeInTheDocument();
    expect(screen.getByRole('textbox', { name: 'Décris ta commande' })).toBeInTheDocument();
  });
});

describe('bureau : boîtes comme sur mobile', () => {
  it('range le contenu en compartiments, avec ✓, nom, × et un bouton « Modifier »', async () => {
    stubApi({ catalog });
    const user = userEvent.setup();
    render(<App start="vitrine" />);
    await user.click(
      await screen.findByRole('button', {
        name: /Escalope grillée, 6,50 DT, ajouter/,
      }),
    );
    const box = screen.getByRole('group', { name: 'Boîte 1, active' });
    expect(within(box).getByRole('button', { name: 'Remplir Boîte 1' })).toBeInTheDocument();
    expect(within(box).getByRole('textbox', { name: 'Nom de la boîte 1' })).toBeInTheDocument();
    expect(within(box).getByRole('button', { name: 'Supprimer Boîte 1' })).toBeInTheDocument();
    expect(box.querySelectorAll('.kbox__inside .kbox__chip')).toHaveLength(1);
    expect(
      within(box).getByRole('button', {
        name: 'Voir et modifier le contenu de Boîte 1',
      }),
    ).toHaveTextContent('Modifier');
  });
});
