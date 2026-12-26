import { apiUrl } from './config';
import type { Portion } from './catalog';
import type { Variant } from './variants';
import type { CheckoutSettings, Mode } from './checkout';
import { DEFAULT_MAX_CART, type ReadyMeals, type Storage } from './readyMeals';

/** GET /api/catalog : catalogue public, avec la seule disponibilité (pas de quantité). */
export async function fetchCatalog(signal?: AbortSignal): Promise<Portion[]> {
  const response = await fetch(apiUrl('/api/catalog'), { signal, headers: { Accept: 'application/json' } });
  if (!response.ok) {
    throw new Error(`Catalogue indisponible (HTTP ${response.status})`);
  }
  const body: unknown = await response.json();
  if (!Array.isArray(body)) {
    throw new Error('Catalogue illisible');
  }
  return body.map((entry) => ({
    id: String(entry.id),
    name: String(entry.name),
    category: String(entry.category),
    price: Number(entry.price),
    available: Boolean(entry.available),
    bestSellerRank: entry.bestSellerRank == null ? null : Number(entry.bestSellerRank),
    unit: entry.unit == null ? undefined : String(entry.unit),
    quantity: entry.quantity == null ? undefined : Number(entry.quantity),
    proteinGrams: entry.proteinGrams == null ? null : Number(entry.proteinGrams),
    glycemicIndex: entry.glycemicIndex == null ? null : Number(entry.glycemicIndex),
    variants: readVariants(entry.variants),
  }));
}

/** GET /api/checkout/settings : emballage par boîte, livraison et délais (valeurs de la configuration). */
export async function fetchCheckoutSettings(signal?: AbortSignal): Promise<CheckoutSettings> {
  const response = await fetch(apiUrl('/api/checkout/settings'), { signal, headers: { Accept: 'application/json' } });
  if (!response.ok) {
    throw new Error(`Réglages de la caisse indisponibles (HTTP ${response.status})`);
  }
  const body = (await response.json()) as Record<string, unknown>;
  return {
    packagingPerBox: Number(body.packagingPerBox),
    deliveryFee: Number(body.deliveryFee),
    deliveryEstimateMinutes: Number(body.deliveryEstimateMinutes),
    pickupEstimateMinutes: Number(body.pickupEstimateMinutes),
    orderCutoff: String(body.orderCutoff ?? ""),
    ordersOpen: body.ordersOpen !== false,
    restaurantPhone: typeof body.restaurantPhone === 'string' && body.restaurantPhone.trim() ? body.restaurantPhone : undefined,
  };
}

/** Variantes d'un produit telles que l'API les donne (aucune référence, aucun stock) ; absentes : liste vide. */
function readVariants(raw: unknown): Variant[] {
  if (!Array.isArray(raw)) return [];
  return raw.map((v) => ({
    id: String(v.id),
    label: String(v.label ?? ''),
    format: String(v.format ?? ''),
    price: Number(v.price),
    pricePerKg: v.pricePerKg == null ? null : Number(v.pricePerKg),
    onDemand: Boolean(v.onDemand),
  }));
}

/** GET /api/ready-meals : rayons et plats prêts à cuire, avec la seule disponibilité (jamais de stock). */
export async function fetchReadyMeals(signal?: AbortSignal, path = '/api/ready-meals'): Promise<ReadyMeals> {
  const response = await fetch(apiUrl(path), { signal, headers: { Accept: 'application/json' } });
  if (!response.ok) {
    throw new Error(`Prêt à cuisiner indisponibles (HTTP ${response.status})`);
  }
  const body = (await response.json()) as { aisles?: unknown; meals?: unknown; maxItemsInCart?: unknown };
  if (!Array.isArray(body.aisles) || !Array.isArray(body.meals)) {
    throw new Error('Prêt à cuisiner illisibles');
  }
  const max = Number(body.maxItemsInCart);
  return {
    maxItemsInCart: Number.isFinite(max) && max > 0 ? max : DEFAULT_MAX_CART,
    aisles: body.aisles.map((a) => ({ id: String(a.id), name: String(a.name) })),
    meals: body.meals.map((m) => ({
      id: String(m.id),
      aisle: String(m.aisle),
      name: String(m.name),
      description: String(m.description ?? ''),
      price: Number(m.price),
      storage: (m.storage === 'SURGELE' ? 'SURGELE' : 'FRAIS') as Storage,
      shelfLifeDays: Number(m.shelfLifeDays),
      cookMinutes: Number(m.cookMinutes),
      available: Boolean(m.available),
      ...(Array.isArray(m.allergens) ? { allergens: m.allergens.map(String) } : {}),
      variants: readVariants(m.variants),
    })),
  };
}

