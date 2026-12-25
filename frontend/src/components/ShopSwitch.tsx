export type Shop = 'cuites' | 'frais';

interface Props {
  shop: Shop;
  onPick: (shop: Shop) => void;
}

/** Passer d'une vitrine à l'autre sans repasser par le village : les deux boutiques coexistent. */
export function ShopSwitch({ shop, onPick }: Props) {
  return (
    <nav className="shop-switch" aria-label="Choisir la vitrine">
      <button type="button" aria-current={shop === 'cuites' ? 'true' : undefined} onClick={() => shop !== 'cuites' && onPick('cuites')}>
        Portions cuites
      </button>
      <button type="button" aria-current={shop === 'frais' ? 'true' : undefined} onClick={() => shop !== 'frais' && onPick('frais')}>
        Prêt à cuisiner
      </button>
    </nav>
  );
}
