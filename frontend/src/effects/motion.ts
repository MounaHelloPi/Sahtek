/** Le système demande-t-il de réduire les animations ? (FR-36, FR-46) */
export function prefersReducedMotion(): boolean {
  return typeof window !== 'undefined' && typeof window.matchMedia === 'function'
    ? window.matchMedia('(prefers-reduced-motion: reduce)').matches
    : false;
}

/** Durée du vol d'une portion, comme dans la maquette. */
const FLIGHT_MS = 650;

/** Taille de la pastille qui vole. */
const SIZE = 46;

/**
 * Fait voler une copie de l'icône d'une portion d'un rectangle à un autre, en arc (FR-36, FR-46c).
 * Élément temporaire hors de React, retiré à la fin. Sans animation possible (animations réduites,
 * navigateur sans Web Animations), la promesse se résout tout de suite.
 */
export function flyIcon(icon: Element | null, from: DOMRect, to: DOMRect, mode: 'in' | 'back' = 'in'): Promise<void> {
  if (!icon || prefersReducedMotion() || typeof document === 'undefined') return Promise.resolve();
  const bubble = document.createElement('div');
  bubble.className = 'flight';
  bubble.setAttribute('aria-hidden', 'true');
  bubble.appendChild(icon.cloneNode(true));
  if (typeof bubble.animate !== 'function') return Promise.resolve();
  document.body.appendChild(bubble);

  const x0 = from.left + from.width / 2 - SIZE / 2;
  const y0 = from.top + from.height / 2 - SIZE / 2;
  const x1 = to.left + to.width / 2 - SIZE / 2;
  const y1 = to.top + to.height / 2 - SIZE / 2;
  const mx = (x0 + x1) / 2;
  const my = Math.min(y0, y1) - 80;
  const endScale = mode === 'in' ? 0.5 : 0.4;

  const animation = bubble.animate(
    [
      { transform: `translate(${x0}px, ${y0}px) scale(1)`, opacity: 0 },
      { transform: `translate(${x0}px, ${y0}px) scale(1)`, opacity: 1, offset: 0.06 },
      { transform: `translate(${mx}px, ${my}px) scale(1.15)`, opacity: 1, offset: 0.45 },
      { transform: `translate(${x1}px, ${y1}px) scale(${endScale})`, opacity: mode === 'in' ? 1 : 0 },
    ],
    { duration: FLIGHT_MS, easing: 'ease-in-out', fill: 'forwards' },
  );
  return animation.finished.then(
    () => bubble.remove(),
    () => bubble.remove(),
  );
}
