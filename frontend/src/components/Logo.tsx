/** Le bol de Sahtek (logo de la maquette). Décoratif : le nom est écrit à côté. */
export function Logo({ size = 38 }: { size?: number }) {
  return (
    <svg width={size} height={(size * 88) / 84} viewBox="0 0 84 88" aria-hidden="true">
      <ellipse cx="42" cy="83" rx="26" ry="3" fill="#000000" opacity=".12" />
      <path d="M10 40 C10 22 26 14 42 18 C58 12 76 22 74 40Z" fill="#86A05B" />
      <circle cx="57" cy="25" r="7" fill="#D4533B" />
      <path d="M30 20 C26 8 36 4 40 12 C36 14 34 18 30 20Z" fill="#5E7F3B" />
      <path d="M6 40 H78 C78 66 60 80 42 80 C24 80 6 66 6 40Z" fill="#FFFFFF" stroke="#1F4E9C" strokeWidth="3" />
      <circle cx="31" cy="57" r="4" fill="#12294D" />
      <circle cx="53" cy="57" r="4" fill="#12294D" />
      <circle cx="23" cy="64" r="4" fill="#F4B3A0" opacity=".8" />
      <circle cx="61" cy="64" r="4" fill="#F4B3A0" opacity=".8" />
      <path d="M35 65 Q42 71 49 65" stroke="#12294D" strokeWidth="3" fill="none" strokeLinecap="round" />
    </svg>
  );
}
