/**
 * Plateau = file de boîtes (FR-31). Logique pure, sans React : chaque action renvoie un nouvel état.
 * Les boîtes sont rangées par ordre de création ; la plus ancienne est la plus proche de la caisse.
 * Les quantités ne concernent que le plateau du client, jamais le stock (CLAUDE.md règle 8).
 */

import { splitKey } from './variants';

export interface Line {
  /** Clé de la ligne : identifiant de la portion, suivi de « #variante » si le client en a choisi une (voir variants.ts). */
  portionId: string;
  quantity: number;
}

export interface Box {
  id: number;
  name: string;
  lines: Line[];
  /** Terminée et mise au chariot (chariot unique, Mouna 24 déc.). */
  carted?: boolean;
  /** Ordre d'arrivée au chariot : la dernière boîte posée se range après les autres. */
  cartOrder?: number;
}

export interface Tray {
  boxes: Box[];
  activeId: number | null;
  nextId: number;
}

/** Au départ : une seule boîte vide sur le tapis (FR-42, « Nouvelle commande »). */
export function emptyTray(): Tray {
  return { boxes: [{ id: 1, name: '', lines: [] }], activeId: 1, nextId: 2 };
}

/** Prend une boîte vide sur la pile ; elle devient la boîte active (FR-46a). */
export function takeBox(tray: Tray): Tray {
  const box: Box = { id: tray.nextId, name: '', lines: [] };
  return { boxes: [...tray.boxes, box], activeId: box.id, nextId: tray.nextId + 1 };
}

/** La boîte la plus récente encore sur le tapis (pas au chariot), ou aucune. */
function latestOnBelt(boxes: Box[]): number | null {
  return boxes.filter((b) => !b.carted).at(-1)?.id ?? null;
}

/**
 * Met la boîte (remplie) au chariot. Aucune boîte vide n'est ajoutée (Mouna, 25 déc. 2026) : la suivante vient de la
 * pile ou du premier « + Ajouter ». Sur téléphone, `prepareNext` garde l'ancien enchaînement : une boîte vide est prête.
 */
export function cartBox(tray: Tray, boxId: number, prepareNext = false): Tray {
  const box = tray.boxes.find((b) => b.id === boxId);
  if (!box || box.lines.length === 0) return tray;
  const cartOrder = Math.max(0, ...tray.boxes.map((b) => (b.carted ? (b.cartOrder ?? 0) : 0))) + 1;
  const marked = updateBox(tray, boxId, (b) => ({ ...b, carted: true, cartOrder }));
  const empty = marked.boxes.find((b) => b.lines.length === 0);
  if (empty) return { ...marked, activeId: empty.id };
  return prepareNext ? takeBox(marked) : { ...marked, activeId: latestOnBelt(marked.boxes) };
}

/** Reprend une boîte du chariot : elle revient sur le tapis et redevient la boîte active. */
export function uncartBox(tray: Tray, boxId: number): Tray {
  return selectBox(updateBox(tray, boxId, (b) => ({ ...b, carted: false })), boxId);
}

export function selectBox(tray: Tray, boxId: number): Tray {
  return tray.boxes.some((b) => b.id === boxId) ? { ...tray, activeId: boxId } : tray;
}

export function renameBox(tray: Tray, boxId: number, name: string): Tray {
  return updateBox(tray, boxId, (b) => ({ ...b, name }));
}

/** Ajoute une portion à la boîte donnée, ou à la boîte active ; sans boîte, en prend une. */
export function addPortion(tray: Tray, portionId: string, boxId?: number): Tray {
  let current = tray;
  let target = boxId ?? current.activeId;
  if (target === null || !current.boxes.some((b) => b.id === target)) {
    current = takeBox(current);
    target = current.activeId!;
  }
  return updateBox(current, target, (b) => ({ ...b, lines: setQuantity(b.lines, portionId, quantityIn(b, portionId) + 1) }));
}

/** Une portion de moins ; à zéro, la ligne disparaît. */
export function decrement(tray: Tray, boxId: number, portionId: string): Tray {
  return updateBox(tray, boxId, (b) => ({ ...b, lines: setQuantity(b.lines, portionId, quantityIn(b, portionId) - 1) }));
}

