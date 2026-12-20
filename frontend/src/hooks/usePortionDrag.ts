import { useCallback, useEffect, useRef, useState, type PointerEvent as ReactPointerEvent } from 'react';
import type { Portion } from '../catalog';

/** Où l'on peut lâcher une portion : une boîte du tapis, ou la pile (nouvelle boîte). */
export type DropTarget = { kind: 'box'; boxId: number } | { kind: 'pile' };

export interface DragState {
  portion: Portion;
  x: number;
  y: number;
  over: DropTarget | null;
}

interface Callbacks {
  onDrop: (portion: Portion, target: DropTarget) => void;
  onMiss: (portion: Portion, point: { x: number; y: number }, card: HTMLElement) => void;
}

/** Distance en pixels avant qu'un appui devienne un glisser (en dessous, c'est un clic). */
const DRAG_THRESHOLD = 6;
/** Après un glisser, le clic que le navigateur envoie ensuite sur la carte est ignoré. */
const CLICK_GUARD_MS = 350;

/** Lit la cible de dépôt sous le pointeur grâce à l'attribut data-drop (« box:3 » ou « pile »). */
export function dropTargetAt(x: number, y: number): DropTarget | null {
  const element = document.elementFromPoint?.(x, y);
  const zone = element?.closest<HTMLElement>('[data-drop]');
  const value = zone?.dataset.drop;
  if (value === 'pile') return { kind: 'pile' };
  if (value?.startsWith('box:')) return { kind: 'box', boxId: Number(value.slice(4)) };
  return null;
}

/**
 * Glisser-déposer d'une portion (FR-46c), à la souris ou au stylet. Au doigt, rien ne démarre :
 * la grille garde son défilement et une touche sur la carte ajoute la portion (FR-46).
 */
export function usePortionDrag({ onDrop, onMiss }: Callbacks) {
  const [drag, setDrag] = useState<DragState | null>(null);
  const pending = useRef<{ portion: Portion; card: HTMLElement; x0: number; y0: number; started: boolean } | null>(null);
  const latest = useRef<DragState | null>(null);
  const frame = useRef(0);
  const lastDragEnd = useRef(0);
  const callbacks = useRef<Callbacks>({ onDrop, onMiss });
  const listeners = useRef<{ move: (e: PointerEvent) => void; up: (e: PointerEvent) => void; key: (e: KeyboardEvent) => void } | null>(null);

  useEffect(() => {
    callbacks.current = { onDrop, onMiss };
  }, [onDrop, onMiss]);

  const stop = useCallback(() => {
    const l = listeners.current;
    if (l) {
      window.removeEventListener('pointermove', l.move);
      window.removeEventListener('pointerup', l.up);
      window.removeEventListener('pointercancel', l.up);
      window.removeEventListener('keydown', l.key);
    }
    listeners.current = null;
    cancelAnimationFrame(frame.current);
    frame.current = 0;
  }, []);

  useEffect(() => stop, [stop]);

  const finish = useCallback(
    (point: { x: number; y: number } | null, cancelled: boolean) => {
      const p = pending.current;
      pending.current = null;
      stop();
      if (!p || !p.started) return;
      lastDragEnd.current = Date.now();
      const state = latest.current;
      latest.current = null;
      setDrag(null);
      const at = point ?? (state ? { x: state.x, y: state.y } : { x: p.x0, y: p.y0 });
      const target = cancelled ? null : dropTargetAt(at.x, at.y);
      if (target) callbacks.current.onDrop(p.portion, target);
      else callbacks.current.onMiss(p.portion, at, p.card);
    },
    [stop],
  );

  const startDrag = useCallback(
    (event: ReactPointerEvent<HTMLElement>, portion: Portion) => {
      if (event.button !== 0 || event.pointerType === 'touch' || !portion.available) return;
      stop();
      pending.current = { portion, card: event.currentTarget, x0: event.clientX, y0: event.clientY, started: false };

      const move = (e: PointerEvent) => {
        const p = pending.current;
        if (!p) return;
        if (!p.started) {
          if (Math.hypot(e.clientX - p.x0, e.clientY - p.y0) < DRAG_THRESHOLD) return;
          p.started = true;
        }
        e.preventDefault();
        latest.current = { portion: p.portion, x: e.clientX, y: e.clientY, over: dropTargetAt(e.clientX, e.clientY) };
        if (!frame.current) {
          frame.current = requestAnimationFrame(() => {
            frame.current = 0;
            setDrag(latest.current);
          });
        }
      };
      const up = (e: PointerEvent) => finish({ x: e.clientX, y: e.clientY }, e.type === 'pointercancel');
      const key = (e: KeyboardEvent) => {
        if (e.key === 'Escape' && pending.current?.started) finish(null, true);
      };
      listeners.current = { move, up, key };
      window.addEventListener('pointermove', move);
      window.addEventListener('pointerup', up);
      window.addEventListener('pointercancel', up);
      window.addEventListener('keydown', key);
    },
    [finish, stop],
  );

  /** Vrai si un clic arrive juste après un glisser : il ne doit pas ajouter la portion une 2e fois. */
  const isClickAfterDrag = useCallback(() => Date.now() - lastDragEnd.current < CLICK_GUARD_MS, []);

  return { drag, startDrag, isClickAfterDrag };
}
