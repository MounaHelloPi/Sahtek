/**
 * Catalogue côté client : types de l'API publique et logique d'affichage pure (testée).
 * L'API ne donne que la disponibilité, jamais de quantité de stock (CLAUDE.md règle 8).
 */

export interface Portion {
  id: string;
  name: string;
  category: string;
  price: number;
  available: boolean;
}

/** Libellés des catégories renvoyées par le backend, dans l'ordre d'affichage. */
const CATEGORY_LABELS: Record<string, string> = {
  PROTEIN: 'Protéines',
  VEGETABLE: 'Légumes',
  SAUCE: 'Sauces',
  SALAD: 'Salades',
  STARCH: 'Féculents',
  BREAD: 'Pains',
};

const CATEGORY_ORDER = Object.keys(CATEGORY_LABELS);

export const ALL = 'ALL';

export function categoryLabel(category: string): string {
  return CATEGORY_LABELS[category] ?? category;
}

/** Onglets : « Tout » puis les catégories présentes, dans l'ordre de la maquette. */
export function tabs(portions: Portion[]): { key: string; label: string; count: number }[] {
  const present = [...new Set(portions.map((p) => p.category))].sort(byCategoryOrder);
  return [
    { key: ALL, label: 'Tout', count: portions.length },
    ...present.map((c) => ({
      key: c,
      label: categoryLabel(c),
      count: portions.filter((p) => p.category === c).length,
    })),
  ];
}

function byCategoryOrder(a: string, b: string): number {
  const rank = (c: string) => (CATEGORY_ORDER.includes(c) ? CATEGORY_ORDER.indexOf(c) : CATEGORY_ORDER.length);
  return rank(a) - rank(b) || a.localeCompare(b, 'fr');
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
  if (tab === ALL) {
    return [...portions].sort((a, b) => byCategoryOrder(a.category, b.category));
  }
  return portions.filter((p) => p.category === tab);
}

/** Prix en dinars, comme la maquette : deux décimales, trois s'il reste des millimes. */
export function formatPrice(price: number): string {
  const millimes = Math.round(price * 1000);
  const digits = millimes % 10 === 0 ? 2 : 3;
  return `${(millimes / 1000).toFixed(digits).replace('.', ',')} DT`;
}
