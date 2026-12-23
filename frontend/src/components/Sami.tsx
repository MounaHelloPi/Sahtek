import { Logo } from './Logo';

/**
 * Sami, assistant de commande (FR-46f) : vignette au visage du logo, en bas à gauche de la vitrine.
 * Un clic ouvre ou ferme la discussion (FR-37).
 */
export function Sami({ open, unavailable = false, onToggle }: { open: boolean; unavailable?: boolean; onToggle: () => void }) {
  return (
    <button
      type="button"
      className={unavailable ? 'sami sami--down' : 'sami'}
      aria-expanded={open}
      aria-label={`Sami, assistant de commande : ouvrir la discussion${unavailable ? ' (indisponible pour le moment)' : ''}`}
      title={unavailable ? 'Sami est indisponible pour le moment' : 'Discuter avec Sami'}
      onClick={onToggle}
    >
      <span className="sami__face">
        <Logo size={34} />
      </span>
      <span className="sami__name">{unavailable ? 'Sami (indisponible)' : 'Sami'}</span>
    </button>
  );
}
