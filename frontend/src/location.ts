/** Position de livraison partagée par le client : demandée seulement quand il appuie sur le bouton. */
export interface Position {
  latitude: number;
  longitude: number;
}

export type LocateResult = { ok: true; position: Position } | { ok: false; reason: 'unsupported' | 'denied' | 'unavailable' };

/** Une seule demande de position, jamais en arrière-plan ; rien n'est gardé par le navigateur au-delà de l'appel. */
export function locate(timeoutMs = 10000): Promise<LocateResult> {
  return new Promise((resolve) => {
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      resolve({ ok: false, reason: 'unsupported' });
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (p) => resolve({ ok: true, position: { latitude: p.coords.latitude, longitude: p.coords.longitude } }),
      (error) => resolve({ ok: false, reason: error.code === 1 ? 'denied' : 'unavailable' }),
      { enableHighAccuracy: false, timeout: timeoutMs, maximumAge: 0 },
    );
  });
}

export const MAP_URL = 'https://www.openstreetmap.org/';

/** Préfixe du texte écrit dans le champ d'adresse quand le client partage sa position. */
export const POSITION_PREFIX = 'Ma position : ';

/** Texte du champ : coordonnées arrondies (~1 km, comme le journal), jamais la position exacte (CLAUDE.md : pas de coordonnées précises en clair). */
export function positionText(p: Position): string {
  return `${POSITION_PREFIX}${p.latitude.toFixed(2)}, ${p.longitude.toFixed(2)}`;
}

/**
 * Lien de la carte (nouvel onglet) : la position exacte avec un repère si le client l'a partagée, sinon une recherche
 * sur l'adresse saisie, sinon la carte seule. Le site ne reçoit rien en retour de la carte.
 */
export function mapUrl(position: Position | null, address: string): string {
  if (position) {
    const { latitude: la, longitude: lo } = position;
    return `https://www.openstreetmap.org/?mlat=${la}&mlon=${lo}#map=17/${la}/${lo}`;
  }
  const query = address.trim();
  return query ? `https://www.openstreetmap.org/search?query=${encodeURIComponent(query)}` : MAP_URL;
}
