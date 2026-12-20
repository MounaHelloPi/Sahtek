import { Logo } from './Logo';

/**
 * Sami, assistant de commande (FR-46f) : vignette au visage du logo, en bas à gauche de la vitrine.
 * Provisoire : la discussion (FR-37, FR-40) est la tranche 5 ; sans elle, la vignette est affichée mais
 * inactive, pour ne pas laisser croire qu'un clic ouvre quelque chose.
 */
export function Sami() {
  return (
    <button
      type="button"
      className="sami"
      disabled
      aria-label="Sami, assistant de commande : discussion bientôt disponible"
      title="Discussion bientôt disponible"
    >
      <span className="sami__face">
        <Logo size={34} />
      </span>
      <span className="sami__name">Sami</span>
    </button>
  );
}
