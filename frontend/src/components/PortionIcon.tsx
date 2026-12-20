import { tonesOf } from '../visuals';

/** Pastille ronde d'une portion (carte, glisser, vol). Décorative : le nom est toujours écrit à côté. */
export function PortionIcon({ id, category, size = 34 }: { id: string; category: string; size?: number }) {
  const [tone, tone2] = tonesOf(id, category);
  return (
    <svg width={size} height={size} viewBox="0 0 56 56" aria-hidden="true">
      <circle cx="28" cy="28" r="26" fill="#FFFFFF" stroke="#D5CBB7" strokeWidth="2" />
      <circle cx="28" cy="28" r="18" fill={tone} />
      <circle cx="35" cy="22" r="7" fill={tone2} />
      <circle cx="21" cy="34" r="4" fill={tone2} opacity=".8" />
      <path d="M14 30 Q28 41 42 30" stroke="#FFFFFF" strokeWidth="2" opacity=".35" fill="none" />
    </svg>
  );
}
