import { useEffect, useState } from 'react';
import { fetchCheckoutSettings } from '../api';
import type { CheckoutSettings } from '../checkout';

/** Tarifs et délais de la caisse. `null` tant qu'ils ne sont pas chargés (ou si le serveur ne répond pas). */
export function useCheckoutSettings(): CheckoutSettings | null {
  const [settings, setSettings] = useState<CheckoutSettings | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    fetchCheckoutSettings(controller.signal)
      .then(setSettings)
      .catch((error: unknown) => {
        if (!controller.signal.aborted) console.error(error);
      });
    return () => controller.abort();
  }, []);

  return settings;
}
