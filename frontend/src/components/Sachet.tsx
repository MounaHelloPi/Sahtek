import { useId } from 'react';
import { sachetLook } from '../sachet';
import type { ReadyMeal } from '../readyMeals';

interface Props {
  meal: Pick<ReadyMeal, 'id' | 'aisle' | 'name'>;
  /** « front » : le sachet décrit pour les lecteurs d'écran ; « back » : copies décoratives derrière. */
  variant?: 'front' | 'bk1' | 'bk2' | 'plain';
  className?: string;
}

const BODY = 'M20 46h100l6 114q0 10-9 10H23q-9 0-9-10z';

/** Sachet cru mariné, dessiné en SVG (maquette validée). Les morceaux sont tirés d'une graine stable. */
export function Sachet({ meal, variant = 'plain', className }: Props) {
  const uid = useId().replace(/:/g, '');
  const look = sachetLook(meal);
  let s = (look.seed + (variant === 'bk1' ? 17 : variant === 'bk2' ? 31 : 0)) % 2147483647 || 1;
  const rnd = () => {
    s = (s * 16807) % 2147483647;
    return s / 2147483647;
  };
  const pieces = Array.from({ length: 30 }, (_, i) => {
    const x = 26 + rnd() * 88;
    const y = 56 + rnd() * 100;
    const r = 6 + rnd() * 8;
    return { i, x, y, r, rot: Math.round(rnd() * 180), fill: look.pieces[i % look.pieces.length] };
  });
  const front = variant === 'front';
  const cls = [variant === 'front' ? 'fz-fr' : variant === 'bk1' ? 'fz-bk1' : variant === 'bk2' ? 'fz-bk2' : '', className ?? ''].filter(Boolean).join(' ') || undefined;
  return (
    <svg
      className={cls}
      viewBox="0 0 140 180"
      role={front ? 'img' : undefined}
      aria-label={front ? `Sachet mariné : ${meal.name}` : undefined}
      aria-hidden={front ? undefined : true}
      focusable="false"
    >
      <path d="M12 20h116l6 142q0 12-11 12H17q-11 0-11-12z" fill="#fff" fillOpacity=".6" stroke="#8FA2C3" strokeWidth="2" />
      <path d={BODY} fill={look.marinade} opacity=".62" />
      <clipPath id={`${uid}c`}>
        <path d={BODY} />
      </clipPath>
      <g clipPath={`url(#${uid}c)`}>
        {pieces.map((p) => (
          <g key={p.i}>
            <ellipse cx={p.x.toFixed(1)} cy={p.y.toFixed(1)} rx={p.r.toFixed(1)} ry={(p.r * 0.78).toFixed(1)} fill={p.fill} transform={`rotate(${p.rot} ${p.x.toFixed(1)} ${p.y.toFixed(1)})`} />
            <ellipse cx={(p.x - p.r * 0.25).toFixed(1)} cy={(p.y - p.r * 0.3).toFixed(1)} rx={(p.r * 0.35).toFixed(1)} ry={(p.r * 0.22).toFixed(1)} fill="#fff" opacity=".35" />
          </g>
        ))}
        <path d="M14 150q56 22 112 0v30H14z" fill={look.marinade} opacity=".45" />
      </g>
      <path d="M26 60c4 26 2 60 8 98" stroke="#fff" strokeWidth="5" strokeLinecap="round" fill="none" opacity=".55" />
      <path d="M112 70c-3 20-2 50-6 80" stroke="#fff" strokeWidth="2" strokeLinecap="round" fill="none" opacity=".35" />
      <path d="M10 34c20 8 40 8 60 4s40-4 60 2M12 100c20-6 40-6 60-2s40 4 58-2" stroke="#fff" strokeWidth="1.5" fill="none" opacity=".5" />
      <rect x="8" y="12" width="124" height="18" rx="4" fill="#1F4E9C" />
      <rect x="8" y="12" width="124" height="6" rx="3" fill="#4F7FCB" />
      <g stroke="#12294D" strokeWidth="1.5">
        {Array.from({ length: 14 }, (_, i) => (
          <path key={i} d={`M${16 + i * 8.6} 21v8`} />
        ))}
      </g>
      <path d="M10 33h120" stroke="#fff" strokeWidth="2" opacity=".6" />
    </svg>
  );
}
