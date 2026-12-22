interface Props {
  /** Le client vient de cliquer : la caméra avance vers la porte (FR-38). */
  walking: boolean;
  onEnter: () => void;
}

/** Fenêtre en arc à moucharabieh, comme sur le bureau (FR-1). */
function Window({ x }: { x: number }) {
  const w = 92;
  const y = 150;
  const h = 200;
  const d = `M${x} ${y + h}V${y + w / 2}a${w / 2} ${w / 2} 0 0 1 ${w} 0V${y + h}Z`;
  return (
    <g>
      <path d={d} fill="#fde7a6" stroke="#e6d6b4" strokeWidth="6" />
      <clipPath id={`entree-p-win-${x}`}>
        <path d={d} />
      </clipPath>
      <g clipPath={`url(#entree-p-win-${x})`} stroke="#fff" strokeOpacity=".75" strokeWidth="3">
        {Array.from({ length: 12 }, (_, i) => (
          <path key={i} d={`M${x - 20 + i * 16} ${y}l${h} ${h}M${x + w + 20 - i * 16} ${y}l${-h} ${h}`} />
        ))}
      </g>
    </g>
  );
}

function Lamp({ x, y, length }: { x: number; y: number; length: number }) {
  return (
    <g>
      <line x1={x} y1={y} x2={x} y2={y + length} stroke="#7a5a2b" strokeWidth="2" />
      <path d={`M${x - 26} ${y + length + 22}Q${x} ${y + length - 6} ${x + 26} ${y + length + 22}Z`} fill="#c8924b" />
      <ellipse cx={x} cy={y + length + 22} rx="26" ry="4" fill="#f6d68a" />
      <circle cx={x} cy={y + length + 30} r="30" fill="#f8dc8e" opacity=".25" />
    </g>
  );
}

/**
 * Entrée en portrait (< 600 px, FR-1, FR-38) : la même scène (porte bleue cloutée, ardoise de bienvenue)
 * en pied, avec un seul bouton évident « Entrer · compose ton plateau ». Les zones se changent aussi
 * aux onglets du bas ; la porte reste cliquable.
 */
export function EntreePortrait({ walking, onEnter }: Props) {
  return (
    <section className="entree-p" aria-label="L’entrée du resto">
      <div className={walking ? 'entree-p__stage entree-p__stage--walking' : 'entree-p__stage'}>
        <svg className="entree-p__art" viewBox="0 0 390 760" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
          <rect width="390" height="760" fill="#f8f1e0" />
          <rect y="500" width="390" height="260" fill="#efdcb4" />
          {Array.from({ length: 6 }, (_, i) => (
            <path key={i} d={`M0 ${520 + i * 42}H390`} stroke="#e2cc9c" />
          ))}
          <Window x={-10} />
          <Window x={306} />
          <path d="M105 500V300a90 90 0 0 1 180 0V500Z" fill="#e6d9bd" />
          <path d="M117 500V300a78 78 0 0 1 156 0V500Z" fill="#1f4e9c" />
          <path d="M195 222V500" stroke="#12294d" strokeWidth="3" />
          {Array.from({ length: 9 }, (_, r) =>
            Array.from({ length: 6 }, (_, c) => (
              <circle key={`${r}-${c}`} cx={130 + c * 26} cy={250 + r * 28} r="2.2" fill="#12294d" opacity=".55" />
            )),
          )}
          <circle cx="178" cy="400" r="10" fill="none" stroke="#d9b44a" strokeWidth="3" />
          <circle cx="212" cy="400" r="10" fill="none" stroke="#d9b44a" strokeWidth="3" />
          <Lamp x={70} y={40} length={40} />
          <Lamp x={320} y={40} length={70} />
          <path d="M335 540V350" stroke="#6b7f3a" strokeWidth="4" />
          {[
            [350, 380],
            [326, 410],
            [348, 440],
            [322, 470],
          ].map(([x, y]) => (
            <circle key={`${x}-${y}`} cx={x} cy={y} r="13" fill="#c94a78" opacity=".85" />
          ))}
          <path d="M150 760 195 560 240 760Z" fill="#fff" opacity=".35" />
          <path d="M300 760V680h56v80Z" fill="#fff" stroke="#1f4e9c" strokeWidth="3" />
          <path d="M328 680V600M328 640l-30-30M328 630l34-26" stroke="#5e7f3b" strokeWidth="4" />
          <ellipse cx="298" cy="606" rx="20" ry="8" fill="#86a05b" />
          <ellipse cx="364" cy="600" rx="20" ry="8" fill="#86a05b" />
        </svg>
        <p className="entree-p__sign">Ahla bik</p>
        <div className="entree-p__chalk">
          <b>Ici, tu paies</b>
          <b>ce que tu manges</b>
          Portions au choix
          <br />
          Prix affichés
        </div>
        <button
          type="button"
          className="entree-p__door"
          aria-label="Entrer : aller à la vitrine"
          onClick={onEnter}
          disabled={walking}
        />
        <button
          type="button"
          className="entree-p__enter"
          aria-label="Entrer et composer ton plateau"
          onClick={onEnter}
          disabled={walking}
        >
          <b>Entrer</b> · compose ton plateau
        </button>
      </div>
    </section>
  );
}
