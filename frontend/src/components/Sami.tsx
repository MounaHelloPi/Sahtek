import { Logo } from './Logo';

/**
 * Sami, assistant de commande (FR-46f) : vignette au visage du logo, en bas à gauche de la vitrine.
 * Un clic ouvre ou ferme la discussion (FR-37).
 */
export function Sami({ open, onToggle }: { open: boolean; onToggle: () => void }) {
  return (
    <button
      type="button"
      className="sami"
      aria-expanded={open}
      aria-label="Sami, assistant de commande : ouvrir la discussion"
      title="Discuter avec Sami"
      onClick={onToggle}
    >
      <span className="sami__face">
        <Logo size={34} />
      </span>
      <span className="sami__name">Sami</span>
    </button>
  );
}
