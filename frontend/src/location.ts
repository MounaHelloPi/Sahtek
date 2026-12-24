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
