/**
 * Prêt à cuisiner « prêts à cuire » (2e vitrine) et chariot. Le chariot est facturé sans emballage ; la livraison
 * est comptée une seule fois pour toute la commande (portée par les boîtes, ou par le chariot s'il n'y a aucune
 * boîte). Même calcul en millimes que le serveur, qui fait foi. Plats, prix et durées : valeurs simulées.
 * Aucun stock n'existe côté client : un plat est disponible ou « Bientôt de retour » (CLAUDE.md règle 8).
 */

import { describeKey, splitKey, type Variant } from './variants';

export type Storage = 'FRAIS' | 'SURGELE';

export interface Aisle {
  id: string;
  name: string;
}

export interface ReadyMeal {
  id: string;
  aisle: string;
  name: string;
  description: string;
  price: number;
  storage: Storage;
  shelfLifeDays: number;
  cookMinutes: number;
  available: boolean;
  /** Allergènes déclarés (vitrine goûters), gardés pour plus tard : le site client ne les affiche pas pour l'instant. */
  allergens?: string[];
  /** Tailles ou formats proposés (absent ou vide : un seul choix). */
  variants?: Variant[];
}

/** Plafond de sachets par chariot si le serveur ne le dit pas (même valeur que la configuration d'exemple). */
export const DEFAULT_MAX_CART = 12;

export interface ReadyMeals {
  /** Plafond de sachets par chariot (configuration du serveur). */
  maxItemsInCart: number;
  aisles: Aisle[];
  meals: ReadyMeal[];
}

export interface CartLine {
  /** Clé de la ligne : identifiant du plat, suivi de « #variante » si le client en a choisi une (voir variants.ts). */
  mealId: string;
  quantity: number;
}

export interface Cart {
  lines: CartLine[];
}

export const emptyCart = (): Cart => ({ lines: [] });

export function addMeal(cart: Cart, mealId: string): Cart {
  const found = cart.lines.some((l) => l.mealId === mealId);
  return {
    lines: found
      ? cart.lines.map((l) => (l.mealId === mealId ? { ...l, quantity: l.quantity + 1 } : l))
      : [...cart.lines, { mealId, quantity: 1 }],
  };
}

export function decrementMeal(cart: Cart, mealId: string): Cart {
  return {
    lines: cart.lines
      .map((l) => (l.mealId === mealId ? { ...l, quantity: l.quantity - 1 } : l))
      .filter((l) => l.quantity > 0),
  };
}

export function removeMeal(cart: Cart, mealId: string): Cart {
  return { lines: cart.lines.filter((l) => l.mealId !== mealId) };
}

/** Nombre d'articles du chariot (somme des quantités). */
export function cartCount(cart: Cart): number {
  return cart.lines.reduce((sum, l) => sum + l.quantity, 0);
}

export interface PricedLine {
  meal: ReadyMeal;
  /** Clé de la ligne du chariot (plat + variante). */
  key: string;
  /** Variante choisie, s'il y en a une. */
  variant?: Variant;
  /** Prix d'une unité (celui de la variante choisie). */
  unit: number;
  quantity: number;
  total: number;
}

export interface CartPrice {
  lines: PricedLine[];
  items: number;
  delivery: number;
  subtotal: number;
}

const toMillimes = (amount: number) => Math.round(amount * 1000);

/** Prix du chariot ; `delivery` vaut les frais de livraison seulement si le chariot les porte (aucune boîte). */
export function priceCart(cart: Cart, mealsById: Map<string, ReadyMeal>, delivery = 0): CartPrice {
  let items = 0;
  const lines: PricedLine[] = [];
  for (const line of cart.lines) {
    const meal = mealsById.get(splitKey(line.mealId).id);
    if (!meal) continue;
    const { price, variant } = describeKey(mealsById, line.mealId);
    const total = toMillimes(price) * line.quantity;
    items += total;
    lines.push({ meal, key: line.mealId, variant, unit: price, quantity: line.quantity, total: total / 1000 });
  }
  const deliveryMillimes = lines.length > 0 ? toMillimes(delivery) : 0;
  return {
    lines,
    items: items / 1000,
    delivery: deliveryMillimes / 1000,
    subtotal: (items + deliveryMillimes) / 1000,
  };
}

/** « Frais · 2 jours », « Surgelé · 3 mois » : la conservation est toujours écrite, jamais seulement une couleur. */
export function shelfLabel(storage: Storage, days: number): string {
  const duration = days >= 60 ? `${Math.round(days / 30)} mois` : `${days} ${days > 1 ? 'jours' : 'jour'}`;
  return `${storage === 'SURGELE' ? 'Surgelé' : 'Frais'} · ${duration}`;
}
