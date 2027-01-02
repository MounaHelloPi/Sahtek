import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState, type PointerEvent as ReactPointerEvent } from 'react';
import { categoryLabel, proteinLabel, type Portion } from './catalog';
import { ActivityBanner } from './components/ActivityBanner';
import { Belt } from './components/Belt';
import { BoxOnBelt } from './components/BoxOnBelt';
import { BoxZoom } from './components/BoxZoom';
import { VariantSheet } from './components/VariantSheet';
import { Caisse } from './components/Caisse';
import { Confirmation } from './components/Confirmation';
import { SamiSuggestion } from './components/SamiSuggestion';
import { otherShopSuggestion } from './suggest';
import { Chariot, type BoxActions } from './components/Chariot';
import { BoxFlight, type Flight } from './components/BoxFlight';
import { ShopFrais } from './components/ShopFrais';
import { DragGhost } from './components/DragGhost';
import { EdgeArrows } from './components/EdgeArrows';
import { Panorama } from './components/Panorama';
import { MobileDock } from './components/MobileDock';
import { PhoneLink } from './components/PhoneLink';
import { resolvePhone } from './config';
import { TraySheet } from './components/TraySheet';
import { ZoneTabs } from './components/ZoneTabs';
import { Logo } from './components/Logo';
import { Pile } from './components/Pile';
import { Sami } from './components/Sami';
import { SamiChat } from './components/SamiChat';
import { applySamiActions } from './sami';
import { UndoBar } from './components/UndoBar';
import { Vitrine } from './components/Vitrine';
import { ZoneBar, type Shop, type Zone } from './components/ZoneBar';
import { ZoneHotspot } from './components/ZoneHotspot';
import { etaLabel, priceTray, totalLabel } from './checkout';
import { useCatalog } from './hooks/useCatalog';
import { useReadyMeals } from './hooks/useReadyMeals';
import { describeKey, keyLabel, lineKey, needsChoice } from './variants';
import { DEFAULT_MAX_CART, addMeal, cartCount, decrementMeal, emptyCart, priceCart, removeMeal, type Cart, type ReadyMeal } from './readyMeals';
import { useCheckoutFlow } from './hooks/useCheckoutFlow';
import { useCheckoutSettings } from './hooks/useCheckoutSettings';
import { useMobile, useWide } from './hooks/useMobile';
import { usePortionDrag, type DropTarget } from './hooks/usePortionDrag';
import { useTray } from './hooks/useTray';
import { playHeelSteps } from './effects/audio';
import { flyIcon, prefersReducedMotion } from './effects/motion';
import { measureBelt, rollBelt } from './effects/belt';
import { playToc } from './effects/toc';
import {
  addPortion,
  boxLabel,
  clearBox,
  countsByPortion,
  decrement,
  deleteBox,
  movePortion,
  portionCount,
  portionsTotal,
  removeLine,
  renameBox,
  selectBox,
  takeBox,
  cartBox,
  uncartBox,
  type Box,
  type Tray,
} from './tray';

type Motion = { boxId: number; kind: 'arrive' | 'land' } | null;

/** Durée des petites animations de boîte (arrivée, portion posée), en millisecondes. */
const MOTION_MS = 900;
/** Durée du message « Raté… » et du tremblement de la carte (FR-46c), comme dans la maquette. */
const MISS_MS = 1800;
/** Durée de l'avancée vers la porte, de l'entrée à la vitrine (FR-38). */
export const WALK_MS = 1900;
/** Durée du fondu d'arrivée dans la vitrine. */
const ARRIVE_MS = 700;
/** Ordre des zones sur la bande de la caméra : entrée, vitrine, caisse (FR-1a). */
const ZONE_INDEX: Record<Zone, number> = { entree: 0, vitrine: 1, caisse: 2 };

/** Rectangle de l'icône d'une carte (point de départ ou d'arrivée d'un vol). */
function iconOf(card: HTMLElement): { icon: Element | null; rect: DOMRect } {
  const icon = card.querySelector('svg');
  return { icon, rect: (icon ?? card).getBoundingClientRect() };
}

function boxElement(boxId: number): HTMLElement | null {
  return document.querySelector<HTMLElement>(`[data-drop="box:${boxId}"]`);
}

/** Nom écrit sur la boîte en vol : le sien, sinon « Boîte n ». */
function shortLabel(tray: Tray, boxId: number): string {
  const index = tray.boxes.findIndex((b) => b.id === boxId);
  return tray.boxes[index]?.name.trim() || `Boîte ${index + 1}`;
}

interface AppProps {
  /** Le lien s'ouvre toujours sur l'entrée (FR-38) ; les tests démarrent dans la vitrine. */
  start?: 'entree' | 'vitrine';
}

