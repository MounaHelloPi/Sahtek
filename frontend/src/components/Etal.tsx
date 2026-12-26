import { useEffect, useRef, useState } from 'react';
import { formatPrice } from '../catalog';
import type { ReadyMeal } from '../readyMeals';
import type { ReadyMealsLoad } from '../hooks/useReadyMeals';
import { flyIcon, prefersReducedMotion } from '../effects/motion';
import './etal.css';

interface Props {
  load: ReadyMealsLoad;
  /** Ajoute au chariot ; renvoie faux si le chariot est plein. */
  onAdd: (meal: ReadyMeal) => boolean;
  /** Quantité de ce plat dans le chariot (pour le chevalet). */
  quantityOf: (mealId: string) => number;
  /** Retire un exemplaire du chariot. */
  onRemove: (mealId: string) => void;
  /** Élément où le plat arrive : le chariot (bureau) ou la barre du bas (téléphone). */
  getTarget: () => HTMLElement | null;
  /** Plafond d'articles du chariot. */
  max: number;
}

const UTENSIL: Record<string, 'louche' | 'pince'> = { saladier: 'louche' };

/** Pince ou louche qui sert le plat quand on le touche (décor animé, masqué aux lecteurs d'écran). */
function Utensil({ kind }: { kind: 'louche' | 'pince' }) {
  return kind === 'louche' ? (
    <svg viewBox="0 0 60 80" className="et-ut" aria-hidden="true" focusable="false"><path d="M42 4L22 52" stroke="#8A5A2E" strokeWidth="5" strokeLinecap="round" /><ellipse cx="20" cy="58" rx="12" ry="7" fill="#C0C7C9" stroke="#8D9799" strokeWidth="2" /></svg>
  ) : (
    <svg viewBox="0 0 60 80" className="et-ut" aria-hidden="true" focusable="false"><path d="M44 4L24 60M30 4l10 56" stroke="#B8C0C2" strokeWidth="5" strokeLinecap="round" /><path d="M22 62q2 8 10 10M38 62q-2 8-10 10" stroke="#8D9799" strokeWidth="4" strokeLinecap="round" fill="none" /></svg>
  );
}

const num = (v: number) => formatPrice(v).replace(/\s*DT$/, '');

type Kind = 'muffins' | 'cookies' | 'saladier' | 'pyramide' | 'barres-claires' | 'barres-cacao' | 'etages';
const KIND: Record<string, Kind> = {
  'g-bsissa': 'saladier',
  'g-boule-dattes': 'pyramide',
  'g-barre-granola': 'barres-claires',
  'g-barre-datte-cacao': 'barres-cacao',
  'g-donuts': 'etages',
  'g-muffin-banane': 'muffins',
  'g-cookies-avoine': 'cookies',
};
/** Les plats hauts au fond (gradin), les plats larges devant. */
const BACK: Kind[] = ['etages', 'pyramide', 'muffins'];

const NUT = ['#7A4B2A', '#F1E0B8', '#9DB35B', '#C9A15A', '#E8D5A0'];

