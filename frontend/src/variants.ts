/**
 * Variantes d'un produit (taille, format) et lignes qui les portent. Une ligne du plateau ou du chariot est repérée par une
 * clé : l'identifiant du produit, suivi de « # » et de l'identifiant de la variante si le client en a choisi une. Ainsi
 * « Petite » et « Grande » du même produit sont deux lignes, et tout le reste du code (ajout, retrait, déplacement) marche
 * sur la clé sans rien savoir des variantes. Une clé sans variante vaut la variante principale. Aucun stock côté client.
 */

export interface Variant {
  id: string;
  label: string;
  format: string;
  price: number;
  /** Prix au kilo, quand il a un sens. */
  pricePerKg?: number | null;
  /** Sur commande : préparée pour demain, jamais lue dans un stock. */
  onDemand: boolean;
}

/** « Sachet 400 g » : libellé et format, sans doublon (même règle que le serveur pour les lignes de commande). */
export function variantText(v: Variant): string {
  const label = v.label.trim();
  const format = v.format.trim();
  if (!label) return format;
  return !format || label.includes(format) ? label : `${label} ${format}`;
}

/** Texte affiché quand une variante est sur commande, avant de valider (Mouna, 26 déc.). */
export const ON_DEMAND_LABEL = 'Sur commande · prêt demain';

export function lineKey(id: string, variantId?: string | null): string {
  return variantId ? `${id}#${variantId}` : id;
}

export function splitKey(key: string): { id: string; variantId?: string } {
  const i = key.indexOf('#');
  return i < 0 ? { id: key } : { id: key.slice(0, i), variantId: key.slice(i + 1) };
}

/** Variante principale : la première en vente, à défaut la première (le serveur applique la même règle). */
export function mainVariant(variants: Variant[] | undefined): Variant | undefined {
  return variants?.find((v) => !v.onDemand) ?? variants?.[0];
}

/** Variante d'une clé : celle choisie, sinon la principale ; absente si le produit n'a pas de variante. */
export function variantOf(variants: Variant[] | undefined, key: string): Variant | undefined {
  const { variantId } = splitKey(key);
  return variants?.find((v) => v.id === variantId) ?? mainVariant(variants);
}

/** Faut-il demander au client ? Oui s'il y a plusieurs variantes, ou une seule sur commande (le délai doit se voir). */
export function needsChoice(variants: Variant[] | undefined): boolean {
  return !!variants && (variants.length > 1 || (variants.length === 1 && variants[0].onDemand));
}

/** Nom, prix et libellé de variante d'une clé, d'après un produit (portion ou plat) qui porte `name`, `price`, `variants`. */
export function describeKey(
  byId: Map<string, { name: string; price: number; variants?: Variant[] }>,
  key: string,
): { name: string; price: number; variant?: Variant } {
  const item = byId.get(splitKey(key).id);
  if (!item) return { name: splitKey(key).id, price: 0 };
  const variant = splitKey(key).variantId ? variantOf(item.variants, key) : undefined;
  return { name: item.name, price: variant ? variant.price : item.price, variant };
}

/** Quantité d'un produit toutes variantes confondues (pastille « ×n », bouton « Retirer »). */
export function quantityOfItem(lines: { key: string; quantity: number }[], id: string): number {
  return lines.reduce((sum, l) => sum + (splitKey(l.key).id === id ? l.quantity : 0), 0);
}

/** « Escalope grillée (Grande) » : nom du produit, suivi de la variante choisie s'il y en a une. */
export function keyLabel(
  byId: Map<string, { name: string; price: number; variants?: Variant[] }>,
  key: string,
): string {
  const { name, variant } = describeKey(byId, key);
  return variant ? `${name} (${variantText(variant)})` : name;
}
