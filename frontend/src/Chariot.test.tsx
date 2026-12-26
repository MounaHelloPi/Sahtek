import { render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { Chariot } from './components/Chariot';

describe('chariot unique', () => {
  it('liste les boîtes de portions cuites avec les sachets, un seul total et un seul bouton', () => {
    const meal = { id: 'm1', aisle: 'poulet', name: 'Émincés de poulet marinés', description: '', price: 11, storage: 'FRAIS' as const, shelfLifeDays: 2, cookMinutes: 12, available: true };
    render(
      <Chariot
        lines={[{ meal, key: 'm1', unit: 11, quantity: 2, total: 22 }]}
        boxes={[{ id: 1, label: 'Boîte 1', portions: 3, subtotal: 9.6 }]}
        total={22}
        max={12}
        open={false}
        onClose={vi.fn()}
        onIncrement={vi.fn()}
        onDecrement={vi.fn()}
        onCheckout={vi.fn()}
      />,
    );
    expect(screen.getByText(/Boîte 1 · 3 portions/)).toBeInTheDocument();
    expect(screen.getByText('31,60 DT')).toBeInTheDocument();
    expect(screen.getByText('compris dans les boîtes')).toBeInTheDocument();
    expect(screen.queryByText(/livraison/i)).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Commander ce chariot' })).toBeEnabled();
  });
});