export function App({ start = 'entree' }: AppProps) {
  // Sous 600 px (portrait) : onglets en bas, plateau du bas, feuilles (SPEC FR-1a, FR-37, FR-46).
  const mobile = useMobile();
  const [trayOpen, setTrayOpen] = useState(false);
  const [bannerNote, setBannerNote] = useState('');
  const swipe = useRef<{ x: number; y: number } | null>(null);
  const [entered, setEntered] = useState(start === 'vitrine');
  const [walking, setWalking] = useState(false);
  const [arrived, setArrived] = useState(false);
  const walkTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  // Caméra (FR-1a) : sans transition quand on saute, par exemple après la marche vers la porte.
  const [snap, setSnap] = useState(false);
  const snapTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const panels = useRef<(HTMLElement | null)[]>([]);
  const [viewHeight, setViewHeight] = useState<number | undefined>(undefined);
  // Ambiance sonore optionnelle, coupée par défaut (FR-1f).
  const { load, retry } = useCatalog();
  // Deux boutiques coexistent : portions cuites (boîtes) et repas préparés (chariot), une seule caisse.
  const [shop, setShop] = useState<Shop>('cuites');
  // Suggestion de Sami à la caisse : une seule fois par visite (idle → shown → done).
  const [suggestState, setSuggestState] = useState<'idle' | 'shown' | 'done'>('idle');
  const [cart, setCart] = useState<Cart>(emptyCart);
  /** Choix de variante en cours (feuille ouverte avant l'ajout) ; la portion ou le plat attend la réponse du client. */
  const [choice, setChoice] = useState<
    | { kind: 'portion'; portion: Portion; card?: HTMLElement; target?: DropTarget }
    | { kind: 'meal'; meal: ReadyMeal }
    | null
  >(null);
  const [choiceError, setChoiceError] = useState<string | null>(null);
  const { load: fraisLoad, retry: fraisRetry } = useReadyMeals();
  // Les goûters ne se chargent qu'à l'ouverture de leur vitrine (le serveur gratuit se réveille lentement).
  const { load: goutersLoad, retry: goutersRetry } = useReadyMeals('gouters', shop === 'gouters');
  const mealsById = useMemo(
    () =>
      new Map<string, ReadyMeal>(
        [...(fraisLoad.state === 'ready' ? fraisLoad.data.meals : []), ...(goutersLoad.state === 'ready' ? goutersLoad.data.meals : [])].map((m) => [m.id, m]),
      ),
    [fraisLoad, goutersLoad],
  );
  const articles = cartCount(cart);
  const { tray, apply, applyUndoable, undo, undoLast, dismissUndo } = useTray();
  const [zoomId, setZoomId] = useState<number | null>(null);
  const [motion, setMotion] = useState<Motion>(null);
  const [lifting, setLifting] = useState(false);
  const [flight, setFlight] = useState<(Flight & { edit?: boolean }) | null>(null);
  const wide = useWide();
  const beltBefore = useRef<ReturnType<typeof measureBelt> | null>(null);
  const [announce, setAnnounce] = useState('');
  const [missedId, setMissedId] = useState<string | null>(null);
  const [missShown, setMissShown] = useState(false);
  const [samiOpen, setSamiOpen] = useState(false);
  /** Vrai quand le dernier appel à Sami a échoué : sa vignette est grisée (FR-46f). */
  const [samiDown, setSamiDown] = useState(false);
  const missTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const zoomOpener = useRef<HTMLElement | null>(null);
  const zoomedBox = useRef<number | null>(null);
  const motionTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  const portions = useMemo(() => (load.state === 'ready' ? load.portions : []), [load]);
  const portionsById = useMemo(() => new Map(portions.map((p) => [p.id, p])), [portions]);
  const samiPortions = useMemo(
    () => [...portionsById.values()].map((p) => ({ id: p.id, name: p.name })),
    [portionsById],
  );
  const nameOf = useCallback((key: string) => keyLabel(portionsById, key), [portionsById]);
  const priceOf = useCallback((key: string) => describeKey(portionsById, key).price, [portionsById]);
  const counts = useMemo(() => countsByPortion(tray), [tray]);
  const settings = useCheckoutSettings();
  const phone = useMemo(() => resolvePhone(settings?.restaurantPhone), [settings?.restaurantPhone]);
  const empty = tray.boxes.every((b) => portionCount(b) === 0);

  const closeZoomNow = useCallback(() => setZoomId(null), []);
  const flow = useCheckoutFlow({
    tray,
    apply,
    portionsById,
    cart,
    mealsById,
    onNewOrder: useCallback(() => {
      setCart(emptyCart());
      setSuggestState('idle');
    }, []),
    settings,
    onLeaveVitrine: useCallback(() => {
      closeZoomNow();
      dismissUndo();
    }, [closeZoomNow, dismissUndo]),
  });
  const { view, mode } = flow;
  const price = settings ? priceTray(tray, priceOf, settings, mode) : null;
  // Sans les tarifs (serveur muet), on n'affiche que les portions plutôt qu'un total faux.
  // Dans la vitrine, aucun frais de livraison n'est compté ni affiché : il n'apparaît qu'à la caisse (Mouna, 24 déc.).
  const vitrinePrice = settings ? priceTray(tray, priceOf, settings, 'PICKUP') : null;
  const traySubtotal = vitrinePrice ? vitrinePrice.total : portionsTotal(tray, priceOf);
  // La livraison est comptée une fois : portée par les boîtes, ou par le chariot s'il n'y a aucune boîte.
  const chariotDelivery = mode === 'DELIVERY' && settings && price && price.boxes.length === 0 ? settings.deliveryFee : 0;
  const chariotPrice = useMemo(() => priceCart(cart, mealsById, chariotDelivery), [cart, mealsById, chariotDelivery]);
  // Chariot unique : les boîtes de portions cuites et les sachets du rayon frais se paient ensemble (Mouna, 24 déc.).
  const total = traySubtotal + chariotPrice.items;
  const chariotBoxes = useMemo(
    () =>
      (vitrinePrice?.boxes ?? []).map((b) => ({
        id: b.box.id,
        label: boxLabel(tray, b.box.id),
        name: b.box.name,
        number: tray.boxes.indexOf(b.box) + 1,
        items: b.box.lines.map((l) => ({ id: l.portionId, name: nameOf(l.portionId), quantity: l.quantity })),
        portions: portionCount(b.box),
        subtotal: b.subtotal,
        carted: b.box.carted === true,
        cartOrder: b.box.cartOrder,
      })),
    [vitrinePrice, tray, nameOf],
  );
  const [sway, setSway] = useState(false);
  useEffect(() => {
    if (view !== 'caisse') return;
    setSway(true);
    const t = setTimeout(() => setSway(false), 1500);
    return () => clearTimeout(t);
  }, [view]);

  useEffect(
    () => () => {
      clearTimeout(motionTimer.current);
      clearTimeout(missTimer.current);
      clearTimeout(walkTimer.current);
      clearTimeout(snapTimer.current);
    },
    [],
  );

  // Mobile : l'annonce passe aussi 2,5 s dans le bandeau du haut (« Boîte 1 créée · … »).
  useEffect(() => {
    if (!mobile || !announce) return;
    setBannerNote(announce);
    const t = setTimeout(() => setBannerNote(''), 2500);
    return () => clearTimeout(t);
  }, [mobile, announce]);

  const zone: Zone = !entered ? 'entree' : view === 'vitrine' ? 'vitrine' : 'caisse';
  const zoneIndex = ZONE_INDEX[zone];
  const { backToVitrine, showCaisse } = flow;

  // Le chat (FR-37) et la feuille du plateau n'existent que dans la vitrine : changer de zone les ferme.
  useEffect(() => {
    if (zone === 'vitrine') return;
    setTrayOpen(false);
    setSamiOpen(false);
  }, [zone]);

  /** Le prochain changement de zone se fait sans glissement (arrivée après la marche). */
  const snapNext = useCallback(() => {
    setSnap(true);
    clearTimeout(snapTimer.current);
    snapTimer.current = setTimeout(() => setSnap(false), 60);
  }, []);

  /** Entrée → vitrine : la caméra avance vers la porte, puis la vitrine apparaît en fondu (FR-38). */
  const enter = useCallback((target?: Shop) => {
    if (walking) return;
    if (target) setShop(target);
    const arrive = () => {
      // Rien ne doit rester décalé après la marche (un focus hors champ peut faire défiler la caméra).
      document.querySelectorAll('.camera-view, .camera, .zone-panel, .zone-panel__scroll').forEach((el) => {
        el.scrollLeft = 0;
      });
      window.scrollTo({ left: 0 });
      snapNext();
      setEntered(true);
      setWalking(false);
      setArrived(true);
      walkTimer.current = setTimeout(() => setArrived(false), ARRIVE_MS);
    };
    if (view === 'caisse') backToVitrine();
    if (prefersReducedMotion()) return arrive();
    setWalking(true);
    playHeelSteps();
    setAnnounce('Tu entres dans le resto.');
    walkTimer.current = setTimeout(arrive, WALK_MS);
  }, [walking, view, backToVitrine, snapNext]);

  // La hauteur de la fenêtre de caméra suit la zone affichée : l'entrée reste courte (FR-38).
  useLayoutEffect(() => {
    const panel = panels.current[zoneIndex];
    if (mobile || !panel || typeof ResizeObserver === 'undefined') return;
    const measure = () => setViewHeight(panel.offsetHeight);
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(panel);
    return () => observer.disconnect();
  }, [zoneIndex, mobile]);

  const pickZone = useCallback(
    (target: Zone) => {
      if (walking) return;
      if (target === 'entree') {
        closeZoomNow();
        dismissUndo();
        setEntered(false);
      } else if (target === 'vitrine') {
        if (entered) backToVitrine();
        else enter();
      } else {
        setEntered(true);
        showCaisse();
      }
    },
    [walking, entered, enter, backToVitrine, showCaisse, closeZoomNow, dismissUndo],
  );
  const cartEmpty = articles === 0;
  const suggestion = otherShopSuggestion(tray.boxes.filter((b) => portionCount(b) > 0).length, articles);
  useEffect(() => {
    if (view === 'caisse' && suggestState === 'idle' && suggestion && !samiDown) setSuggestState('shown');
    else if (view !== 'caisse' && suggestState === 'shown') setSuggestState('done');
  }, [view, suggestState, suggestion, samiDown]);
  const zoneLocks: Partial<Record<Zone, string>> = {};
  if (view === 'done') {
    zoneLocks.entree = 'Commande envoyée : utilise « Nouvelle commande »';
    zoneLocks.vitrine = zoneLocks.entree;
  } else if (empty && cartEmpty && view !== 'caisse') {
    zoneLocks.caisse = 'Plateau et chariot vides';
  }

  const play = useCallback((next: Motion) => {
    clearTimeout(motionTimer.current);
    setMotion(next);
    motionTimer.current = setTimeout(() => {
      setMotion(null);
      setLifting(false);
    }, MOTION_MS);
  }, []);

  /** Portion posée dans une boîte : la boîte s'écrase un peu et on entend le « toc ». */
  const landIn = useCallback(
    (boxId: number) => {
      play({ boxId, kind: 'land' });
      playToc();
    },
    [play],
  );

  /** Portion lâchée sur une boîte (elle devient active) ou sur la pile (nouvelle boîte qui la contient). */
  const dropKey = useCallback(
    (key: string, target: DropTarget) => {
      const label = keyLabel(portionsById, key);
      if (target.kind === 'pile') {
        const withBox = takeBox(tray);
        const next = addPortion(withBox, key);
        apply(() => next);
        setLifting(true);
        play({ boxId: next.activeId!, kind: 'arrive' });
        playToc();
        setAnnounce(`Nouvelle boîte : ${boxLabel(next, next.activeId!)}, avec ${label}.`);
        return;
      }
      const next = selectBox(addPortion(tray, key, target.boxId), target.boxId);
      apply(() => next);
      landIn(target.boxId);
      setAnnounce(`Ajouté dans ${boxLabel(next, target.boxId)} : ${label}.`);
    },
    [tray, apply, play, landIn, portionsById],
  );

  /** Portion lâchée sur une boîte ou la pile : si elle a des variantes, on demande laquelle avant de la poser. */
  const dropOn = useCallback(
    (portion: Portion, target: DropTarget) => {
      if (needsChoice(portion.variants)) {
        setChoice({ kind: 'portion', portion, target });
        return;
      }
      dropKey(portion.id, target);
    },
    [dropKey],
  );

  /** Lâchée hors d'une boîte : la portion revole vers sa carte, qui tremble (FR-46c). */
  const miss = useCallback((portion: Portion, point: { x: number; y: number }, card: HTMLElement) => {
    const { icon, rect } = iconOf(card);
    const from = new DOMRect(point.x - 23, point.y - 23, 46, 46);
    clearTimeout(missTimer.current);
    setMissShown(true);
    void flyIcon(icon, from, rect, 'back').then(() => setMissedId(portion.id));
    missTimer.current = setTimeout(() => {
      setMissShown(false);
      setMissedId(null);
    }, MISS_MS);
  }, []);

  const { drag, startDrag, isClickAfterDrag } = usePortionDrag({ onDrop: dropOn, onMiss: miss });

  /** « + Ajouter » : la portion vole de sa carte jusqu'à la boîte active (FR-36). */
  const addKey = useCallback(
    (key: string, card: HTMLElement | null) => {
      const label = keyLabel(portionsById, key);
      const next = addPortion(tray, key);
      const target = next.activeId!;
      const newBox = next.boxes.length > tray.boxes.length;
      // Mobile : tant que rien n'est posé, il n'y a pas encore de boîte ; le premier ajout crée la Boîte 1 et l'annonce.
      const firstBox = mobile && tray.boxes.length <= 1 && tray.boxes.every((b) => portionCount(b) === 0);
      apply(() => next);
      setAnnounce(
        firstBox
          ? `${boxLabel(next, target)} créée : ${label} dedans.`
          : `Ajouté dans ${boxLabel(next, target)} : ${label}.`,
      );
      if (!card) {
        // Posé depuis la feuille de choix : pas de carte d'où faire voler la portion.
        if (newBox) play({ boxId: target, kind: 'arrive' });
        else landIn(target);
        playToc();
        return;
      }
      if (mobile) {
        const { icon, rect } = iconOf(card);
        requestAnimationFrame(() => {
          const dock = document.querySelector<HTMLElement>('.dock__tray');
          if (!dock) return landIn(target);
          void flyIcon(icon, rect, dock.getBoundingClientRect()).then(() => landIn(target));
        });
        return;
      }
      if (newBox) {
        play({ boxId: target, kind: 'arrive' });
        playToc();
        return;
      }
      const { icon, rect } = iconOf(card);
      requestAnimationFrame(() => {
        const box = boxElement(target);
        if (!box) return landIn(target);
        void flyIcon(icon, rect, box.getBoundingClientRect()).then(() => landIn(target));
      });
    },
    [tray, apply, play, landIn, mobile, portionsById],
  );

  /** « + Ajouter » : tout de suite si la portion n'a qu'un choix ; sinon la feuille de choix s'ouvre d'abord. */
  const add = useCallback(
    (portion: Portion, card: HTMLElement) => {
      if (isClickAfterDrag()) return;
      if (needsChoice(portion.variants)) {
        setChoice({ kind: 'portion', portion, card });
        return;
      }
      addKey(portion.id, card);
    },
    [addKey, isClickAfterDrag],
  );

  const dropState = (target: DropTarget): 'off' | 'ready' | 'over' => {
    if (!drag) return 'off';
    const over = drag.over;
    const same =
      over?.kind === target.kind && (over.kind === 'pile' || (target.kind === 'box' && over.boxId === target.boxId));
    return same ? 'over' : 'ready';
  };

  const take = useCallback(() => {
    const next = takeBox(tray);
    apply(() => next);
    setLifting(true);
    play({ boxId: next.activeId!, kind: 'arrive' });
    setAnnounce(`${boxLabel(next, next.activeId!)} posée sur le tapis. C’est la boîte active.`);
  }, [tray, apply, play]);

  const closeZoom = useCallback(() => {
    setZoomId(null);
    const opener = zoomOpener.current;
    zoomOpener.current = null;
    // La boîte peut avoir été vidée : « Modifier » a laissé sa place à « Choisir cette boîte », qui reprend le focus.
    requestAnimationFrame(() => {
      if (opener?.isConnected) return opener.focus();
      document.querySelector<HTMLElement>(`[data-drop="box:${zoomedBox.current}"] .kbox__open`)?.focus();
    });
  }, []);

  const zoomBox = tray.boxes.find((b) => b.id === zoomId) ?? null;

  // Une boîte vient de quitter le tapis : il roule un peu, avant que le navigateur ne redessine.
  useLayoutEffect(() => {
    if (!beltBefore.current) return;
    rollBelt(beltBefore.current);
    beltBefore.current = null;
  }, [tray]);

  /** Une boîte mise au chariot quitte le tapis et vole jusqu'au chariot, comme un sachet du rayon frais. */
  const sendToCart = (b: Box, from: DOMRect) => {
    const label = boxLabel(tray, b.id);
    if (wide) beltBefore.current = measureBelt();
    apply((t) => cartBox(t, b.id, !wide));
    setAnnounce(`${label} mise au chariot. Tu peux en commencer une autre.`);
    if (wide && !prefersReducedMotion()) setFlight({ boxId: b.id, label: shortLabel(tray, b.id), from, to: 'cart' });
  };
  const boxActions: BoxActions = {
    onRename: (id, name) => apply((t) => renameBox(t, id, name)),
    onReturn: (id, from, edit) => {
      const label = boxLabel(tray, id);
      setShop('cuites');
      apply((t) => uncartBox(t, id));
      setAnnounce(`${label} remise sur le tapis. C’est la boîte active.`);
      if (prefersReducedMotion()) {
        if (edit) openZoom(id);
        return;
      }
      setFlight({ boxId: id, label: shortLabel(tray, id), from, to: 'belt', edit });
    },
  };
  const openZoom = (id: number) => {
    zoomOpener.current = null;
    zoomedBox.current = id;
    setZoomId(id);
  };
  const landFlight = () => {
    if (!flight) return;
    setFlight(null);
    playToc();
    if (flight.to === 'cart') {
      document.querySelector('.fz-basket')?.animate?.(
        [{ transform: 'none' }, { transform: 'scale(1.08) rotate(-3deg)', offset: 0.4 }, { transform: 'none' }],
        { duration: 500, easing: 'cubic-bezier(.3,1.6,.5,1)' },
      );
      return;
    }
    play({ boxId: flight.boxId, kind: 'land' });
    if (flight.edit) openZoom(flight.boxId);
  };

  const boxes = [...tray.boxes].reverse().filter((box) => !(wide && box.carted)).map((box) => {
    const number = tray.boxes.indexOf(box) + 1;
    const label = boxLabel(tray, box.id);
    return (
      <BoxOnBelt
        key={box.id}
        box={box}
        label={label}
        number={number}
        active={box.id === tray.activeId}
        motion={motion?.boxId === box.id ? motion.kind : null}
        drop={dropState({ kind: 'box', boxId: box.id })}
        portionsById={portionsById}
        onOpen={(b: Box, opener) => {
          zoomOpener.current = opener;
          zoomedBox.current = b.id;
          apply((t) => selectBox(t, b.id));
          setZoomId(b.id);
        }}
        onSelect={(b) => apply((t) => selectBox(t, b.id))}
        onRename={(b, name) => apply((t) => renameBox(t, b.id, name))}
        onDelete={(b) => applyUndoable((t) => deleteBox(t, b.id), `${label} supprimée`)}
        onCart={sendToCart}
        hidden={flight?.to === 'belt' && flight.boxId === box.id}
      />
    );
  });

  const etaText = settings ? `${etaLabel(settings, mode)[0].toUpperCase() + etaLabel(settings, mode).slice(1)} (exemple)` : null;
  const portionsInTray = tray.boxes.reduce((n, b) => n + portionCount(b), 0);
  const activeBox = tray.boxes.find((b) => b.id === tray.activeId);
  // Variante A : dès deux boîtes, « + Ajouter » nomme la boîte qui reçoit.
  const destination = mobile && tray.boxes.length >= 2 && activeBox ? boxLabel(tray, activeBox.id) : undefined;
  const sheetOpen = mobile && (trayOpen || samiOpen || zoomBox !== null);

  /** Balayage horizontal au doigt : zone voisine (≥ 60 px, surtout horizontal, hors rangées défilantes, champs et panorama de l'entrée, qui garde ses glissements pour faire défiler les lieux). */
  const swipeStart = (e: ReactPointerEvent) => {
    const t = e.target as HTMLElement;
    swipe.current = e.pointerType === 'mouse' || t.closest('.tabs, .dock__pills, .sheet, .pano, input, textarea, select') ? null : { x: e.clientX, y: e.clientY };
  };
  const swipeEnd = (e: ReactPointerEvent) => {
    const from = swipe.current;
    swipe.current = null;
    if (!from || sheetOpen) return;
    const dx = e.clientX - from.x;
    const dy = e.clientY - from.y;
    if (Math.abs(dx) < 60 || Math.abs(dx) < 2 * Math.abs(dy)) return;
    const order: Zone[] = ['entree', 'vitrine', 'caisse'];
    const target = order[zoneIndex + (dx < 0 ? 1 : -1)];
    if (target && !zoneLocks[target]) pickZone(target);
  };

  return (
    <div className={mobile ? (zone === 'entree' ? 'page page--mobile page--entree' : shop === 'frais' && zone === 'vitrine' ? 'page page--mobile page--frais' : 'page page--mobile') : zone === 'entree' ? 'page page--entree-wide' : zone === 'vitrine' && shop === 'gouters' ? 'page page--gouters-wide' : 'page'}>
      {mobile ? (
        <header className="topbar topbar--mobile">
          <div className="topbar__row">
            <div className="brand">
              <Logo size={34} />
              <div className="brand__text">
                <h1>Sahtek</h1>
              </div>
            </div>
            <PhoneLink phone={phone} />
          </div>
          <div className="banner">
            <p className="banner__text" role="status">
              <i aria-hidden="true" />
              <span>{bannerNote || etaText || (load.state === 'error' ? 'Restaurant injoignable pour l’instant' : 'Resto ouvert')}</span>
            </p>
          </div>
          <p className="simulated">
            Démo : données simulées, aucune commande réelle
          </p>
        </header>
      ) : (
      <header className="topbar">
        <div className="brand">
          <Logo />
          <div className="brand__text">
            <h1>Sahtek</h1>
          </div>
        </div>
        <ZoneBar
          zone={zone}
          shop={shop}
          disabled={zoneLocks}
          onPick={(target, nextShop) => {
            if (walking) return;
            if (nextShop) setShop(nextShop);
            if (target !== zone) pickZone(target);
          }}
        />
        <div className="topbar__info">
          <PhoneLink phone={phone} />
          {etaText && <p className="eta">{etaText}</p>}
          <p className="simulated">Démo : données simulées, aucune commande réelle</p>
        </div>
      </header>
      )}
      <main className={arrived ? 'wall wall--arrive' : 'wall'} data-zone={zone}>
        <ActivityBanner portions={portions} />
        <div
          className="camera-view"
          style={mobile || viewHeight === undefined ? undefined : { height: viewHeight }}
          onPointerDown={mobile ? swipeStart : undefined}
          onPointerUp={mobile ? swipeEnd : undefined}
        >
          {/* Bande de trois zones : la caméra glisse de l'une à l'autre (FR-1a). Les zones hors écran sont inertes. */}
          <div
            className={snap ? 'camera camera--snap' : 'camera'}
            style={{ transform: `translateX(-${(zoneIndex * 100) / 3}%)` }}
          >
            <section
              ref={(el) => {
                panels.current[0] = el;
              }}
              className="zone-panel zone-panel--entree"
              aria-hidden={zoneIndex !== 0 || undefined}
              inert={zoneIndex !== 0}
            >
              <div className="zone-panel__scroll">
                <Panorama walking={walking} walkTo={shop} onEnter={enter} onEnterGouters={() => enter('gouters')} compact={mobile} active={zoneIndex === 0} />
              </div>
            </section>
            <div
              ref={(el) => {
                panels.current[1] = el;
              }}
              className="zone-panel zone-panel--vitrine"
              aria-hidden={zoneIndex !== 1 || undefined}
              inert={zoneIndex !== 1}
            >
              <div className="zone-panel__scroll">
              {!mobile && <Decor sway={sway} />}
              {shop === 'cuites' ? (
              <>
              {!mobile && <ZoneHotspot target="caisse" disabled={zoneLocks.caisse} onPick={pickZone} />}
              <div className={mobile ? undefined : 'cuites-layout fz-wrap'}>
              <div className="fz-main">
              <Vitrine
                load={load}
                onRetry={retry}
                counts={counts}
                onAdd={add}
                onDragStart={startDrag}
                draggingId={drag?.portion.id ?? null}
                missedId={missedId}
                destination={destination}
                compact={mobile}
              />
              {load.state === 'ready' && !mobile && (
                <div className="floor-wrap">
                  {undo && <UndoBar label={undo.label} onUndo={undoLast} onDismiss={dismissUndo} />}
                  <p className="miss" role="status">
                    {missShown ? 'Raté, la portion retourne en vitrine. Vise une boîte !' : ''}
                  </p>
                  <Sami open={samiOpen} unavailable={samiDown} onToggle={() => setSamiOpen((open) => !open)} />
                  {samiOpen && (
                    <SamiChat
                      tray={tray}
                      nameOf={nameOf}
                      portions={samiPortions}
                      onApply={(actions) => {
                        apply((current) => applySamiActions(current, actions));
                        setAnnounce('Sami a mis à jour tes boîtes.');
                      }}
                      onClose={() => setSamiOpen(false)}
                      onAvailability={(up) => setSamiDown(!up)}
                      portal
                    />
                  )}
                  <Belt
                    pile={<Pile onTake={take} lifting={lifting} drop={dropState({ kind: 'pile' })} />}
                    boxes={boxes}
                    running={flow.running}
                  />
                </div>
              )}
              </div>
              {!mobile && load.state === 'ready' && (
                <Chariot
                  lines={chariotPrice.lines}
                  boxes={chariotBoxes}
                  total={chariotPrice.items}
                  max={fraisLoad.state === 'ready' ? fraisLoad.data.maxItemsInCart : DEFAULT_MAX_CART}
                  arrivingId={flight?.to === 'cart' ? flight.boxId : null}
                  boxActions={wide ? boxActions : undefined}
                  otherShop={{ label: 'Voir Prêt à cuisiner', onGo: () => setShop('frais') }}
                  open={false}
                  onClose={() => undefined}
                  onIncrement={(id) => setCart((c) => addMeal(c, id))}
                  onDecrement={(id) => setCart((c) => decrementMeal(c, id))}
                  onCheckout={flow.goCaisse}
                  busy={flow.running}
                />
              )}
              </div>
              </>
              ) : (
              <ShopFrais
                key={shop}
                variant={shop === 'gouters' ? 'gouters' : 'frais'}
                load={shop === 'gouters' ? goutersLoad : fraisLoad}
                onRetry={shop === 'gouters' ? goutersRetry : fraisRetry}
                lines={chariotPrice.lines}
                boxes={chariotBoxes}
                total={chariotPrice.items}
                max={fraisLoad.state === 'ready' ? fraisLoad.data.maxItemsInCart : DEFAULT_MAX_CART}
                onAdd={(meal) => {
                  setCart((c) => addMeal(c, meal.id));
                  setAnnounce(`Ajouté au chariot : ${meal.name}.`);
                }}
                onChoose={(meal) => {
                  setChoiceError(null);
                  setChoice({ kind: 'meal', meal });
                }}
                onIncrement={(id) => setCart((c) => addMeal(c, id))}
                onDecrement={(id) => setCart((c) => decrementMeal(c, id))}
                onCheckout={showCaisse}
                active={zone === 'vitrine'}
                boxActions={wide ? boxActions : undefined}
                onOtherShop={mobile ? undefined : () => setShop('cuites')}
              />
              )}
              </div>
            </div>
            <div
              ref={(el) => {
                panels.current[2] = el;
              }}
              className="zone-panel zone-panel--caisse"
              aria-hidden={zoneIndex !== 2 || undefined}
              inert={zoneIndex !== 2}
            >
              <div className="zone-panel__scroll">
              {!mobile && <ZoneHotspot target="vitrine" disabled={zoneLocks.vitrine} onPick={pickZone} />}
              {entered && view === 'caisse' && suggestState === 'shown' && suggestion && (
                <SamiSuggestion
                  shop={suggestion}
                  onDismiss={() => setSuggestState('done')}
                  onGo={() => {
                    setSuggestState('done');
                    setShop(suggestion);
                    flow.backToVitrine();
                  }}
                />
              )}
              {entered && view === 'caisse' && settings && price && (
                <Caisse
                  tray={tray}
                  price={price}
                  mode={mode}
                  address={flow.address}
                  phone={flow.phone}
                  position={flow.position}
                  chariot={chariotPrice}
                  portionsById={portionsById}
                  paying={flow.paying}
                  error={flow.error}
                  closed={!settings.ordersOpen}
                  cutoff={settings.orderCutoff}
                  onMode={flow.setMode}
                  onAddress={flow.setAddress}
                  onPhone={flow.setPhone}
                  onPosition={flow.setPosition}
                  onCartIncrement={(id) => setCart((c) => addMeal(c, id))}
                  onCartDecrement={(id) => setCart((c) => decrementMeal(c, id))}
                  onCartRemove={(id) => setCart((c) => removeMeal(c, id))}
                  onIncrement={(boxId, id) => apply((t) => addPortion(t, id, boxId))}
                  onDecrement={(boxId, id) => apply((t) => decrement(t, boxId, id))}
                  onRemove={(boxId, id) => apply((t) => removeLine(t, boxId, id))}
                  onDeleteBox={(boxId) => apply((t) => deleteBox(t, boxId))}
                  onBack={flow.backToVitrine}
                  onPay={() => void flow.pay()}
                />
              )}
              {entered && view === 'done' && flow.order && (
                <Confirmation order={flow.order.confirmation} portions={flow.order.portions} articles={flow.order.articles} onNew={flow.newOrder} />
              )}
              </div>
            </div>
          </div>
          {!mobile && zone !== 'entree' && <EdgeArrows zone={zone} disabled={zoneLocks} onPick={pickZone} />}
        </div>
      </main>
      {mobile && zone === 'vitrine' && shop === 'cuites' && load.state === 'ready' && (
        <MobileDock
          tray={tray}
          total={total}
          samiOpen={samiOpen}
          samiDown={samiDown}
          running={flow.running}
          onPick={(boxId) => {
            apply((t) => selectBox(t, boxId));
            setAnnounce(`Tu remplis maintenant : ${boxLabel(selectBox(tray, boxId), boxId)}.`);
          }}
          onNewBox={() => {
            // Rien n'est encore posé : « + Nouvelle boîte » crée la Boîte 1 (la première boîte) et l'annonce.
            if (portionsInTray === 0 && tray.boxes.length <= 1) {
              const next = tray.boxes.length === 0 ? takeBox(tray) : selectBox(tray, tray.boxes[0].id);
              apply(() => next);
              setAnnounce(`${boxLabel(next, next.activeId!)} créée : tu la remplis.`);
              return;
            }
            take();
          }}
          onOpenTray={() => setTrayOpen(true)}
          onOpenSami={() => setSamiOpen(true)}
          onCheckout={flow.goCaisse}
        />
      )}
      {mobile && zone !== 'entree' && (
        <ZoneTabs
          zone={zone}
          disabled={zoneLocks}
          portions={portionsInTray + articles}
          onPick={pickZone}
          shop={shop}
          onPickShop={setShop}
        />
      )}
      {mobile && undo && (
        <div className={sheetOpen ? 'undo-wrap undo-wrap--sheet' : 'undo-wrap'}>
          <UndoBar label={undo.label} onUndo={undoLast} onDismiss={dismissUndo} />
        </div>
      )}
      {mobile && trayOpen && (
        <TraySheet
          boxes={boxes}
          total={total}
          totalLabel={vitrinePrice ? totalLabel('PICKUP') : 'Total des portions'}
          empty={empty && cartEmpty}
          onTake={take}
          onCheckout={() => {
            setTrayOpen(false);
            flow.goCaisse();
          }}
          onClose={() => setTrayOpen(false)}
        />
      )}
      {mobile && samiOpen && load.state === 'ready' && (
        <>
          <div className="sheet-veil" aria-hidden="true" onClick={() => setSamiOpen(false)} />
          <SamiChat
            tray={tray}
            nameOf={nameOf}
            portions={samiPortions}
            onApply={(actions) => {
              apply((current) => applySamiActions(current, actions));
              setAnnounce('Sami a mis à jour tes boîtes.');
            }}
            onClose={() => setSamiOpen(false)}
            onAvailability={(up) => setSamiDown(!up)}
          />
        </>
      )}
      {choice && (
        <VariantSheet
          category={choice.kind === 'portion' ? categoryLabel(choice.portion.category) : undefined}
          name={choice.kind === 'portion' ? choice.portion.name : choice.meal.name}
          detail={choice.kind === 'portion' ? (proteinLabel(choice.portion) ?? undefined) : undefined}
          question={choice.kind === 'portion' ? 'Choisis ta taille' : 'Choisis ton format'}
          variants={(choice.kind === 'portion' ? choice.portion.variants : choice.meal.variants) ?? []}
          addLabel={choice.kind === 'portion' ? `Ajouter à ${boxLabel(tray, tray.activeId ?? tray.boxes[0].id)}` : 'Ajouter au chariot'}
          error={choiceError}
          sheet={mobile}
          onClose={() => {
            setChoice(null);
            setChoiceError(null);
          }}
          onConfirm={(variantId) => {
            if (choice.kind === 'portion') {
              const key = lineKey(choice.portion.id, variantId);
              if (choice.target) dropKey(key, choice.target);
              else addKey(key, choice.card ?? null);
            } else {
              const max = fraisLoad.state === 'ready' ? fraisLoad.data.maxItemsInCart : DEFAULT_MAX_CART;
              if (cartCount(cart) >= max) {
                setChoiceError(`Le chariot est plein, ${max} articles. Retire un article pour en ajouter un autre.`);
                return;
              }
              const key = lineKey(choice.meal.id, variantId);
              setCart((c) => addMeal(c, key));
              setAnnounce(`Ajouté au chariot : ${keyLabel(mealsById, key)}.`);
            }
            setChoice(null);
            setChoiceError(null);
          }}
        />
      )}
      {zoomBox && (
        <BoxZoom
          box={zoomBox}
          label={boxLabel(tray, zoomBox.id)}
          portionsById={portionsById}
          destinations={tray.boxes
            .filter((b) => b.id !== zoomBox.id)
            .map((b) => ({ id: b.id, label: boxLabel(tray, b.id) }))}
          onIncrement={(id) => apply((t) => addPortion(t, id, zoomBox.id))}
          onDecrement={(id) =>
            applyUndoable((t) => decrement(t, zoomBox.id, id), `Une portion en moins : ${nameOf(id)}`)
          }
          onRemove={(id) => applyUndoable((t) => removeLine(t, zoomBox.id, id), `Retiré de la boîte : ${nameOf(id)}`)}
          onMove={(id, to) =>
            applyUndoable(
              (t) => movePortion(t, zoomBox.id, to, id),
              `Déplacé vers ${boxLabel(tray, to)} : ${nameOf(id)}`,
            )
          }
          onClear={() => applyUndoable((t) => clearBox(t, zoomBox.id), `${boxLabel(tray, zoomBox.id)} vidée`)}
          onClose={closeZoom}
        />
      )}
      {drag && <DragGhost drag={drag} />}
      {flight && <BoxFlight flight={flight} onDone={landFlight} />}
      <p className="visually-hidden" role="status" aria-live="polite">
        {announce}
      </p>
    </div>
  );
}

