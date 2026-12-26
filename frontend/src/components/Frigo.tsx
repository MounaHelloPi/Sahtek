import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useMobile } from '../hooks/useMobile';
import { formatPrice } from '../catalog';
import { prefersReducedMotion } from '../effects/motion';
import { shelfLabel, type Aisle, type ReadyMeal } from '../readyMeals';
import { groupAisles } from '../sachet';
import type { ReadyMealsLoad } from '../hooks/useReadyMeals';
import { useSlowLoading } from '../hooks/useSlowLoading';
import { Sachet } from './Sachet';
import { needsChoice } from '../variants';
import './frigo.css';

interface Props {
  load: ReadyMealsLoad;
  onRetry: () => void;
  /** Ajoute un plat au chariot ; renvoie faux si le chariot est plein (rien n'est ajouté). */
  onAdd: (meal: ReadyMeal) => boolean;
  /** Plat à variantes (ou sur commande) : l'appli ouvre le choix avant l'ajout. */
  onChoose: (meal: ReadyMeal) => void;
  /** Élément qui reçoit les sachets glissés : le chariot (bureau) ou la barre du bas (mobile). */
  getTarget: () => HTMLElement | null;
  /** Défilement horizontal du frigo (fait tourner les roues du chariot). */
  onScrollX: (x: number) => void;
}

const num = (v: number) => formatPrice(v).replace(/\s*DT$/, '');
const names = (frigo: Aisle[]) => frigo.map((a) => a.name).join(' · ');

interface Pending {
  meal: ReadyMeal;
  button: HTMLElement;
  x: number;
  y: number;
  touch: boolean;
  moved: boolean;
  timer?: ReturnType<typeof setTimeout>;
}
interface Drag {
  meal: ReadyMeal;
  clone: HTMLElement;
  ox: number;
  oy: number;
  r0: DOMRect;
  button: HTMLElement;
  hot: boolean;
  lastX: number;
}

/**
 * Rayon frigo ouvert (2e vitrine, maquette validée) : on marche le long de frigos pleine taille, un ou deux
 * rayons par frigo selon le nombre de plats. Ajout par « + », double clic (ou double toucher) sur un sachet, ou
 * glisser-déposer dans le chariot. Un plat indisponible affiche « Bientôt de retour », jamais un stock.
 * Plats, prix et durées : valeurs d'exemple (démo, données simulées).
 */
