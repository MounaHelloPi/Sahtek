import { forwardRef } from 'react';
import { formatPrice } from '../catalog';
import type { PricedLine } from '../readyMeals';

interface Props {
  lines: PricedLine[];
  /** Total des plats du chariot (sans livraison : elle se décide à la caisse). */
  total: number;
  onIncrement: (mealId: string) => void;
  onDecrement: (mealId: string) => void;
  onCheckout: () => void;
}

/**
 * Chariot du rayon frais : plats choisis, quantités, total. Aucune quantité en stock n'est connue ici.
 * « Aller à la caisse » mène à la caisse unique, où le chariot s'ajoute aux boîtes (sans emballage).
 */
export const Chariot = forwardRef<HTMLElement, Props>(function Chariot({ lines, total, onIncrement, onDecrement, onCheckout }, ref) {
  const count = lines.reduce((n, l) => n + l.quantity, 0);
  return (
    <aside className="chariot" aria-labelledby="chariot-title" ref={ref} tabIndex={-1}>
      <h2 id="chariot-title">Chariot <small>{count} {count > 1 ? 'articles' : 'article'}</small></h2>
      {lines.length === 0 ? (
        <p className="chariot__empty">Ton chariot est vide. Ajoute un plat depuis le rayon.</p>
      ) : (
        <ul className="chariot__lines">
          {lines.map(({ meal, quantity, total: lineTotal }) => (
            <li key={meal.id}>
              <span className="chariot__name">{meal.name}<small>{formatPrice(meal.price)} l’unité</small></span>
              <span className="chariot__qty">
                <button type="button" aria-label={`Un de moins : ${meal.name}`} onClick={() => onDecrement(meal.id)}>−</button>
                <b>{quantity}</b>
                <button type="button" aria-label={`Un de plus : ${meal.name}`} disabled={!meal.available} onClick={() => onIncrement(meal.id)}>+</button>
              </span>
              <b className="chariot__line">{formatPrice(lineTotal)}</b>
            </li>
          ))}
        </ul>
      )}
      <div className="chariot__total">
        <span>Total des plats</span>
        <b>{formatPrice(total)}</b>
      </div>
      <p className="chariot__note">Pas d’emballage facturé pour le chariot. La livraison se calcule à la caisse.</p>
      <button type="button" className="button button--big" disabled={lines.length === 0} onClick={onCheckout}>
        Aller à la caisse
      </button>
    </aside>
  );
});
