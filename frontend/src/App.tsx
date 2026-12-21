import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import type { Portion } from './catalog';
import { ActivityBanner } from './components/ActivityBanner';
import { Belt } from './components/Belt';
import { BoxOnBelt } from './components/BoxOnBelt';
import { BoxZoom } from './components/BoxZoom';
import { Caisse } from './components/Caisse';
import { Confirmation } from './components/Confirmation';
import { DragGhost } from './components/DragGhost';
import { EdgeArrows } from './components/EdgeArrows';
import { Entree } from './components/Entree';
import { Logo } from './components/Logo';
import { Pile } from './components/Pile';
import { Sami } from './components/Sami';
import { SamiChat } from './components/SamiChat';
import { applySamiActions } from './sami';
import { UndoBar } from './components/UndoBar';
import { Vitrine } from './components/Vitrine';
import { ZoneBar, type Zone } from './components/ZoneBar';
import { ZoneHotspot } from './components/ZoneHotspot';
import { etaLabel, priceTray, totalLabel } from './checkout';
import { useCatalog } from './hooks/useCatalog';
import { useCheckoutFlow } from './hooks/useCheckoutFlow';
import { useCheckoutSettings } from './hooks/useCheckoutSettings';
import { usePortionDrag, type DropTarget } from './hooks/usePortionDrag';
import { useTray } from './hooks/useTray';
import { playHeelSteps, setAmbience } from './effects/audio';
import { flyIcon, prefersReducedMotion } from './effects/motion';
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
  type Box,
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

interface AppProps {
  /** Le lien s'ouvre toujours sur l'entrée (FR-38) ; les tests démarrent dans la vitrine. */
  start?: 'entree' | 'vitrine';
}

