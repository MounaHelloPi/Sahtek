import { useEffect, useState } from 'react';

/** Largeur sous laquelle la version mobile s'applique (SPEC FR-1a, FR-37, FR-46). */
export const MOBILE_QUERY = '(max-width: 599px)';

function matches(): boolean {
  return (
    typeof window !== 'undefined' &&
    typeof window.matchMedia === 'function' &&
    window.matchMedia(MOBILE_QUERY).matches === true
  );
}

/** Vrai en portrait étroit (< 600 px). Sans `matchMedia` (tests), la version bureau s'applique. */
export function useMobile(): boolean {
  const [mobile, setMobile] = useState(matches);
  useEffect(() => {
    if (typeof window.matchMedia !== 'function') return;
    const query = window.matchMedia(MOBILE_QUERY);
    const onChange = () => setMobile(query.matches === true);
    onChange();
    // Les anciens navigateurs (et les faux `matchMedia` des tests) n'ont pas toujours addEventListener.
    if (typeof query.addEventListener !== 'function') return;
    query.addEventListener('change', onChange);
    return () => query.removeEventListener('change', onChange);
  }, []);
  return mobile;
}
