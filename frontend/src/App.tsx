import { Logo } from './components/Logo';
import { Vitrine } from './components/Vitrine';

export function App() {
  return (
    <div className="page">
      <header className="topbar">
        <div className="brand">
          <Logo />
          <div className="brand__text">
            <h1>Sahtek</h1>
            <span>nom provisoire</span>
          </div>
        </div>
        <p className="simulated">Démo : données simulées, aucune commande réelle</p>
      </header>
      <main className="wall">
        <Decor />
        <Vitrine />
      </main>
    </div>
  );
}

/** Lampes et vases bleus au mur, comme dans la scène de la maquette. Décoratif. */
function Decor() {
  const vases = [110, 230, 490, 790, 1050, 1170];
  const lamps = [350, 640, 930];
  return (
    <svg className="decor" viewBox="0 0 1280 120" preserveAspectRatio="xMidYMin slice" aria-hidden="true">
      <defs>
        <radialGradient id="glow" cx=".5" cy=".5" r=".5">
          <stop offset="0" stopColor="#FFF1C9" stopOpacity=".9" />
          <stop offset="1" stopColor="#FFF1C9" stopOpacity="0" />
        </radialGradient>
      </defs>
      {vases.map((x) => (
        <g key={x} transform={`translate(${x} 84) scale(1.1)`}>
          <path d="M-12 0 C-22 -14 -16 -30 -6 -36 V-44 H6 V-36 C16 -30 22 -14 12 0Z" fill="#1F4E9C" />
          <path d="M-15 -16 H15" stroke="#FFFFFF" strokeWidth="3" opacity=".7" />
        </g>
      ))}
      {lamps.map((x) => (
        <g key={x} transform={`translate(${x} 26)`}>
          <line x1="0" y1="-40" x2="0" y2="0" stroke="#7A5A2E" strokeWidth="2" />
          <circle cx="0" cy="40" r="96" fill="url(#glow)" />
          <path d="M-46 36 A46 40 0 0 1 46 36Z" fill="#C99D5E" stroke="#8E6A33" strokeWidth="2" />
          <path d="M-30 36 Q-26 12 -12 5 M0 36 V1 M30 36 Q26 12 12 5" fill="none" stroke="#A47B3F" strokeWidth="2" />
          <ellipse cx="0" cy="38" rx="30" ry="5" fill="#FFE9A8" />
        </g>
      ))}
    </svg>
  );
}
