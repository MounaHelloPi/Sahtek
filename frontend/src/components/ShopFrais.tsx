import { useCallback, useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { formatPrice } from '../catalog';
import type { ReadyMeal, PricedLine } from '../readyMeals';
import type { ReadyMealsLoad } from '../hooks/useReadyMeals';
import { Chariot, type BoxActions, type ChariotBox } from './Chariot';
import { Frigo } from './Frigo';
import { Etal } from './Etal';

interface Props {
  load: ReadyMealsLoad;
  onRetry: () => void;
  lines: PricedLine[];
  boxes?: ChariotBox[];
  total: number;
  /** Plafond de sachets par chariot. */
  max: number;
  onAdd: (meal: ReadyMeal) => void;
  /** Plat à plusieurs variantes (ou sur commande) : l'appli ouvre le choix avant l'ajout. */
  onChoose: (meal: ReadyMeal) => void;
  onIncrement: (mealId: string) => void;
  onDecrement: (mealId: string) => void;
  onCheckout: () => void;
  /** Faux quand une autre zone est à l'écran : la barre et le tiroir (posés dans le body) ne doivent pas rester par-dessus. */
  active?: boolean;
  boxActions?: BoxActions;
  onOtherShop?: () => void;
  variant?: 'frais' | 'gouters';
}

const NARROW = '(max-width: 900px)';
const useNarrow = () => {
  const get = () => typeof window !== 'undefined' && typeof window.matchMedia === 'function' && window.matchMedia(NARROW).matches === true;
  const [narrow, setNarrow] = useState(get);
  useEffect(() => {
    if (typeof window.matchMedia !== 'function') return;
    const q = window.matchMedia(NARROW);
    const on = () => setNarrow(q.matches === true);
    on();
    if (typeof q.addEventListener !== 'function') return;
    q.addEventListener('change', on);
    return () => q.removeEventListener('change', on);
  }, []);
  return narrow;
};

/**
 * Deuxième vitrine : rayon frigo + chariot. Sur écran étroit, le chariot devient un tiroir ouvert par une barre
 * fixe en bas (posée dans le <body> : la caméra de l'appli déplace les zones avec une transformation CSS).
 */
export function ShopFrais({ load, onRetry, lines, boxes = [], total, max, onAdd, onChoose, onIncrement, onDecrement, onCheckout, active = true, boxActions, onOtherShop, variant = 'frais' }: Props) {
  const narrow = useNarrow();
  const [open, setOpen] = useState(false);
  const rootRef = useRef<HTMLDivElement>(null);
  const asideRef = useRef<HTMLElement>(null);
  const barRef = useRef<HTMLButtonElement>(null);
  const count = lines.reduce((n, l) => n + l.quantity, 0);
  const grand = total + boxes.reduce((n, b) => n + b.subtotal, 0);
  const countRef = useRef(count);
  countRef.current = count;

  const add = useCallback(
    (meal: ReadyMeal) => {
      if (countRef.current >= max) return false;
      onAdd(meal);
      return true;
    },
    [max, onAdd],
  );
  const increment = useCallback((id: string) => (countRef.current >= max ? false : (onIncrement(id), true)), [max, onIncrement]);
  const getTarget = useCallback(() => (narrow ? barRef.current : asideRef.current), [narrow]);
  const onScrollX = useCallback((x: number) => rootRef.current?.style.setProperty('--sx', String(x)), []);

  useEffect(() => {
    if (!narrow) setOpen(false);
  }, [narrow]);

  const chariot = (
    <Chariot
      ref={asideRef}
      lines={lines}
      boxes={boxes}
      total={total}
      max={max}
      boxActions={boxActions}
      otherShop={onOtherShop && {
        label: 'Voir Portions cuites',
        onGo: () => {
          setOpen(false);
          onOtherShop();
        },
      }}
      open={open}
      onClose={() => setOpen(false)}
      onIncrement={increment}
      onDecrement={onDecrement}
      onCheckout={() => {
        setOpen(false);
        onCheckout();
      }}
    />
  );

  return (
    <div className="shop-frais fz-wrap" ref={rootRef}>
      <div className="fz-main">
        {variant === 'gouters' ? <Etal load={load} onAdd={add} quantityOf={(id) => lines.filter((l) => l.meal.id === id).reduce((n, l) => n + l.quantity, 0)} onRemove={(id) => { const last = [...lines].reverse().find((l) => l.meal.id === id); if (last) onDecrement(last.key); }} onChoose={onChoose} getTarget={getTarget} max={max} /> : <Frigo load={load} onRetry={onRetry} onAdd={add} onChoose={onChoose} getTarget={getTarget} onScrollX={onScrollX} />}
      </div>
      {narrow ? (
        !active ? null : createPortal(
          <div className="fz-portal">
            <div className={`fz-scrim${open ? ' fz-on' : ''}`} onClick={() => setOpen(false)} />
            {chariot}
            <button type="button" className="fz-bar-m" ref={barRef} aria-label="Ouvrir mon chariot" onClick={() => setOpen(true)}>
              <span>{count ? `Mon chariot · ${count} article${count > 1 ? 's' : ''}` : 'Mon chariot · vide'}</span>
              <b>{formatPrice(grand)}</b>
            </button>
          </div>,
          document.body,
        )
      ) : (
        chariot
      )}
    </div>
  );
}