export function Frigo({ load, onRetry, onAdd, onChoose, getTarget, onScrollX }: Props) {
  const waking = useSlowLoading(load.state === 'loading');
  const aisleRef = useRef<HTMLDivElement>(null);
  const mobile = useMobile();
  const [cur, setCur] = useState(0);
  const [atStart, setAtStart] = useState(true);
  const [atEnd, setAtEnd] = useState(false);
  const [detail, setDetail] = useState<ReadyMeal | null>(null);
  const [live, setLive] = useState('');
  const [seen, setSeen] = useState<Set<number>>(() => new Set([0]));
  const [hint, setHint] = useState(true);

  const aisles: Aisle[] = load.state === 'ready' ? load.data.aisles : [];
  const meals: ReadyMeal[] = load.state === 'ready' ? load.data.meals : [];
  const frigos = useMemo(
    () => groupAisles(aisles, (id) => meals.filter((m) => m.aisle === id).length),
    [aisles, meals],
  );
  const frigoOf = (aisleId: string) => frigos.findIndex((f) => f.some((a) => a.id === aisleId));

  const sections = () => Array.from(aisleRef.current?.querySelectorAll<HTMLElement>('.fz-ray') ?? []);
  const left = (el: HTMLElement) => el.offsetLeft - (aisleRef.current?.offsetLeft ?? 0) - 8;

  const goTo = useCallback((index: number) => {
    const a = aisleRef.current;
    const s = sections()[index];
    if (!a || !s) return;
    const behavior = prefersReducedMotion() ? 'auto' : 'smooth';
    if (mobile) {
      // Téléphone : les rayons se suivent à la verticale ; la barre des rayons est collée en haut.
      if (typeof s.scrollIntoView === 'function') s.scrollIntoView({ behavior, block: 'start' });
      setCur(index);
      return;
    }
    if (typeof a.scrollTo === 'function') a.scrollTo({ left: left(s), behavior });
    else a.scrollLeft = left(s);
    setCur(index);
  }, [mobile]);

  const update = useCallback(() => {
    const a = aisleRef.current;
    const secs = sections();
    if (!a || !secs.length || !a.clientWidth) return;
    if (mobile) {
      const sc = a.closest<HTMLElement>('.zone-panel__scroll');
      const bar = a.closest('.fz-frigo')?.querySelector<HTMLElement>('.fz-rays');
      if (!sc) return;
      const line = sc.getBoundingClientRect().top + (bar?.offsetHeight ?? 0) + 40;
      let b = 0;
      secs.forEach((s, i) => {
        if (s.getBoundingClientRect().top <= line) b = i;
      });
      if (sc.scrollTop + sc.clientHeight >= sc.scrollHeight - 4) b = secs.length - 1;
      setCur(b);
      return;
    }
    const x = a.scrollLeft;
    const end = x >= a.scrollWidth - a.clientWidth - 4;
    let best = 0;
    secs.forEach((s, i) => {
      if (left(s) <= x + 30) best = i;
    });
    if (end) best = secs.length - 1;
    setCur(best);
    setAtStart(x <= 4);
    setAtEnd(end);
    a.style.setProperty('--sx', String(x));
    onScrollX(x);
  }, [onScrollX, mobile]);

  useEffect(() => {
    const a = aisleRef.current;
    if (!a) return;
    const scroller: HTMLElement | Window = mobile ? (a.closest<HTMLElement>('.zone-panel__scroll') ?? a) : a;
    let raf = 0;
    const onScroll = () => {
      cancelAnimationFrame(raf);
      raf = requestAnimationFrame(() => {
        update();
        setHint(false);
      });
    };
    scroller.addEventListener('scroll', onScroll, { passive: true });
    window.addEventListener('resize', update);
    update();
    return () => {
      cancelAnimationFrame(raf);
      scroller.removeEventListener('scroll', onScroll);
      window.removeEventListener('resize', update);
    };
  }, [update, load.state, frigos.length]);

  // Les rayons apparaissent un à un quand on arrive devant (sauf animations réduites).
  const animated = typeof IntersectionObserver !== 'undefined' && !prefersReducedMotion() && !mobile;
  useEffect(() => {
    const a = aisleRef.current;
    if (!a || !animated) return;
    const io = new IntersectionObserver(
      (entries) => {
        entries.forEach((e) => {
          if (e.isIntersecting) {
            const i = Number((e.target as HTMLElement).dataset.r);
            setSeen((prev) => (prev.has(i) ? prev : new Set(prev).add(i)));
          }
        });
      },
      { root: a, threshold: 0.25 },
    );
    sections().forEach((s) => io.observe(s));
    return () => io.disconnect();
  }, [animated, frigos.length, load.state]);

  // ---- ajout : animation de vol, étincelles, annonce ----
  const burst = useCallback((el: HTMLElement) => {
    if (prefersReducedMotion() || typeof el.animate !== 'function') return;
    const r = el.getBoundingClientRect();
    const cx = r.left + r.width / 2;
    const cy = r.top + r.height * 0.4;
    for (let i = 0; i < 9; i++) {
      const k = document.createElement('i');
      k.className = 'fz-spk';
      k.setAttribute('aria-hidden', 'true');
      k.style.left = `${cx}px`;
      k.style.top = `${cy}px`;
      document.body.appendChild(k);
      const ang = (i / 9) * 6.283;
      const d = 40 + Math.random() * 30;
      const an = k.animate(
        [
          { transform: 'translate(0,0) scale(.4)', opacity: 1 },
          { transform: `translate(${Math.cos(ang) * d}px,${Math.sin(ang) * d - 14}px) scale(1.1) rotate(90deg)`, opacity: 0 },
        ],
        { duration: 600, easing: 'ease-out' },
      );
      an.onfinish = () => k.remove();
    }
    el.classList.remove('fz-roll', 'fz-bump');
    void el.offsetWidth;
    el.classList.add('fz-roll', 'fz-bump');
  }, []);

  const fly = useCallback(
    (meal: ReadyMeal) => {
      const pz = aisleRef.current?.querySelector<HTMLElement>(`.fz-it[data-id="${meal.id}"] .fz-pz`);
      const target = getTarget();
      const src = pz?.querySelector<SVGElement>('.fz-fr');
      if (!pz || !target || !src || prefersReducedMotion() || typeof src.animate !== 'function') {
        if (target) burst(target);
        return;
      }
      const r = src.getBoundingClientRect();
      const t = target.getBoundingClientRect();
      const c = src.cloneNode(true) as SVGElement;
      c.removeAttribute('role');
      c.removeAttribute('aria-label');
      c.setAttribute('aria-hidden', 'true');
      c.classList.add('fz-fly');
      Object.assign(c.style, { left: `${r.left}px`, top: `${r.top}px`, width: `${r.width}px`, height: `${r.height}px` });
      document.body.appendChild(c);
      const dx = t.left + t.width / 2 - (r.left + r.width / 2);
      const dy = t.top + t.height * 0.35 - (r.top + r.height / 2);
      const a = c.animate(
        [
          { transform: 'translate(0,0) scale(1) rotate(0)' },
          { transform: `translate(${dx * 0.35}px,${Math.min(dy * 0.35, -60) - 40}px) scale(.85) rotate(-14deg)`, offset: 0.35 },
          { transform: `translate(${dx}px,${dy}px) scale(.28) rotate(12deg)`, opacity: 0.9 },
        ],
        { duration: 700, easing: 'cubic-bezier(.5,0,.4,1)' },
      );
      a.onfinish = () => {
        c.remove();
        burst(target);
      };
      pz.classList.add('fz-gone');
      setTimeout(() => pz.classList.remove('fz-gone'), 900);
    },
    [getTarget, burst],
  );

  const add = useCallback(
    (meal: ReadyMeal, noFly = false) => {
      if (needsChoice(meal.variants)) {
        onChoose(meal);
        setLive(`Choisis une variante : ${meal.name}`);
        return false;
      }
      const ok = onAdd(meal);
      if (!ok) {
        setLive('Chariot plein');
        return false;
      }
      if (!noFly) fly(meal);
      setLive(`${meal.name} ajouté au chariot`);
      return true;
    },
    [onAdd, onChoose, fly],
  );

  // ---- glisser-déposer (souris ; au doigt : appui long puis glisser) et double clic / double toucher ----
  const pending = useRef<Pending | null>(null);
  const drag = useRef<Drag | null>(null);
  const lastTap = useRef({ id: '', t: 0 });
  const tapTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const edge = useRef(0);
  const edgeRaf = useRef(0);
  const startDragRef = useRef<((st: Pending, x: number, y: number) => void) | null>(null);
  const addRef = useRef(add);
  addRef.current = add;
  const mealsRef = useRef(meals);
  mealsRef.current = meals;

  useEffect(() => {
    const overTarget = (x: number, y: number) => {
      const t = getTarget();
      if (!t) return false;
      const r = t.getBoundingClientRect();
      return x > r.left - 14 && x < r.right + 14 && y > r.top - 14 && y < r.bottom + 14;
    };
    const startDrag = (st: Pending, x: number, y: number) => {
      const src = st.button.querySelector<SVGElement>('.fz-fr');
      if (!src) return;
      const r = src.getBoundingClientRect();
      const c = src.cloneNode(true) as unknown as HTMLElement;
      c.removeAttribute('role');
      c.removeAttribute('aria-label');
      c.setAttribute('aria-hidden', 'true');
      c.classList.add('fz-fly', 'fz-dragging');
      Object.assign(c.style, { left: `${r.left}px`, top: `${r.top}px`, width: `${r.width}px`, height: `${r.height}px` });
      document.body.appendChild(c);
      drag.current = { meal: st.meal, clone: c, ox: x - r.left, oy: y - r.top, r0: r, button: st.button, hot: false, lastX: x };
      pending.current = null;
      document.body.classList.add('fz-dragging');
      getSelection()?.removeAllRanges();
      st.button.classList.add('fz-gone');
      getTarget()?.classList.add('fz-drop-ready');
      navigator.vibrate?.(12);
    };
    startDragRef.current = startDrag;
    const endDrag = (drop: boolean) => {
      const d = drag.current;
      if (!d) return;
      drag.current = null;
      edge.current = 0;
      document.body.classList.remove('fz-dragging');
      const target = getTarget();
      target?.classList.remove('fz-drop-ready', 'fz-hot');
      const cr = d.clone.getBoundingClientRect();
      const reduced = prefersReducedMotion();
      const animate = typeof d.clone.animate === 'function';
      if (drop && d.hot && target) {
        const t = target.getBoundingClientRect();
        const dx = t.left + t.width / 2 - (cr.left + cr.width / 2);
        const dy = t.top + t.height * 0.35 - (cr.top + cr.height / 2);
        d.clone.classList.remove('fz-dragging');
        const finish = () => {
          d.clone.remove();
          const ok = addRef.current(d.meal, true);
          if (ok) burst(target);
          d.button.classList.remove('fz-gone');
        };
        if (!animate) return finish();
        const a = d.clone.animate(
          [{ transform: d.clone.style.transform }, { transform: `translate(${dx}px,${dy}px) scale(.28) rotate(10deg)`, opacity: 0.9 }],
          { duration: reduced ? 1 : 260, easing: 'ease-in', fill: 'forwards' },
        );
        a.onfinish = finish;
      } else {
        const back = () => {
          d.clone.remove();
          d.button.classList.remove('fz-gone');
        };
        if (!animate) return back();
        const a = d.clone.animate(
          [
            { transform: d.clone.style.transform },
            { transform: `translate(${d.r0.left - cr.left}px,${d.r0.top - cr.top}px) rotate(0) scale(1)` },
          ],
          { duration: reduced ? 1 : 320, easing: 'cubic-bezier(.3,1.6,.5,1)', fill: 'forwards' },
        );
        a.onfinish = back;
      }
    };
    const onMove = (e: PointerEvent) => {
      const p = pending.current;
      if (p && !drag.current) {
        const dist = Math.hypot(e.clientX - p.x, e.clientY - p.y);
        if (p.touch) {
          if (dist > 8) {
            p.moved = true;
            clearTimeout(p.timer);
            pending.current = null;
          }
        } else if (dist > 6) {
          startDrag(p, e.clientX, e.clientY);
        }
      }
      const d = drag.current;
      if (d) {
        const tilt = Math.max(-18, Math.min(18, (e.clientX - d.lastX) * 1.2));
        d.lastX = e.clientX;
        d.clone.style.left = `${e.clientX - d.ox}px`;
        d.clone.style.top = `${e.clientY - d.oy}px`;
        d.clone.style.transform = `rotate(${tilt}deg) scale(1.08)`;
        const hot = overTarget(e.clientX, e.clientY);
        if (hot !== d.hot) {
          d.hot = hot;
          getTarget()?.classList.toggle('fz-hot', hot);
        }
        const ar = aisleRef.current?.getBoundingClientRect();
        edge.current = ar ? (e.clientX < ar.left + 50 ? -1 : e.clientX > ar.right - 50 ? 1 : 0) : 0;
        if (edge.current && !edgeRaf.current) {
          const step = () => {
            if (!drag.current || !edge.current || !aisleRef.current) {
              edgeRaf.current = 0;
              return;
            }
            aisleRef.current.scrollLeft += edge.current * 12;
            edgeRaf.current = requestAnimationFrame(step);
          };
          edgeRaf.current = requestAnimationFrame(step);
        }
      }
    };
    const onUp = (e: PointerEvent) => {
      if (drag.current) return endDrag(true);
      const p = pending.current;
      if (!p) return;
      pending.current = null;
      clearTimeout(p.timer);
      if (Math.hypot(e.clientX - p.x, e.clientY - p.y) > 10) return;
      const now = Date.now();
      if (lastTap.current.id === p.meal.id && now - lastTap.current.t < 320) {
        clearTimeout(tapTimer.current);
        lastTap.current = { id: '', t: 0 };
        addRef.current(p.meal);
      } else {
        lastTap.current = { id: p.meal.id, t: now };
        clearTimeout(tapTimer.current);
        tapTimer.current = setTimeout(() => {
          lastTap.current = { id: '', t: 0 };
          setDetail(p.meal);
        }, 330);
      }
    };
    const onCancel = () => {
      if (drag.current) endDrag(false);
      if (pending.current) {
        clearTimeout(pending.current.timer);
        pending.current = null;
      }
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && drag.current) endDrag(false);
    };
    const onTouchMove = (e: TouchEvent) => {
      if (drag.current) e.preventDefault();
    };
    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
    window.addEventListener('pointercancel', onCancel);
    window.addEventListener('keydown', onKey);
    window.addEventListener('touchmove', onTouchMove, { passive: false });
    return () => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
      window.removeEventListener('pointercancel', onCancel);
      window.removeEventListener('keydown', onKey);
      window.removeEventListener('touchmove', onTouchMove);
      clearTimeout(tapTimer.current);
      cancelAnimationFrame(edgeRaf.current);
    };
  }, [getTarget, burst]);

  const onPointerDown = (e: React.PointerEvent, meal: ReadyMeal) => {
    if (e.pointerType === 'mouse' && e.button !== 0) return;
    const button = e.currentTarget as HTMLElement;
    const st: Pending = { meal, button, x: e.clientX, y: e.clientY, touch: e.pointerType !== 'mouse', moved: false };
    pending.current = st;
    if (st.touch) {
      st.timer = setTimeout(() => {
        // Appui long : le sachet se détache et suit le doigt.
        if (pending.current === st && !st.moved) startDragRef.current?.(st, st.x, st.y);
      }, 280);
    }
  };

  // ---- fiche détail ----
  const dialogRef = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const d = dialogRef.current;
    if (!d || !detail) return;
    if (typeof d.showModal === 'function' && !d.open) d.showModal();
    else d.setAttribute('open', '');
  }, [detail]);
  const closeDetail = () => {
    const d = dialogRef.current;
    if (d && typeof d.close === 'function' && d.open) d.close();
    setDetail(null);
  };

  // Téléphone : la barre des rayons glisse à gauche pour garder l'onglet courant visible.
  const raysRef = useRef<HTMLElement>(null);
  useEffect(() => {
    const bar = raysRef.current;
    const btn = bar?.querySelector<HTMLElement>('button[aria-current="true"]');
    if (!mobile || !bar || !btn || typeof bar.scrollTo !== 'function') return;
    bar.scrollTo({ left: Math.max(0, btn.offsetLeft - 12), behavior: prefersReducedMotion() ? 'auto' : 'smooth' });
  }, [cur, mobile]);

  if (load.state === 'loading') {
    return (
      <section className="fz-frigo" aria-label="Prêt à cuisiner">
        <p className="fz-status" role="status">Ouverture du rayon frais…{waking && ' Le serveur se réveille, ça peut prendre une minute.'}</p>
      </section>
    );
  }
  if (load.state === 'error') {
    return (
      <section className="fz-frigo" aria-label="Prêt à cuisiner">
        <p className="fz-status" role="alert">Le rayon frais ne répond pas pour l’instant.</p>
        <button type="button" className="button" onClick={onRetry}>Réessayer</button>
      </section>
    );
  }

  const prevIndex = (() => {
    const a = aisleRef.current;
    const s = sections()[cur];
    const inside = a && s ? a.scrollLeft - left(s) > 30 && !atEnd : false;
    return inside ? cur : Math.max(cur - 1, 0);
  })();
  const nextIndex = Math.min(cur + 1, frigos.length - 1);

  return (
    <section className="fz-frigo" aria-labelledby="frigo-title">
      <div className="fz-head">
        <h2 id="frigo-title">Prêt à cuisiner <small>prêts à cuire</small></h2>
        <p className="fz-lead">
          <span className="fz-lead__full">Des sachets crus ou à réchauffer : tu termines la cuisson chez toi. Plats, prix et durées d’exemple (démo, données simulées).</span>
          <span className="fz-lead__short">Sachets crus ou à réchauffer : tu finis la cuisson chez toi.</span>
        </p>
      </div>

      <nav className="fz-rays" aria-label="Rayons du frigo" ref={raysRef}>
        {aisles.map((aisle) => (
          <button key={aisle.id} type="button" aria-current={frigoOf(aisle.id) === cur ? 'true' : undefined} onClick={() => goTo(frigoOf(aisle.id))}>
            {aisle.name}
          </button>
        ))}
        <span className="fz-pos">Frigo {cur + 1} sur {frigos.length}</span>
      </nav>

      <div className="fz-aislewrap">
        <div className="fz-fridge">
          <div className={`fz-aisle${animated ? ' fz-anim' : ''}`} ref={aisleRef} tabIndex={0} aria-label="Frigo ouvert : fais défiler vers la droite pour changer de rayon"
            onKeyDown={(e) => {
              if (e.key === 'ArrowRight') { e.preventDefault(); goTo(Math.min(cur + 1, frigos.length - 1)); }
              if (e.key === 'ArrowLeft') { e.preventDefault(); goTo(Math.max(cur - 1, 0)); }
            }}>
            {frigos.map((frigo, i) => (
              <section key={frigo.map((a) => a.id).join('+')} className={`fz-ray${seen.has(i) || !animated ? ' fz-seen' : ''}`} data-r={i} aria-label={`Frigo : ${names(frigo)}`}>
                {frigo.length === 2 ? (
                  <div className="fz-sign fz-shared">
                    <h3>{frigo[0].name}</h3>
                    <span className="fz-led" role="img" aria-label="3 degrés">3 °C</span>
                    <h3 className="fz-r">{frigo[1].name}</h3>
                  </div>
                ) : (
                  <div className="fz-sign fz-solo">
                    <h3>{frigo[0].name}</h3>
                    <span className="fz-led" role="img" aria-label="3 degrés">3 °C</span>
                  </div>
                )}
                <div className="fz-lightbar" aria-hidden="true" />
                <div className="fz-cats">
                  {frigo.map((aisle) => {
                    const items = meals.filter((m) => m.aisle === aisle.id);
                    return (
                      <div key={aisle.id} className="fz-cat" data-c={aisle.id} role="group" aria-label={`Rayon ${aisle.name}`}>
                        <div className="fz-bay">
                          {items.map((meal, k) => (
                            <div key={meal.id} className="fz-it" data-id={meal.id} style={{ ['--i' as string]: k }}>
                              {meal.available ? (
                                <button
                                  type="button"
                                  className="fz-pz"
                                  aria-label={`Voir le détail : ${meal.name}`}
                                  onPointerDown={(e) => onPointerDown(e, meal)}
                                  onContextMenu={(e) => e.preventDefault()}
                                  onClick={(e) => { if (e.detail === 0) setDetail(meal); }}
                                >
                                  <Sachet meal={meal} variant="bk2" />
                                  <Sachet meal={meal} variant="bk1" />
                                  <Sachet meal={meal} variant="front" />
                                </button>
                              ) : (
                                <div className="fz-pz fz-soon"><div className="fz-ghost">à venir</div></div>
                              )}
                              <div className="fz-deck" aria-hidden="true"><div className="fz-top" /><div className="fz-edge" /></div>
                              <div className="fz-tag">
                                <button type="button" className="fz-nm" onClick={() => setDetail(meal)}>{meal.name}</button>
                                <div className="fz-buy">
                                  <span className="fz-pr">{num(meal.price)}</span>
                                  {meal.available ? (
                                    <button type="button" className="fz-plus" aria-label={`Ajouter au chariot : ${meal.name}`} onClick={() => add(meal)}>+</button>
                                  ) : (
                                    <span className="fz-soonb">Bientôt de retour</span>
                                  )}
                                </div>
                              </div>
                            </div>
                          ))}
                        </div>
                      </div>
                    );
                  })}
                </div>
                <div className="fz-fog" aria-hidden="true" />
                <div className="fz-flk" aria-hidden="true">
                  {Array.from({ length: 9 }, (_, k) => (
                    <i key={k} style={{ left: `${6 + k * 11}%`, animationDuration: `${4 + ((k * 7) % 5)}s`, animationDelay: `${-((k * 13) % 7)}s` }} />
                  ))}
                </div>
                <div className="fz-rkick" aria-hidden="true" />
              </section>
            ))}
          </div>
          <div className="fz-under">
            <span>Ajouter : double clic (ou double toucher) sur un sachet, ou glisse-le dans le chariot (sur mobile, maintiens puis glisse). Au clavier : bouton +</span>
            <span>Rayon suivant : glisse vers la droite ou touche la flèche</span>
            <span>Prix en DT par sachet · crus, à cuire selon la durée indiquée sur la fiche</span>
          </div>
        </div>
        {!atStart && (
          <button type="button" className="fz-nav fz-l" aria-label="Rayon précédent" onClick={() => goTo(prevIndex)}>
            <b aria-hidden="true">‹</b>
            <span>{names(frigos[prevIndex])}</span>
          </button>
        )}
        {!atEnd && frigos.length > 1 && (
          <button type="button" className={`fz-nav fz-r${hint ? ' fz-hint' : ''}`} aria-label={`Rayon suivant : ${names(frigos[nextIndex])}`} onClick={() => goTo(nextIndex)}>
            <span>{names(frigos[nextIndex])}</span>
            <b aria-hidden="true">›</b>
          </button>
        )}
      </div>

      <div className="fz-sr" aria-live="polite" role="status">{live}</div>

      {detail && (
        <dialog ref={dialogRef} className="fz-det" aria-label="Détail du plat" onClose={() => setDetail(null)} onCancel={() => setDetail(null)}>
          <div className="fz-top2">
            <Sachet meal={detail} />
            <div>
              <h2>{detail.name}</h2>
              <div className="fz-chips">
                <span className="fz-chip fz-t">{detail.cookMinutes > 0 ? 'Cru · à cuire' : 'Déjà cuit · à manger froid'}</span>
                <span className="fz-chip">{shelfLabel(detail.storage, detail.shelfLifeDays)}</span>
                {detail.cookMinutes > 0 && <span className="fz-chip">Cuisson {detail.cookMinutes} min</span>}
              </div>
            </div>
          </div>
          <p>{detail.description}</p>
          <p><b>{formatPrice(detail.price)}</b> le sachet</p>
          <div className="fz-actions">
            <button type="button" onClick={closeDetail}>Fermer</button>
            {detail.available && (
              <button type="button" className="fz-add" onClick={() => { add(detail, true); closeDetail(); }}>+ Ajouter au chariot</button>
            )}
          </div>
        </dialog>
      )}
    </section>
  );
}
