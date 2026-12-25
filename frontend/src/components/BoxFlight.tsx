import { useLayoutEffect, useRef } from 'react';
import { KraftBox } from './KraftBox';

export interface Flight {
  boxId: number;
  /** Nom sur l'étiquette pendant le vol. */
  label: string;
  /** Point de départ, mesuré avant que la boîte ne quitte sa place. */
  from: DOMRect;
  /** `cart` : du tapis au chariot ; `belt` : du chariot au tapis. */
  to: 'cart' | 'belt';
}

/** Durée du vol : la boîte se ferme (premier cinquième), puis part en arc comme un sachet du rayon frais. */
const FLIGHT_MS = 950;

const targetOf = (f: Flight) =>
  document.querySelector(f.to === 'cart' ? `[data-trolley-box="${f.boxId}"]` : `[data-drop="box:${f.boxId}"]`);

/** Boîte kraft fermée qui vole entre le tapis et le chariot, avec son nom. Décorative : l'annonce est faite par l'appli. */
export function BoxFlight({ flight, onDone }: { flight: Flight; onDone: () => void }) {
  const ref = useRef<HTMLDivElement>(null);
  const done = useRef(onDone);
  done.current = onDone;
  useLayoutEffect(() => {
    const el = ref.current;
    const target = targetOf(flight)?.getBoundingClientRect();
    if (!el || !target || typeof el.animate !== 'function') {
      done.current();
      return;
    }
    const { from } = flight;
    const big = flight.to === 'cart' ? from : target;
    const w = big.width;
    const h = (w * 84) / 120;
    el.style.width = `${w}px`;
    el.style.height = `${h}px`;
    const place = (r: DOMRect) => ({ x: r.left + r.width / 2 - w / 2, y: r.top + r.height / 2 - h / 2, s: r.width / w });
    const a = place(from);
    const b = place(target);
    const t = (x: number, y: number, s: number, r = 0) => `translate(${x}px, ${y}px) scale(${s}) rotate(${r}deg)`;
    const top = Math.max(8, Math.min(a.y, b.y) - 50);
    const midScale = a.s + (b.s - a.s) * 0.45;
    const animation = el.animate(
      [
        { transform: t(a.x, a.y, a.s), offset: 0 },
        { transform: t(a.x, a.y - 8, a.s), offset: 0.22, easing: 'cubic-bezier(.4,0,.5,1)' },
        { transform: t(a.x + (b.x - a.x) * 0.5, top + (Math.min(a.y, b.y) - top) * 0.2, midScale, flight.to === 'cart' ? 5 : -5), offset: 0.6, easing: 'cubic-bezier(.4,0,.7,1)' },
        { transform: t(b.x, b.y, b.s), offset: 1 },
      ],
      { duration: FLIGHT_MS, fill: 'forwards' },
    );
    animation.onfinish = () => done.current();
    return () => {
      animation.onfinish = null;
      animation.cancel();
    };
  }, [flight]);
  return (
    <div className={`box-flight box-flight--${flight.to}`} ref={ref} aria-hidden="true">
      <svg viewBox="0 0 120 84">
        <KraftBox label={flight.label} />
      </svg>
    </div>
  );
}
