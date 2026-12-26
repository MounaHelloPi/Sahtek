import { useEffect, useState } from 'react';
import type { Shop, Zone } from './ZoneBar';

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
  /** Boutique affichée dans la vitrine, et choix d'une autre : « Vitrine » propose Portions cuites ou Prêt à cuisiner. */
  shop?: Shop;
  onPickShop?: (shop: Shop) => void;
}

/**
 * Onglets du bas (< 600 px, FR-1a) : le pouce choisit la zone. Chaque onglet a un libellé écrit ;
 * l'onglet de la zone affichée est marqué « page » et souligné, pas seulement coloré.
 */
export function ZoneTabs({ zone, disabled, portions, onPick, shop, onPickShop }: Props) {
  const [choosing, setChoosing] = useState(false);
  useEffect(() => {
    if (!choosing) return;
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setChoosing(false);
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [choosing]);
  const pickShop = (next: Shop) => {
    setChoosing(false);
    onPickShop?.(next);
    if (zone !== 'vitrine') onPick('vitrine');
  };
  return (
    <>
      {choosing && (
        <>
          <button type="button" className="shop-pop__scrim" aria-label="Fermer le choix de vitrine" onClick={() => setChoosing(false)} />
          <div className="shop-pop" role="group" aria-label="Choisir la vitrine">
            <button type="button" aria-current={shop === 'cuites' ? 'true' : undefined} onClick={() => pickShop('cuites')}>
              <b>Portions cuites</b>
              <span>Compose tes boîtes</span>
              {shop === 'cuites' && <i>Affichée</i>}
            </button>
            <button type="button" aria-current={shop === 'frais' ? 'true' : undefined} onClick={() => pickShop('frais')}>
              <b>Prêt à cuisiner</b>
              <span>Frais, prêts à cuire</span>
              {shop === 'frais' && <i>Affichée</i>}
            </button>
            <button type="button" aria-current={shop === 'gouters' ? 'true' : undefined} onClick={() => pickShop('gouters')}>
              <b>Goûters healthy</b>
              <span>Petit déj, goûter, garderie</span>
              {shop === 'gouters' && <i>Affichée</i>}
            </button>
          </div>
        </>
      )}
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
            aria-expanded={id === 'vitrine' && onPickShop ? choosing : undefined}
            onClick={() => {
              if (reason) return;
              if (id === 'vitrine' && onPickShop) {
                setChoosing((open) => !open);
                return;
              }
              if (id !== zone) onPick(id);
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
    </>
  );
}
