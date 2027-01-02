import { useCallback, useEffect, useRef, useState } from 'react';
import type { PointerEvent } from 'react';
import { LAYER_MIN_X, LAYER_SPEEDS, LAYER_W, STOPS, cartMarkup, layerMarkups, samiMarkup } from './panoramaArt';
import { lightAt, progressAt } from './panoramaLight';
import { createAmbience, soundFilesPresent, soundSupported, type Ambience } from './panoramaSound';

type Shop = 'cuites' | 'frais';

interface Props {
  /** Le client vient d'entrer dans un lieu : la caméra avance (FR-38). */
  walking: boolean;
  /** Lieu vers lequel la caméra avance pendant la marche. */
  walkTo?: Shop | 'gouters';
  /** Entrer dans la vitrine des portions cuites ou dans le rayon prêt à cuisiner. */
  onEnter: (shop: Shop) => void;
  /** Entrer dans le buffet des goûters healthy. Absent : le lieu est signalé « bientôt » et ne mène nulle part. */
  onEnterGouters?: () => void;
  /** Sous 600 px : libellés courts sur les boutons du bas. */
  compact?: boolean;
  /** L'entrée est à l'écran : sinon le son se coupe (la scène reste montée sous la vitrine). */
  active?: boolean;
}

const reducedMotion = () => typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;
const WORLD_VIEW = 600;
/** Sur un écran haut et étroit, la scène garde ses proportions (≈ 1,1 × la largeur de haut : toute la boutique tient dans la largeur), centrée ; le ciel remplit le haut, le sol le bas. */
const sceneHeight = (stage: HTMLElement) => (stage.clientWidth > 0 ? Math.min(stage.clientHeight, stage.clientWidth * 1.1) : stage.clientHeight);
const ARRIVED_PX = 60;
const SWIPE_UNITS = 80;
/** En dessous de ce déplacement (px), le geste est un toucher, pas un glissement. */
const TAP_PX = 10;
/** Défilement cumulé (px) qui déclenche un changement de lieu, et pause qui suit (le pavé tactile continue d'envoyer de l'inertie). */
const WHEEL_STEP = 40;
const WHEEL_PAUSE_MS = 450;
const MUTED_KEY = 'sahtek-entree-son-coupe';

/**
 * Entrée « panorama de la journée » (maquette D validée le 26 déc.) : un chemin au bord de la mer avec la
 * place, puis trois lieux (goûters healthy, portions cuites, prêt à cuisiner). Sami pousse l'unique chariot.
 * Seule l'ambiance change en avançant : ciel, soleil, ombres, fenêtres, guirlande du soir. Rien ne dépend du
 * client ni ne pousse à acheter. On va à un lieu par les boutons, les flèches ou en glissant la scène.
 */
