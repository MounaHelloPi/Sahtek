interface Props {
  /** Le client vient de cliquer : la caméra avance vers la porte (FR-38). */
  walking: boolean;
  onEnter: () => void;
  /** Commande rapide (FR-4) : la vitrine tout de suite, sans la scène ni l'avancée. */
  onQuick: () => void;
  /** Hotspot « Caisse · paie » (FR-1b) : la caméra glisse vers la caisse. */
  onCaisse: () => void;
  /** Raison du verrou de la caisse (plateau vide) : le hotspot reste visible, grisé, avec la raison. */
  caisseLock?: string;
}

/**
 * Entrée du resto (FR-1, FR-38) : décor de la maquette en SVG, hotspots placés en pourcentages de
 * l'image (FR-1b), donc fidèles à toute largeur : la porte et la flèche au sol vers la vitrine, et
 * « Caisse · paie » à droite. Ce sont de vrais boutons : Tab puis Entrée au clavier (FR-1f).
 */
export function Entree({ walking, onEnter, onQuick, onCaisse, caisseLock }: Props) {
  return (
    <section className="entree" aria-label="L’entrée du resto">
      <div className={walking ? 'entree__stage entree__stage--walking' : 'entree__stage'}>
        <svg className="entree__art" viewBox="0 0 1280 700" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
          <defs>
            <linearGradient id="entree-wall" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0" stopColor="#FBF8F1" />
              <stop offset="1" stopColor="#EFE7D6" />
            </linearGradient>
            <radialGradient id="entree-glow" cx=".5" cy=".5" r=".5">
              <stop offset="0" stopColor="#FFF1C9" stopOpacity=".9" />
              <stop offset="1" stopColor="#FFF1C9" stopOpacity="0" />
            </radialGradient>
            <pattern id="entree-lattice" width="40" height="40" patternUnits="userSpaceOnUse">
              <path d="M20 2 L38 20 L20 38 L2 20Z" fill="none" stroke="#FFFFFF" strokeWidth="4" />
              <circle cx="20" cy="20" r="4" fill="#FFFFFF" />
            </pattern>
            <pattern id="entree-floor" width="96" height="48" patternUnits="userSpaceOnUse">
              <rect width="96" height="48" fill="#E9D8BD" />
              <path d="M0 0H96M0 24H96M48 0V24M0 24V48M96 24V48" stroke="#D5BE9B" strokeWidth="2" fill="none" />
            </pattern>
            <pattern id="entree-studs" width="34" height="34" patternUnits="userSpaceOnUse">
              <circle cx="17" cy="17" r="4" fill="#0E2347" />
            </pattern>
            <g id="entree-lamp">
              <line x1="0" y1="-700" x2="0" y2="0" stroke="#7A5A2E" strokeWidth="2" />
              <circle cx="0" cy="40" r="96" fill="url(#entree-glow)" />
              <path d="M-46 36 A46 40 0 0 1 46 36Z" fill="#C99D5E" stroke="#8E6A33" strokeWidth="2" />
              <path d="M-30 36 Q-26 12 -12 5 M0 36 V1 M30 36 Q26 12 12 5" fill="none" stroke="#A47B3F" strokeWidth="2" />
              <ellipse cx="0" cy="38" rx="30" ry="5" fill="#FFE9A8" />
            </g>
            <g id="entree-vase">
              <path d="M-12 0 C-22 -14 -16 -30 -6 -36 V-44 H6 V-36 C16 -30 22 -14 12 0Z" fill="#1F4E9C" />
              <path d="M-15 -16 H15" stroke="#FFFFFF" strokeWidth="3" opacity=".7" />
            </g>
          </defs>

          <rect width="1280" height="520" fill="url(#entree-wall)" />
          <rect y="520" width="1280" height="180" fill="url(#entree-floor)" />
          <rect y="514" width="1280" height="8" fill="#D9CDB6" />
          <path d="M360 700 L450 522 H600 L700 700Z" fill="#FFFFFF" opacity=".4" />

          {/* Deux fenêtres à moucharabieh */}
          {[90, 840].map((x) => {
            const d = `M${x} 410 V190 A85 85 0 0 1 ${x + 170} 190 V410Z`;
            return (
              <g key={x}>
                <path d={d} fill="#FDE6AE" />
                <path d={d} fill="url(#entree-lattice)" opacity=".9" />
                <path d={d} fill="none" stroke="#EDE5D3" strokeWidth="8" />
              </g>
            );
          })}

          {/* Porte bleue cloutée, double battant */}
          <path d="M360 520 V290 A160 160 0 0 1 680 290 V520Z" fill="#F4EEE0" stroke="#D9CDB6" strokeWidth="6" />
          <path d="M376 520 V292 A144 144 0 0 1 664 292 V520Z" fill="#1F4E9C" />
          <path d="M376 520 V292 A144 144 0 0 1 664 292 V520Z" fill="url(#entree-studs)" opacity=".55" />
          <path d="M376 520 V292 A144 144 0 0 1 520 148 V520Z" fill="#FFFFFF" opacity=".07" />
          <path d="M520 148 V520" stroke="#12294D" strokeWidth="4" />
          <circle cx="494" cy="400" r="14" fill="none" stroke="#D9B35F" strokeWidth="5" />
          <circle cx="546" cy="400" r="14" fill="none" stroke="#D9B35F" strokeWidth="5" />
          <rect x="440" y="66" width="160" height="44" rx="10" fill="#FFFFFF" stroke="#1F4E9C" strokeWidth="3" />
          <text x="520" y="96" textAnchor="middle" fontFamily="Outfit, sans-serif" fontWeight="700" fontSize="24" fill="#1F4E9C">
            Ahla bik
          </text>

          {/* Bougainvillée */}
          <path d="M700 520 C732 400 706 280 656 176" stroke="#5E7F3B" strokeWidth="4" fill="none" />
          <ellipse cx="716" cy="330" rx="14" ry="6" transform="rotate(35 716 330)" fill="#5E7F3B" />
          <ellipse cx="690" cy="260" rx="14" ry="6" transform="rotate(-30 690 260)" fill="#6F8D49" />
          <ellipse cx="704" cy="400" rx="14" ry="6" transform="rotate(30 704 400)" fill="#6F8D49" />
          {[
            [700, 150, 14, '#C23B72'],
            [724, 176, 12, '#DA5C93'],
            [690, 190, 12, '#DA5C93'],
            [742, 208, 13, '#C23B72'],
            [712, 232, 12, '#C23B72'],
            [758, 244, 11, '#DA5C93'],
          ].map(([cx, cy, r, fill]) => (
            <circle key={`${cx}-${cy}`} cx={cx} cy={cy} r={r} fill={String(fill)} />
          ))}

          <use href="#entree-lamp" x="300" y="150" />
          <use href="#entree-lamp" x="770" y="120" />
          <use href="#entree-vase" transform="translate(900 640) scale(2)" />

          {/* Ardoise de bienvenue : la promesse (FR-38) */}
          <g transform="translate(112 500)">
            <path d="M40 186 L62 20 M170 186 L148 20" stroke="#8E6A33" strokeWidth="7" strokeLinecap="round" />
            <rect x="22" y="8" width="166" height="128" rx="8" fill="#2F3B33" stroke="#A47B3F" strokeWidth="7" />
            <text x="105" y="40" textAnchor="middle" fontFamily="Outfit, sans-serif" fontWeight="700" fontSize="17" fill="#F6F1E6">
              Ici, tu paies
            </text>
            <text x="105" y="62" textAnchor="middle" fontFamily="Outfit, sans-serif" fontWeight="700" fontSize="17" fill="#F2C14E">
              ce que tu manges
            </text>
            <text x="105" y="94" textAnchor="middle" fontFamily="DM Sans, sans-serif" fontSize="13" fill="#E4DCCB">
              Portions au choix
            </text>
            <text x="105" y="114" textAnchor="middle" fontFamily="DM Sans, sans-serif" fontSize="13" fill="#E4DCCB">
              Prix affichés
            </text>
          </g>
        </svg>

        {/* Hotspots : coordonnées relatives à l'image de 1280 × 700 (FR-1b) */}
        <button type="button" className="hotspot hotspot--door" aria-label="Entrer : aller à la vitrine" onClick={onEnter} disabled={walking} />
        <button
          type="button"
          className="hotspot hotspot--arrow"
          aria-label="Entrer et composer ton plateau"
          onClick={onEnter}
          disabled={walking}
        >
          <svg width="171" height="95" viewBox="0 0 270 150" aria-hidden="true">
            <path
              d="M135 10 L200 62 L161 62 L171 142 L99 142 L109 62 L70 62 Z"
              fill="rgba(255,255,255,.55)"
              stroke="#FFFFFF"
              strokeWidth="3"
              strokeLinejoin="round"
            />
            <path d="M135 30 L172 58 M135 30 L98 58" stroke="rgba(31,78,156,.35)" strokeWidth="3" fill="none" strokeLinecap="round" />
          </svg>
          <span className="hotspot__label">
            <b>Entrer</b>
            <span>· compose ton plateau ↑</span>
          </span>
        </button>
        <button
          type="button"
          className="hotspot hotspot--caisse"
          aria-label={caisseLock ? `Caisse : ${caisseLock}` : 'Aller à la caisse : payer'}
          aria-disabled={caisseLock ? 'true' : undefined}
          title={caisseLock}
          onClick={() => {
            if (!caisseLock) onCaisse();
          }}
          disabled={walking}
        >
          <span className="hotspot__label">
            <b>Caisse</b>
            <span>{caisseLock ? `· ${caisseLock}` : '· paie'}</span>
          </span>
        </button>
      </div>
      <button type="button" className="entree__quick" onClick={onQuick} disabled={walking}>
        Commande rapide
        <span>directement à la vitrine</span>
      </button>
    </section>
  );
}
