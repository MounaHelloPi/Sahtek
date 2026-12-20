import { useCallback, useEffect, useRef, useState } from 'react';
import { emptyTray, type Tray } from '../tray';

/** Durée du bandeau « … · Annuler » (SPEC FR-46e). */
export const UNDO_MS = 8000;

export interface Undo {
  label: string;
  previous: Tray;
}

/**
 * État du plateau. `apply` change le plateau sans retour possible (ajout, choix de boîte) ;
 * `applyUndoable` garde l'état d'avant et affiche « label · Annuler » pendant 8 s.
 */
export function useTray() {
  const [tray, setTray] = useState<Tray>(emptyTray);
  const [undo, setUndo] = useState<Undo | null>(null);
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  const dismissUndo = useCallback(() => {
    clearTimeout(timer.current);
    setUndo(null);
  }, []);

  useEffect(() => () => clearTimeout(timer.current), []);

  const apply = useCallback((change: (tray: Tray) => Tray) => {
    setTray((current) => change(current));
  }, []);

  const applyUndoable = useCallback(
    (change: (tray: Tray) => Tray, label: string) => {
      const next = change(tray);
      if (next === tray) return;
      clearTimeout(timer.current);
      setUndo({ label, previous: tray });
      setTray(next);
      timer.current = setTimeout(() => setUndo(null), UNDO_MS);
    },
    [tray],
  );

  const undoLast = useCallback(() => {
    if (!undo) return;
    setTray(undo.previous);
    dismissUndo();
  }, [undo, dismissUndo]);

  return { tray, apply, applyUndoable, undo, undoLast, dismissUndo };
}
