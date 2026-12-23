/**
 * Réglages du resto côté client. Rien ici n'est un seuil métier : ce sont des textes de contact.
 * Le numéro ci-dessous est un EXEMPLE fictif (SPEC FR-47) : le vrai numéro se règle à la construction
 * (`VITE_RESTAURANT_PHONE`, ex. « +216 71 123 456 ») et jamais dans un composant.
 */

export interface RestaurantPhone {
  /** Texte affiché, avec espaces. */
  display: string;
  /** Lien `tel:` sans espaces. */
  href: string;
  /** Vrai tant que le numéro est celui d'exemple : l'accessibilité le dit (« numéro d'exemple »). */
  isExample: boolean;
}

const EXAMPLE_PHONE = '+216 71 000 000';

export function phoneFrom(value: string | undefined): RestaurantPhone {
  const display = value?.trim() ? value.trim() : EXAMPLE_PHONE;
  return {
    display,
    href: `tel:${display.replace(/[^\d+]/g, '')}`,
    isExample: display === EXAMPLE_PHONE,
  };
}

/** Repli à la construction : utilisé tant que le réglage du backend (`restaurant.phone`) n'est pas chargé ou est vide. */
export const restaurantPhone: RestaurantPhone = phoneFrom(import.meta.env.VITE_RESTAURANT_PHONE as string | undefined);

/** Le réglage du backend l'emporte ; sinon `VITE_RESTAURANT_PHONE` ; sinon le numéro fictif d'exemple. */
export function resolvePhone(fromBackend: string | undefined): RestaurantPhone {
  return fromBackend?.trim() ? phoneFrom(fromBackend) : restaurantPhone;
}

/**
 * Adresse du backend. Vide (défaut) : le front et l'API partagent l'origine (développement via le proxy Vite,
 * `docker compose`). En production gratuite (ADR 0022), le front est sur Cloudflare Pages et l'API ailleurs :
 * `VITE_API_URL` = adresse https du backend, sans barre finale. Lu à la construction.
 */
export const apiBase: string = ((import.meta.env.VITE_API_URL as string | undefined) ?? '').trim().replace(/\/+$/, '');

/** Préfixe un chemin d'API (`/api/...`) par l'adresse du backend. */
export function apiUrl(path: string): string {
  return `${apiBase}${path}`;
}
