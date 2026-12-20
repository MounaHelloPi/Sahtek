import type { Portion } from './catalog';

/** GET /api/catalog : catalogue public, avec la seule disponibilité (pas de quantité). */
export async function fetchCatalog(signal?: AbortSignal): Promise<Portion[]> {
  const response = await fetch('/api/catalog', { signal, headers: { Accept: 'application/json' } });
  if (!response.ok) {
    throw new Error(`Catalogue indisponible (HTTP ${response.status})`);
  }
  const body: unknown = await response.json();
  if (!Array.isArray(body)) {
    throw new Error('Catalogue illisible');
  }
  return body.map((entry) => ({
    id: String(entry.id),
    name: String(entry.name),
    category: String(entry.category),
    price: Number(entry.price),
    available: Boolean(entry.available),
  }));
}
