import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { App } from './App';
import { stubApi } from './test-api';

const catalog = [{ id: 'escalope', name: 'Escalope grillée', category: 'PROTEIN', price: 6.5, available: true }];

async function ready() {
  stubApi({ catalog });
  const user = userEvent.setup();
  render(<App start="vitrine" />);
  await screen.findByRole('button', { name: /Escalope grillée, 6,50 DT, ajouter/ });
  return user;
}

const samiButton = () => screen.getByRole('button', { name: /Sami, assistant de commande/ });

describe('chat de Sami sur grand écran (FR-37, FR-46f)', () => {
  it('se ferme quand le client change de zone', async () => {
    const user = await ready();
    await user.click(samiButton());
    expect(screen.getByRole('textbox', { name: 'Décris ta commande' })).toBeInTheDocument();
    const zones = screen.getByRole('group', { name: 'Zone du resto' });
    await user.click(within(zones).getByRole('button', { name: /Entrée/ }));
    await user.click(within(zones).getByRole('button', { name: 'Portions cuites' }));
    expect(screen.queryByRole('textbox', { name: 'Décris ta commande' })).not.toBeInTheDocument();
  });

  it('grise la vignette, avec un libellé, quand Sami est indisponible', async () => {
    const user = await ready();
    expect(samiButton()).not.toHaveClass('sami--down');
    await user.click(samiButton());
    await user.type(screen.getByRole('textbox', { name: 'Décris ta commande' }), 'une boîte');
    await user.click(screen.getByRole('button', { name: /Envoyer|Demander|Valider/ }));
    expect(await screen.findByText(/Samahni/)).toBeInTheDocument();
    expect(samiButton()).toHaveClass('sami--down');
    expect(samiButton()).toHaveAccessibleName(/indisponible/);
  });
});
