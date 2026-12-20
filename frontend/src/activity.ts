import type { Portion } from './catalog';

/**
 * Bandeau d'activité de la scène (FR-1d). Décision de Mouna : un produit hors stock ne s'affiche
 * pas, et le client ne voit aucun chiffre de stock (CLAUDE.md règle 8). Le bandeau ne dit donc
 * qu'une chose : une portion revient en vitrine (lot prêt). Jamais « épuisée » ni « stock bas ».
 */

/** Portions qui reviennent en vitrine entre deux états : indisponible avant, disponible après. */
export function restockedPortions(previous: Portion[], next: Portion[]): Portion[] {
  const before = new Map(previous.map((p) => [p.id, p.available]));
  return next.filter((p) => p.available && before.get(p.id) === false);
}

/** Texte du bandeau pour un lot prêt ; `null` s'il n'y a rien à annoncer. */
export function restockBanner(restocked: Portion[]): string | null {
  if (restocked.length === 0) return null;
  const names = restocked.map((p) => p.name);
  const list = names.length === 1 ? names[0] : `${names.slice(0, -1).join(', ')} et ${names[names.length - 1]}`;
  const verb = names.length === 1 ? 'est' : 'sont';
  return `Lot prêt : ${list} ${verb} de retour en vitrine.`;
}
