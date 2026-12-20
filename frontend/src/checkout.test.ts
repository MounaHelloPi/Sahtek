import { describe, expect, it } from 'vitest';
import { estimatedMinutes, etaLabel, filledBoxes, priceTray, totalLabel, type CheckoutSettings } from './checkout';
import { addPortion, emptyTray, takeBox } from './tray';

const settings: CheckoutSettings = {
  packagingPerBox: 0.6,
  deliveryFee: 4,
  deliveryEstimateMinutes: 30,
  pickupEstimateMinutes: 12,
  orderCutoff: '13:30',
  ordersOpen: true,
};
const prices: Record<string, number> = { escalope: 6.5, boulgour: 2, pain: 0.825 };
const priceOf = (id: string) => prices[id];

describe('priceTray', () => {
  it('compte emballage et livraison pour une boîte', () => {
    const tray = addPortion(addPortion(emptyTray(), 'escalope'), 'boulgour');
    const price = priceTray(tray, priceOf, settings, 'DELIVERY');
    expect(price.boxes[0]).toMatchObject({ portions: 8.5, packaging: 0.6, delivery: 4, subtotal: 13.1 });
    expect(price.total).toBe(13.1);
  });

  it('ne compte aucune livraison à emporter', () => {
    const price = priceTray(addPortion(emptyTray(), 'boulgour'), priceOf, settings, 'PICKUP');
    expect(price.deliveryTotal).toBe(0);
    expect(price.total).toBe(2.6);
  });

  it('ne facture pas les boîtes vides', () => {
    const tray = takeBox(addPortion(emptyTray(), 'boulgour'));
    expect(filledBoxes(tray)).toHaveLength(1);
    expect(priceTray(tray, priceOf, settings, 'PICKUP').total).toBe(2.6);
    expect(priceTray(emptyTray(), priceOf, settings, 'DELIVERY').total).toBe(0);
  });

  it('partage la livraison en millimes, le reste aux premières boîtes, et la somme est exacte', () => {
    let tray = addPortion(emptyTray(), 'pain');
    tray = addPortion(takeBox(tray), 'boulgour');
    tray = addPortion(takeBox(tray), 'pain');
    const price = priceTray(tray, priceOf, settings, 'DELIVERY');
    expect(price.boxes.map((b) => b.delivery)).toEqual([1.334, 1.333, 1.333]);
    expect(price.boxes.reduce((sum, b) => sum + Math.round(b.subtotal * 1000), 0)).toBe(Math.round(price.total * 1000));
  });
});

describe('libellés', () => {
  it('suivent le mode de retrait', () => {
    expect(totalLabel('DELIVERY')).toBe('Total, emballage et livraison inclus');
    expect(totalLabel('PICKUP')).toBe('Total, emballage inclus');
    expect(etaLabel(settings, 'DELIVERY')).toBe('livraison estimée 30 min');
    expect(etaLabel(settings, 'PICKUP')).toBe('retrait estimé 12 min');
    expect(estimatedMinutes(settings, 'PICKUP')).toBe(12);
  });
});
