import { useCallback, useEffect, useRef, useState } from 'react';
import { formatPrice } from '../catalog';
import { prefersReducedMotion } from '../effects/motion';
import { shelfLabel, type Aisle, type ReadyMeal } from '../readyMeals';
import type { ReadyMealsLoad } from '../hooks/useReadyMeals';
import './frigo.css';

interface Props {
  load: ReadyMealsLoad;
  onRetry: () => void;
  /** Quantité de chaque plat dans le chariot (pour l'annonce du bouton). */
  counts: Map<string, number>;
  onAdd: (meal: ReadyMeal) => void;
  /** Résumé du chariot pour la barre du haut. */
  cartItems: number;
  cartTotal: string;
  onOpenCart: () => void;
}

/**
 * Rayon frigo ouvert (2e vitrine) : un rayon par écran, qui défile vers le rayon suivant (boutons, balayage
 * ou rayons nommés). Chaque plat dit s'il est frais ou surgelé et pour combien de temps ; un plat indisponible
 * affiche « Bientôt de retour », jamais un stock. Les plats, prix et durées sont des valeurs d'exemple.
 */
export function Frigo({ load, onRetry, counts, onAdd, cartItems, cartTotal, onOpenCart }: Props) {
  const scroller = useRef<HTMLDivElement>(null);
  const [index, setIndex] = useState(0);
  const aisles: Aisle[] = load.state === 'ready' ? load.data.aisles : [];

  const goTo = useCallback(
    (target: number) => {
      const clamped = Math.max(0, Math.min(aisles.length - 1, target));
      setIndex(clamped);
      const el = scroller.current;
      if (el && typeof el.scrollTo === 'function') {
        el.scrollTo({ left: clamped * el.clientWidth, behavior: prefersReducedMotion() ? 'auto' : 'smooth' });
      }
    },
    [aisles.length],
  );

  // Le balayage au doigt ou à la molette met à jour le rayon courant.
  useEffect(() => {
    const el = scroller.current;
    if (!el) return;
    const onScroll = () => {
      if (el.clientWidth > 0) setIndex(Math.round(el.scrollLeft / el.clientWidth));
    };
    el.addEventListener('scroll', onScroll, { passive: true });
    return () => el.removeEventListener('scroll', onScroll);
  }, [load.state]);

  if (load.state === 'loading') {
    return (
      <section className="frigo" aria-label="Repas préparés">
        <p className="frigo__status" role="status">Ouverture du rayon frais…</p>
      </section>
    );
  }
  if (load.state === 'error') {
    return (
      <section className="frigo" aria-label="Repas préparés">
        <p className="frigo__status" role="alert">Le rayon frais ne répond pas pour l’instant.</p>
        <button type="button" className="button" onClick={onRetry}>Réessayer</button>
      </section>
    );
  }

  const { meals } = load.data;
  const previous = aisles[index - 1];
  const next = aisles[index + 1];

  return (
    <section className="frigo" aria-labelledby="frigo-title">
      <div className="frigo__head">
        <div>
          <h2 id="frigo-title">Repas préparés <small>prêts à cuire</small></h2>
          <p className="frigo__lead">
            Des sachets crus ou à réchauffer : tu termines la cuisson chez toi. Plats, prix et durées d’exemple (démo, données simulées).
          </p>
        </div>
        <button type="button" className="frigo__cartbar" onClick={onOpenCart} aria-label={`Chariot : ${cartItems} ${cartItems > 1 ? 'articles' : 'article'}, ${cartTotal}. Aller au chariot`}>
          <span aria-hidden="true">Chariot · {cartItems} {cartItems > 1 ? 'articles' : 'article'} · {cartTotal}</span>
        </button>
      </div>

      <nav className="frigo__aisles" aria-label="Rayons du frigo">
        {aisles.map((aisle, i) => (
          <button key={aisle.id} type="button" aria-current={i === index ? 'true' : undefined} onClick={() => goTo(i)}>
            {aisle.name}
          </button>
        ))}
      </nav>

      <div className="frigo__frame">
        <div className="frigo__scroller" ref={scroller}>
          {aisles.map((aisle, i) => {
            const items = meals.filter((m) => m.aisle === aisle.id);
            return (
              <section key={aisle.id} className="frigo__aisle" aria-label={`Rayon ${aisle.name}`} aria-hidden={i !== index || undefined}>
                <div className="frigo__sign">
                  <h3>{aisle.name}</h3>
                  <span>{items.length} {items.length > 1 ? 'plats' : 'plat'}</span>
                </div>
                <ul className="frigo__meals">
                  {items.map((meal) => {
                    const inCart = counts.get(meal.id) ?? 0;
                    return (
                      <li key={meal.id} className="meal">
                        <h4 className="meal__name">{meal.name}</h4>
                        <p className="meal__desc">{meal.description}</p>
                        <p className="meal__tags">
                          <span className={meal.storage === 'SURGELE' ? 'chip chip--cold' : 'chip'}>{shelfLabel(meal.storage, meal.shelfLifeDays)}</span>
                          <span className="chip chip--plain">Cuisson {meal.cookMinutes} min</span>
                        </p>
                        <div className="meal__buy">
                          <b className="meal__price">{formatPrice(meal.price)}</b>
                          {meal.available ? (
                            <button
                              type="button"
                              className="meal__add"
                              aria-label={`Ajouter au chariot : ${meal.name}${inCart > 0 ? ` (${inCart} dans le chariot)` : ''}`}
                              tabIndex={i === index ? 0 : -1}
                              onClick={() => onAdd(meal)}
                            >
                              + Ajouter
                            </button>
                          ) : (
                            <span className="meal__soon">Bientôt de retour</span>
                          )}
                        </div>
                      </li>
                    );
                  })}
                </ul>
              </section>
            );
          })}
        </div>
        <div className="frigo__navrow">
          {previous && (
          <button type="button" className="frigo__nav frigo__nav--prev" onClick={() => goTo(index - 1)}>
            <b aria-hidden="true">←</b> {previous.name}
          </button>
        )}
          {next && (
          <button type="button" className="frigo__nav frigo__nav--next" onClick={() => goTo(index + 1)}>
            Rayon suivant : {next.name} <b aria-hidden="true">→</b>
          </button>
        )}
        </div>
      </div>
    </section>
  );
}
