import { prefersReducedMotion } from './motion';

/** Le tapis avance un peu quand une boîte le quitte : assez long pour se voir, plus court que le vol. */
const ROLL_MS = 700;
/** Avance du tapis quand aucune boîte n'a à se rapprocher. Multiple du motif (26 px) pour finir sans saut. */
const ROLL_PX = 104;
const PATTERN_PX = 26;

type Lefts = Map<string, number>;

const boxesOnBelt = () => [...document.querySelectorAll<HTMLElement>('.belt .kbox')];

/** Position de chaque boîte avant le départ de l'une d'elles. */
export function measureBelt(): Lefts {
  return new Map(boxesOnBelt().map((el) => [el.dataset.drop ?? '', el.getBoundingClientRect().left]));
}

/** Fait rouler le tapis une fois : le motif défile et les boîtes restantes glissent de leur ancienne place à la nouvelle. */
export function rollBelt(before: Lefts): void {
  const band = document.querySelector<HTMLElement>('.belt__band');
  if (!band || typeof band.animate !== 'function' || prefersReducedMotion()) return;
  const timing = { duration: ROLL_MS, easing: 'cubic-bezier(.45,0,.25,1)' };
  let shift = 0;
  for (const el of boxesOnBelt()) {
    const old = before.get(el.dataset.drop ?? '');
    const dx = old === undefined ? 0 : old - el.getBoundingClientRect().left;
    if (Math.abs(dx) < 1) continue;
    shift = Math.max(shift, dx);
    el.animate([{ transform: `translateX(${dx}px)` }, { transform: 'none' }], timing);
  }
  // Les boîtes se rapprochent de la pile : le motif part avec elles. Sinon le tapis avance vers la caisse.
  const travel = shift > 0 ? -Math.round(shift / PATTERN_PX) * PATTERN_PX : ROLL_PX;
  band.animate([{ backgroundPositionX: '0px' }, { backgroundPositionX: `${travel}px` }], timing);
}
