import { useEffect, useState } from 'react';

/** Délai avant d'annoncer que le serveur gratuit se réveille (il s'endort après 15 min sans visite). */
export const WAKE_NOTICE_DELAY_MS = 3000;

/** Vrai quand un chargement dure plus que le délai : le serveur est sans doute en train de se réveiller. */
export function useSlowLoading(loading: boolean, delayMs: number = WAKE_NOTICE_DELAY_MS): boolean {
  const [slow, setSlow] = useState(false);
  useEffect(() => {
    if (!loading) {
      setSlow(false);
      return;
    }
    const timer = setTimeout(() => setSlow(true), delayMs);
    return () => clearTimeout(timer);
  }, [loading, delayMs]);
  return slow;
}
