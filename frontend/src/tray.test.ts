import { describe, expect, it } from 'vitest';
import {
  addPortion,
  boxLabel,
  cartBox,
  clearBox,
  countsByPortion,
  decrement,
  deleteBox,
  emptyTray,
  movePortion,
  portionsTotal,
  quantityIn,
  removeEmptyBoxes,
  removeLine,
  renameBox,
  selectBox,
  takeBox,
  uncartBox,
} from './tray';

const prices: Record<string, number> = { escalope: 6.5, boulgour: 2, mechouia: 3 };
const priceOf = (id: string) => prices[id];

describe('plateau', () => {
  it('commence avec une seule boîte vide, active', () => {
    const tray = emptyTray();
    expect(tray.boxes).toHaveLength(1);
    expect(tray.activeId).toBe(tray.boxes[0].id);
  });

  it('prend une boîte sur la pile et la rend active, la plus ancienne restant en tête', () => {
    const tray = takeBox(emptyTray());
    expect(tray.boxes.map((b) => b.id)).toEqual([1, 2]);
    expect(tray.activeId).toBe(2);
  });

  it('ajoute dans la boîte active, ou dans la boîte donnée', () => {
    let tray = takeBox(emptyTray());
    tray = addPortion(tray, 'escalope');
    tray = addPortion(tray, 'escalope');
    tray = addPortion(tray, 'boulgour', 1);
    expect(quantityIn(tray.boxes[1], 'escalope')).toBe(2);
    expect(quantityIn(tray.boxes[0], 'boulgour')).toBe(1);
    expect(countsByPortion(tray)).toEqual({ escalope: 2, boulgour: 1 });
  });

  it('prend une boîte si le plateau n’en a plus', () => {
    const tray = addPortion(deleteBox(emptyTray(), 1), 'mechouia');
    expect(tray.boxes).toHaveLength(1);
    expect(quantityIn(tray.boxes[0], 'mechouia')).toBe(1);
  });

  it('retire une portion, puis la ligne quand elle tombe à zéro', () => {
    let tray = addPortion(addPortion(emptyTray(), 'escalope'), 'escalope');
    tray = decrement(tray, 1, 'escalope');
    expect(quantityIn(tray.boxes[0], 'escalope')).toBe(1);
    tray = decrement(tray, 1, 'escalope');
    expect(tray.boxes[0].lines).toEqual([]);
  });

  it('retire une ligne entière et vide une boîte', () => {
    let tray = addPortion(addPortion(addPortion(emptyTray(), 'escalope'), 'escalope'), 'boulgour');
    tray = removeLine(tray, 1, 'escalope');
    expect(tray.boxes[0].lines).toEqual([{ portionId: 'boulgour', quantity: 1 }]);
    expect(clearBox(tray, 1).boxes[0].lines).toEqual([]);
  });

  it('déplace une seule portion vers une autre boîte', () => {
    let tray = takeBox(addPortion(addPortion(emptyTray(), 'escalope'), 'escalope'));
    tray = movePortion(tray, 1, 2, 'escalope');
    expect(quantityIn(tray.boxes[0], 'escalope')).toBe(1);
    expect(quantityIn(tray.boxes[1], 'escalope')).toBe(1);
    expect(movePortion(tray, 1, 1, 'escalope')).toBe(tray);
    expect(movePortion(tray, 1, 2, 'boulgour')).toBe(tray);
  });

  it('supprime une boîte et donne la main à la plus récente des autres', () => {
    let tray = takeBox(takeBox(emptyTray()));
    tray = deleteBox(tray, 3);
    expect(tray.boxes.map((b) => b.id)).toEqual([1, 2]);
    expect(tray.activeId).toBe(2);
    expect(deleteBox(selectBox(tray, 1), 2).activeId).toBe(1);
  });

  it('nomme les boîtes par leur rang, avec le prénom s’il y en a un', () => {
    let tray = takeBox(emptyTray());
    tray = renameBox(tray, 2, '  Sonia ');
    expect(boxLabel(tray, 1)).toBe('Boîte 1');
    expect(boxLabel(tray, 2)).toBe('Sonia (boîte 2)');
    expect(boxLabel(deleteBox(tray, 1), 2)).toBe('Sonia (boîte 1)');
  });

  it('additionne les portions en millimes, sans erreur d’arrondi', () => {
    let tray = addPortion(addPortion(emptyTray(), 'escalope'), 'mechouia');
    tray = addPortion(takeBox(tray), 'boulgour');
    expect(portionsTotal(tray, priceOf)).toBe(11.5);
    expect(portionsTotal(addPortion(emptyTray(), 'x'), () => 0.1 + 0.2)).toBe(0.3);
  });
});

describe('boîte au chariot', () => {
  const filled = addPortion(emptyTray(), 'poulet');

  it('quitte le tapis sans ajouter de boîte vide', () => {
    const tray = cartBox(filled, 1);
    expect(tray.boxes).toHaveLength(1);
    expect(tray.activeId).toBeNull();
    expect(addPortion(tray, 'houmous').boxes.map((b) => b.lines.length)).toEqual([1, 1]);
  });

  it('prépare la suivante sur téléphone', () => {
    expect(cartBox(filled, 1, true)).toMatchObject({ activeId: 2, boxes: [{ carted: true }, { lines: [] }] });
  });

  it('ne redevient active que si elle revient sur le tapis', () => {
    const carted = cartBox(filled, 1);
    expect(removeEmptyBoxes(takeBox(carted)).activeId).toBeNull();
    expect(uncartBox(carted, 1)).toMatchObject({ activeId: 1, boxes: [{ carted: false }] });
  });
});
