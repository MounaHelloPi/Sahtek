import { useCallback, useEffect, useState } from 'react';
import { fetchCatalog } from '../api';
import type { Portion } from '../catalog';

export type CatalogLoad = { state: 'loading' } | { state: 'error' } | { state: 'ready'; portions: Portion[] };

/** Charge le catalogue public ; `retry` relance après une erreur. */
export function useCatalog() {
  const [load, setLoad] = useState<CatalogLoad>({ state: 'loading' });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    fetchCatalog(controller.signal)
      .then((portions) => setLoad({ state: 'ready', portions }))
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
