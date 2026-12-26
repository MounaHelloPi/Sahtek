export type Zone = 'entree' | 'vitrine' | 'caisse';
/** Les deux vitrines qui coexistent : portions cuites (boîtes) et prêt à cuisiner (rayon frais). */
export type Shop = 'cuites' | 'frais' | 'gouters';

const ITEMS: { zone: Zone; shop?: Shop; name: string; where: string }[] = [
  { zone: 'entree', name: 'Entrée', where: 'L’entrée' },
  { zone: 'vitrine', shop: 'cuites', name: 'Portions cuites', where: 'La vitrine des portions cuites' },
  { zone: 'vitrine', shop: 'frais', name: 'Prêt à cuisiner', where: 'La vitrine prêt à cuisiner' },
  { zone: 'vitrine', shop: 'gouters', name: 'Goûters healthy', where: 'La vitrine des goûters healthy' },
  { zone: 'caisse', name: 'Caisse', where: 'La caisse' },
];

interface Props {
  zone: Zone;
  shop: Shop;
  /** Zones inaccessibles pour l'instant (ex. la caisse tant que le plateau est vide). */
  disabled: Partial<Record<Zone, string>>;
  onPick: (zone: Zone, shop?: Shop) => void;
}

/** Menu unique de l'en-tête (FR-1a) : les zones et les deux vitrines, et le libellé « Tu regardes : … » (lecteurs d'écran). */
export function ZoneBar({ zone, shop, disabled, onPick }: Props) {
  const isCurrent = (item: (typeof ITEMS)[number]) => item.zone === zone && (item.shop === undefined || item.shop === shop);
  const current = ITEMS.find(isCurrent)!;
  return (
    <div className="zones">
      <div className="zones__pill" role="group" aria-label="Zone du resto">
        {ITEMS.map((item) => {
          const reason = disabled[item.zone];
          return (
            <button
              key={item.name}
              type="button"
              className="zones__btn"
              aria-current={isCurrent(item) ? 'true' : undefined}
              aria-disabled={reason ? 'true' : undefined}
              title={reason}
              onClick={() => {
                if (!reason && !isCurrent(item)) onPick(item.zone, item.shop);
              }}
            >
              {item.name}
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
