import { apiUrl } from './config';
import { addPortion, decrement, deleteBox, emptyTray, quantityIn, takeBox, type Tray } from './tray';

/**
 * Sami (FR-35, FR-37) côté navigateur : contexte envoyé au serveur, propositions reçues, application après
 * confirmation. Logique pure, sans React. Le serveur ne renvoie jamais de stock : rien ici n'en affiche.
 */

export interface SamiItem {
  portionId: string;
  quantity: number;
}

export interface SamiBox {
  items: SamiItem[];
}

export type SamiKind = 'NEW_BOXES' | 'ADD_ITEM' | 'REMOVE_ITEM' | 'DELETE_BOX' | 'CLEAR';

/** box : numéro 1-based, null = boîte active. */
export interface SamiAction {
  kind: SamiKind;
  box: number | null;
  item: SamiItem | null;
  boxes: SamiBox[];
}

/** Portion proposée dans une question. `available` est la disponibilité publique, jamais un stock (règle 8). */
export interface SamiOption {
  portionId: string;
  name: string;
  available: boolean;
}

/** Question de confirmation (FR-47) : le client répond, sa réponse est un vote sur le lexique. */
export interface SamiQuestion {
  word: string;
  options: SamiOption[];
  confidence: number;
}

export interface SamiReply {
  actions: SamiAction[];
  messages: string[];
  questions: SamiQuestion[];
}

/** Trop de messages à Sami pour cette session : la vitrine reste utilisable (FR-40). */
export class SamiBusyError extends Error {}

export type SamiAnswer = 'YES' | 'NO' | 'OTHER' | 'NONE';

export interface SamiContext {
  boxCount: number;
  activeBox: number;
  boxNames: string[];
  boxItems: string[][];
}

/** Ce que Sami sait du plateau : nombre de boîtes, boîte active, noms et portions de chaque boîte. */
export function samiContext(tray: Tray): SamiContext {
  return {
    boxCount: tray.boxes.length,
    activeBox: tray.boxes.findIndex((b) => b.id === tray.activeId) + 1,
    boxNames: tray.boxes.map((b) => b.name),
    boxItems: tray.boxes.map((b) => b.lines.filter((l) => l.quantity > 0).map((l) => l.portionId)),
  };
}

function activeBoxIsEmpty(tray: Tray): boolean {
  const active = tray.boxes.find((b) => b.id === tray.activeId);
  return !!active && active.lines.every((l) => l.quantity <= 0);
}

function boxIdAt(tray: Tray, box: number | null): number | null {
  if (box === null) return tray.activeId;
  return tray.boxes[box - 1]?.id ?? null;
}

/** Applique les actions confirmées par le client. Une référence à une boîte absente ne change rien. */
export function applySamiActions(tray: Tray, actions: SamiAction[]): Tray {
  return actions.reduce((t, action) => applyOne(t, action), tray);
}

function applyOne(tray: Tray, action: SamiAction): Tray {
  switch (action.kind) {
    case 'NEW_BOXES':
      return action.boxes.reduce((t, box) => {
        // La boîte active encore vide (celle du départ) est réutilisée au lieu d'en laisser une vide derrière.
        let next = activeBoxIsEmpty(t) ? t : takeBox(t);
        const id = next.activeId;
        for (const item of box.items) {
          for (let i = 0; i < item.quantity; i += 1) next = addPortion(next, item.portionId, id ?? undefined);
        }
        return next;
      }, tray);
    case 'ADD_ITEM': {
      if (!action.item) return tray;
      const id = boxIdAt(tray, action.box);
      let next = tray;
      for (let i = 0; i < action.item.quantity; i += 1) next = addPortion(next, action.item.portionId, id ?? undefined);
      return next;
    }
    case 'REMOVE_ITEM': {
      if (!action.item) return tray;
      const id = boxIdAt(tray, action.box);
      const box = tray.boxes.find((b) => b.id === id);
      if (!box || id === null) return tray;
      const times = Math.min(action.item.quantity, quantityIn(box, action.item.portionId));
      let next = tray;
      for (let i = 0; i < times; i += 1) next = decrement(next, id, action.item.portionId);
      return next;
    }
    case 'DELETE_BOX': {
      const id = boxIdAt(tray, action.box);
      return id === null ? tray : deleteBox(tray, id);
    }
    case 'CLEAR':
      return emptyTray();
    default:
      return tray;
  }
}

