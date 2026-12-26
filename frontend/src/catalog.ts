/**
 * Catalogue côté client : types de l'API publique et logique d'affichage pure (testée).
 * L'API ne donne que la disponibilité, jamais de quantité de stock (CLAUDE.md règle 8).
 */

import type { Variant } from './variants';

export interface Portion {
  id: string;
  name: string;
  category: string;
  price: number;
  available: boolean;
  /** 1 = le plus vendu ; absent ou null si la portion n'est pas dans le top (FR-30). */
  bestSellerRank?: number | null;
  /** GRAM ou PIECE (FR-25). */
  unit?: string;
  quantity?: number;
  /** Estimation de protéines par portion, protéines seulement (FR-26). */
  proteinGrams?: number | null;
  /** IG approximatif, féculents et pains seulement (FR-27). */
  glycemicIndex?: number | null;
  /** Tailles ou formats proposés (absent ou vide : un seul choix). */
  variants?: Variant[];
}

/** Quantité d'une portion : « 120 g » ou « 3 pièces ». Absente si la configuration ne la donne pas. */
export function quantityLabel(portion: Portion): string | null {
  if (!portion.quantity) return null;
  // Avec plusieurs variantes, la quantité dépend de la taille choisie : elle s'affiche dans la feuille de choix.
  if ((portion.variants?.length ?? 0) > 1) return null;
  if (portion.unit === 'PIECE') return `${portion.quantity} ${portion.quantity > 1 ? 'pièces' : 'pièce'}`;
  return `${portion.quantity} g`;
}

/** Protéines, catégorie Protéines seulement (FR-26) : « ≈ 37 g de protéines ». */
export function proteinLabel(portion: Portion): string | null {
  if (portion.category !== 'PROTEIN' || portion.proteinGrams == null) return null;
  return `≈ ${portion.proteinGrams} g de protéines`;
}

/** Niveau d'IG en toutes lettres (FR-27) : bas ≤ 55, moyen 56 à 69, élevé ≥ 70. */
export function glycemicLevel(index: number): 'bas' | 'moyen' | 'élevé' {
  if (index <= 55) return 'bas';
  if (index <= 69) return 'moyen';
  return 'élevé';
}

/** IG, féculents et pains seulement (FR-27) : « IG ≈ 53 · bas ». */
export function glycemicLabel(portion: Portion): string | null {
  if (portion.category !== 'STARCH' && portion.category !== 'BREAD') return null;
  if (portion.glycemicIndex == null) return null;
  return `IG ≈ ${portion.glycemicIndex} · ${glycemicLevel(portion.glycemicIndex)}`;
}

/** Nombre de portions dans « Les plus vendus » (FR-30). Le serveur ne renvoie jamais plus de rangs. */
export const BEST_SELLERS = 'BEST_SELLERS';

/** Libellés des catégories renvoyées par le backend, dans l'ordre d'affichage. */
const CATEGORY_LABELS: Record<string, string> = {
  PROTEIN: 'Protéines',
  VEGETABLE: 'Légumes',
  SAUCE: 'Sauces',
  SALAD: 'Salades',
  STARCH: 'Féculents',
  BREAD: 'Pains',
};


export const ALL = 'ALL';

export function categoryLabel(category: string): string {
  return CATEGORY_LABELS[category] ?? category;
}

/** Portions classées, du plus vendu au moins vendu (FR-30). */
export function bestSellers(portions: Portion[]): Portion[] {
  return portions
    .filter((p) => p.bestSellerRank != null)
    .sort((a, b) => (a.bestSellerRank ?? 0) - (b.bestSellerRank ?? 0));
}

/**
 * Onglets : « Les plus vendus » en tête (accueil, FR-30) tant qu'un classement existe, puis « Tout »
 * et les catégories présentes, dans l'ordre de la maquette.
 */
export function tabs(portions: Portion[]): { key: string; label: string; count: number }[] {
  // Ordre des catégories = ordre de la réponse du serveur (la Carte du backoffice le règle).
  const present = [...new Set(portions.map((p) => p.category))];
  const top = bestSellers(portions).length;
  return [
    ...(top > 0 ? [{ key: BEST_SELLERS, label: 'Les plus vendus', count: top }] : []),
    { key: ALL, label: 'Tout', count: portions.length },
    ...present.map((c) => ({
      key: c,
      label: categoryLabel(c),
      count: portions.filter((p) => p.category === c).length,
    })),
  ];
}


/** Minuscules sans accents, pour chercher « mechouia » ou « féculent » indifféremment. */
export function normalize(text: string): string {
  return text.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim();
}

/**
 * Portions à afficher. Une recherche porte sur toutes les catégories (nom et catégorie) ; chaque mot
 * doit être trouvé. Sans recherche, on filtre par onglet ; « Tout » trie par catégorie.
 */
export function visiblePortions(portions: Portion[], tab: string, query: string): Portion[] {
  const words = normalize(query).split(/\s+/).filter(Boolean);
  if (words.length > 0) {
    return portions.filter((p) => {
      const haystack = normalize(`${p.name} ${categoryLabel(p.category)}`);
      return words.every((w) => haystack.includes(w));
    });
  }
  if (tab === BEST_SELLERS) {
    return bestSellers(portions);
  }
  if (tab === ALL) {
    const order = [...new Set(portions.map((p) => p.category))];
    return [...portions].sort((a, b) => order.indexOf(a.category) - order.indexOf(b.category));
  }
  return portions.filter((p) => p.category === tab);
}

/** Prix en dinars, comme la maquette : deux décimales, trois s'il reste des millimes. */
export function formatPrice(price: number): string {
  const millimes = Math.round(price * 1000);
  const digits = millimes % 10 === 0 ? 2 : 3;
  return `${(millimes / 1000).toFixed(digits).replace('.', ',')} DT`;
}
