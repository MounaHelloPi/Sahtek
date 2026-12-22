import { useCallback, useEffect, useState } from 'react';
import { apiUrl } from '../config';
import { fetchCatalog } from '../api';
import type { Portion } from '../catalog';

export type CatalogLoad = { state: 'loading' } | { state: 'error' } | { state: 'ready'; portions: Portion[] };

/** Flux SSE de la vitrine (ADR 0007) : état complet à chaque connexion, puis chaque changement. */
export const STREAM_URL = apiUrl('/api/catalog/stream');

interface AvailabilityEvent {
  portions: { id: string; available: boolean }[];
}

/** Applique un état de disponibilité reçu du flux ; une portion inconnue du catalogue est ignorée. */
export function applyAvailability(portions: Portion[], event: AvailabilityEvent): Portion[] {
  const available = new Map(event.portions.map((p) => [p.id, Boolean(p.available)]));
  let changed = false;
  const next = portions.map((p) => {
    const now = available.get(p.id);
    if (now === undefined || now === p.available) return p;
    changed = true;
    return { ...p, available: now };
  });
  return changed ? next : portions;
}

/**
 * Charge le catalogue public, puis le tient à jour en direct (FR-3) : une portion épuisée passe à
 * « Bientôt de retour » sans recharger la page. Le flux ne transporte que des booléens (ADR 0010).
 * Après une coupure, EventSource se reconnecte seul et reçoit l'état complet.
 */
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

  const ready = load.state === 'ready';

  useEffect(() => {
    if (!ready || typeof EventSource === 'undefined') return;
    const source = new EventSource(STREAM_URL);
    source.addEventListener('availability', (message) => {
      try {
        const event = JSON.parse((message as MessageEvent<string>).data) as AvailabilityEvent;
        setLoad((current) => {
          if (current.state !== 'ready') return current;
          const portions = applyAvailability(current.portions, event);
          return portions === current.portions ? current : { state: 'ready', portions };
        });
      } catch (error) {
        console.error('Flux de la vitrine illisible', error);
      }
    });
    return () => source.close();
  }, [ready]);

  const retry = useCallback(() => {
    setLoad({ state: 'loading' });
    setAttempt((n) => n + 1);
  }, []);

  return { load, retry };
}
