import { describe, expect, it } from 'vitest';
import { applySamiActions, describeActions, rewriteWith, samiContext, type SamiAction } from './sami';
import { addPortion, emptyTray, type Tray } from './tray';

const name = (id: string) => ({ escalope: 'Escalope grillée', mechouia: 'Salade méchouia' })[id] ?? id;

function trayWithTwoBoxes(): Tray {
  // boîte 1 : 1 escalope ; boîte 2 (active) : 1 méchouia
  const first = addPortion(emptyTray(), 'escalope');
  return addPortion({ ...first, boxes: [...first.boxes, { id: 2, name: 'Sonia', lines: [] }], nextId: 3, activeId: 2 }, 'mechouia', 2);
}

describe('samiContext', () => {
  it('décrit le plateau sans aucune quantité de stock', () => {
    const ctx = samiContext(trayWithTwoBoxes());
    expect(ctx).toEqual({
      boxCount: 2,
      activeBox: 2,
      boxNames: ['', 'Sonia'],
      boxItems: [['escalope'], ['mechouia']],
    });
  });
});

describe('applySamiActions', () => {
  it('ajoute des boîtes avec leurs portions, sans toucher aux boîtes existantes', () => {
    const actions: SamiAction[] = [
      { kind: 'NEW_BOXES', box: null, item: null, boxes: [
        { items: [{ portionId: 'escalope', quantity: 1 }, { portionId: 'mechouia', quantity: 1 }] },
        { items: [{ portionId: 'escalope', quantity: 1 }, { portionId: 'mechouia', quantity: 1 }] },
      ] },
    ];
    const next = applySamiActions(trayWithTwoBoxes(), actions);
    expect(next.boxes).toHaveLength(4);
    expect(next.boxes[2].lines).toEqual([
      { portionId: 'escalope', quantity: 1 },
      { portionId: 'mechouia', quantity: 1 },
    ]);
    expect(next.boxes[0].lines).toEqual([{ portionId: 'escalope', quantity: 1 }]);
  });

  it('retire une portion de la boîte demandée, sans dépasser ce qu’elle contient', () => {
    const actions: SamiAction[] = [
      { kind: 'REMOVE_ITEM', box: 2, item: { portionId: 'mechouia', quantity: 3 }, boxes: [] },
    ];
    const next = applySamiActions(trayWithTwoBoxes(), actions);
    expect(next.boxes[1].lines).toEqual([]);
  });

  it('supprime une boîte désignée par son numéro', () => {
    const actions: SamiAction[] = [{ kind: 'DELETE_BOX', box: 1, item: null, boxes: [] }];
    const next = applySamiActions(trayWithTwoBoxes(), actions);
    expect(next.boxes.map((b) => b.id)).toEqual([2]);
  });

  it('une boîte inexistante ne change rien', () => {
    const tray = trayWithTwoBoxes();
    const actions: SamiAction[] = [{ kind: 'REMOVE_ITEM', box: 9, item: { portionId: 'escalope', quantity: 1 }, boxes: [] }];
    expect(applySamiActions(tray, actions)).toEqual(tray);
  });

  it('vide tout le plateau sur demande', () => {
    const actions: SamiAction[] = [{ kind: 'CLEAR', box: null, item: null, boxes: [] }];
    expect(applySamiActions(trayWithTwoBoxes(), actions)).toEqual(emptyTray());
  });
});

describe('describeActions', () => {
  it('numérote les nouvelles boîtes à la suite de celles du plateau', () => {
    const actions: SamiAction[] = [
      { kind: 'NEW_BOXES', box: null, item: null, boxes: [{ items: [{ portionId: 'escalope', quantity: 1 }] }] },
    ];
    expect(describeActions(trayWithTwoBoxes(), actions, name)).toEqual(['Boîte 3 : 1 × Escalope grillée']);
  });

  it('décrit retraits et suppressions avec les noms du catalogue', () => {
    const actions: SamiAction[] = [
      { kind: 'REMOVE_ITEM', box: 2, item: { portionId: 'mechouia', quantity: 1 }, boxes: [] },
      { kind: 'DELETE_BOX', box: 1, item: null, boxes: [] },
    ];
    expect(describeActions(trayWithTwoBoxes(), actions, name)).toEqual([
      'Retirer 1 × Salade méchouia dans la boîte 2',
      'Supprimer la boîte 1',
    ]);
  });
});

describe('boîte de départ vide', () => {
  const twoBoxes: SamiAction[] = [
    { kind: 'NEW_BOXES', box: null, item: null, boxes: [
      { items: [{ portionId: 'escalope', quantity: 1 }] },
      { items: [{ portionId: 'mechouia', quantity: 1 }] },
    ] },
  ];

  it('réutilise la boîte active encore vide au lieu de la laisser derrière', () => {
    const next = applySamiActions(emptyTray(), twoBoxes);
    expect(next.boxes).toHaveLength(2);
    expect(next.boxes[0].lines).toEqual([{ portionId: 'escalope', quantity: 1 }]);
    expect(next.boxes[1].lines).toEqual([{ portionId: 'mechouia', quantity: 1 }]);
  });

  it('numérote la proposition comme elle sera appliquée (Boîte 1 et Boîte 2)', () => {
    expect(describeActions(emptyTray(), twoBoxes, name)).toEqual([
      'Boîte 1 : 1 × Escalope grillée\nBoîte 2 : 1 × Salade méchouia',
    ]);
  });
});

describe('rewriteWith', () => {
  it('remplace le mot incertain par la portion choisie, sans toucher au reste de la phrase', () => {
    expect(rewriteWith('2 boîtes avec Boulgur et escalope', 'boulgur', 'Boulgour')).toBe('2 boites avec Boulgour et escalope');
  });

  it("ne remplace pas un mot qui n'en est que le début ou la fin", () => {
    expect(rewriteWith('boulgurs et sboulgur', 'boulgur', 'Boulgour')).toBe('boulgurs et sboulgur');
  });

  it('remplace chaque occurrence du mot', () => {
    expect(rewriteWith('boulgur puis boulgur', 'boulgur', 'Riz')).toBe('Riz puis Riz');
  });
});
