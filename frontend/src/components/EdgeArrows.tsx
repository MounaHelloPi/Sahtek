import type { Zone } from './ZoneBar';

const ORDER: { zone: Zone; name: string }[] = [
  { zone: 'entree', name: 'Entrée' },
  { zone: 'vitrine', name: 'Vitrine' },
  { zone: 'caisse', name: 'Caisse' },
];

interface Props {
  zone: Zone;
  /** Mêmes verrous que le sélecteur de zone (ex. la caisse tant que le plateau est vide). */
  disabled: Partial<Record<Zone, string>>;
  onPick: (zone: Zone) => void;
}

/**
 * Flèches de bord (FR-1a) : zone voisine à gauche et à droite, en complément du sélecteur.
 * Pas de flèche là où il n'y a pas de voisine. Une cible verrouillée reste visible, grisée, avec la raison.
 */
export function EdgeArrows({ zone, disabled, onPick }: Props) {
  const index = ORDER.findIndex((z) => z.zone === zone);
  const prev = index > 0 ? ORDER[index - 1] : null;
  const next = index < ORDER.length - 1 ? ORDER[index + 1] : null;
  return (
    <>
      {prev && <Arrow zoneNow={zone} side="prev" target={prev} disabled={disabled[prev.zone]} onPick={onPick} />}
      {next && <Arrow zoneNow={zone} side="next" target={next} disabled={disabled[next.zone]} onPick={onPick} />}
    </>
  );
}

function Arrow({
  side,
  target,
  disabled,
  onPick,
  zoneNow,
}: {
  zoneNow: Zone;
  side: 'prev' | 'next';
  target: { zone: Zone; name: string };
  disabled?: string;
  onPick: (zone: Zone) => void;
}) {
  const label = `${side === 'prev' ? 'Zone précédente' : 'Zone suivante'} : ${target.name}`;
  return (
    <button
      type="button"
      className={`edge-arrow edge-arrow--${side}`}
      data-zone={zoneNow}
      aria-label={label}
      aria-disabled={disabled ? 'true' : undefined}
      title={disabled ?? label}
      onClick={() => {
        if (!disabled) onPick(target.zone);
      }}
    >
      <svg width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
        <path
          d={side === 'prev' ? 'M15 5 L8 12 L15 19' : 'M9 5 L16 12 L9 19'}
          fill="none"
          stroke="currentColor"
          strokeWidth="2.5"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
    </button>
  );
}
