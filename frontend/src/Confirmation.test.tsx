import { render, screen } from '@testing-library/react';
import { expect, it, vi } from 'vitest';
import { Confirmation } from './components/Confirmation';

it('le détail compte les boîtes et les plats prêts à cuire : la somme donne le total', () => {
  render(
    <Confirmation
      portions={4}
      articles={5}
      onNew={vi.fn()}
      order={{
        orderId: 'f4150bb3-0000', total: 56.2, mode: 'DELIVERY', address: 'Bureau 3', estimatedMinutes: 30, deliveryFee: 4,
        boxes: [{ name: '', delivery: 2, subtotal: 7.1 }, { name: 'Sonia', delivery: 2, subtotal: 7.6 }],
        cart: { lines: [{ name: 'Merguez crues (6)', quantity: 5, total: 41.5 }], items: 41.5, delivery: 0 },
      }}
    />,
  );
  const detail = screen.getByRole('group', { name: 'Détail du total' });
  expect(detail).toHaveTextContent('Qui paie quoi');
  expect(detail).toHaveTextContent('Boîte 1dont livraison 2,00 DT7,10 DT');
  expect(detail).toHaveTextContent('Prêt à cuisiner41,50 DT');
  expect(detail).toHaveTextContent('Total56,20 DT');
  expect(screen.queryByText('Livraison')).not.toBeInTheDocument(); // déjà dans les boîtes
});
