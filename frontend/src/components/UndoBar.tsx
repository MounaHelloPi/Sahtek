/** Bandeau « … · Annuler » au-dessus du tapis (FR-46e). Sa durée est gérée par useTray. */
export function UndoBar({ label, onUndo, onDismiss }: { label: string; onUndo: () => void; onDismiss: () => void }) {
  return (
    <div className="undo" role="status">
      <span>{label}</span>
      <button type="button" className="undo__action" onClick={onUndo}>
        Annuler
      </button>
      <button type="button" className="undo__close" aria-label="Fermer ce message" onClick={onDismiss}>
        ×
      </button>
    </div>
  );
}
