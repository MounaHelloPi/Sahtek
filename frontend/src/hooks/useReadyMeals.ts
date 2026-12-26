import { useCallback, useEffect, useState } from 'react';
import { fetchGouters, fetchReadyMeals } from '../api';
import type { ReadyMeals } from '../readyMeals';

export type ReadyMealsLoad = { state: 'loading' } | { state: 'error' } | { state: 'ready'; data: ReadyMeals };

/** Charge les rayons et les plats d'une vitrine (disponibilité seulement, jamais de stock) ; `enabled` faux : pas d'appel. */
export function useReadyMeals(shop: 'frais' | 'gouters' = 'frais', enabled = true) {
  const [load, setLoad] = useState<ReadyMealsLoad>({ state: 'loading' });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    if (!enabled) return;
    const controller = new AbortController();
    (shop === 'gouters' ? fetchGouters : fetchReadyMeals)(controller.signal)
      .then((data) => setLoad({ state: 'ready', data }))
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          console.error(error);
          setLoad({ state: 'error' });
        }
      });
    return () => controller.abort();
  }, [attempt, shop, enabled]);

  const retry = useCallback(() => {
    setLoad({ state: 'loading' });
    setAttempt((n) => n + 1);
  }, []);

  return { load, retry };
}
