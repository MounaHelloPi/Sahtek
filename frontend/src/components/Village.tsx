import type { PointerEvent } from 'react';

interface Props {
  /** Le client vient de cliquer : la caméra avance vers la maison bleue (FR-38). */
  walking: boolean;
  /** Maison vers laquelle la caméra avance pendant la marche. */
  walkTo?: 'cuites' | 'frais';
  /** Maison bleue : la vitrine des portions cuites. */
  onEnter: () => void;
  /** Maison verte : le rayon frigo des repas préparés (prêts à cuire). */
  onEnterFrais: () => void;
  /** Sous 600 px : deux gros boutons sous la scène, en plus des maisons. */
  compact?: boolean;
}

/**
 * Entrée « Le petit village » (FR-38, maquette validée le 24 déc.) : une scène vivante en SVG avec
 * deux maisons de même poids. La maison bleue (portions cuites) mène à la vitrine ; la maison verte
 * (repas préparés, prêts à cuire) mène au rayon frigo. Les deux boutiques coexistent.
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
        <svg className="village__art" viewBox="0 0 1000 600" preserveAspectRatio="xMidYMid slice" role="group" aria-label="Village au bord de la mer avec deux maisons">
          <defs>
            <linearGradient id="vil-sky" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0" stopColor="#b9def2" />
              <stop offset="1" stopColor="#eaf6fb" />
            </linearGradient>
            <linearGradient id="vil-sea" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0" stopColor="#5aa5d3" />
              <stop offset="1" stopColor="#2f78ad" />
            </linearGradient>
            <pattern id="vil-stripe" width="40" height="40" patternUnits="userSpaceOnUse">
              <rect width="20" height="40" fill="#5F8460" />
              <rect x="20" width="20" height="40" fill="#F6EBD3" />
            </pattern>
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
              <rect x="-10" y="6" width="20" height="18" rx="3" fill="#fff" stroke="#5F8460" strokeWidth="1.5" opacity=".95" />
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
            <g transform="translate(420 372)">
              <rect width="50" height="36" fill="#fff" stroke="#d9e2e8" />
              <rect x="8" y="10" width="12" height="14" fill="#1F5FA8" />
              <rect x="30" y="10" width="12" height="14" fill="#1F5FA8" />
            </g>
            <g transform="translate(540 368)">
              <rect width="56" height="40" fill="#fff" stroke="#d9e2e8" />
              <use href="#vil-dome" />
              <path d="M22 40v-16a6 6 0 0 1 12 0v16z" fill="#5F8460" />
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

            {/* Maison bleue : portions cuites → la vitrine */}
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
              <g transform="translate(95 0)">
                <ellipse cx="140" cy="532" rx="160" ry="14" fill="#23303b" opacity=".22" />
                <g className="v-bld v-raised">
                  <rect className="v-focus" x="-10" y="170" width="300" height="370" rx="14" />
                  <g className="v-steam"><circle cx="228" cy="236" r="9" fill="#fff" /></g>
                  <g className="v-steam v-steam--2"><circle cx="232" cy="236" r="8" fill="#fff" /></g>
                  <g className="v-steam v-steam--3"><circle cx="226" cy="236" r="9" fill="#fff" /></g>
                  <rect x="214" y="236" width="26" height="60" fill="#fff" stroke="#d9e2e8" strokeWidth="2" />
                  <rect x="210" y="230" width="34" height="9" fill="#1F5FA8" />
                  <rect x="0" y="290" width="280" height="230" fill="#fff" stroke="#d9e2e8" strokeWidth="2" />
                  <path d="M40 290A100 100 0 0 1 240 290Z" fill="#1F5FA8" />
                  <path d="M60 290A80 80 0 0 1 130 212" fill="none" stroke="#5b95d1" strokeWidth="6" strokeLinecap="round" opacity=".7" />
                  <rect x="136" y="170" width="8" height="26" fill="#1F5FA8" />
                  <circle cx="140" cy="166" r="7" fill="#f2c14e" />
                  <path d="M0 330h280" stroke="#1F5FA8" strokeWidth="6" />
                  <rect x="25" y="395" width="62" height="62" rx="6" fill="#dcebf6" stroke="#1F5FA8" strokeWidth="4" />
                  <rect x="193" y="395" width="62" height="62" rx="6" fill="#dcebf6" stroke="#1F5FA8" strokeWidth="4" />
                  <rect className="v-glow" x="193" y="395" width="62" height="62" rx="6" fill="#f6c85f" />
                  <g className="v-hop"><rect x="199" y="425" width="22" height="20" rx="3" fill="#E9D3AE" stroke="#b48a4a" /></g>
                  <g className="v-hop v-hop--2"><rect x="227" y="425" width="22" height="20" rx="3" fill="#E9D3AE" stroke="#b48a4a" /></g>
                  <rect x="187" y="455" width="74" height="7" fill="#1F5FA8" />
                  <path className="v-inner" d="M103 520V440a37 37 0 0 1 74 0V520Z" />
                  <g className="v-leaf">
                    <path d="M103 520V440a37 37 0 0 1 74 0V520Z" fill="#1F5FA8" />
                    <circle cx="162" cy="484" r="5" fill="#f2c14e" />
                    <g fill="#174a86">
                      <circle cx="124" cy="450" r="3.5" />
                      <circle cx="124" cy="480" r="3.5" />
                      <circle cx="124" cy="508" r="3.5" />
                    </g>
                  </g>
                  <rect x="100" y="520" width="80" height="8" fill="#e3d8c4" />
                  <g className="v-sign">
                    <path d="M70 340V362M210 340V362" stroke="#8a6a3a" strokeWidth="2" />
                    <rect x="42" y="360" width="196" height="40" rx="9" fill="#fff" stroke="#1F5FA8" strokeWidth="3" />
                    <text x="140" y="387" textAnchor="middle" fontSize="19" fontWeight="700" fill="#1F5FA8">Portions cuites</text>
                  </g>
                  <g className="v-cta">
                    <rect x="80" y="540" width="120" height="34" rx="17" fill="#1F5FA8" stroke="#fff" strokeWidth="3" />
                    <text x="140" y="563" textAnchor="middle" fontSize="16" fontWeight="700" fill="#fff">Entrer ›</text>
                  </g>
                  <use href="#vil-bush" x="-6" y="500" />
                </g>
              </g>
            </g>

            {/* Maison verte : repas préparés → le rayon frigo */}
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
              <g transform="translate(620 0)">
                <ellipse cx="145" cy="532" rx="170" ry="14" fill="#23303b" opacity=".22" />
                <g className="v-bld v-raised">
                  <rect className="v-focus" x="-14" y="270" width="318" height="270" rx="14" />
                  <rect x="0" y="312" width="290" height="208" fill="#fff" stroke="#d9e2e8" strokeWidth="2" />
                  <rect x="-6" y="296" width="302" height="18" rx="3" fill="#5F8460" />
                  <rect x="20" y="332" width="40" height="30" fill="#fff" stroke="#5F8460" strokeWidth="2" />
                  <path d="M26 362c0 14 28 14 28 0" fill="#e5efdf" />
                  <rect x="20" y="425" width="250" height="95" fill="#e5efdf" stroke="#5F8460" strokeWidth="2" />
                  <rect className="v-glow" x="20" y="425" width="250" height="95" fill="#f6c85f" />
                  <g>
                    <rect x="34" y="478" width="96" height="42" rx="4" fill="#D8B98A" stroke="#a97d36" strokeWidth="2" />
                    <rect x="160" y="478" width="96" height="42" rx="4" fill="#D8B98A" stroke="#a97d36" strokeWidth="2" />
                    <g className="v-sach"><use href="#vil-sachet" x="44" y="448" /></g>
                    <g className="v-sach v-sach--b"><use href="#vil-sachet" x="84" y="450" /></g>
                    <g className="v-sach"><use href="#vil-sachet" x="172" y="449" /></g>
                    <g className="v-sach v-sach--b"><use href="#vil-sachet" x="212" y="447" /></g>
                    <rect x="34" y="492" width="96" height="28" rx="4" fill="#D8B98A" stroke="#a97d36" strokeWidth="2" />
                    <rect x="160" y="492" width="96" height="28" rx="4" fill="#D8B98A" stroke="#a97d36" strokeWidth="2" />
                  </g>
                  <g className="v-awn">
                    <path d="M-12 380H302L284 430H6Z" fill="url(#vil-stripe)" stroke="#476848" strokeWidth="2" />
                    <path d="M6 430q11 10 22 0t22 0t22 0t22 0t22 0t22 0t22 0t22 0t22 0t22 0t22 0t22 0t22 0" fill="url(#vil-stripe)" stroke="#476848" strokeWidth="2" transform="translate(0 -1)" />
                  </g>
                  <g className="v-couf"><use href="#vil-couffin" x="62" y="426" /></g>
                  <g className="v-couf v-couf--2"><use href="#vil-couffin" x="145" y="426" /></g>
                  <g className="v-couf v-couf--3"><use href="#vil-couffin" x="228" y="426" /></g>
                  <g className="v-sign">
                    <rect x="46" y="318" width="198" height="40" rx="9" fill="#fff" stroke="#5F8460" strokeWidth="3" />
                    <text x="145" y="338" textAnchor="middle" fontSize="18" fontWeight="700" fill="#476848">Prêt à cuisiner</text>
                    <text x="145" y="353" textAnchor="middle" fontSize="11.5" fill="#476848">prêts à cuire</text>
                  </g>
                  <g className="v-cta">
                    <rect x="85" y="540" width="120" height="34" rx="17" fill="#476848" stroke="#fff" strokeWidth="3" />
                    <text x="145" y="563" textAnchor="middle" fontSize="16" fontWeight="700" fill="#fff">Entrer ›</text>
                  </g>
                  <use href="#vil-bush" x="300" y="506" />
                </g>
              </g>
            </g>

            {/* Chat au milieu du chemin */}
            <g transform="translate(486 520)" aria-hidden="true">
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
          <button type="button" className="village__choice village__choice--blue" onClick={onEnter} disabled={walking}>
            Portions cuites
            <small>compose ton plateau</small>
          </button>
          <button type="button" className="village__choice village__choice--green" onClick={onEnterFrais} disabled={walking}>
            Prêt à cuisiner
            <small>prêts à cuire</small>
          </button>
        </div>
      )}
    </section>
  );
}
