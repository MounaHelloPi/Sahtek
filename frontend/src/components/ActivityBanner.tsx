import { useEffect, useRef, useState } from 'react';
import type { Portion } from '../catalog';
import { restockBanner, restockedPortions } from '../activity';

/** Durée d'affichage d'une annonce, en millisecondes. Pas de clignotement : elle s'efface en douceur. */
export const BANNER_MS = 6000;

/**
 * Bandeau d'activité en haut de la scène (FR-1d, flux SSE). Il ne réagit qu'aux changements
 * d'une vitrine déjà chargée : l'état initial ne déclenche rien.
 */
export function ActivityBanner({ portions }: { portions: Portion[] }) {
  const [message, setMessage] = useState<string | null>(null);
  const previous = useRef<Portion[]>([]);
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  useEffect(() => {
    const before = previous.current;
    previous.current = portions;
    if (before.length === 0) return; // premier chargement, pas un changement
    const text = restockBanner(restockedPortions(before, portions));
    if (text === null) return;
    setMessage(text);
    clearTimeout(timer.current);
    timer.current = setTimeout(() => setMessage(null), BANNER_MS);
  }, [portions]);

  useEffect(() => () => clearTimeout(timer.current), []);

  return (
    <div className="activity" role="status" aria-live="polite">
      {message && <p className="activity__msg">{message}</p>}
    </div>
  );
}
