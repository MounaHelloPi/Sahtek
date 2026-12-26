import type { PointerEvent } from 'react';

const TERRA = '#E3A72F'; // or chaud du thème
const TERRA_DARK = '#A87912';
const TERRA_TEXT = '#7a5200';

/** Arche en plein cintre : base y0, départ de la voûte ys, largeur w. */
const arch = (cx: number, w: number, y0: number, ys: number) =>
  `M${cx - w / 2} ${y0}V${ys}A${w / 2} ${w / 2} 0 0 1 ${cx + w / 2} ${ys}V${y0}Z`;

interface Props {
  /** Le client vient de cliquer : la caméra avance vers la porte de gauche (FR-38). */
  walking: boolean;
  /** Porte vers laquelle la caméra avance pendant la marche. */
  walkTo?: 'cuites' | 'frais' | 'gouters';
  /** Porte en terre cuite : la vitrine des portions cuites. */
  onEnter: () => void;
  /** Porte bleue : le rayon frigo des repas préparés (prêts à cuire). */
  onEnterFrais: () => void;
  /** Sous 600 px : deux gros boutons sous la scène, en plus des maisons. */
  compact?: boolean;
}

/**
 * Entrée « Le petit village » (FR-38, maquette validée le 24 déc.) : une scène vivante en SVG avec
 * un seul souk à coupole, deux portes de même poids. La porte en terre cuite (portions cuites) mène à
 * la vitrine ; la porte bleue (prêt à cuisiner) mène au rayon frigo. Les deux boutiques coexistent.
 * Les noms sont écrits en permanence sur les enseignes (jamais la couleur seule) ; ce sont de vrais
 * boutons, atteints par Tab, activés par Entrée ou Espace (FR-1f).
 */
