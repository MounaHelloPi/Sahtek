import { forwardRef } from 'react';
import { formatPrice } from '../catalog';
import type { PricedLine } from '../readyMeals';
import { sachetLook } from '../sachet';

export interface ChariotBox {
  id: number;
  label: string;
  portions: number;
  /** Terminée et mise au chariot ; sinon encore en préparation. */
  carted?: boolean;
  /** Sous-total de la boîte, emballage compris (sans livraison). */
  subtotal: number;
}

interface Props {
  lines: PricedLine[];
  /** Boîtes de portions cuites déjà composées : elles sont dans le même chariot (caisse unique). */
  boxes?: ChariotBox[];
  /** Total des plats du chariot (sans livraison : elle se calcule à la caisse). */
  total: number;
  /** Plafond de sachets par chariot (réglage du serveur). */
  max: number;
  onIncrement: (mealId: string) => boolean | void;
  onDecrement: (mealId: string) => void;
  onCheckout: () => void;
  /** Le tapis est déjà parti vers la caisse. */
  busy?: boolean;
  /** Mobile : le chariot est un tiroir qui monte du bas. */
  open: boolean;
  onClose: () => void;
}

function Trolley({ lines, max }: { lines: PricedLine[]; max: number }) {
  const units = lines.flatMap((l) => Array.from({ length: l.quantity }, () => l.meal)).slice(0, max);
  return (
    <svg viewBox="0 0 230 150" aria-hidden="true" focusable="false">
      <path d="M8 20h22l14 82" fill="none" stroke="#12294D" strokeWidth="6" strokeLinecap="round" />
      <path d="M4 20h30" stroke="#12294D" strokeWidth="8" strokeLinecap="round" />
      {units.map((meal, i) => {
        const look = sachetLook(meal);
        const col = i % 5;
        const row = Math.floor(i / 5);
        return (
          <g key={i} transform={`translate(${62 + col * 24 + row * 8} ${34 - row * 22}) rotate(${(i % 3 - 1) * 6} 11 18)`}>
            <rect width="22" height="38" rx="4" fill={look.marinade} stroke="#12294D" strokeWidth="2" />
            <rect width="22" height="7" rx="3" fill="#1F4E9C" />
            <circle cx="8" cy="22" r="4" fill={look.pieces[1] ?? look.pieces[0]} />
            <circle cx="15" cy="28" r="4" fill={look.pieces[2] ?? look.pieces[0]} />
          </g>
        );
      })}
      <path d="M44 56h172l-20 52H62z" fill="#DDE6F5" fillOpacity=".55" stroke="#1F4E9C" strokeWidth="4" strokeLinejoin="round" />
      <g stroke="#1F4E9C" strokeWidth="2.5" opacity=".8">
        <path d="M76 56l8 52M108 56l4 52M140 56v52M172 56l-4 52M204 56l-12 52M52 72h160M58 90h146" />
      </g>
      <path d="M62 108l-8 16h140l6-16" fill="none" stroke="#12294D" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round" />
      <g className="fz-wheel"><circle cx="70" cy="134" r="10" fill="#12294D" /><path d="M70 126v16M62 134h16" stroke="#F2C14E" strokeWidth="2.5" /></g>
      <g className="fz-wheel"><circle cx="184" cy="134" r="10" fill="#12294D" /><path d="M184 126v16M176 134h16" stroke="#F2C14E" strokeWidth="2.5" /></g>
    </svg>
  );
}

/**
 * Chariot du rayon frais (maquette validée) : sachets choisis, quantités, total. Aucune quantité en stock n'est
 * connue ici. « Commander ce chariot » mène à la caisse unique, où le chariot s'ajoute aux boîtes (sans emballage).
 */
export const Chariot = forwardRef<HTMLElement, Props>(function Chariot({ lines, boxes = [], total, max, onIncrement, onDecrement, onCheckout, busy = false, open, onClose }, ref) {
  const count = lines.reduce((n, l) => n + l.quantity, 0);
  const full = count >= max;
  const boxesTotal = boxes.reduce((n, b) => n + b.subtotal, 0);
  const grand = total + boxesTotal;
  const nothing = lines.length === 0 && boxes.length === 0;
  return (
    <aside className={`fz-cf${open ? ' fz-open' : ''}`} aria-labelledby="chariot-title" ref={ref} tabIndex={-1}>
      <h2 id="chariot-title">
        <span>Mon chariot</span>
        <button type="button" className="fz-close" aria-label="Fermer le chariot" onClick={onClose}>✕</button>
      </h2>
      <div className="fz-basket"><Trolley lines={lines} max={max} /></div>
      <div className={`fz-cnt${full ? ' fz-full' : ''}`}>
        {count ? `${count} sachet${count > 1 ? 's' : ''} sur ${max} dans ce chariot` : nothing ? `Chariot vide · jusqu’à ${max} sachets` : `Aucun sachet · jusqu’à ${max}`}
      </div>
      <ul className="fz-lines">
        {boxes.map((b) => (
          <li key={`box-${b.id}`} className="fz-boxline">
            <span className="fz-n">{b.label} · {b.portions} portion{b.portions > 1 ? 's' : ''}{b.carted === false ? ' (en préparation)' : ''}<small>{formatPrice(b.subtotal)} · emballage compris</small></span>
          </li>
        ))}
        {nothing ? (
          <li className="fz-empty">Touche « + » sur un plat : le sachet part dans le chariot.</li>
        ) : (
          lines.map(({ meal, quantity, total: lineTotal }) => (
            <li key={meal.id}>
              <span className="fz-n">{meal.name}<small>{formatPrice(lineTotal)}</small></span>
              <span className="fz-q">
                <button type="button" aria-label={`Un de moins : ${meal.name}`} onClick={() => onDecrement(meal.id)}>−</button>
                <span aria-live="polite">{quantity}</span>
                <button type="button" aria-label={`Un de plus : ${meal.name}`} disabled={!meal.available || full} onClick={() => onIncrement(meal.id)}>+</button>
              </span>
            </li>
          ))
        )}
      </ul>
      <div className="fz-tot">
        {boxes.length > 0 && <div><span>Boîtes</span><span>{formatPrice(boxesTotal)}</span></div>}
        <div><span>Sachets</span><span>{formatPrice(total)}</span></div>
        <div className="fz-mut"><span>Emballage</span><span>{boxes.length > 0 ? 'compris dans les boîtes' : 'aucun frais'}</span></div>
        <div className="fz-big"><span>Total</span><span>{formatPrice(grand)}</span></div>
      </div>
      <button type="button" className="fz-go" disabled={nothing || busy} onClick={onCheckout}>Commander ce chariot</button>
      <p className="fz-fine">Sachets crus : conservation et durée indiquées sur chaque fiche. Le client ne voit jamais les quantités : un plat est disponible ou « Bientôt de retour ».</p>
    </aside>
  );
});
