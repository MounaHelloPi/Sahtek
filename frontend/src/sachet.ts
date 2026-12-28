import type { ReadyMeal } from './readyMeals';

/**
 * Apparence d'un sachet cru (dessin original, sans marque) : couleur de la marinade et des morceaux, dérivées
 * du rayon et d'un numéro tiré de l'identifiant du plat. Pure décoration : aucune donnée métier.
 */
export interface SachetLook {
  /** Couleur de la marinade. */
  marinade: string;
  /** Couleurs des morceaux (dans le sachet). */
  pieces: string[];
  /** Graine du dessin des morceaux, stable pour un plat donné. */
  seed: number;
}

const LOOKS: Record<string, SachetLook[]> = {
  poulet: [
    { marinade: '#F1E27A', pieces: ['#F6E3D0', '#9DB35B', '#E7D26A'], seed: 0 },
    { marinade: '#D8663A', pieces: ['#F6E3D0', '#C0392B', '#E8A93B'], seed: 0 },
    { marinade: '#D9783A', pieces: ['#E7B07A', '#B8452B', '#E8A93B'], seed: 0 },
  ],
  viandes: [
    { marinade: '#9C5A3C', pieces: ['#8B4A32', '#6F8F3E', '#C0392B'], seed: 0 },
    { marinade: '#B5452B', pieces: ['#8E2F1E', '#C0392B', '#D9663A'], seed: 0 },
    { marinade: '#F0DDB0', pieces: ['#E8C77A', '#C58B4B', '#7FA04A'], seed: 0 },
  ],
  vegetarien: [
    { marinade: '#E8A93B', pieces: ['#E08A2B', '#7FA04A', '#F2D77A'], seed: 0 },
    { marinade: '#E3B93A', pieces: ['#D9B25A', '#3F7A3F', '#E8A93B'], seed: 0 },
  ],
  soupes: [
    { marinade: '#C7742E', pieces: ['#7C9A4B', '#C0392B', '#D9B25A'], seed: 0 },
    { marinade: '#E3A02F', pieces: ['#E08A2B', '#7FA04A', '#F2D77A'], seed: 0 },
    { marinade: '#E88F3A', pieces: ['#E88F3A', '#F2B84A', '#C0392B'], seed: 0 },
  ],
  ramadan: [
    { marinade: '#C7742E', pieces: ['#7C9A4B', '#C0392B', '#D9B25A'], seed: 0 },
    { marinade: '#B5452B', pieces: ['#8E2F1E', '#C0392B', '#D9663A'], seed: 0 },
    { marinade: '#E3A02F', pieces: ['#E08A2B', '#7FA04A', '#F2D77A'], seed: 0 },
  ],
};
const FALLBACK: SachetLook[] = [{ marinade: '#E8A93B', pieces: ['#E08A2B', '#7FA04A', '#F2D77A'], seed: 0 }];

/** Petit hachage stable d'une chaîne (pour varier les sachets sans hasard à l'affichage). */
export function hash(text: string): number {
  let h = 7;
  for (let i = 0; i < text.length; i++) h = (h * 31 + text.charCodeAt(i)) % 2147483647;
  return h || 1;
}

export function sachetLook(meal: Pick<ReadyMeal, 'id' | 'aisle'>): SachetLook {
  const choices = LOOKS[meal.aisle] ?? FALLBACK;
  const h = hash(meal.id);
  return { ...choices[h % choices.length], seed: h };
}

/** Regroupe les rayons en frigos : deux rayons voisins partagent un frigo quand ils ont peu de plats. */
export function groupAisles<A extends { id: string }>(aisles: A[], countOf: (aisleId: string) => number, maxShared = 6): A[][] {
  const frigos: A[][] = [];
  for (let i = 0; i < aisles.length; i++) {
    const next = aisles[i + 1];
    if (next && countOf(aisles[i].id) + countOf(next.id) <= maxShared) {
      frigos.push([aisles[i], next]);
      i++;
    } else {
      frigos.push([aisles[i]]);
    }
  }
  return frigos;
}
