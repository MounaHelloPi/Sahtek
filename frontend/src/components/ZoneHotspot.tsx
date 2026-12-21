import type { Zone } from './ZoneBar';

interface Props {
  /** Zone où mène la pastille ; elle est posée dans la scène de la zone voisine (FR-1b). */
  target: Exclude<Zone, 'entree'>;
  /** Raison du verrou (ex. « Plateau vide ») : la pastille reste visible, grisée, et n'agit pas. */
  disabled?: string;
  onPick: (zone: Zone) => void;
}

const SPOTS = {
  vitrine: { title: 'La vitrine', hint: 'compose ton plateau', label: 'Aller à la vitrine : compose ton plateau' },
  caisse: { title: 'Caisse', hint: 'paie', label: 'Aller à la caisse : payer' },
} as const;

/**
 * Hotspot de la scène (FR-1b) : pastille libellée posée sur le décor, en pourcentage de la largeur
 * de la zone. C'est un vrai bouton, donc atteignable au clavier (FR-1f). Le libellé suffit à
 * comprendre : jamais d'étoile, de récompense ni d'incitation.
 */
export function ZoneHotspot({ target, disabled, onPick }: Props) {
  const spot = SPOTS[target];
  return (
    <button
      type="button"
      className={`hotspot hotspot--zone hotspot--to-${target}`}
      aria-label={spot.label}
      aria-disabled={disabled ? 'true' : undefined}
      title={disabled ?? spot.label}
      onClick={() => {
        if (!disabled) onPick(target);
      }}
    >
      <span className="hotspot__label">
        <b>{spot.title}</b>
        <span>· {spot.hint}</span>
        {disabled && <span className="hotspot__lock">({disabled})</span>}
      </span>
    </button>
  );
}
