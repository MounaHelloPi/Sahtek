import { vi } from 'vitest';

export const settings = { packagingPerBox: 0.6, deliveryFee: 4, deliveryEstimateMinutes: 30, pickupEstimateMinutes: 12, orderCutoff: '13:30', ordersOpen: true };

export interface ApiOptions {
  catalog?: unknown;
  /** Statut de GET /api/catalog (503 pour simuler un backend qui ne répond pas). */
  catalogStatus?: number;
  /** Réponse à POST /api/orders ; reçoit le corps JSON envoyé. */
  /** Réglages de la caisse : false simule le service après l'heure limite. */
  ordersOpen?: boolean;
  /** Réponse à GET /api/ready-meals (rayons et plats prêts à cuire) ; vide par défaut. */
  readyMeals?: unknown;
  /** Réponse à GET /api/gouters (la vitrine Goûters healthy) ; vide par défaut. */
  gouters?: unknown;
  order?: (body: Record<string, unknown>) => Response | Promise<Response>;
}

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

/** Faux serveur : répond selon l'URL, comme le vrai backend. Renvoie le `fetch` simulé pour les assertions. */
export function stubApi({ catalog = [], catalogStatus = 200, order, ordersOpen = true, readyMeals = { aisles: [], meals: [] }, gouters = { aisles: [], meals: [] } }: ApiOptions = {}) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    if (url.endsWith('/api/catalog')) return json(catalogStatus === 200 ? catalog : {}, catalogStatus);
    if (url.endsWith('/api/ready-meals')) return json(readyMeals);
    if (url.endsWith('/api/gouters')) return json(gouters);
    if (url.endsWith('/api/checkout/settings')) return json({ ...settings, ordersOpen });
    if (url.endsWith('/api/orders') && init?.method === 'POST') {
      if (!order) return json({ message: 'non prévu' }, 500);
      return order(JSON.parse(String(init.body)) as Record<string, unknown>);
    }
    return json({ message: `URL inattendue : ${url}` }, 404);
  });
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}
