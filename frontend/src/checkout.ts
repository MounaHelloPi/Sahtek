import { portionCount, type Box, type Tray } from './tray';

/**
 * Prix affiché avant de payer (FR-32, FR-34, FR-41). Même calcul que le serveur, en millimes :
 * emballage par boîte remplie, livraison comptée une fois et partagée à parts égales, le reste aux
 * premières boîtes. Le serveur recalcule et fait foi ; ceci n'est qu'un aperçu.
 */
export type Mode = 'DELIVERY' | 'PICKUP';

export interface CheckoutSettings {
  packagingPerBox: number;
  deliveryFee: number;
  deliveryEstimateMinutes: number;
  pickupEstimateMinutes: number;
  /** Heure limite de commande, « HH:mm » (FR-5). */
  orderCutoff: string;
  /** Calculé par le serveur avec son horloge au chargement des réglages. */
  ordersOpen: boolean;
  /** Téléphone fictif du resto, réglage `restaurant.phone` du backend (FR-47) ; absent : valeur de la construction. */
  restaurantPhone?: string;
}

export interface BoxPrice {
  box: Box;
  portions: number;
  packaging: number;
  delivery: number;
  subtotal: number;
}

export interface TrayPrice {
  boxes: BoxPrice[];
  deliveryTotal: number;
  total: number;
}

const toMillimes = (amount: number) => Math.round(amount * 1000);
const fromMillimes = (millimes: number) => millimes / 1000;

/** Les boîtes vides ne sont pas facturées (FR-32). */
export function filledBoxes(tray: Tray): Box[] {
  return tray.boxes.filter((b) => portionCount(b) > 0);
}

export function priceTray(
  tray: Tray,
  priceOf: (portionId: string) => number,
  settings: CheckoutSettings,
  mode: Mode,
): TrayPrice {
  const boxes = filledBoxes(tray);
  const n = Math.max(boxes.length, 1);
  const deliveryMillimes = mode === 'DELIVERY' && boxes.length > 0 ? toMillimes(settings.deliveryFee) : 0;
  const base = Math.floor(deliveryMillimes / n);
  const remainder = deliveryMillimes % n;

  let total = 0;
  const priced = boxes.map((box, i) => {
    const portions = box.lines.reduce((sum, l) => sum + toMillimes(priceOf(l.portionId)) * l.quantity, 0);
    const packaging = toMillimes(settings.packagingPerBox);
    const delivery = base + (i < remainder ? 1 : 0);
    const subtotal = portions + packaging + delivery;
    total += subtotal;
    return {
      box,
      portions: fromMillimes(portions),
      packaging: fromMillimes(packaging),
      delivery: fromMillimes(delivery),
      subtotal: fromMillimes(subtotal),
    };
  });
  return { boxes: priced, deliveryTotal: fromMillimes(deliveryMillimes), total: fromMillimes(total) };
}

export function estimatedMinutes(settings: CheckoutSettings, mode: Mode): number {
  return mode === 'DELIVERY' ? settings.deliveryEstimateMinutes : settings.pickupEstimateMinutes;
}

/** Libellé du total sous la vitrine (FR-41, FR-42). */
export function totalLabel(mode: Mode): string {
  return mode === 'DELIVERY' ? 'Total, emballage et livraison inclus' : 'Total, emballage inclus';
}

export function etaLabel(settings: CheckoutSettings, mode: Mode): string {
  const minutes = estimatedMinutes(settings, mode);
  return mode === 'DELIVERY' ? `livraison estimée ${minutes} min` : `retrait estimé ${minutes} min`;
}

/** Numéro tunisien à 8 chiffres, avec ou sans indicatif (+216 ou 00216) ; `null` s'il n'est pas valide. */
export function normalizePhone(raw: string): string | null {
  let digits = raw.replace(/[\s.\-()]/g, '');
  if (digits.startsWith('+216')) digits = digits.slice(4);
  else if (digits.startsWith('00216')) digits = digits.slice(5);
  return /^\d{8}$/.test(digits) ? digits : null;
}
