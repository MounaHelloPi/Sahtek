import { useCallback, useEffect, useState } from 'react';
import { fetchReadyMeals } from '../api';
import type { ReadyMeals } from '../readyMeals';

export type ReadyMealsLoad = { state: 'loading' } | { state: 'error' } | { state: 'ready'; data: ReadyMeals };

/** Charge les rayons et les plats prêts à cuire (disponibilité seulement, jamais de stock). */
export function useReadyMeals() {
  const [load, setLoad] = useState<ReadyMealsLoad>({ state: 'loading' });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    fetchReadyMeals(controller.signal)
      .then((data) => setLoad({ state: 'ready', data }))
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          console.error(error);
          setLoad({ state: 'error' });
        }
      });
    return () => controller.abort();
  }, [attempt]);

  const retry = useCallback(() => {
    setLoad({ state: 'loading' });
    setAttempt((n) => n + 1);
  }, []);

  return { load, retry };
}