export function Village({ walking, walkTo = 'cuites', onEnter, onEnterFrais, compact = false }: Props) {
  const parallax = (e: PointerEvent<HTMLDivElement>) => {
    const r = e.currentTarget.getBoundingClientRect();
    e.currentTarget.style.setProperty('--px', (((e.clientX - r.left) / r.width) * 2 - 1).toFixed(2));
  };

  return (
    <section className="village" aria-label="Le petit village : choisis où aller">
      <div className={walking ? `village__stage village__stage--walking village__stage--to-${walkTo}` : 'village__stage'} onPointerMove={parallax}>
        <svg className="village__art" viewBox="0 0 1000 600" preserveAspectRatio="xMidYMid slice" role="group" aria-label="Village au bord de la mer avec un souk à deux portes">
          <defs>
            <linearGradient id="vil-sky" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0" stopColor="#b9def2" />
              <stop offset="1" stopColor="#eaf6fb" />
            </linearGradient>
            <linearGradient id="vil-sea" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0" stopColor="#5aa5d3" />
              <stop offset="1" stopColor="#2f78ad" />
            </linearGradient>
            <pattern id="vil-stripe-terra" width="40" height="40" patternUnits="userSpaceOnUse">
              <rect width="20" height="40" fill={TERRA} />
              <rect x="20" width="20" height="40" fill="#F6EBD3" />
            </pattern>
            <pattern id="vil-stripe-blue" width="40" height="40" patternUnits="userSpaceOnUse">
              <rect width="20" height="40" fill="#1F5FA8" />
              <rect x="20" width="20" height="40" fill="#F6EBD3" />
            </pattern>
            <g id="vil-lantern">
              <path d="M0 0V8" stroke="#8a6a3a" strokeWidth="2" />
              <path d="M-9 8h18l-3 6h-12z" fill="#8a6a3a" />
              <rect x="-8" y="14" width="16" height="22" rx="4" fill="#f6c85f" stroke="#8a6a3a" strokeWidth="2" />
              <path d="M-6 36h12l-2 5h-8z" fill="#8a6a3a" />
            </g>
            <pattern id="vil-cob" width="36" height="24" patternUnits="userSpaceOnUse">
              <rect width="36" height="24" fill="#F3E9D6" />
              <ellipse cx="9" cy="6" rx="8" ry="5" fill="#ebdfc8" />
              <ellipse cx="27" cy="18" rx="8" ry="5" fill="#ebdfc8" />
            </pattern>
            <g id="vil-dome">
              <path d="M0 0A28 28 0 0 1 56 0Z" fill="#1F5FA8" />
              <rect x="26" y="-36" width="4" height="10" fill="#1F5FA8" />
            </g>
            <g id="vil-bush">
              <circle cx="0" cy="0" r="16" fill="#C2457A" opacity=".9" />
              <circle cx="20" cy="8" r="12" fill="#C2457A" opacity=".9" />
              <circle cx="-18" cy="9" r="11" fill="#d35c91" opacity=".9" />
              <circle cx="6" cy="10" r="7" fill="#6c9a5a" />
            </g>
            <g id="vil-couffin">
              <path d="M-2 0V16" stroke="#a97d36" strokeWidth="2" />
              <path d="M-26 18c0-26 52-26 52 0" fill="none" stroke="#a97d36" strokeWidth="4" />
              <path d="M-30 20h60l-7 30h-46z" fill="#D9B574" stroke="#a97d36" strokeWidth="2" />
              <path d="M-27 31h54M-25 41h50" stroke="#a97d36" />
              <rect x="-10" y="6" width="20" height="18" rx="3" fill="#fff" stroke="#1F5FA8" strokeWidth="1.5" opacity=".95" />
            </g>
            <g id="vil-sachet">
              <path d="M0 0h34l-2 44H2z" fill="#fff" fillOpacity=".75" stroke="#7d9bb0" strokeWidth="1.5" />
              <path d="M0 7h34" stroke="#2fa9a3" strokeWidth="3" />
              <circle cx="12" cy="26" r="6" fill="#d9695a" />
              <circle cx="23" cy="30" r="6" fill="#9cc47a" />
              <circle cx="16" cy="38" r="5" fill="#e8a33d" />
            </g>
          </defs>

          <g className="v-layer v-sky">
            <rect width="1000" height="330" fill="url(#vil-sky)" />
            <circle cx="830" cy="90" r="42" fill="#fbe3a1" />
            <circle cx="830" cy="90" r="62" fill="#fbe3a1" opacity=".3" />
            <g className="v-cloud" fill="#fff" opacity=".9">
              <ellipse cx="170" cy="100" rx="58" ry="18" />
              <ellipse cx="210" cy="86" rx="38" ry="18" />
              <ellipse cx="130" cy="92" rx="30" ry="13" />
            </g>
            <g className="v-cloud v-cloud--2" fill="#fff" opacity=".8">
              <ellipse cx="560" cy="150" rx="50" ry="14" />
              <ellipse cx="595" cy="138" rx="32" ry="14" />
            </g>
            <g className="v-bird" fill="none" stroke="#3b4b58" strokeWidth="2" strokeLinecap="round">
              <path d="M0 130q8-9 16 0q8-9 16 0" />
            </g>
            <g className="v-bird v-bird--2" fill="none" stroke="#3b4b58" strokeWidth="2" strokeLinecap="round">
              <path d="M0 175q6-7 12 0q6-7 12 0" />
            </g>
          </g>

          <g className="v-layer v-sea">
            <rect y="300" width="1000" height="150" fill="url(#vil-sea)" />
            <g stroke="#fff" strokeWidth="2" strokeLinecap="round" opacity=".5">
              <path className="v-spark" d="M80 330h40M300 345h50M620 325h46M860 350h50" />
              <path className="v-spark v-spark--2" d="M190 365h36M470 372h60M740 380h44" />
            </g>
            <g className="v-boat">
              <path d="M440 360h90l-12 20h-66z" fill="#fff" stroke="#1F5FA8" strokeWidth="3" />
              <path d="M485 358V300l34 52z" fill="#F6EBD3" stroke="#c9b48a" strokeWidth="2" />
              <path d="M485 358V312l-26 40z" fill="#1F5FA8" />
            </g>
          </g>

          <g className="v-layer v-hill">
            <path d="M0 430C120 380 200 372 330 392C430 405 520 375 640 380C780 386 880 370 1000 400V470H0z" fill="#FFFDF8" stroke="#e2e9ee" />
            <g transform="translate(20 372)">
              <rect width="56" height="40" fill="#fff" stroke="#d9e2e8" />
              <use href="#vil-dome" />
              <path d="M22 40v-16a6 6 0 0 1 12 0v16z" fill="#1F5FA8" />
            </g>
            <g transform="translate(930 368)">
              <rect width="50" height="40" fill="#fff" stroke="#d9e2e8" />
              <path d="M0 0l25-18 25 18z" fill="#C98A3B" />
            </g>
            <use href="#vil-bush" x="395" y="410" />
            <use href="#vil-bush" x="905" y="408" />
          </g>

          <g className="v-layer v-front">
            <path d="M-40 470H1040V600H-40z" fill="url(#vil-cob)" />
            <path d="M440 470H560L640 600H360z" fill="#fffaf0" opacity=".8" />
            <path d="M-40 470H1040" stroke="#d9c9a8" strokeWidth="3" />

            <ellipse cx="500" cy="534" rx="440" ry="14" fill="#23303b" opacity=".22" />
            <g className="v-raised">
              {/* Cheminée de l'aile gauche */}
              <rect x="170" y="206" width="28" height="70" fill="#fff" stroke="#d9e2e8" strokeWidth="2" />
              <rect x="165" y="200" width="38" height="9" fill="#1F5FA8" />
              <g className="v-steam"><circle cx="184" cy="190" r="9" fill="#fff" /></g>
              <g className="v-steam v-steam--2"><circle cx="188" cy="190" r="8" fill="#fff" /></g>
              <g className="v-steam v-steam--3"><circle cx="182" cy="190" r="9" fill="#fff" /></g>
              {/* Ailes crénelées */}
              {Array.from({ length: 23 }, (_, i) => (
                <rect key={i} x={100 + i * 36} y="258" width="22" height="13" fill="#fff" stroke="#d9e2e8" strokeWidth="2" />
              ))}
              <rect x="100" y="270" width="800" height="250" fill="#fff" stroke="#d9e2e8" strokeWidth="2" />
              <rect x="100" y="494" width="800" height="26" fill="#dcebf6" />
              <path d="M100 494H900" stroke="#1F5FA8" strokeWidth="3" />
              {/* Tour centrale à coupole */}
              <rect x="400" y="210" width="200" height="310" fill="#fff" stroke="#d9e2e8" strokeWidth="2" />
              <path d="M408 212A92 92 0 0 1 592 212Z" fill="#1F5FA8" />
              <path d="M430 212A72 72 0 0 1 480 148" fill="none" stroke="#5b95d1" strokeWidth="6" strokeLinecap="round" opacity=".7" />
              <rect x="496" y="84" width="8" height="36" fill="#1F5FA8" />
              <circle cx="500" cy="80" r="7" fill="#f2c14e" />
              <g className="v-flag"><path d="M504 88l34 8-34 10z" fill="#f2c14e" /></g>
              <rect x="400" y="212" width="200" height="8" fill="#1F5FA8" />
              <rect x="426" y="262" width="148" height="52" rx="10" fill="#fff" stroke="#c9a14a" strokeWidth="3" />
              <text x="500" y="282" textAnchor="middle" fontSize="12" fontWeight="700" fill="#4a5a73" letterSpacing="2">SOUK</text>
              <text x="500" y="304" textAnchor="middle" fontSize="22" fontWeight="700" fill="#12395f">Sahtek</text>
              <path d={arch(500, 92, 520, 424)} fill="#dcebf6" stroke="#1F5FA8" strokeWidth="4" />
              <g fill="#f2c14e" opacity=".85">
                <path d="M500 440l6 8-6 8-6-8z" />
                <path d="M500 470l6 8-6 8-6-8z" />
                <path d="M500 500l6 8-6 8-6-8z" />
              </g>
              <g fill="#dcebf6" stroke="#1F5FA8" strokeWidth="3">
                <rect x="350" y="380" width="40" height="64" rx="5" />
                <rect x="610" y="380" width="40" height="64" rx="5" />
              </g>
              <path d="M370 380v64M350 412h40M630 380v64M610 412h40" stroke="#1F5FA8" strokeWidth="2" />

              {/* Porte de gauche, en terre cuite : portions cuites → la vitrine */}
              <g
                className="v-dest"
                role="button"
                tabIndex={walking ? -1 : 0}
                aria-label="Entrer : aller à la vitrine"
                aria-disabled={walking || undefined}
                onClick={onEnter}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    onEnter();
                  }
                }}
              >
                <rect x="140" y="280" width="220" height="250" fill="transparent" />
                <rect className="v-focus" x="150" y="282" width="200" height="246" rx="14" />
                <path d={arch(250, 164, 520, 432)} fill="#e9eef2" stroke="#d9e2e8" strokeWidth="2" />
                <path className="v-inner" d={arch(250, 136, 520, 432)} />
                <rect className="v-glow" x="182" y="432" width="136" height="88" fill="#f6c85f" />
                <g className="v-hop"><rect x="220" y="490" width="26" height="22" rx="3" fill="#E9D3AE" stroke="#b48a4a" /></g>
                <g className="v-hop v-hop--2"><rect x="250" y="490" width="26" height="22" rx="3" fill="#E9D3AE" stroke="#b48a4a" /></g>
                <g className="v-leaf">
                  <path d={arch(250, 136, 520, 432)} fill={TERRA} />
                  <path d="M198 520V450a52 52 0 0 1 104 0V520" fill="none" stroke={TERRA_DARK} strokeWidth="3" />
                  <circle cx="298" cy="484" r="5" fill="#f2c14e" />
                  <g fill={TERRA_DARK}>
                    {[226, 274].flatMap((x) => [452, 479, 506].map((y) => <circle key={`${x}-${y}`} cx={x} cy={y} r="3.5" />))}
                  </g>
                </g>
                <rect x="166" y="520" width="168" height="8" fill="#e3d8c4" />
                <g className="v-awn">
                  <path d="M154 356H346L334 384H166Z" fill="url(#vil-stripe-terra)" stroke={TERRA_DARK} strokeWidth="2" />
                  <path d="M166 384q9 9 18 0t18 0t18 0t18 0t18 0t18 0t18 0t18 0t18 0" fill="url(#vil-stripe-terra)" stroke={TERRA_DARK} strokeWidth="2" transform="translate(0 -1)" />
                </g>
                <g className="v-couf"><use href="#vil-lantern" x="142" y="372" /></g>
                <g className="v-sign">
                  <path d="M180 284V300M320 284V300" stroke="#8a6a3a" strokeWidth="2" />
                  <rect x="152" y="298" width="196" height="40" rx="9" fill="#fff" stroke={TERRA} strokeWidth="3" />
                  <text x="250" y="325" textAnchor="middle" fontSize="19" fontWeight="700" fill={TERRA_TEXT}>Portions cuites</text>
                </g>
                <g className="v-cta">
                  <rect x="190" y="540" width="120" height="34" rx="17" fill={TERRA} stroke="#fff" strokeWidth="3" />
                  <text x="250" y="563" textAnchor="middle" fontSize="16" fontWeight="700" fill="#12294d">Entrer ›</text>
                </g>
              </g>

              {/* Porte de droite, bleue : prêt à cuisiner → le rayon frigo */}
              <g
                className="v-dest"
                role="button"
                tabIndex={walking ? -1 : 0}
                aria-label="Prêt à cuisiner, prêts à cuire : aller au rayon frais"
                aria-disabled={walking || undefined}
                onClick={onEnterFrais}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    onEnterFrais();
                  }
                }}
              >
                <rect x="640" y="280" width="220" height="250" fill="transparent" />
                <rect className="v-focus" x="650" y="282" width="200" height="246" rx="14" />
                <path d={arch(750, 164, 520, 432)} fill="#e9eef2" stroke="#d9e2e8" strokeWidth="2" />
                <path className="v-inner" d={arch(750, 136, 520, 432)} />
                <rect className="v-glow" x="682" y="432" width="136" height="88" fill="#f6c85f" />
                <g className="v-sach"><use href="#vil-sachet" x="698" y="470" /></g>
                <g className="v-sach v-sach--b"><use href="#vil-sachet" x="766" y="472" /></g>
                <g className="v-leaf">
                  <path d={arch(750, 136, 520, 432)} fill="#1F5FA8" />
                  <path d="M698 520V450a52 52 0 0 1 104 0V520" fill="none" stroke="#174a86" strokeWidth="3" />
                  <circle cx="798" cy="484" r="5" fill="#f2c14e" />
                  <g fill="#174a86">
                    {[726, 774].flatMap((x) => [452, 479, 506].map((y) => <circle key={`${x}-${y}`} cx={x} cy={y} r="3.5" />))}
                  </g>
                </g>
                <rect x="666" y="520" width="168" height="8" fill="#e3d8c4" />
                <g className="v-awn">
                  <path d="M654 356H846L834 384H666Z" fill="url(#vil-stripe-blue)" stroke="#174a86" strokeWidth="2" />
                  <path d="M666 384q9 9 18 0t18 0t18 0t18 0t18 0t18 0t18 0t18 0t18 0" fill="url(#vil-stripe-blue)" stroke="#174a86" strokeWidth="2" transform="translate(0 -1)" />
                </g>
                <g transform="translate(864 372) scale(.7)"><g className="v-couf"><use href="#vil-couffin" /></g></g>
                <g className="v-sign">
                  <path d="M680 284V300M820 284V300" stroke="#8a6a3a" strokeWidth="2" />
                  <rect x="652" y="298" width="196" height="40" rx="9" fill="#fff" stroke="#1F5FA8" strokeWidth="3" />
                  <text x="750" y="318" textAnchor="middle" fontSize="18" fontWeight="700" fill="#1F5FA8">Prêt à cuisiner</text>
                  <text x="750" y="333" textAnchor="middle" fontSize="11.5" fill="#1F5FA8">prêts à cuire</text>
                </g>
                <g className="v-cta">
                  <rect x="690" y="540" width="120" height="34" rx="17" fill="#1F5FA8" stroke="#fff" strokeWidth="3" />
                  <text x="750" y="563" textAnchor="middle" fontSize="16" fontWeight="700" fill="#fff">Entrer ›</text>
                </g>
              </g>
              <use href="#vil-bush" x="92" y="508" />
              <use href="#vil-bush" x="906" y="508" />
            </g>

            {/* Deux pigeons sur les créneaux */}
            <g className="v-pig" transform="translate(300 250)" aria-hidden="true">
              <ellipse cx="0" cy="0" rx="9" ry="6" fill="#8d99a6" />
              <circle cx="-8" cy="-4" r="4" fill="#8d99a6" />
              <path d="M-12-4l-4 2 4 1z" fill="#f2c14e" />
            </g>
            <g className="v-pig v-pig--2" transform="translate(704 250)" aria-hidden="true">
              <ellipse cx="0" cy="0" rx="9" ry="6" fill="#aab4bf" />
              <circle cx="8" cy="-4" r="4" fill="#aab4bf" />
              <path d="M12-4l4 2-4 1z" fill="#f2c14e" />
            </g>

            {/* Le chariot unique attend à l'entrée du village */}
            <g transform="translate(52 556)" aria-hidden="true">
              <ellipse cx="32" cy="38" rx="40" ry="6" fill="#23303b" opacity=".2" />
              <path d="M-6 -22h14" stroke="#8a6a3a" strokeWidth="4" strokeLinecap="round" />
              <path d="M6 -22l8 30" stroke="#8a6a3a" strokeWidth="4" strokeLinecap="round" />
              <path d="M6 8h64l-8 20h-48z" fill="#D9B574" stroke="#a97d36" strokeWidth="2.5" />
              <path d="M10 16h56M14 24h48M22 8v20M38 8v20M54 8v20" stroke="#a97d36" strokeWidth="1.5" />
              <circle cx="22" cy="34" r="8" fill="#fff" stroke="#12295d" strokeWidth="3" />
              <circle cx="56" cy="34" r="8" fill="#fff" stroke="#12295d" strokeWidth="3" />
              <circle cx="22" cy="34" r="2.5" fill="#12295d" />
              <circle cx="56" cy="34" r="2.5" fill="#12295d" />
            </g>

            {/* Chat au milieu du chemin */}
            <g transform="translate(486 560)" aria-hidden="true">
              <path className="v-tail" d="M34 6q22-6 18-30" fill="none" stroke="#3b4b58" strokeWidth="6" strokeLinecap="round" />
              <ellipse cx="14" cy="8" rx="26" ry="15" fill="#3b4b58" />
              <circle cx="-12" cy="-8" r="13" fill="#3b4b58" />
              <path d="M-22-18l4 8-9 2zM-4-20l-1 9 8-3z" fill="#3b4b58" />
              <ellipse className="v-eye" cx="-16" cy="-9" rx="2.5" ry="3" fill="#f2c14e" />
              <ellipse className="v-eye" cx="-7" cy="-9" rx="2.5" ry="3" fill="#f2c14e" />
            </g>
          </g>
        </svg>

        <div className="village__hello">
          <b>Marhba ! Où voulez-vous aller ?</b>
          <span className="visually-hidden">Ici, tu paies ce que tu manges</span>
        </div>
      </div>

      {compact && (
        <div className="village__choices">
          <button type="button" className="village__choice village__choice--terra" onClick={onEnter} disabled={walking}>
            Portions cuites
            <small>compose ton plateau</small>
          </button>
          <button type="button" className="village__choice village__choice--blue" onClick={onEnterFrais} disabled={walking}>
            Prêt à cuisiner
            <small>prêts à cuire</small>
          </button>
        </div>
      )}
    </section>
  );
}
