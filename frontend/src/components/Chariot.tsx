import { forwardRef, useEffect, useRef, useState } from 'react';
import { formatPrice } from '../catalog';
import { ON_DEMAND_LABEL, variantText } from '../variants';
import type { PricedLine } from '../readyMeals';
import { sachetLook } from '../sachet';
import { KraftBox } from './KraftBox';

export interface ChariotBox {
  id: number;
  label: string;
  /** Nom choisi par le client, vide par défaut. */
  name?: string;
  /** Rang de la boîte (« Boîte 2 »). */
  number?: number;
  /** Contenu, pour l'aperçu dans le chariot. */
  items?: { id: string; name: string; quantity: number }[];
  portions: number;
  /** Terminée et mise au chariot ; sinon encore en préparation. */
  carted?: boolean;
  /** Ordre d'arrivée au chariot. */
  cartOrder?: number;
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
  /** Boîte en vol vers le chariot : sa place est gardée, mais elle n'apparaît qu'à l'arrivée. */
  arrivingId?: number | null;
  /** Actions sur une boîte du chariot ; absentes, les boîtes sont seulement listées. */
  boxActions?: BoxActions;
  /** Passage à l'autre vitrine, sous « Commander ce chariot » ; le chariot garde son contenu. */
  otherShop?: { label: string; onGo: () => void };
}

export interface BoxActions {
  onRename: (boxId: number, name: string) => void;
  /** Remet la boîte sur le tapis ; `edit` ouvre en plus son contenu à l'arrivée. */
  onReturn: (boxId: number, from: DOMRect, edit: boolean) => void;
}

/** Boîtes dessinées dans le chariot : au-delà, elles restent dans la liste. */
const DRAWN_BOXES = 6;

interface TrolleyProps {
  lines: PricedLine[];
  max: number;
  boxes: ChariotBox[];
  arrivingId: number | null;
  openId: number | null;
  onPick?: (boxId: number) => void;
}