function Dish({ kind }: { kind: Kind }) {
  return (
    <svg viewBox="0 0 200 170" className="et-dish" aria-hidden="true" focusable="false">
      <ellipse cx="100" cy="160" rx="84" ry="8" fill="#0000002b" />
      {kind === 'muffins' && (
        <g>
          <rect x="96" y="124" width="8" height="26" fill="#CFAE72" />
          <ellipse cx="100" cy="152" rx="26" ry="5.5" fill="#F4E9D2" stroke="#B89A62" strokeWidth="2" />
          <ellipse cx="100" cy="122" rx="84" ry="13" fill="#F4E9D2" stroke="#B89A62" strokeWidth="2" />
          {[44, 80, 120, 156].map((x, i) => (
            <g key={x}>
              <path d={`M${x - 16} 100h32l-5 20h-22z`} fill={i % 2 ? '#E8C27A' : '#D9A35A'} stroke="#B07A2E" strokeWidth="1.5" />
              <path d={`M${x - 10} 100v18M${x} 100v18M${x + 10} 100v18`} stroke="#B07A2E" strokeWidth="1" opacity=".6" />
              <path d={`M${x - 20} 100q-2-26 20-28q22 2 20 28z`} fill="#C98A3B" />
              <path d={`M${x - 14} 88q8-10 18-8`} stroke="#F1C887" strokeWidth="3" strokeLinecap="round" fill="none" />
              {[-8, 2, 10].map((d, k) => <circle key={k} cx={x + d} cy={92 + (k % 2) * 3} r="1.8" fill="#6B3E1E" />)}
            </g>
          ))}
        </g>
      )}
      {kind === 'cookies' && (
        <g>
          <ellipse cx="100" cy="130" rx="86" ry="18" fill="#F4E9D2" stroke="#B89A62" strokeWidth="2" />
          <ellipse cx="100" cy="128" rx="70" ry="12" fill="#FFF8E8" />
          {[[60, 120], [100, 124], [140, 120], [80, 104], [122, 104], [100, 88], [70, 96], [132, 94]].map(([x, y], i) => (
            <g key={i}>
              <ellipse cx={x} cy={y} rx="22" ry="10" fill="#C08A45" stroke="#8E5F27" strokeWidth="1.5" />
              <ellipse cx={x - 4} cy={y - 3} rx="12" ry="4" fill="#E0B070" opacity=".7" />
              {[-9, 0, 8, 13].map((d, k) => <ellipse key={k} cx={x + d} cy={y + ((k * 5) % 7) - 3} rx="3" ry="2" fill="#5B2E5A" />)}
            </g>
          ))}
        </g>
      )}
      {kind === 'saladier' && (
        <g>
          <rect x="70" y="146" width="60" height="12" rx="4" fill="#8E3420" />
          <path d="M22 78Q22 148 100 150Q178 148 178 78Z" fill="#B5482F" />
          <path d="M32 90Q40 132 70 142" stroke="#fff" strokeWidth="5" strokeLinecap="round" fill="none" opacity=".35" />
          <ellipse cx="100" cy="78" rx="78" ry="17" fill="#8E3420" />
          <ellipse cx="100" cy="79" rx="70" ry="13.5" fill="#C99B4E" />
          <ellipse cx="100" cy="78" rx="58" ry="10" fill="#BF8E43" />
          {Array.from({ length: 14 }, (_, i) => {
            const a = (i / 14) * Math.PI * 2;
            return <ellipse key={i} cx={100 + Math.cos(a) * 50} cy={79 + Math.sin(a) * 8.5} rx="6" ry="3" fill={NUT[i % NUT.length]} transform={`rotate(${(i * 47) % 120 - 60} ${100 + Math.cos(a) * 50} ${79 + Math.sin(a) * 8.5})`} />;
          })}
          {Array.from({ length: 7 }, (_, i) => <ellipse key={i} cx={86 + (i % 4) * 9} cy={77 + (i % 3) * 3} rx="5" ry="2.6" fill={NUT[(i + 2) % NUT.length]} />)}
          <path d="M150 74L192 14" stroke="#8A5A2E" strokeWidth="5" strokeLinecap="round" />
          <ellipse cx="146" cy="78" rx="11" ry="6" fill="#C0C7C9" stroke="#8D9799" strokeWidth="2" />
        </g>
      )}
      {kind === 'pyramide' && (
        <g>
          <rect x="94" y="126" width="12" height="28" fill="#E6D3A8" stroke="#B89A62" strokeWidth="2" />
          <ellipse cx="100" cy="154" rx="30" ry="6" fill="#F4E9D2" stroke="#B89A62" strokeWidth="2" />
          <ellipse cx="100" cy="124" rx="84" ry="14" fill="#F4E9D2" stroke="#B89A62" strokeWidth="2" />
          {[[4, 116, 15], [3, 96, 15], [2, 76, 15], [1, 58, 15]].map(([n, y, r]) =>
            Array.from({ length: n }, (_, i) => {
              const x = 100 + (i - (n - 1) / 2) * 29;
              return (
                <g key={`${n}-${i}`}>
                  <circle cx={x} cy={y} r={r} fill={(n + i) % 2 ? '#7A4B2A' : '#8E5A34'} />
                  <ellipse cx={x - 4} cy={y - 5} rx="5" ry="2.6" fill="#fff" opacity=".28" />
                  <circle cx={x + 5} cy={y + 2} r="1.6" fill="#E9D3AE" />
                  <circle cx={x - 3} cy={y + 6} r="1.4" fill="#E9D3AE" />
                </g>
              );
            }),
          )}
        </g>
      )}
      {(kind === 'barres-claires' || kind === 'barres-cacao') && (
        <g>
          <path d="M14 118h172l-8 36H22z" fill="#A87040" />
          <rect x="14" y="108" width="172" height="14" rx="6" fill="#C58B4B" />
          <path d="M22 140h156" stroke="#8A5A2E" strokeWidth="2" opacity=".5" />
          {[0, 1, 2].map((row) =>
            Array.from({ length: 4 - (row === 2 ? 1 : 0) }, (_, i) => {
              const x = 26 + i * 40 + row * 10;
              const y = 98 - row * 22;
              const light = kind === 'barres-claires';
              return (
                <g key={`${row}-${i}`} transform={`rotate(${(i % 2 ? 2 : -2)} ${x + 17} ${y + 8})`}>
                  <rect x={x} y={y} width="36" height="18" rx="4" fill={light ? '#D8A55B' : '#5B3A24'} stroke={light ? '#B9792A' : '#3B2415'} strokeWidth="1.5" />
                  <rect x={x + 2} y={y + 2} width="32" height="5" rx="2.5" fill="#fff" opacity={light ? 0.35 : 0.16} />
                  {light ? [6, 14, 22, 30].map((d) => <circle key={d} cx={x + d} cy={y + 12} r="1.8" fill="#8A4A2B" />) : [8, 18, 28].map((d) => <ellipse key={d} cx={x + d} cy={y + 11} rx="4" ry="2.6" fill="#D9A866" stroke="#A8702E" strokeWidth=".8" />)}
                </g>
              );
            }),
          )}
          <path d="M172 112l12-30M180 114l16-26" stroke="#B8C0C2" strokeWidth="4" strokeLinecap="round" />
        </g>
      )}
      {kind === 'etages' && (
        <g>
          <rect x="97" y="40" width="6" height="108" fill="#CFAE72" />
          <ellipse cx="100" cy="150" rx="28" ry="6" fill="#F4E9D2" stroke="#B89A62" strokeWidth="2" />
          {[[116, 82, 14], [82, 60, 11], [50, 38, 8]].map(([y, rx, ry], i) => (
            <g key={i}>
              <ellipse cx="100" cy={y} rx={rx} ry={ry} fill="#F4E9D2" stroke="#B89A62" strokeWidth="2" />
              <ellipse cx="100" cy={y - 2} rx={rx - 8} ry={ry - 4} fill="#FFF8E8" />
            </g>
          ))}
          {[[64, 112, 0], [100, 118, 1], [136, 112, 0], [82, 104, 1], [118, 104, 0], [80, 76, 1], [100, 80, 0], [120, 76, 1], [90, 48, 0], [110, 48, 1]].map(([x, y, k], i) => (
            <g key={i}>
              <ellipse cx={x} cy={y} rx="17" ry="8.5" fill="#D9A25A" />
              <ellipse cx={x} cy={y - 3} rx="17" ry="8" fill={k ? '#F3D9A4' : '#E9B979'} />
              <ellipse cx={x} cy={y - 3} rx="5" ry="2.4" fill="#FFF8E8" />
              <path d={`M${x - 11} ${y - 6}q6-3 10-2`} stroke="#fff" strokeWidth="2" strokeLinecap="round" fill="none" opacity=".6" />
            </g>
          ))}
        </g>
      )}
    </svg>
  );
}