export function Panorama({ walking, walkTo = 'cuites', onEnter, onEnterGouters, compact = false, active = true }: Props) {
  const stageRef = useRef<HTMLDivElement>(null);
  const layerRefs = useRef<(HTMLDivElement | null)[]>([]);
  const sunRef = useRef<HTMLDivElement>(null);
  const walkerRef = useRef<HTMLDivElement>(null);
  const cx = useRef(STOPS[0].x);
  const target = useRef(STOPS[0].x);
  const dragging = useRef<{ lastX: number; startX: number; downX: number; moved: boolean; shop: Shop | 'gouters' | null } | null>(null);
  const raf = useRef(0);
  const [here, setHere] = useState<{ index: number; arrived: boolean }>({ index: 0, arrived: true });
  const hereRef = useRef(here);
  const ambience = useRef<Ambience | null>(null);
  const [muted, setMuted] = useState(() => {
    try {
      return localStorage.getItem(MUTED_KEY) === '1';
    } catch {
      return false;
    }
  });
  const [hasSound, setHasSound] = useState(false);
  useEffect(() => {
    if (!soundSupported()) return;
    let alive = true;
    void soundFilesPresent().then((ok) => alive && setHasSound(ok));
    return () => {
      alive = false;
    };
  }, []);
  const audible = active && !muted;
  const audibleRef = useRef(audible);

  const draw = useCallback(() => {
    const stage = stageRef.current;
    if (!stage) return;
    const h = stage.clientHeight;
    const w = stage.clientWidth;
    const sceneH = sceneHeight(stage);
    const sceneTop = (h - sceneH) * 0.5;
    const under = h - sceneTop - sceneH;
    stage.style.setProperty('--pano-under', `${under.toFixed(1)}px`);
    const s = sceneH / WORLD_VIEW;
    layerRefs.current.forEach((layer, i) => {
      if (layer) layer.style.height = `${sceneH}px`;
      if (layer) layer.style.top = `${sceneTop}px`;
      if (layer) layer.style.transform = `translateX(${(w / 2 - (cx.current * LAYER_SPEEDS[i] - LAYER_MIN_X) * s).toFixed(1)}px)`;
    });
    ambience.current?.setProgress(progressAt(cx.current));
    const light = lightAt(cx.current);
    for (const [name, value] of Object.entries(light.vars)) stage.style.setProperty(name, value);
    if (sunRef.current) {
      sunRef.current.style.left = `${light.sunX}%`;
      sunRef.current.style.top = sceneH < h ? `${sceneTop + (light.sunY / 100) * sceneH}px` : `${light.sunY}%`;
    }
    const moving = Math.abs(target.current - cx.current) > 3 || dragging.current !== null;
    if (walkerRef.current) walkerRef.current.style.bottom = sceneH < h ? `${(under + sceneH * 0.12).toFixed(1)}px` : '';
    walkerRef.current?.classList.toggle('pano__walker--moving', moving);
    let index = 0;
    let best = Infinity;
    STOPS.forEach((stop, i) => {
      const d = Math.abs(cx.current - stop.x);
      if (d < best) {
        best = d;
        index = i;
      }
    });
    const next = { index, arrived: best < ARRIVED_PX && !moving };
    if (next.index !== hereRef.current.index || next.arrived !== hereRef.current.arrived) {
      hereRef.current = next;
      setHere(next);
    }
  }, []);

  const tick = useCallback(() => {
    if (dragging.current === null) {
      const d = target.current - cx.current;
      if (Math.abs(d) > 0.5) cx.current += d * 0.07;
      else cx.current = target.current;
      draw();
      if (cx.current !== target.current) raf.current = requestAnimationFrame(tick);
    }
  }, [draw]);

  const goTo = useCallback(
    (index: number) => {
      target.current = STOPS[Math.max(0, Math.min(STOPS.length - 1, index))].x;
      cancelAnimationFrame(raf.current);
      if (reducedMotion() || typeof requestAnimationFrame !== 'function') {
        cx.current = target.current;
        draw();
      } else {
        raf.current = requestAnimationFrame(tick);
      }
    },
    [draw, tick],
  );

  useEffect(() => {
    draw();
    const stage = stageRef.current;
    const observer = typeof ResizeObserver === 'function' && stage ? new ResizeObserver(draw) : null;
    if (observer && stage) observer.observe(stage);
    return () => {
      observer?.disconnect();
      cancelAnimationFrame(raf.current);
    };
  }, [draw]);

  // Le son démarre au premier geste du visiteur (les navigateurs l'exigent) ; il se coupe quand l'entrée n'est plus à l'écran.
  useEffect(() => {
    audibleRef.current = audible;
    ambience.current?.setActive(audible);
  }, [audible]);

  useEffect(() => {
    if (!hasSound) return;
    const begin = () => {
      if (!ambience.current) {
        ambience.current = createAmbience();
        ambience.current?.setProgress(progressAt(cx.current));
        ambience.current?.setActive(audibleRef.current);
      }
      ambience.current?.start();
    };
    const hide = () => ambience.current?.setActive(!document.hidden && audibleRef.current);
    const events = ['pointerup', 'keydown', 'click'] as const;
    for (const type of events) document.addEventListener(type, begin);
    document.addEventListener('visibilitychange', hide);
    return () => {
      for (const type of events) document.removeEventListener(type, begin);
      document.removeEventListener('visibilitychange', hide);
      ambience.current?.dispose();
      ambience.current = null;
    };
  }, [hasSound]);

  const toggleSound = () => {
    const next = !muted;
    setMuted(next);
    try {
      localStorage.setItem(MUTED_KEY, next ? '1' : '0');
    } catch {
      // la préférence ne sera pas gardée, le bouton marche quand même
    }
  };

  // La boutique où l'on est arrivé au moment de poser le doigt (pendant l'appui, la scène compte comme « en mouvement »).
  const shopAtDown = (): Shop | 'gouters' | null => {
    const { index, arrived } = hereRef.current;
    return arrived && index > 0 ? (STOPS[index].id as Shop | 'gouters') : null;
  };
  // Pavé tactile et molette : un défilement (à deux doigts, ou à la molette) avance d'un lieu dans son sens.
  // Le pavé tactile envoie une rafale d'événements (avec inertie) : un seul lieu par rafale.
  useEffect(() => {
    const stage = stageRef.current;
    if (!stage) return;
    let sum = 0;
    let lockUntil = 0;
    let resetTimer: ReturnType<typeof setTimeout> | undefined;
    const onWheel = (e: WheelEvent) => {
      e.preventDefault();
      const now = Date.now();
      if (now < lockUntil) {
        lockUntil = now + WHEEL_PAUSE_MS; // l'inertie prolonge la pause
        return;
      }
      sum += Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY;
      clearTimeout(resetTimer);
      resetTimer = setTimeout(() => (sum = 0), 200);
      if (Math.abs(sum) < WHEEL_STEP) return;
      const from = STOPS.reduce((best, stop, i) => (Math.abs(target.current - stop.x) < Math.abs(target.current - STOPS[best].x) ? i : best), 0);
      goTo(Math.max(0, Math.min(STOPS.length - 1, from + (sum > 0 ? 1 : -1))));
      sum = 0;
      lockUntil = now + WHEEL_PAUSE_MS;
    };
    stage.addEventListener('wheel', onWheel, { passive: false });
    return () => {
      stage.removeEventListener('wheel', onWheel);
      clearTimeout(resetTimer);
    };
  }, [goTo]);

  const onDown = (e: PointerEvent<HTMLDivElement>) => {
    dragging.current = { lastX: e.clientX, startX: cx.current, downX: e.clientX, moved: false, shop: shopAtDown() };
    try {
      e.currentTarget.setPointerCapture(e.pointerId);
    } catch {
      // le pointeur a déjà disparu : le glissement continue sans capture
    }
  };
  const onMove = (e: PointerEvent<HTMLDivElement>) => {
    const drag = dragging.current;
    const stage = stageRef.current;
    if (!drag || !stage) return;
    const s = sceneHeight(stage) / WORLD_VIEW;
    if (Math.abs(e.clientX - drag.downX) > TAP_PX) drag.moved = true;
    const dx = e.clientX - drag.lastX;
    drag.lastX = e.clientX;
    cx.current = Math.max(STOPS[0].x - 150, Math.min(STOPS[STOPS.length - 1].x + 150, cx.current - dx / s));
    target.current = cx.current;
    draw();
  };
  const onUp = (e: PointerEvent<HTMLDivElement>) => {
    const drag = dragging.current;
    if (!drag) return;
    dragging.current = null;
    // Un simple toucher sur la boutique où l'on est arrivé l'ouvre, comme le bouton « Entrer ».
    if (!drag.moved && e.type !== 'pointercancel' && drag.shop && !walking) {
      if (drag.shop === 'gouters') onEnterGouters?.();
      else onEnter(drag.shop);
      return;
    }
    // Un vrai glissement (≥ 80 unités du monde, soit environ 70 px sur téléphone) avance d'un lieu dans son sens ;
    // un petit geste revient au lieu le plus proche.
    const nearest = (x: number) => STOPS.reduce((best, stop, i) => (Math.abs(x - stop.x) < Math.abs(x - STOPS[best].x) ? i : best), 0);
    const moved = cx.current - drag.startX;
    const from = nearest(drag.startX);
    const best = Math.abs(moved) >= SWIPE_UNITS ? Math.max(0, Math.min(STOPS.length - 1, from + (moved > 0 ? 1 : -1))) : nearest(cx.current);
    goTo(best);
  };

  const stop = STOPS[here.index];
  const atPlace = here.index === 0;
  const prev = STOPS[here.index - 1];
  const next = STOPS[here.index + 1];
  const cta = (() => {
    if (!here.arrived || atPlace) return null;
    if (stop.id === 'gouters') {
      return onEnterGouters ? (
        <button type="button" className="cta cta--green" onClick={onEnterGouters} disabled={walking}>
          Entrer : Goûters healthy ›
        </button>
      ) : (
        <button type="button" className="cta cta--green" aria-disabled="true">
          Goûters healthy : bientôt
        </button>
      );
    }
    const label = stop.id === 'cuites' ? 'Portions cuites' : 'Prêt à cuisiner';
    return (
      <button type="button" className={stop.id === 'cuites' ? 'cta cta--gold' : 'cta cta--blue'} onClick={() => onEnter(stop.id as Shop)} disabled={walking}>
        Entrer : {label} ›
      </button>
    );
  })();

  const bubble = atPlace && here.arrived ? 'Marhba ! Suis le chemin, ou glisse l’écran' : here.arrived ? `Tu es arrivé·e : ${stop.label}` : 'En route…';

  return (
    <section className="pano" aria-label="Le chemin au bord de la mer : choisis où aller">
      <div ref={stageRef} className={walking ? `pano__stage pano__stage--walking pano__stage--to-${walkTo}` : 'pano__stage'}>
        <div ref={sunRef} className="pano__sun" aria-hidden="true" />
        {layerMarkups().map((markup, i) => (
          <div
            key={i}
            ref={(el) => {
              layerRefs.current[i] = el;
            }}
            className="pano__layer"
            aria-hidden="true"
          >
            {/* Dessins constants (panoramaArt.ts), sans donnée du client. */}
            <svg viewBox={`${LAYER_MIN_X} 0 ${LAYER_W} 600`} preserveAspectRatio="xMinYMin slice" dangerouslySetInnerHTML={{ __html: markup }} />
          </div>
        ))}
        <div className="pano__under" aria-hidden="true" />
        <div className="pano__drag" onPointerDown={onDown} onPointerMove={onMove} onPointerUp={onUp} onPointerCancel={onUp} />
        <div ref={walkerRef} className="pano__walker" aria-hidden="true">
          <svg className="pano__sami" viewBox="0 0 84 90" dangerouslySetInnerHTML={{ __html: samiMarkup() }} />
          <svg className="pano__cart" viewBox="-60 -110 140 130" dangerouslySetInnerHTML={{ __html: cartMarkup() }} />
        </div>
        <div className={atPlace || !here.arrived ? 'pano__hello' : 'pano__hello visually-hidden'}>
          <b role="status">{bubble}</b>
          <span className="visually-hidden">Ici, tu paies ce que tu manges</span>
        </div>
        <button type="button" className="pano__arrow pano__arrow--prev" disabled={!prev && here.arrived} onClick={() => goTo(here.index - 1)} aria-label={prev ? `Lieu précédent : ${prev.label}` : 'Lieu précédent'}>
          ‹
        </button>
        <button type="button" className="pano__arrow pano__arrow--next" disabled={!next && here.arrived} onClick={() => goTo(here.index + 1)} aria-label={next ? `Lieu suivant : ${next.label}` : 'Lieu suivant'}>
          ›
        </button>
        {hasSound && (
          <button type="button" className="pano__sound" aria-pressed={muted} aria-label={muted ? 'Remettre le son' : 'Couper le son'} onClick={toggleSound}>
            <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">
              <path d="M4 9v6h4l5 4V5L8 9z" fill="currentColor" />
              {muted ? (
                <path d="M16 9l5 6M21 9l-5 6" stroke="currentColor" strokeWidth="2" strokeLinecap="round" fill="none" />
              ) : (
                <path d="M16 8.5a5 5 0 0 1 0 7M18.5 6a8.5 8.5 0 0 1 0 12" stroke="currentColor" strokeWidth="2" strokeLinecap="round" fill="none" />
              )}
            </svg>
          </button>
        )}
        {cta && <div className="pano__cta">{cta}</div>}
        <div className={compact ? 'pano__dots visually-hidden' : 'pano__dots'} role="group" aria-label="Aller à">
          {STOPS.map((s, i) => (
            <button key={s.id} type="button" aria-label={s.label} aria-current={here.arrived && i === here.index ? 'true' : undefined} onClick={() => goTo(i)}>
              {compact ? s.short : s.label}
            </button>
          ))}
        </div>
      </div>
    </section>
  );
}
