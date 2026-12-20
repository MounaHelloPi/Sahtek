import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { Portion } from './catalog';
import { Belt } from './components/Belt';
import { BoxOnBelt } from './components/BoxOnBelt';
import { BoxZoom } from './components/BoxZoom';
import { Logo } from './components/Logo';
import { Pile } from './components/Pile';
import { UndoBar } from './components/UndoBar';
import { Vitrine } from './components/Vitrine';
import { useCatalog } from './hooks/useCatalog';
import { useTray } from './hooks/useTray';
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

export function App() {
  const { load, retry } = useCatalog();
  const { tray, apply, applyUndoable, undo, undoLast, dismissUndo } = useTray();
  const [zoomId, setZoomId] = useState<number | null>(null);
  const [motion, setMotion] = useState<Motion>(null);
  const [lifting, setLifting] = useState(false);
  const [announce, setAnnounce] = useState('');
  const zoomOpener = useRef<HTMLElement | null>(null);
  const motionTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  const portions = useMemo(() => (load.state === 'ready' ? load.portions : []), [load]);
  const portionsById = useMemo(() => new Map(portions.map((p) => [p.id, p])), [portions]);
  const nameOf = useCallback((id: string) => portionsById.get(id)?.name ?? id, [portionsById]);
  const priceOf = useCallback((id: string) => portionsById.get(id)?.price ?? 0, [portionsById]);
  const counts = useMemo(() => countsByPortion(tray), [tray]);
  const total = portionsTotal(tray, priceOf);
  const empty = tray.boxes.every((b) => portionCount(b) === 0);

  useEffect(() => () => clearTimeout(motionTimer.current), []);

  const play = useCallback((next: Motion) => {
    clearTimeout(motionTimer.current);
    setMotion(next);
    motionTimer.current = setTimeout(() => {
      setMotion(null);
      setLifting(false);
    }, MOTION_MS);
  }, []);

  const add = useCallback(
    (portion: Portion) => {
      const next = addPortion(tray, portion.id);
      const target = next.activeId!;
      apply(() => next);
      play({ boxId: target, kind: next.boxes.length > tray.boxes.length ? 'arrive' : 'land' });
      setAnnounce(`Ajouté dans ${boxLabel(next, target)} : ${portion.name}.`);
    },
    [tray, apply, play],
  );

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
        <p className="simulated">Démo : données simulées, aucune commande réelle</p>
      </header>
      <main className="wall">
        <Decor />
        <Vitrine load={load} onRetry={retry} counts={counts} onAdd={add} />
        {load.state === 'ready' && (
          <div className="floor-wrap">
            {undo && <UndoBar label={undo.label} onUndo={undoLast} onDismiss={dismissUndo} />}
            <Belt pile={<Pile onTake={take} lifting={lifting} />} boxes={boxes} total={total} empty={empty} />
          </div>
        )}
      </main>
      {zoomBox && (
        <BoxZoom
          box={zoomBox}
          label={boxLabel(tray, zoomBox.id)}
          portionsById={portionsById}
          destinations={tray.boxes.filter((b) => b.id !== zoomBox.id).map((b) => ({ id: b.id, label: boxLabel(tray, b.id) }))}
          onIncrement={(id) => apply((t) => addPortion(t, id, zoomBox.id))}
          onDecrement={(id) => applyUndoable((t) => decrement(t, zoomBox.id, id), `Une portion en moins : ${nameOf(id)}`)}
          onRemove={(id) => applyUndoable((t) => removeLine(t, zoomBox.id, id), `Retiré de la boîte : ${nameOf(id)}`)}
          onMove={(id, to) =>
            applyUndoable((t) => movePortion(t, zoomBox.id, to, id), `Déplacé vers ${boxLabel(tray, to)} : ${nameOf(id)}`)
          }
          onClear={() => applyUndoable((t) => clearBox(t, zoomBox.id), `${boxLabel(tray, zoomBox.id)} vidée`)}
          onClose={closeZoom}
        />
      )}
      <p className="visually-hidden" role="status" aria-live="polite">
        {announce}
      </p>
    </div>
  );
}

/** Lampes et vases bleus au mur, comme dans la scène de la maquette. Décoratif. */
function Decor() {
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
          <line x1="0" y1="-40" x2="0" y2="0" stroke="#7A5A2E" strokeWidth="2" />
          <circle cx="0" cy="40" r="96" fill="url(#glow)" />
          <path d="M-46 36 A46 40 0 0 1 46 36Z" fill="#C99D5E" stroke="#8E6A33" strokeWidth="2" />
          <path d="M-30 36 Q-26 12 -12 5 M0 36 V1 M30 36 Q26 12 12 5" fill="none" stroke="#A47B3F" strokeWidth="2" />
          <ellipse cx="0" cy="38" rx="30" ry="5" fill="#FFE9A8" />
        </g>
      ))}
    </svg>
  );
}
