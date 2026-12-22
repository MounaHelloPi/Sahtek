import type { Zone } from './ZoneBar';

const TABS: { zone: Zone; name: string; icon: string }[] = [
  {
    zone: 'entree',
    name: 'Entrée',
    icon: 'M5 21V9a7 7 0 0 1 14 0v12M3 21h18M12 21v-6',
  },
  { zone: 'vitrine', name: 'Vitrine', icon: 'M3 7h18v10H3zM3 12h18M7 21h10' },
  { zone: 'caisse', name: 'Caisse', icon: 'M4 3h16v9H4zM3 12h18v9H3zM8 16h8' },
];

interface Props {
  zone: Zone;
  /** Même verrous que le sélecteur de zone du bureau (ex. la caisse tant que le plateau est vide). */
  disabled: Partial<Record<Zone, string>>;
  /** Portions dans le plateau : pastille sur « Caisse » (nombre, jamais de stock). */
  portions: number;
  onPick: (zone: Zone) => void;
}

/**
 * Onglets du bas (< 600 px, FR-1a) : le pouce choisit la zone. Chaque onglet a un libellé écrit ;
 * l'onglet de la zone affichée est marqué « page » et souligné, pas seulement coloré.
 */
export function ZoneTabs({ zone, disabled, portions, onPick }: Props) {
  return (
    <nav className="tabs-bottom" aria-label="Zones du resto">
      {TABS.map(({ zone: id, name, icon }) => {
        const reason = disabled[id];
        const count = id === 'caisse' ? portions : 0;
        return (
          <button
            key={id}
            type="button"
            aria-current={id === zone ? 'page' : undefined}
            aria-disabled={reason ? 'true' : undefined}
            aria-label={count > 0 ? `${name}, ${count} ${count > 1 ? 'portions' : 'portion'}` : name}
            title={reason}
            onClick={() => {
              if (!reason && id !== zone) onPick(id);
            }}
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <path d={icon} />
            </svg>
            {name}
            {count > 0 && (
              <span className="tabs-bottom__n" aria-hidden="true">
                {count}
              </span>
            )}
          </button>
        );
      })}
    </nav>
  );
}