/** Lampes et vases bleus au mur, comme dans la scène de la maquette. Décoratif. */
function Decor({ sway }: { sway: boolean }) {
  // Bande basse (56 px) : les objets laissent « Caisse » libre, à droite.
  const vases = [120, 215, 480, 790];
  const lamps = [340, 640, 890];
  return (
    <svg className="decor" viewBox="0 0 1280 56" preserveAspectRatio="xMidYMin meet" aria-hidden="true">
      <defs>
        <radialGradient id="glow" cx=".5" cy=".5" r=".5">
          <stop offset="0" stopColor="#FFF1C9" stopOpacity=".9" />
          <stop offset="1" stopColor="#FFF1C9" stopOpacity="0" />
        </radialGradient>
      </defs>
      {vases.map((x) => (
        <g key={x} className={x > 700 ? 'decor__right' : undefined} transform={`translate(${x} 48) scale(.8)`}>
          <path d="M-12 0 C-22 -14 -16 -30 -6 -36 V-44 H6 V-36 C16 -30 22 -14 12 0Z" fill="#1F4E9C" />
          <path d="M-15 -16 H15" stroke="#FFFFFF" strokeWidth="3" opacity=".7" />
        </g>
      ))}
      {lamps.map((x) => (
        <g key={x} className={x > 700 ? 'decor__right' : undefined} transform={`translate(${x} 12) scale(.8)`}>
          <g className={sway ? 'lamp lamp--sway' : 'lamp'}>
            <line x1="0" y1="-40" x2="0" y2="0" stroke="#7A5A2E" strokeWidth="2" />
            <circle cx="0" cy="40" r="96" fill="url(#glow)" />
            <path d="M-46 36 A46 40 0 0 1 46 36Z" fill="#C99D5E" stroke="#8E6A33" strokeWidth="2" />
            <path d="M-30 36 Q-26 12 -12 5 M0 36 V1 M30 36 Q26 12 12 5" fill="none" stroke="#A47B3F" strokeWidth="2" />
            <ellipse cx="0" cy="38" rx="30" ry="5" fill="#FFE9A8" />
          </g>
        </g>
      ))}
    </svg>
  );
}