/** Réponse HTTP d'erreur du serveur : 400 = message refusé (trop long ou vide), le reste = Sami indisponible. */
export class SamiHttpError extends Error {
  readonly status: number;

  constructor(status: number) {
    super(`Sami indisponible (HTTP ${status})`);
    this.status = status;
  }
}

/** POST /api/assistant/parse : lit la phrase, renvoie une proposition (rien n'est écrit côté serveur). */
export async function parseWithSami(text: string, tray: Tray, signal?: AbortSignal): Promise<SamiReply> {
  const response = await fetch(apiUrl('/api/assistant/parse'), {
    method: 'POST',
    signal,
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ text, ...samiContext(tray) }),
  });
  if (response.status === 429) {
    const body = (await response.json().catch(() => ({}))) as { message?: string };
    throw new SamiBusyError(body.message ?? 'Reviens dans une minute.');
  }
  if (!response.ok) {
    throw new SamiHttpError(response.status);
  }
  const body = (await response.json()) as Partial<SamiReply>;
  return { actions: body.actions ?? [], messages: body.messages ?? [], questions: body.questions ?? [] };
}

/**
 * POST /api/assistant/answer : la réponse du client à une question devient un vote sur le lexique de Sami.
 * Seul le mot isolé est envoyé, jamais la phrase. Une erreur ne bloque jamais la commande : on l'ignore.
 */
export async function sendAnswer(
  tray: Tray,
  question: SamiQuestion,
  answer: SamiAnswer,
  chosenPortionId?: string,
): Promise<void> {
  try {
    await fetch(apiUrl('/api/assistant/answer'), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({
        word: question.word,
        answer,
        portionId: question.options[0]?.portionId ?? null,
        chosenPortionId: chosenPortionId ?? null,
        offered: question.options.map((o) => o.portionId),
        boxNames: tray.boxes.map((b) => b.name),
      }),
    });
  } catch {
    /* le vote est un bonus : la commande continue sans lui */
  }
}

/** Remplace le mot incertain de la phrase par le nom de la portion choisie, pour relire la phrase entière. */
export function rewriteWith(text: string, word: string, portionName: string): string {
  const plain = text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
  const escaped = word.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  return plain.replace(new RegExp(`(^|[^a-z0-9])${escaped}(?![a-z0-9])`, 'g'), `$1${portionName}`);
}

/** Résumé lisible d'une proposition, pour le fil de discussion (boîte par boîte, avec les noms). */
export function describeActions(tray: Tray, actions: SamiAction[], nameOf: (id: string) => string): string[] {
  let count = tray.boxes.length;
  // Même règle qu'à l'application : la boîte active encore vide reçoit la première boîte proposée.
  let reuse = activeBoxIsEmpty(tray) ? tray.boxes.findIndex((b) => b.id === tray.activeId) + 1 : 0;
  return actions.map((a) => {
    switch (a.kind) {
      case 'NEW_BOXES':
        return a.boxes
          .map((box) => {
            let label: number;
            if (reuse > 0) {
              label = reuse;
              reuse = 0;
            } else {
              count += 1;
              label = count;
            }
            return `Boîte ${label} : ${box.items.map((i) => `${i.quantity} × ${nameOf(i.portionId)}`).join(', ')}`;
          })
          .join('\n');
      case 'ADD_ITEM':
        return `Ajouter ${a.item?.quantity ?? 1} × ${nameOf(a.item?.portionId ?? '')} ${boxWord(a.box)}`;
      case 'REMOVE_ITEM':
        return `Retirer ${a.item?.quantity ?? 1} × ${nameOf(a.item?.portionId ?? '')} ${boxWord(a.box)}`;
      case 'DELETE_BOX':
        return `Supprimer la boîte ${a.box ?? tray.boxes.length}`;
      case 'CLEAR':
        return 'Vider tout le plateau';
      default:
        return '';
    }
  });
}

function boxWord(box: number | null): string {
  return box === null ? 'dans la boîte active' : `dans la boîte ${box}`;
}