function Trolley({ lines, max, boxes, arrivingId, openId, onPick }: TrolleyProps) {
  const drawn = boxes.slice(0, DRAWN_BOXES);
  const rows = Math.ceil(drawn.length / 2);
  // Les sachets sont derrière les boîtes et dépassent au-dessus.
  const lift = rows * 44;
  const units = lines.flatMap((l) => Array.from({ length: l.quantity }, () => l.meal)).slice(0, max);
  return (
    <svg viewBox={rows > 1 || (rows === 1 && units.length > 5) ? `0 ${-40 * (rows - 1) - 26} 230 ${176 + 40 * (rows - 1)}` : '0 0 230 150'} aria-hidden="true" focusable="false">
      <path d="M8 20h22l14 82" fill="none" stroke="#12294D" strokeWidth="6" strokeLinecap="round" />
      <path d="M4 20h30" stroke="#12294D" strokeWidth="8" strokeLinecap="round" />
      {units.map((meal, i) => {
        const look = sachetLook(meal);
        const col = i % 5;
        const row = Math.floor(i / 5);
        return (
          <g key={i} transform={`translate(${62 + col * 24 + row * 8} ${34 - row * 22 - (rows ? lift - 34 : 0)}) rotate(${(i % 3 - 1) * 6} 11 18)`}>
            <rect width="22" height="38" rx="4" fill={look.marinade} stroke="#12294D" strokeWidth="2" />
            <rect width="22" height="7" rx="3" fill="#1F4E9C" />
            <circle cx="8" cy="22" r="4" fill={look.pieces[1] ?? look.pieces[0]} />
            <circle cx="15" cy="28" r="4" fill={look.pieces[2] ?? look.pieces[0]} />
          </g>
        );
      })}
      {/* La grille passe derrière les boîtes : leur nom reste lisible. */}
      <g stroke="#1F4E9C" strokeWidth="2.5" opacity={rows ? 0.5 : 0.8} pointerEvents="none">
        <path d="M76 56l8 52M108 56l4 52M140 56v52M172 56l-4 52M204 56l-12 52M52 72h160M58 90h146" />
      </g>
      {drawn.map((b, i) => (
        <g
          key={b.id}
          data-trolley-box={b.id}
          className={`trolley-box${onPick ? ' trolley-box--pick' : ''}`}
          transform={`translate(${59 + (i % 2) * 71 + (Math.floor(i / 2) % 2) * 3} ${51 - Math.floor(i / 2) * 40}) scale(.61)`}
          opacity={b.id === arrivingId ? 0 : 1}
          onClick={onPick ? () => onPick(b.id) : undefined}
        >
          <KraftBox label={b.name?.trim() || `Boîte ${b.number ?? i + 1}`} open={b.id === openId} />
        </g>
      ))}
      <path pointerEvents="none" d="M44 56h172l-20 52H62z" fill="#DDE6F5" fillOpacity={rows ? 0 : 0.55} stroke="#1F4E9C" strokeWidth="4" strokeLinejoin="round" />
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
export const Chariot = forwardRef<HTMLElement, Props>(function Chariot({ lines, boxes = [], total, max, onIncrement, onDecrement, onCheckout, busy = false, open, onClose, arrivingId = null, boxActions, otherShop }, ref) {
  const count = lines.reduce((n, l) => n + l.quantity, 0);
  const full = count >= max;
  const boxesTotal = boxes.reduce((n, b) => n + b.subtotal, 0);
  const grand = total + boxesTotal;
  const inCart = boxActions ? boxes.filter((b) => b.carted).sort((a, b) => (a.cartOrder ?? 0) - (b.cartOrder ?? 0)) : [];
  const settled = inCart.filter((b) => b.id !== arrivingId);
  const listed = boxActions ? boxes.filter((b) => !b.carted) : boxes;
  const [openId, setOpenId] = useState<number | null>(null);
  const shown = settled.some((b) => b.id === openId) ? openId : null;
  const toggle = (id: number) => setOpenId((current) => (current === id ? null : id));
  const nothing = lines.length === 0 && boxes.length === 0;
  return (
    <aside className={`fz-cf${open ? ' fz-open' : ''}`} aria-labelledby="chariot-title" ref={ref} tabIndex={-1}>
      <h2 id="chariot-title">
        <span>Mon chariot</span>
        <button type="button" className="fz-close" aria-label="Fermer le chariot" onClick={onClose}>✕</button>
      </h2>
      <div className="fz-basket"><Trolley lines={lines} max={max} boxes={inCart} arrivingId={arrivingId} openId={shown} onPick={boxActions && toggle} /></div>
      <div className={`fz-cnt${full ? ' fz-full' : ''}`}>
        {settled.length > 0
          ? `${settled.length} boîte${settled.length > 1 ? 's' : ''} · ${count} article${count > 1 ? 's' : ''} sur ${max}`
          : count ? `${count} article${count > 1 ? 's' : ''} sur ${max} dans ce chariot` : nothing ? `Chariot vide · jusqu’à ${max} articles` : `Aucun article · jusqu’à ${max}`}
      </div>
      <ul className="fz-lines">
        {settled.map((b) => (
          <CartBoxRow key={`cart-${b.id}`} box={b} open={b.id === shown} onToggle={() => toggle(b.id)} actions={boxActions!} />
        ))}
        {listed.map((b) => (
          <li key={`box-${b.id}`} className="fz-boxline">
            <span className="fz-n">{b.label} · {b.portions} portion{b.portions > 1 ? 's' : ''}{b.carted === false ? (boxActions ? ' · encore sur le tapis' : ' (en préparation)') : ''}<small>{formatPrice(b.subtotal)} · emballage compris</small></span>
          </li>
        ))}
        {nothing ? (
          <li className="fz-empty">Choisis un plat : il arrive ici, dans le chariot.</li>
        ) : (
          lines.map(({ meal, key, variant, quantity, total: lineTotal }) => (
            <li key={key}>
              <span className="fz-n">{variant ? `${meal.name} · ${variantText(variant)}` : meal.name}<small>{formatPrice(lineTotal)}{variant?.onDemand && <> · <span className="ondemand">{ON_DEMAND_LABEL}</span></>}</small></span>
              <span className="fz-q">
                <button type="button" aria-label={`Un de moins : ${meal.name}`} onClick={() => onDecrement(key)}>−</button>
                <span aria-live="polite">{quantity}</span>
                <button type="button" aria-label={`Un de plus : ${meal.name}`} disabled={!meal.available || full} onClick={() => onIncrement(key)}>+</button>
              </span>
            </li>
          ))
        )}
      </ul>
      <div className="fz-tot">
        {boxes.length > 0 && <div><span>Boîtes</span><span>{formatPrice(boxesTotal)}</span></div>}
        <div><span>Articles</span><span>{formatPrice(total)}</span></div>
        <div className="fz-mut"><span>Emballage</span><span>{boxes.length > 0 ? 'compris dans les boîtes' : 'aucun frais'}</span></div>
        <div className="fz-big"><span>Total</span><span>{formatPrice(grand)}</span></div>
      </div>
      {lines.some((l) => l.variant?.onDemand) && (
        <p className="vs__note" role="status"><b>Prêt demain.</b> Un article est sur commande : toute ta commande sera prête demain.</p>
      )}
      <button type="button" className="fz-go" disabled={nothing || busy} onClick={onCheckout}>Commander ce chariot</button>
      {otherShop && <button type="button" className="fz-other" disabled={busy} onClick={otherShop.onGo}>{otherShop.label}</button>}
      <p className="fz-fine">Conservation et durée indiquées sur chaque fiche. Le client ne voit jamais les quantités : un plat est disponible ou sur commande (prêt demain).</p>
    </aside>
  );
});

/** Une boîte du chariot : fermée, une ligne à toucher ; ouverte, son nom à écrire, son contenu et les deux retours au tapis. */
function CartBoxRow({ box, open, onToggle, actions }: { box: ChariotBox; open: boolean; onToggle: () => void; actions: BoxActions }) {
  const row = useRef<HTMLLIElement>(null);
  const title = box.name?.trim() || `Boîte ${box.number ?? box.id}`;
  useEffect(() => {
    if (open) row.current?.scrollIntoView?.({ block: 'nearest', behavior: 'smooth' });
  }, [open]);
  const back = (edit: boolean) => {
    const drawn = document.querySelector(`[data-trolley-box="${box.id}"]`) ?? row.current;
    if (drawn) actions.onReturn(box.id, drawn.getBoundingClientRect(), edit);
  };
  return (
    <li className={`cart-box${open ? ' cart-box--open' : ''}`} ref={row}>
      <button type="button" className="cart-box__head" aria-expanded={open} aria-label={`${open ? 'Fermer' : 'Ouvrir'} ${title}`} onClick={onToggle}>
        <svg viewBox="0 0 120 84" aria-hidden="true"><KraftBox label="" open={open} /></svg>
        <span className="fz-n">{title}<small>{box.portions} portion{box.portions > 1 ? 's' : ''} · {formatPrice(box.subtotal)}</small></span>
        <svg className="cart-box__chevron" viewBox="0 0 24 24" aria-hidden="true"><path d="M6 9l6 6 6-6" fill="none" stroke="currentColor" strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round" /></svg>
      </button>
      {open && (
        <div className="cart-box__body">
          <input
            aria-label={`Nom de ${title}`}
            placeholder={`Boîte ${box.number ?? box.id} · écris un nom`}
            value={box.name ?? ''}
            maxLength={18}
            onChange={(e) => actions.onRename(box.id, e.target.value)}
          />
          <ul className="cart-box__items">
            {(box.items ?? []).map((i) => (
              <li key={i.id} className="kbox__chip">{i.name} ×{i.quantity}</li>
            ))}
          </ul>
          <button type="button" className="cart-box__edit" onClick={() => back(true)}>Modifier le contenu</button>
          <button type="button" className="cart-box__back" onClick={() => back(false)}>Remettre sur le tapis</button>
        </div>
      )}
    </li>
  );
}
