/** Nom écrit sur l'étiquette : coupé pour rester lisible. */
const short = (label: string) => (label.length > 13 ? `${label.slice(0, 12)}…` : label);

/**
 * Boîte kraft fermée, vue de trois quarts : même kraft que la pile et que les boîtes du tapis.
 * Sert au vol vers le chariot, au dessin du chariot et aux lignes « boîte » du chariot. Dessin sur 120 × 84.
 */
export function KraftBox({ label, open = false, className }: { label: string; open?: boolean; className?: string }) {
  return (
    <g className={`kraft${open ? ' kraft--open' : ''}${className ? ` ${className}` : ''}`}>
      <path d="M98 26 L116 12 V58 L98 80Z" fill="#C49A60" stroke="#8E6A33" strokeWidth="2" strokeLinejoin="round" />
      {open && <path d="M3 26 L21 12 H116 L98 26Z" fill="#A57F48" stroke="#8E6A33" strokeWidth="2" strokeLinejoin="round" />}
      {open && (
        <g stroke="#12294D" strokeOpacity=".25">
          <circle cx="34" cy="20" r="7" fill="#C0392B" />
          <circle cx="54" cy="19" r="8" fill="#E8A93B" />
          <circle cx="75" cy="20" r="7" fill="#7FA04A" />
          <circle cx="92" cy="19" r="6" fill="#F6E3D0" />
        </g>
      )}
      <path d="M3 26 H98 V80 H8 Q3 80 3 75Z" fill="#E6CFA6" stroke="#8E6A33" strokeWidth="2" strokeLinejoin="round" />
      <path d="M8 31 H52" stroke="#FFFFFF" strokeWidth="2.5" opacity=".5" strokeLinecap="round" />
      <g className="kraft__lid">
        <path d="M3 26 L21 12 H116 L98 26Z" fill="#F1E3C8" stroke="#8E6A33" strokeWidth="2" strokeLinejoin="round" />
        <path d="M40 26 L57 12 H68 L51 26Z" fill="#DDBF8C" />
      </g>
      {!open && <path d="M40 26 H51 V37 Q45.5 41 40 37Z" fill="#DDBF8C" stroke="#8E6A33" strokeWidth="1.2" />}
      <rect x="10" y="43" width="81" height="25" rx="5" fill="#FFFFFF" stroke="#CDBD9C" strokeWidth="1.5" />
      <text x="50.5" y="60" textAnchor="middle" fontFamily="'DM Sans', sans-serif" fontWeight="700" fontSize={label.length > 10 ? 10.5 : 13} fill="#12294D">
        {short(label)}
      </text>
    </g>
  );
}
