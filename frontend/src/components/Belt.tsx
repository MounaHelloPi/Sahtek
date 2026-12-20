import type { ReactNode } from 'react';
import { formatPrice } from '../catalog';

interface Props {
  pile: ReactNode;
  /** Boîtes déjà rendues, de la plus récente (près de la pile) à la plus ancienne (près de la caisse). */
  boxes: ReactNode;
  total: number;
  empty: boolean;
}

/**
 * Tapis roulant en carreaux crème à motif bleu (FR-36, FR-46b), avec la pile à gauche et le total à
 * droite. Il reste immobile pendant le choix. Pas de récapitulatif chiffré au-dessus du tapis.
 */
export function Belt({ pile, boxes, total, empty }: Props) {
  return (
    <section className="floor" aria-label="Ton plateau">
      <div className="floor__row">
        {pile}
        <div className="belt">
          <div className="belt__band" aria-hidden="true" />
          <div className="belt__boxes">{boxes}</div>
        </div>
        <div className="total">
          <span className="total__label">Total des portions</span>
          <span className="total__amount">{formatPrice(total)}</span>
          <span className="total__note">Emballage et livraison ajoutés à la caisse</span>
          <button type="button" className="button" disabled aria-describedby="total-hint">
            Aller à la caisse →
          </button>
          <span id="total-hint" className="total__hint">
            {empty ? 'Ajoute une portion pour continuer' : 'La caisse arrive à la prochaine étape'}
          </span>
        </div>
      </div>
    </section>
  );
}
