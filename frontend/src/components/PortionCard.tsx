import { categoryLabel, formatPrice, type Portion } from '../catalog';
import { tonesOf } from '../visuals';

interface Props {
  portion: Portion;
  showCategory: boolean;
  inTray: number;
  onAdd: (portion: Portion) => void;
}

/**
 * Carte de la vitrine. Le client ne voit jamais de quantité : seulement « + Ajouter » ou
 * « Bientôt de retour » (CLAUDE.md règle 8). Une portion épuisée reste focusable (aria-disabled)
 * pour que les lecteurs d'écran l'annoncent, mais un clic ne fait rien.
 */
export function PortionCard({ portion, showCategory, inTray, onAdd }: Props) {
  const out = !portion.available;
  const [tone, tone2] = tonesOf(portion.id, portion.category);
  const price = formatPrice(portion.price);
  const label = out
    ? `${portion.name}, ${price}, bientôt de retour`
    : `${portion.name}, ${price}, ajouter${inTray > 0 ? ` (déjà ${inTray} dans ton plateau)` : ''}`;

  return (
    <button
      type="button"
      className={out ? 'card card--out' : 'card'}
      aria-disabled={out || undefined}
      aria-label={label}
      onClick={() => {
        if (!out) onAdd(portion);
      }}
    >
      {inTray > 0 && (
        <span className="card__count" aria-hidden="true">
          ×{inTray}
        </span>
      )}
      {showCategory && <span className="card__category">{categoryLabel(portion.category)}</span>}
      <svg width="34" height="34" viewBox="0 0 56 56" aria-hidden="true">
        <circle cx="28" cy="28" r="26" fill="#FFFFFF" stroke="#D5CBB7" strokeWidth="2" />
        <circle cx="28" cy="28" r="18" fill={tone} />
        <circle cx="35" cy="22" r="7" fill={tone2} />
        <circle cx="21" cy="34" r="4" fill={tone2} opacity=".8" />
        <path d="M14 30 Q28 41 42 30" stroke="#FFFFFF" strokeWidth="2" opacity=".35" fill="none" />
      </svg>
      <span className="card__name">{portion.name}</span>
      <span className="card__price">{price}</span>
      <span className="card__chip" aria-hidden="true">
        {out ? 'Bientôt de retour' : '+ Ajouter'}
      </span>
    </button>
  );
}