export function removeLine(tray: Tray, boxId: number, portionId: string): Tray {
  return updateBox(tray, boxId, (b) => ({ ...b, lines: setQuantity(b.lines, portionId, 0) }));
}

/** Déplace une portion (une seule) d'une boîte vers une autre. */
export function movePortion(tray: Tray, fromId: number, toId: number, portionId: string): Tray {
  const from = tray.boxes.find((b) => b.id === fromId);
  if (fromId === toId || !from || quantityIn(from, portionId) === 0 || !tray.boxes.some((b) => b.id === toId)) {
    return tray;
  }
  return addPortion(decrement(tray, fromId, portionId), portionId, toId);
}

export function clearBox(tray: Tray, boxId: number): Tray {
  return updateBox(tray, boxId, (b) => ({ ...b, lines: [] }));
}

/** Supprime une boîte ; si c'était la boîte active, la plus récente des autres le devient. */
export function deleteBox(tray: Tray, boxId: number): Tray {
  const boxes = tray.boxes.filter((b) => b.id !== boxId);
  const activeId = tray.activeId === boxId ? latestOnBelt(boxes) : tray.activeId;
  return { ...tray, boxes, activeId };
}

/** Au passage en caisse, les boîtes vides disparaissent (FR-31). Une boîte active supprimée passe à la plus récente. */
export function removeEmptyBoxes(tray: Tray): Tray {
  const boxes = tray.boxes.filter((b) => b.lines.length > 0);
  if (boxes.length === tray.boxes.length) return tray;
  const activeId = boxes.some((b) => b.id === tray.activeId) ? tray.activeId : latestOnBelt(boxes);
  return { ...tray, boxes, activeId };
}

export function quantityIn(box: Box, portionId: string): number {
  return box.lines.find((l) => l.portionId === portionId)?.quantity ?? 0;
}

export function portionCount(box: Box): number {
  return box.lines.reduce((sum, l) => sum + l.quantity, 0);
}

/** Total par portion sur toutes les boîtes (pastille « ×n » des cartes). */
export function countsByPortion(tray: Tray): Record<string, number> {
  const counts: Record<string, number> = {};
  for (const box of tray.boxes) {
    for (const line of box.lines) {
      const id = splitKey(line.portionId).id;
      counts[id] = (counts[id] ?? 0) + line.quantity;
    }
  }
  return counts;
}

/** « Boîte 2 », ou « Sonia (boîte 2) » si elle a un nom. Numéro = rang sur le tapis. */
export function boxLabel(tray: Tray, boxId: number): string {
  const index = tray.boxes.findIndex((b) => b.id === boxId);
  const box = tray.boxes[index];
  if (!box) return '';
  const name = box.name.trim();
  return name ? `${name} (boîte ${index + 1})` : `Boîte ${index + 1}`;
}

/** Somme des portions en millimes, pour éviter les erreurs d'arrondi des flottants. */
export function portionsTotal(tray: Tray, priceOf: (portionId: string) => number): number {
  let millimes = 0;
  for (const box of tray.boxes) {
    for (const line of box.lines) {
      millimes += Math.round(priceOf(line.portionId) * 1000) * line.quantity;
    }
  }
  return millimes / 1000;
}

export function boxTotal(box: Box, priceOf: (portionId: string) => number): number {
  return portionsTotal({ boxes: [box], activeId: box.id, nextId: box.id + 1 }, priceOf);
}

function setQuantity(lines: Line[], portionId: string, quantity: number): Line[] {
  if (quantity <= 0) return lines.filter((l) => l.portionId !== portionId);
  if (lines.some((l) => l.portionId === portionId)) {
    return lines.map((l) => (l.portionId === portionId ? { ...l, quantity } : l));
  }
  return [...lines, { portionId, quantity }];
}

function updateBox(tray: Tray, boxId: number, change: (box: Box) => Box): Tray {
  if (!tray.boxes.some((b) => b.id === boxId)) return tray;
  return { ...tray, boxes: tray.boxes.map((b) => (b.id === boxId ? change(b) : b)) };
}
