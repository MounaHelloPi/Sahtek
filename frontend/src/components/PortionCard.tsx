import type { PointerEvent } from 'react';
import { categoryLabel, formatPrice, glycemicLabel, proteinLabel, quantityLabel, type Portion } from '../catalog';
import { PortionIcon } from './PortionIcon';

interface Props {
  portion: Portion;
  showCategory: boolean;
  inTray: number;
  /** La portion est en main (glisser en cours) : la carte affiche « En main… ». */
  dragging: boolean;
  /** Lâchée hors d'une boîte : la carte tremble quand la portion revient (FR-46c). */
  shaking: boolean;
  /** Boîte où va l'ajout, nommée seulement quand il y en a au moins deux (mobile) : « + Ajouter à Boîte 2 ». */
  destination?: string;
  onAdd: (portion: Portion, card: HTMLElement) => void;
  onDragStart: (event: PointerEvent<HTMLElement>, portion: Portion) => void;
}

/**
 * Carte de la vitrine. Le client ne voit jamais de quantité : seulement « + Ajouter » ou
 * « Bientôt de retour » (CLAUDE.md règle 8). Une portion épuisée reste focusable (aria-disabled)
 * pour que les lecteurs d'écran l'annoncent, mais un clic ne fait rien.
 */
export function PortionCard({ portion, showCategory, inTray, dragging, shaking, destination, onAdd, onDragStart }: Props) {
  const out = !portion.available;
  const price = formatPrice(portion.price);
  const quantity = quantityLabel(portion);
  // Protéines et IG : estimations indicatives, affichées seulement dans leur catégorie (FR-26, FR-27).
  const nutrition = proteinLabel(portion) ?? glycemicLabel(portion);
  const label = out
    ? `${portion.name}, ${price}, bientôt de retour`
    : `${portion.name}, ${price}, ajouter${destination ? ` à ${destination}` : ''}${inTray > 0 ? ` (déjà ${inTray} dans ton plateau)` : ''}`;
  const classes = ['card', out ? 'card--out' : '', dragging ? 'card--dragging' : '', shaking ? 'card--shake' : '']
    .filter(Boolean)
    .join(' ');

  return (
    <button
      type="button"
      className={classes}
      data-card={portion.id}
      aria-disabled={out || undefined}
      aria-label={label}
      onPointerDown={(e) => onDragStart(e, portion)}
      onClick={(e) => {
        if (!out) onAdd(portion, e.currentTarget);
      }}
    >
      {inTray > 0 && (
        <span className="card__count" aria-hidden="true">
          ×{inTray}
        </span>
      )}
      {showCategory && <span className="card__category">{categoryLabel(portion.category)}</span>}
      <PortionIcon id={portion.id} category={portion.category} />
      <span className="card__name">{portion.name}</span>
      <span className="card__price">
        {price}
        {quantity && <span className="card__qty"> · {quantity}</span>}
      </span>
      {nutrition && <span className="card__nutri">{nutrition}</span>}
      <span className="card__chip" aria-hidden="true">
        {out ? 'Bientôt de retour' : dragging ? 'En main…' : destination ? `+ Ajouter à ${destination}` : '+ Ajouter'}
      </span>
    </button>
  );
}