export function App({ start = 'entree' }: AppProps) {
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
  const [ambient, setAmbient] = useState(false);
  const { load, retry } = useCatalog();
  const { tray, apply, applyUndoable, undo, undoLast, dismissUndo } = useTray();
  const [zoomId, setZoomId] = useState<number | null>(null);
  const [motion, setMotion] = useState<Motion>(null);
  const [lifting, setLifting] = useState(false);
  const [announce, setAnnounce] = useState('');
  const [missedId, setMissedId] = useState<string | null>(null);
  const [missShown, setMissShown] = useState(false);
  const [samiOpen, setSamiOpen] = useState(false);
  const missTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const zoomOpener = useRef<HTMLElement | null>(null);
  const motionTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  const portions = useMemo(() => (load.state === 'ready' ? load.portions : []), [load]);
  const portionsById = useMemo(() => new Map(portions.map((p) => [p.id, p])), [portions]);
  const nameOf = useCallback((id: string) => portionsById.get(id)?.name ?? id, [portionsById]);
  const priceOf = useCallback((id: string) => portionsById.get(id)?.price ?? 0, [portionsById]);
  const counts = useMemo(() => countsByPortion(tray), [tray]);
  const settings = useCheckoutSettings();
  const empty = tray.boxes.every((b) => portionCount(b) === 0);

  const closeZoomNow = useCallback(() => setZoomId(null), []);
  const flow = useCheckoutFlow({
    tray,
    apply,
    portionsById,
    settings,
    onLeaveVitrine: useCallback(() => {
      closeZoomNow();
      dismissUndo();
    }, [closeZoomNow, dismissUndo]),
  });
  const { view, mode } = flow;
  const price = settings ? priceTray(tray, priceOf, settings, mode) : null;
  // Sans les tarifs (serveur muet), on n'affiche que les portions plutôt qu'un total faux.
  const total = price ? price.total : portionsTotal(tray, priceOf);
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

  useEffect(() => {
    setAmbience(ambient);
    return () => setAmbience(false);
  }, [ambient]);

  const zone: Zone = !entered ? 'entree' : view === 'vitrine' ? 'vitrine' : 'caisse';
  const zoneIndex = ZONE_INDEX[zone];
  const { backToVitrine, showCaisse } = flow;

  /** Le prochain changement de zone se fait sans glissement (arrivée après la marche). */
  const snapNext = useCallback(() => {
    setSnap(true);
    clearTimeout(snapTimer.current);
    snapTimer.current = setTimeout(() => setSnap(false), 60);
  }, []);

  /** Entrée → vitrine : la caméra avance vers la porte, puis la vitrine apparaît en fondu (FR-38). */
  const enter = useCallback(() => {
    if (walking) return;
    const arrive = () => {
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
    if (!panel || typeof ResizeObserver === 'undefined') return;
    const measure = () => setViewHeight(panel.offsetHeight);
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(panel);
    return () => observer.disconnect();
  }, [zoneIndex]);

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
  const zoneLocks: Partial<Record<Zone, string>> = {};
  if (view === 'done') {
    zoneLocks.entree = 'Commande envoyée : utilise « Nouvelle commande »';
    zoneLocks.vitrine = zoneLocks.entree;
  } else if (empty && view !== 'caisse') {
    zoneLocks.caisse = 'Plateau vide';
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
  const dropOn = useCallback(
    (portion: Portion, target: DropTarget) => {
      if (target.kind === 'pile') {
        const withBox = takeBox(tray);
        const next = addPortion(withBox, portion.id);
        apply(() => next);
        setLifting(true);
        play({ boxId: next.activeId!, kind: 'arrive' });
        playToc();
        setAnnounce(`Nouvelle boîte : ${boxLabel(next, next.activeId!)}, avec ${portion.name}.`);
        return;
      }
      const next = selectBox(addPortion(tray, portion.id, target.boxId), target.boxId);
      apply(() => next);
      landIn(target.boxId);
      setAnnounce(`Ajouté dans ${boxLabel(next, target.boxId)} : ${portion.name}.`);
    },
    [tray, apply, play, landIn],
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
  const add = useCallback(
    (portion: Portion, card: HTMLElement) => {
      if (isClickAfterDrag()) return;
      const next = addPortion(tray, portion.id);
      const target = next.activeId!;
      const newBox = next.boxes.length > tray.boxes.length;
      apply(() => next);
      setAnnounce(`Ajouté dans ${boxLabel(next, target)} : ${portion.name}.`);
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
    [tray, apply, play, landIn, isClickAfterDrag],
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
    // La boîte peut avoir été vidée : son bouton existe toujours, on lui rend le focus.
    requestAnimationFrame(() => opener?.focus());
  }, []);

  const zoomBox = tray.boxes.find((b) => b.id === zoomId) ?? null;

  const boxes = [...tray.boxes].reverse().map((box) => {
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
          apply((t) => selectBox(t, b.id));
          setZoomId(b.id);
        }}
        onSelect={(b) => apply((t) => selectBox(t, b.id))}
        onRename={(b, name) => apply((t) => renameBox(t, b.id, name))}
        onDelete={(b) => applyUndoable((t) => deleteBox(t, b.id), `${label} supprimée`)}
      />
    );
  });

  return (
    <div className="page">
      <header className="topbar">
        <div className="brand">
          <Logo />
          <div className="brand__text">
            <h1>Sahtek</h1>
            <span>nom provisoire</span>
          </div>
        </div>
        <ZoneBar zone={zone} disabled={zoneLocks} onPick={pickZone} />
        <div className="topbar__info">
          {settings && (
            <p className="eta">
              {etaLabel(settings, mode)[0].toUpperCase() + etaLabel(settings, mode).slice(1)} (exemple)
            </p>
          )}
          {settings && (
            <p className="eta">
              {settings.ordersOpen
                ? `Commande avant ${settings.orderCutoff}`
                : `Commandes closes depuis ${settings.orderCutoff}`}
            </p>
          )}
          <button
            type="button"
            className="sound-toggle"
            aria-pressed={ambient}
            onClick={() => setAmbient((on) => !on)}
          >
            {ambient ? 'Ambiance sonore : activée' : 'Ambiance sonore : coupée'}
          </button>
          <p className="simulated">Démo : données simulées, aucune commande réelle</p>
        </div>
      </header>
      <main className={arrived ? 'wall wall--arrive' : 'wall'}>
        <ActivityBanner portions={portions} />
        <div className="camera-view" style={viewHeight === undefined ? undefined : { height: viewHeight }}>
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
              <Entree
                walking={walking}
                onEnter={enter}
              />
            </section>
            <div
              ref={(el) => {
                panels.current[1] = el;
              }}
              className="zone-panel zone-panel--vitrine"
              aria-hidden={zoneIndex !== 1 || undefined}
              inert={zoneIndex !== 1}
            >
              <Decor sway={sway} />
              <ZoneHotspot target="caisse" disabled={zoneLocks.caisse} onPick={pickZone} />
              <Vitrine
                load={load}
                onRetry={retry}
                counts={counts}
                onAdd={add}
                onDragStart={startDrag}
                draggingId={drag?.portion.id ?? null}
                missedId={missedId}
              />
              {load.state === 'ready' && (
                <div className="floor-wrap">
                  {undo && <UndoBar label={undo.label} onUndo={undoLast} onDismiss={dismissUndo} />}
                  <p className="miss" role="status">
                    {missShown ? 'Raté, la portion retourne en vitrine. Vise une boîte !' : ''}
                  </p>
                  <Sami open={samiOpen} onToggle={() => setSamiOpen((open) => !open)} />
                  {samiOpen && (
                    <SamiChat
                      tray={tray}
                      nameOf={nameOf}
                      onApply={(actions) => {
                        apply((current) => applySamiActions(current, actions));
                        setAnnounce('Sami a mis à jour tes boîtes.');
                      }}
                      onClose={() => setSamiOpen(false)}
                    />
                  )}
                  <Belt
                    pile={<Pile onTake={take} lifting={lifting} drop={dropState({ kind: 'pile' })} />}
                    boxes={boxes}
                    total={total}
                    totalLabel={price ? totalLabel(mode) : 'Total des portions'}
                    empty={empty}
                    running={flow.running}
                    onCheckout={flow.goCaisse}
                  />
                </div>
              )}
            </div>
            <div
              ref={(el) => {
                panels.current[2] = el;
              }}
              className="zone-panel zone-panel--caisse"
              aria-hidden={zoneIndex !== 2 || undefined}
              inert={zoneIndex !== 2}
            >
              <ZoneHotspot target="vitrine" disabled={zoneLocks.vitrine} onPick={pickZone} />
              {entered && view === 'caisse' && settings && price && (
                <Caisse
                  tray={tray}
                  price={price}
                  mode={mode}
                  address={flow.address}
                  portionsById={portionsById}
                  paying={flow.paying}
                  error={flow.error}
                  closed={!settings.ordersOpen}
                  cutoff={settings.orderCutoff}
                  onMode={flow.setMode}
                  onAddress={flow.setAddress}
                  onIncrement={(boxId, id) => apply((t) => addPortion(t, id, boxId))}
                  onDecrement={(boxId, id) => apply((t) => decrement(t, boxId, id))}
                  onRemove={(boxId, id) => apply((t) => removeLine(t, boxId, id))}
                  onDeleteBox={(boxId) => apply((t) => deleteBox(t, boxId))}
                  onBack={flow.backToVitrine}
                  onPay={() => void flow.pay()}
                />
              )}
              {entered && view === 'done' && flow.order && (
                <Confirmation order={flow.order.confirmation} portions={flow.order.portions} onNew={flow.newOrder} />
              )}
            </div>
          </div>
          <EdgeArrows zone={zone} disabled={zoneLocks} onPick={pickZone} />
        </div>
      </main>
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
      <p className="visually-hidden" role="status" aria-live="polite">
        {announce}
      </p>
    </div>
  );
}

/** Lampes et vases bleus au mur, comme dans la scène de la maquette. Décoratif. */
function Decor({ sway }: { sway: boolean }) {
  const vases = [110, 230, 490, 790, 1050, 1170];
  const lamps = [350, 640, 930];
  return (
    <svg className="decor" viewBox="0 0 1280 120" preserveAspectRatio="xMidYMin slice" aria-hidden="true">
      <defs>
        <radialGradient id="glow" cx=".5" cy=".5" r=".5">
          <stop offset="0" stopColor="#FFF1C9" stopOpacity=".9" />
          <stop offset="1" stopColor="#FFF1C9" stopOpacity="0" />
        </radialGradient>
      </defs>
      {vases.map((x) => (
        <g key={x} transform={`translate(${x} 84) scale(1.1)`}>
          <path d="M-12 0 C-22 -14 -16 -30 -6 -36 V-44 H6 V-36 C16 -30 22 -14 12 0Z" fill="#1F4E9C" />
          <path d="M-15 -16 H15" stroke="#FFFFFF" strokeWidth="3" opacity=".7" />
        </g>
      ))}
      {lamps.map((x) => (
        <g key={x} transform={`translate(${x} 26)`}>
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
