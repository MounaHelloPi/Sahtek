import { useCallback, useEffect, useRef, useState } from 'react';
import { OrderError, placeOrder, type OrderConfirmation } from '../api';
import type { Portion } from '../catalog';
import { filledBoxes, normalizePhone, type CheckoutSettings, type Mode } from '../checkout';
import type { Position } from '../location';
import type { Cart, ReadyMeal } from '../readyMeals';
import { playCashRegister } from '../effects/audio';
import { prefersReducedMotion } from '../effects/motion';
import { emptyTray, portionCount, removeEmptyBoxes, type Tray } from '../tray';
import { splitKey } from '../variants';

/** « variantId » seulement quand la ligne en porte un. */
const variantPart = (key: string) => {
  const { variantId } = splitKey(key);
  return variantId ? { variantId } : {};
};

export type View = 'vitrine' | 'caisse' | 'done';

/** Durée du départ du tapis vers la caisse (FR-36), comme dans la maquette. */
export const BELT_MS = 1000;

interface Options {
  tray: Tray;
  apply: (change: (tray: Tray) => Tray) => void;
  portionsById: Map<string, Portion>;
  /** Chariot de repas prêts à cuire : s'ajoute aux boîtes dans la même commande. */
  cart: Cart;
  mealsById: Map<string, ReadyMeal>;
  /** Appelé quand une nouvelle commande repart de zéro. */
  onNewOrder: () => void;
  settings: CheckoutSettings | null;
  /** Appelé en quittant la vitrine : fermer le gros plan et le bandeau « Annuler ». */
  onLeaveVitrine: () => void;
}

/**
 * Parcours vitrine → caisse → confirmation (FR-36, FR-42) : retrait, adresse, paiement simulé.
 * Le serveur recalcule le prix et vérifie la disponibilité ; ses réponses s'affichent telles quelles.
 */
export function useCheckoutFlow({ tray, apply, portionsById, cart, mealsById, onNewOrder, settings, onLeaveVitrine }: Options) {
  const [view, setView] = useState<View>('vitrine');
  const [mode, setMode] = useState<Mode>('DELIVERY'); // livraison par défaut (FR-42)
  const [address, setAddress] = useState('');
  // Données personnelles : en mémoire seulement, jamais écrites dans le stockage du navigateur.
  const [phone, setPhone] = useState('');
  const [position, setPosition] = useState<Position | null>(null);
  const [running, setRunning] = useState(false);
  const [paying, setPaying] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [order, setOrder] = useState<{ confirmation: OrderConfirmation; portions: number; articles: number } | null>(null);
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  useEffect(() => () => clearTimeout(timer.current), []);

  /** « Aller à la caisse » : le tapis roule, les boîtes partent, puis la caisse s'affiche. */
  const goCaisse = useCallback(() => {
    onLeaveVitrine();
    apply(removeEmptyBoxes);
    setError(null);
    if (prefersReducedMotion()) {
      setView('caisse');
      return;
    }
    setRunning(true);
    timer.current = setTimeout(() => {
      setView('caisse');
      setRunning(false);
    }, BELT_MS);
  }, [apply, onLeaveVitrine]);

  /** Sélecteur de zone : la caisse tout de suite, sans le départ du tapis. */
  const showCaisse = useCallback(() => {
    onLeaveVitrine();
    apply(removeEmptyBoxes);
    setError(null);
    setView('caisse');
  }, [apply, onLeaveVitrine]);

  const backToVitrine = useCallback(() => {
    setError(null);
    setView('vitrine');
  }, []);

  const pay = useCallback(async () => {
    if (paying || !settings) return;
    const boxes = filledBoxes(tray);
    const digits = normalizePhone(phone);
    if (mode === 'DELIVERY' && ((address.trim() === '' && !position) || digits === null)) return;
    setPaying(true);
    setError(null);
    try {
      const confirmation = await placeOrder({
        mode,
        address: address.trim(),
        boxes: boxes.map((b) => ({
          name: b.name.trim(),
          items: b.lines.map((l) => ({ portionId: splitKey(l.portionId).id, quantity: l.quantity, ...variantPart(l.portionId) })),
        })),
        ...(cart.lines.length > 0 ? { cart: cart.lines.map((l) => ({ mealId: splitKey(l.mealId).id, quantity: l.quantity, ...variantPart(l.mealId) })) } : {}),
        ...(mode === 'DELIVERY' && digits ? { phone: digits } : {}),
        ...(mode === 'DELIVERY' && position ? { latitude: position.latitude, longitude: position.longitude } : {}),
      });
      setOrder({
        confirmation,
        portions: boxes.reduce((sum, b) => sum + portionCount(b), 0),
        articles: cart.lines.reduce((sum, l) => sum + l.quantity, 0),
      });
      playCashRegister();
      setView('done');
    } catch (failure) {
      if (failure instanceof OrderError && failure.status === 409 && failure.portionId) {
        const meal = mealsById.get(failure.portionId);
        if (meal) {
          setError(`« ${meal.name} » est bientôt de retour. Retire-le du chariot, puis réessaie.`);
        } else {
          const name = portionsById.get(failure.portionId)?.name ?? 'Une portion';
          setError(`Je n’ai pas assez de « ${name} » pour cette quantité. Baisse la quantité ou retire-la, puis réessaie.`);
        }
      } else if (failure instanceof OrderError) {
        setError(failure.message);
      } else {
        setError('La commande a échoué. Réessaie dans un instant.');
      }
    } finally {
      setPaying(false);
    }
  }, [paying, settings, tray, mode, address, phone, position, cart, portionsById, mealsById]);

  /** « Nouvelle commande » : une seule boîte vide, livraison par défaut, adresse effacée (FR-42). */
  const newOrder = useCallback(() => {
    apply(() => emptyTray());
    setMode('DELIVERY');
    setAddress('');
    setPhone('');
    setPosition(null);
    onNewOrder();
    setError(null);
    setOrder(null);
    setView('vitrine');
  }, [apply, onNewOrder]);

  return { view, mode, setMode, address, setAddress, phone, setPhone, position, setPosition, running, paying, error, order, goCaisse, showCaisse, backToVitrine, pay, newOrder };
}
