export type Zone = 'entree' | 'vitrine' | 'caisse';

const ZONES: { zone: Zone; name: string; where: string }[] = [
  { zone: 'entree', name: 'Entrée', where: 'L’entrée' },
  { zone: 'vitrine', name: 'Vitrine', where: 'La vitrine' },
  { zone: 'caisse', name: 'Caisse', where: 'La caisse' },
];

interface Props {
  zone: Zone;
  /** Zones inaccessibles pour l'instant (ex. la caisse tant que le plateau est vide). */
  disabled: Partial<Record<Zone, string>>;
  onPick: (zone: Zone) => void;
}

/** Sélecteur de zone (pastille segmentée) et libellé « Tu regardes : … » (FR-1a). */
export function ZoneBar({ zone, disabled, onPick }: Props) {
  const current = ZONES.find((z) => z.zone === zone)!;
  return (
    <div className="zones">
      <div className="zones__pill" role="group" aria-label="Zone du resto">
        {ZONES.map(({ zone: id, name }) => {
          const reason = disabled[id];
          return (
            <button
              key={id}
              type="button"
              className="zones__btn"
              aria-current={id === zone ? 'true' : undefined}
              aria-disabled={reason ? 'true' : undefined}
              title={reason}
              onClick={() => {
                if (!reason && id !== zone) onPick(id);
              }}
            >
              {name}
            </button>
          );
        })}
      </div>
      <span className="zones__where visually-hidden">
        Tu regardes : <b>{current.where}</b>
      </span>
    </div>
  );
}