/**
 * Vitrine « Goûters healthy » : un open buffet. Une longue table à nappe tombante, les plats posés ensemble,
 * en quantité, à des hauteurs différentes ; un chevalet devant chaque plat (nom, prix, allergènes). On touche le
 * plat pour se servir : il part dans le chariot. Fiche détaillée par le nom, au clavier comme au toucher.
 * Produits, prix et allergènes : valeurs d'exemple (démo, données simulées).
 */
export function Etal({ load, onAdd, quantityOf, onRemove, getTarget, max }: Props) {
  const [detail, setDetail] = useState<ReadyMeal | null>(null);
  const [full, setFull] = useState(false);
  const [pop, setPop] = useState<{ id: string; n: number } | null>(null);
  const [serving, setServing] = useState<{ id: string; n: number } | null>(null);
  const [blocked, setBlocked] = useState<{ id: string; n: number } | null>(null);
  const [toast, setToast] = useState<{ id: string; name: string } | null>(null);
  const [said, setSaid] = useState('');
  const dialogRef = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    if (detail && dialogRef.current && !dialogRef.current.open) dialogRef.current.showModal();
  }, [detail]);
  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 6000);
    return () => clearTimeout(t);
  }, [toast]);
  useEffect(() => {
    if (!blocked) return;
    const t = setTimeout(() => setBlocked(null), 600);
    return () => clearTimeout(t);
  }, [blocked]);
  useEffect(() => {
    if (!serving) return;
    const t = setTimeout(() => setServing(null), 700);
    return () => clearTimeout(t);
  }, [serving]);
  useEffect(() => {
    if (!pop) return;
    const t = setTimeout(() => setPop(null), 900);
    return () => clearTimeout(t);
  }, [pop]);
  if (load.state !== 'ready') return <p className="fz-status" role="status">Ouverture du buffet…</p>;
  const { meals } = load.data;
  const add = (meal: ReadyMeal, from?: HTMLElement | null) => {
    const ok = onAdd(meal);
    setFull(!ok);
    if (!ok) {
      setBlocked((b) => ({ id: meal.id, n: (b?.n ?? 0) + 1 }));
      setSaid(`Le chariot est plein, ${max} articles. Retire un article pour en servir un autre.`);
      return;
    }
    const n = quantityOf(meal.id) + 1;
    setPop((p) => ({ id: meal.id, n: (p?.n ?? 0) + 1 }));
    setServing((p) => ({ id: meal.id, n: (p?.n ?? 0) + 1 }));
    setToast({ id: meal.id, name: meal.name });
    setSaid(`Servi : ${meal.name}. ${n} dans le chariot.`);
    const target = getTarget();
    if (target) {
      if (!prefersReducedMotion()) {
        target.classList.remove('et-bump');
        void target.offsetWidth;
        target.classList.add('et-bump');
      } else {
        target.classList.add('et-bump-still');
      }
      setTimeout(() => target.classList.remove('et-bump', 'et-bump-still'), 900);
      const svg = from?.querySelector('svg.et-dish');
      if (svg) void flyIcon(svg, from!.getBoundingClientRect(), target.getBoundingClientRect());
    }
  };
  const remove = (meal: ReadyMeal) => {
    onRemove(meal.id);
    setFull(false);
    setSaid(`Retiré : ${meal.name}. ${Math.max(0, quantityOf(meal.id) - 1)} dans le chariot.`);
  };
  const row = (back: boolean) => {
    const list = meals.filter((m) => BACK.includes(KIND[m.id]) === back);
    return (
    <ul className={back ? 'et-row et-back' : 'et-row et-front'} style={{ ['--n' as string]: list.length }}>
      {list.map((m) => (
        <li key={m.id} className={`et-item${m.available ? '' : ' et-soon'}${blocked?.id === m.id ? ' et-shake' : ''}`} data-in={quantityOf(m.id) || undefined}>
          {m.available ? (
            <button type="button" className="et-take" onClick={(e) => add(m, e.currentTarget)} aria-label={`Se servir : ${m.name}, ${formatPrice(m.price)}. Ajoute au chariot`}>
              <Dish kind={KIND[m.id]} />
              {serving?.id === m.id && <span key={serving.n} className="et-serve"><Utensil kind={UTENSIL[KIND[m.id]] ?? 'pince'} /></span>}
              {pop?.id === m.id && <span key={pop.n} className="et-pop" aria-hidden="true">+1</span>}
            </button>
          ) : (
            <div className="et-take et-off"><Dish kind={KIND[m.id]} /></div>
          )}
          <div className="et-tent">
            <button type="button" className="et-name" onClick={() => setDetail(m)} aria-label={`Voir la fiche : ${m.name}`}>{m.name}</button>
            <span className="et-pr">{m.available ? `${num(m.price)} DT` : 'Bientôt de retour'}</span>
            <span className="et-alg">{m.allergens && m.allergens.length > 0 ? m.allergens.join(' · ') : 'sans allergène majeur'}</span>
            {quantityOf(m.id) > 0 && (
              <span className="et-qty" role="group" aria-label={`Dans le chariot : ${m.name}`}>
                <button type="button" aria-label={`Remettre un : ${m.name}`} onClick={() => remove(m)}>−</button>
                <b aria-live="polite">{quantityOf(m.id)} dans le chariot</b>
                <button type="button" aria-label={`Servir un de plus : ${m.name}`} onClick={() => add(m, null)}>+</button>
              </span>
            )}
          </div>
        </li>
      ))}
    </ul>
    );
  };
  return (
    <section className="et" aria-labelledby="et-title">
      <div className="et-scene">
        <div className="et-garland" aria-hidden="true">{Array.from({ length: 16 }, (_, i) => <i key={i} />)}</div>
        <div className="et-sign">
          <h2 id="et-title">Open buffet</h2>
          <p>Touche un plat pour te servir. Toutes nos recettes sont peu sucrées. Prix et allergènes d’exemple (démo, données simulées).</p>
        </div>
        <div className="et-status">
        {full && <p className="et-full" role="alert">Le chariot est plein ({max} articles). Retire un article pour en servir un autre.</p>}
        {toast && (
          <p className="et-toast" role="status">
            <span>Servi : {toast.name}</span>
            <button type="button" onClick={() => { const m = meals.find((x) => x.id === toast.id); if (m) remove(m); setToast(null); }}>Annuler</button>
          </p>
        )}
        </div>
        <p className="visually-hidden" role="status" aria-live="polite">{said}</p>
        <div className="et-table">
          {row(true)}
          <div className="et-top">
            {row(false)}
          </div>
          <div className="et-cloth" aria-hidden="true" />
        </div>
        <div className="et-floor" aria-hidden="true" />
      </div>
      {detail && (
        <dialog ref={dialogRef} className="fz-det" aria-label="Détail du produit" onClose={() => setDetail(null)} onCancel={() => setDetail(null)}>
          <div className="fz-top2">
            <div style={{ width: 140 }}><Dish kind={KIND[detail.id]} /></div>
            <div>
              <h2>{detail.name}</h2>
              <div className="fz-chips"><span className="fz-chip fz-t">Prêt à manger</span><span className="fz-chip">Frais · {detail.shelfLifeDays} {detail.shelfLifeDays > 1 ? 'jours' : 'jour'}</span></div>
            </div>
          </div>
          <p>{detail.description}</p>
          <p className="fz-allergens"><b>Allergènes :</b> {detail.allergens && detail.allergens.length ? detail.allergens.join(', ') : 'aucun des 14 allergènes majeurs déclarés'}</p>
          <p><b>{formatPrice(detail.price)}</b> l’article</p>
          <div className="fz-actions">
            <button type="button" onClick={() => dialogRef.current?.close()}>Fermer</button>
            {detail.available && <button type="button" className="fz-add" onClick={() => { add(detail, null); dialogRef.current?.close(); }}>+ Ajouter au chariot</button>}
          </div>
        </dialog>
      )}
    </section>
  );
}