/** GET /api/gouters : la vitrine « Goûters healthy » (même forme, avec les allergènes ; jamais de stock). */
export const fetchGouters = (signal?: AbortSignal) => fetchReadyMeals(signal, '/api/gouters');

export interface OrderPayload {
  mode: Mode;
  address: string;
  boxes: { name: string; items: { portionId: string; quantity: number; variantId?: string }[] }[];
  /** Chariot de repas prêts à cuire (absent s'il est vide). */
  cart?: { mealId: string; quantity: number; variantId?: string }[];
  /** Obligatoire en livraison : 8 chiffres. Jamais affiché ni journalisé en clair côté serveur. */
  phone?: string;
  latitude?: number;
  longitude?: number;
}

export interface OrderConfirmation {
  orderId: string;
  total: number;
  mode: Mode;
  address: string;
  estimatedMinutes: number;
  deliveryFee: number;
  /** Sous-total de chaque boîte, emballage et part de livraison compris. */
  boxes: { name: string; delivery: number; subtotal: number }[];
  /** Vrai si une ligne est sur commande : toute la commande est prête demain. */
  readyTomorrow?: boolean;
  /** Plats prêts à cuire de la commande (absent s'il n'y en a pas) ; `delivery` : la livraison si aucune boîte ne la porte. */
  cart?: { lines: { name: string; quantity: number; total: number; variant?: string | null }[]; items: number; delivery: number };
}

/** Échec d'une commande : `portionId` est renseigné quand une portion vient de s'épuiser (409). */
export class OrderError extends Error {
  readonly status: number;
  readonly portionId: string | null;

  constructor(status: number, message: string, portionId: string | null = null) {
    super(message);
    this.status = status;
    this.portionId = portionId;
  }
}

/** POST /api/orders. Le serveur recalcule le prix et vérifie la disponibilité : il fait foi. */
export async function placeOrder(payload: OrderPayload): Promise<OrderConfirmation> {
  let response: Response;
  try {
    response = await fetch(apiUrl('/api/orders'), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify(payload),
    });
  } catch {
    throw new OrderError(0, 'La caisse ne répond pas pour l’instant. Réessaie dans un instant.');
  }
  const body = (await response.json().catch(() => ({}))) as Record<string, unknown>;
  if (!response.ok) {
    const portionId = typeof body.portionId === 'string' ? body.portionId : null;
    const message =
      typeof body.message === 'string'
        ? body.message
        : response.status >= 500
          ? 'La caisse ne répond pas pour l’instant. Réessaie dans un instant.'
          : 'La commande a échoué. Vérifie ton plateau et réessaie.';
    throw new OrderError(response.status, message, portionId);
  }
  return {
    orderId: String(body.orderId),
    total: Number(body.total),
    mode: body.mode === 'PICKUP' ? 'PICKUP' : 'DELIVERY',
    address: String(body.address ?? ''),
    estimatedMinutes: Number(body.estimatedMinutes),
    deliveryFee: Number(body.deliveryFee),
    boxes: Array.isArray(body.boxes)
      ? body.boxes.map((b: Record<string, unknown>) => ({ name: String(b.name ?? ''), delivery: Number(b.delivery ?? 0), subtotal: Number(b.subtotal) }))
      : [],
    cart: orderedCart(body.cart),
    readyTomorrow: body.readyTomorrow === true,
  };
}

function orderedCart(raw: unknown): OrderConfirmation['cart'] {
  const cart = raw as { lines?: Record<string, unknown>[]; items?: unknown; delivery?: unknown } | null | undefined;
  if (!cart || !Array.isArray(cart.lines) || cart.lines.length === 0) return undefined;
  return {
    lines: cart.lines.map((l) => ({ name: String(l.name ?? ''), quantity: Number(l.quantity ?? 0), total: Number(l.total ?? 0), variant: l.variant == null ? null : String(l.variant) })),
    items: Number(cart.items ?? 0),
    delivery: Number(cart.delivery ?? 0),
  };
}
