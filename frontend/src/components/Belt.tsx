import type { ReactNode } from 'react';
import { formatPrice } from '../catalog';

interface Props {
  pile: ReactNode;
  /** Boîtes déjà rendues, de la plus récente (près de la pile) à la plus ancienne (près de la caisse). */
  boxes: ReactNode;
  total: number;
  /** « Total, emballage et livraison inclus » ou « Total, emballage inclus » selon le retrait (FR-41). */
  totalLabel: string;
  empty: boolean;
  /** Le tapis part vers la caisse : les boîtes glissent à droite (FR-36). */
  running: boolean;
  onCheckout: () => void;
}

/**
 * Tapis roulant en carreaux crème à motif bleu (FR-36, FR-46b), avec la pile à gauche et le total à
 * droite. Il reste immobile pendant le choix et ne roule qu'au clic sur « Aller à la caisse ».
 * Pas de récapitulatif chiffré au-dessus du tapis.
 */
export function Belt({ pile, boxes, total, totalLabel, empty, running, onCheckout }: Props) {
  return (
    <section className={running ? 'floor floor--running' : 'floor'} aria-label="Ton plateau">
      <div className="floor__row">
        {pile}
        <div className="belt">
          <div className="belt__band" aria-hidden="true" />
          <div className="belt__boxes">{boxes}</div>
        </div>
        <div className="total">
          <span className="total__label">{totalLabel}</span>
          <span className="total__amount">{formatPrice(total)}</span>
          <button
            type="button"
            className="button"
            disabled={empty || running}
            aria-describedby={empty ? 'total-hint' : undefined}
            onClick={onCheckout}
          >
            Aller à la caisse →
          </button>
          {empty && (
            <span id="total-hint" className="total__hint">
              Ajoute une portion pour continuer
            </span>
          )}
        </div>
      </div>
    </section>
  );
}
