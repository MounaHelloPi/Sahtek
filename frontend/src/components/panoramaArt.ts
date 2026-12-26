/**
 * Dessins de l'entrée « panorama de la journée » (maquette D validée le 26 déc.).
 * Ce sont des chaînes SVG constantes, sans aucune donnée du client : elles sont injectées telles quelles
 * dans cinq calques qui défilent à des vitesses différentes (parallaxe).
 * Origine des petits objets : pied, centré.
 */

export interface PanoramaStopDef {
  id: 'place' | 'gouters' | 'cuites' | 'frais';
  /** Abscisse du lieu dans le monde (le monde fait 3 800 unités de large, 600 de haut). */
  x: number;
  label: string;
  /** Libellé court des boutons sous 600 px. */
  short: string;
}

export const STOPS: PanoramaStopDef[] = [
  { id: 'place', x: 400, label: 'La place', short: 'Place' },
  { id: 'gouters', x: 1300, label: 'Goûters healthy', short: 'Goûters' },
  { id: 'cuites', x: 2200, label: 'Portions cuites', short: 'Cuites' },
  { id: 'frais', x: 3100, label: 'Prêt à cuisiner', short: 'À cuisiner' },
];

export const WORLD_W = 3800;
/** Chaque calque est dessiné de -600 à WORLD_W + 600. */
export const LAYER_MIN_X = -600;
export const LAYER_W = WORLD_W + 1200;
/** Vitesse de chaque calque par rapport au chemin : ciel, mer, collines, chemin, avant-plan. */
export const LAYER_SPEEDS = [0.05, 0.2, 0.45, 1, 1.5];

const steamPath = (cls: string, d: string) => `<path class="pa-steam ${cls}" d="${d}" stroke="#fff" stroke-width="5" fill="none" stroke-linecap="round" opacity=".85"/>`;

const cake = () => `<g>
  <ellipse cx="0" cy="-8" rx="104" ry="16" fill="#f3e6cc" stroke="#c9b48a" stroke-width="2"/>
  ${[-58, 0, 58].map((x) => `<ellipse cx="${x}" cy="-26" rx="27" ry="11" fill="#e7b36a"/><ellipse cx="${x}" cy="-30" rx="24" ry="8" fill="#fff6e4"/><ellipse cx="${x}" cy="-30" rx="7" ry="3" fill="#e7b36a"/>`).join('')}
  <rect x="-6" y="-78" width="12" height="62" fill="#c9b48a"/>
  <ellipse cx="0" cy="-78" rx="70" ry="12" fill="#f3e6cc" stroke="#c9b48a" stroke-width="2"/>
  ${[-36, 36].map((x) => `<path d="M${x - 20} -76 L${x - 15} -52 H${x + 15} L${x + 20} -76Z" fill="#d9b57a"/><ellipse cx="${x}" cy="-82" rx="23" ry="15" fill="#c9803f"/><circle cx="${x - 8}" cy="-86" r="2.4" fill="#6b3d1a"/><circle cx="${x + 6}" cy="-80" r="2.4" fill="#6b3d1a"/><circle cx="${x + 10}" cy="-90" r="2.4" fill="#6b3d1a"/>`).join('')}
  <rect x="-5" y="-130" width="10" height="46" fill="#c9b48a"/>
  <ellipse cx="0" cy="-130" rx="38" ry="8" fill="#f3e6cc" stroke="#c9b48a" stroke-width="2"/>
  ${[-16, 0, 16].map((x, i) => `<circle cx="${x}" cy="${-140 + (i === 1 ? -8 : 0)}" r="10" fill="#6b3d1a"/><circle cx="${x - 3}" cy="${-143 + (i === 1 ? -8 : 0)}" r="2" fill="#a9703a"/>`).join('')}
 </g>`;

const teapot = () => `<g><ellipse cx="0" cy="-2" rx="34" ry="6" fill="#000" opacity=".1"/>
  <path d="M-28 -6 Q-30 -50 0 -52 Q30 -50 28 -6Z" fill="#fff" stroke="#1f5fa8" stroke-width="3"/>
  <path d="M-30 -30 H30" stroke="#1f5fa8" stroke-width="3"/><path d="M26 -38 Q52 -40 56 -62" fill="none" stroke="#1f5fa8" stroke-width="5" stroke-linecap="round"/>
  <path d="M-26 -42 Q-50 -40 -42 -18" fill="none" stroke="#1f5fa8" stroke-width="4"/>
  <ellipse cx="0" cy="-54" rx="14" ry="5" fill="#fff" stroke="#1f5fa8" stroke-width="3"/><circle cx="0" cy="-62" r="4" fill="#1f5fa8"/>
  <path class="pa-steam" d="M56 -70 q-6 -12 0 -22" stroke="#fff" stroke-width="4" fill="none" stroke-linecap="round" opacity=".8"/></g>`;

const box = () => `<g>
  <ellipse cx="0" cy="2" rx="118" ry="10" fill="#000" opacity=".12"/>
  <path d="M-94 -104 H94 L114 -26 H-114Z" fill="#e8cb98" stroke="#b78b50" stroke-width="3"/>
  <path d="M-114 -26 H114 V6 Q0 14 -114 6Z" fill="#c99a5b" stroke="#b78b50" stroke-width="3"/>
  <path d="M0 -104 V-26 M-104 -65 H104" stroke="#b78b50" stroke-width="3" opacity=".7"/>
  <ellipse cx="-48" cy="-82" rx="34" ry="14" fill="#f6efe0"/><ellipse cx="-48" cy="-86" rx="26" ry="8" fill="#fff"/>
  <ellipse cx="48" cy="-82" rx="34" ry="14" fill="#c9803f"/><circle cx="36" cy="-84" r="5" fill="#e0a05c"/><circle cx="54" cy="-80" r="5" fill="#e0a05c"/><circle cx="60" cy="-88" r="4" fill="#e0a05c"/>
  <ellipse cx="-56" cy="-44" rx="36" ry="14" fill="#7aa04a"/><circle cx="-66" cy="-48" r="5" fill="#9cc468"/><circle cx="-46" cy="-42" r="5" fill="#5f8a36"/><circle cx="-56" cy="-52" r="4" fill="#d4533b"/>
  <ellipse cx="56" cy="-44" rx="36" ry="14" fill="#b2405b"/><circle cx="46" cy="-47" r="5" fill="#d4533b"/><circle cx="66" cy="-42" r="5" fill="#e07a8e"/>
  ${steamPath('', 'M-30 -112 q-7 -12 0 -24')}${steamPath('pa-s2', 'M0 -112 q-7 -12 0 -24')}${steamPath('pa-s3', 'M30 -112 q-7 -12 0 -24')}</g>`;

const sachet = (x = 0, r = 0, lab = 'À cuire') => `<g transform="translate(${x} 0) rotate(${r})">
  <path d="M-34 0 Q-38 -60 -32 -118 H32 Q38 -60 34 0Z" fill="#f4f9ff" fill-opacity=".85" stroke="#8fa9cf" stroke-width="3"/>
  <path d="M-32 -108 H32" stroke="#8fa9cf" stroke-width="3" stroke-dasharray="4 3"/>
  <ellipse cx="-12" cy="-30" rx="13" ry="9" fill="#d46a4a"/><ellipse cx="12" cy="-38" rx="13" ry="9" fill="#c9553a"/><ellipse cx="-8" cy="-52" rx="12" ry="8" fill="#e07d5a"/><circle cx="14" cy="-20" r="4" fill="#5f8a36"/><circle cx="-22" cy="-46" r="3" fill="#5f8a36"/>
  <rect x="-30" y="-96" width="60" height="30" rx="5" fill="#1f4e9c"/><text x="0" y="-76" font-size="14" font-weight="700" fill="#fff" text-anchor="middle" font-family="DM Sans,sans-serif">${lab}</text></g>`;

const pan = () => `<g>
  <ellipse cx="0" cy="0" rx="90" ry="8" fill="#000" opacity=".12"/>
  <path d="M-60 -26 H60 L52 -4 H-52Z" fill="#2c3a52"/><path d="M60 -22 H128" stroke="#2c3a52" stroke-width="9" stroke-linecap="round"/>
  <ellipse cx="0" cy="-26" rx="62" ry="12" fill="#12294d"/><ellipse cx="0" cy="-27" rx="52" ry="8" fill="#d9a44a"/>
  <ellipse cx="-20" cy="-30" rx="16" ry="6" fill="#c9553a"/><ellipse cx="14" cy="-28" rx="16" ry="6" fill="#d46a4a"/><circle cx="32" cy="-31" r="4" fill="#6fa04a"/><circle cx="-38" cy="-27" r="4" fill="#6fa04a"/>
  <g class="pa-flame"><path d="M-30 -4 q6 -16 10 0z M-6 -4 q6 -22 12 0z M20 -4 q6 -16 10 0z" fill="#f59a2b"/><path d="M-5 -4 q5 -12 10 0z" fill="#ffd978"/></g>
  ${steamPath('', 'M-20 -40 q-7 -12 0 -24')}${steamPath('pa-s2', 'M14 -40 q-7 -12 0 -24')}</g>`;

/** Sami (le bol du logo), pied centré à (42, 83). */
export const samiMarkup = () => `<g><ellipse cx="42" cy="83" rx="30" ry="4" fill="#000" opacity=".14"/>
  <path d="M10 40 C10 22 26 14 42 18 C58 12 76 22 74 40Z" fill="#86A05B"/><circle cx="57" cy="25" r="7" fill="#D4533B"/><path d="M30 20 C26 8 36 4 40 12 C36 14 34 18 30 20Z" fill="#5E7F3B"/>
  <path d="M6 40 H78 C78 66 60 80 42 80 C24 80 6 66 6 40Z" fill="#fff" stroke="#1F4E9C" stroke-width="3"/>
  <g class="pa-blink"><circle cx="31" cy="57" r="4" fill="#12294D"/><circle cx="53" cy="57" r="4" fill="#12294D"/></g>
  <circle cx="23" cy="64" r="4" fill="#F4B3A0" opacity=".8"/><circle cx="61" cy="64" r="4" fill="#F4B3A0" opacity=".8"/><path d="M35 65 Q42 71 49 65" stroke="#12294D" stroke-width="3" fill="none" stroke-linecap="round"/></g>`;

/** Le chariot unique, que Sami pousse d'un lieu à l'autre. */
export const cartMarkup = () => `<g><ellipse cx="20" cy="14" rx="70" ry="5" fill="#000" opacity=".14"/>
  <path d="M-52 -96 H-34 L-26 -20" fill="none" stroke="#12294d" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"/>
  <path d="M-30 -74 H70 L56 -16 H-22Z" fill="#eaf0f9" stroke="#1f4e9c" stroke-width="4" stroke-linejoin="round"/>
  <path d="M-4 -74 L0 -16 M22 -74 V-16 M44 -74 L40 -16 M-27 -50 H63 M-24 -32 H60" stroke="#1f4e9c" stroke-width="2" opacity=".6"/>
  <circle cx="-8" cy="4" r="10" fill="#12294d"/><circle cx="44" cy="4" r="10" fill="#12294d"/><path d="M-8 -1 v10 M-13 4 h10 M44 -1 v10 M39 4 h10" stroke="#f2c14e" stroke-width="3"/></g>`;

const bunting = (x1: number, x2: number, y: number, n: number) => {
  let out = `<path d="M${x1} ${y} Q${(x1 + x2) / 2} ${y + 36} ${x2} ${y}" fill="none" stroke="#12294d" stroke-width="2" opacity=".6"/>`;
  const cols = ['#2e6b3f', '#E3A72F', '#1f5fa8'];
  for (let i = 0; i < n; i++) {
    const t = (i + 0.5) / n;
    const xx = x1 + (x2 - x1) * t;
    const yy = y + 36 * (1 - Math.pow(2 * t - 1, 2));
    out += `<path d="M${xx - 11} ${yy} h22 l-11 24z" fill="${cols[i % 3]}"/>`;
  }
  return out;
};

const bush = (x: number, y: number, s = 1) => `<g transform="translate(${x} ${y}) scale(${s})"><ellipse cx="0" cy="0" rx="46" ry="30" fill="#5f8a36"/><ellipse cx="-30" cy="6" rx="30" ry="22" fill="#6fa04a"/><circle cx="-10" cy="-8" r="7" fill="#d4533b"/><circle cx="24" cy="-2" r="6" fill="#d4533b"/><circle cx="-34" cy="-2" r="6" fill="#f2b705"/></g>`;

/** Lampes de la guirlande du soir : x, y sur la courbe, seuil d'allumage de 0 à 0,75. */
const GARLAND_BULBS = 17;
const garland = (x1: number, x2: number, y: number, sag: number) => {
  const mid = (x1 + x2) / 2;
  let out = `<rect x="${x1 - 5}" y="${y}" width="10" height="${474 - y}" fill="#8b5a2b"/><rect x="${x2 - 5}" y="${y}" width="10" height="${474 - y}" fill="#8b5a2b"/>`;
  out += `<path d="M${x1} ${y} Q${mid} ${y + sag * 2} ${x2} ${y}" fill="none" stroke="#12294d" stroke-width="2.5" opacity=".7"/>`;
  for (let i = 0; i < GARLAND_BULBS; i++) {
    const t = (i + 0.5) / GARLAND_BULBS;
    const bx = (1 - t) * (1 - t) * x1 + 2 * (1 - t) * t * mid + t * t * x2;
    const by = (1 - t) * (1 - t) * y + 2 * (1 - t) * t * (y + sag * 2) + t * t * y;
    // les lampes s'allument les unes après les autres, dans un ordre dispersé, à mesure que le soir tombe
    const seuil = ((i * 7) % GARLAND_BULBS) / GARLAND_BULBS * 0.75;
    out += `<g class="pa-bulb" style="--t:${seuil.toFixed(2)}"><circle cx="${bx.toFixed(1)}" cy="${(by + 12).toFixed(1)}" r="9" fill="#d8c9a8" stroke="#8a7a5a" stroke-width="1.5"/><g class="pa-bulb__on"><circle cx="${bx.toFixed(1)}" cy="${(by + 12).toFixed(1)}" r="34" fill="url(#pa-glow)"/><circle cx="${bx.toFixed(1)}" cy="${(by + 12).toFixed(1)}" r="9" fill="${i % 3 === 0 ? '#ffb45a' : '#ffe08a'}"/></g></g>`;
  }
  return out;
};

const place = (x: number) => `<g aria-hidden="true">
  <rect x="${x - 9}" y="270" width="18" height="205" fill="#a9733a"/>
  ${(
    [
      ['Goûters healthy', '#2e6b3f', '#fff', 296],
      ['Portions cuites', '#E3A72F', '#12294d', 342],
      ['Prêt à cuisiner', '#1f4e9c', '#fff', 388],
    ] as const
  )
    .map(([l, c, tc, y]) => `<path d="M${x - 140} ${y - 22} H${x + 112} L${x + 142} ${y} L${x + 112} ${y + 22} H${x - 140}Z" fill="${c}" stroke="#12294d" stroke-width="3" stroke-opacity=".5"/><text x="${x - 6}" y="${y + 7}" font-size="19" font-weight="700" text-anchor="middle" fill="${tc}" class="pa-sign">${l}</text>`)
    .join('')}
  <circle cx="${x}" cy="262" r="12" fill="#12294d"/>
  ${bush(x - 200, 472, 1)}${bush(x + 230, 474, 0.8)}
  <g transform="translate(${x - 330} 470)"><rect x="-30" y="-20" width="60" height="20" fill="#c99a5b"/><rect x="-24" y="-26" width="48" height="6" fill="#b78b50"/></g></g>`;

const cuites = (x: number) => `<g aria-hidden="true">
  <path d="M${x - 250} 220 H${x + 250} V268 ${Array.from({ length: 10 }, () => 'q-25 18 -50 0').join(' ')}z" fill="#E3A72F"/>
  <path d="M${x - 250} 220 H${x + 250}" stroke="#fff" stroke-width="6" stroke-dasharray="25 25" opacity=".8"/>
  <rect x="${x - 240}" y="268" width="480" height="206" fill="#fff4dc" stroke="#c7d3e6" stroke-width="2"/>
  ${[x - 140, x + 20, x + 160].map((lx) => `<g class="pa-sway"><path d="M${lx} 268 V300" stroke="#12294d" stroke-width="3"/><path d="M${lx - 26} 326 Q${lx} 284 ${lx + 26} 326Z" fill="#d9a44a"/><ellipse cx="${lx}" cy="338" rx="46" ry="26" fill="#ffd978" opacity=".35"/></g>`).join('')}
  <rect x="${x - 240}" y="392" width="480" height="82" fill="#a9733a"/><rect x="${x - 240}" y="386" width="480" height="12" fill="#c78b4c"/>
  <g transform="translate(${x - 110} 388) scale(.72)">${box()}</g>
  <g transform="translate(${x + 10} 388) scale(.62)">${pan()}</g>
  <g transform="translate(${x + 150} 388) scale(.6)">${box()}</g></g>`;

const frais = (x: number) => `<g aria-hidden="true">
  <path d="M${x - 250} 220 H${x + 250} L${x + 230} 276 H${x - 230}Z" fill="#1f4e9c"/>
  ${Array.from({ length: 10 }, (_, i) => `<rect x="${x - 250 + i * 50}" y="220" width="25" height="${56 - Math.abs(i - 4.5) * 4}" fill="#fbf3df" opacity=".9"/>`).join('')}
  <rect x="${x - 230}" y="276" width="460" height="198" fill="#e4eefb" stroke="#c7d3e6" stroke-width="2"/>
  <path d="M${x - 210} 296 H${x + 210}" stroke="#12294d" stroke-width="3"/>
  ${[-170, -100, -30, 40, 110, 175].map((d, i) => `<g class="pa-sway" style="animation-delay:-${(i * 0.7).toFixed(1)}s"><path d="M${x + d} 296 v14" stroke="#12294d" stroke-width="2"/><g transform="translate(${x + d} 360) scale(.42)">${sachet(0, 0, i % 2 ? 'À cuire' : 'Marinade')}</g></g>`).join('')}
  <rect x="${x - 215}" y="400" width="300" height="74" fill="#c78b4c" stroke="#8b5a2b" stroke-width="3"/><path d="M${x - 215} 424 H${x + 85} M${x - 215} 448 H${x + 85}" stroke="#8b5a2b" stroke-width="3"/>
  <g transform="translate(${x - 170} 402) scale(.4)">${sachet(0, 0)}${sachet(80, 0, 'Marinade')}</g><g transform="translate(${x - 60} 402) scale(.4)">${sachet(0, 0, 'Marinade')}${sachet(80, 0)}</g>
  <g transform="translate(${x + 150} 474)"><rect x="-56" y="-170" width="112" height="170" rx="14" fill="#fff" stroke="#9fb6d4" stroke-width="4"/><rect x="-48" y="-162" width="96" height="70" rx="8" fill="#eaf5fb"/><rect x="-48" y="-84" width="96" height="76" rx="8" fill="#eaf5fb"/><ellipse cx="0" cy="-125" rx="30" ry="14" fill="#cfe6f3" opacity=".8"/><path d="M42 -140 v26 M42 -70 v26" stroke="#9fb6d4" stroke-width="5" stroke-linecap="round"/><text x="0" y="-18" font-size="13" font-weight="700" text-anchor="middle" fill="#1f4e9c" font-family="DM Sans,sans-serif">Frais</text></g>
  ${garland(x - 400, x + 400, 168, 22)}
 </g>`;

const gouters = (x: number) => `<g aria-hidden="true">
  ${bunting(x - 280, x + 280, 170, 14)}
  <g transform="translate(${x - 205} 474)"><rect x="-4" y="-176" width="8" height="176" fill="#a9733a"/><path d="M-110 -176 Q0 -250 110 -176Z" fill="#2e6b3f"/>${[-70, -35, 0, 35, 70].map((d) => `<path d="M${d} -176 Q${d * 0.8} -214 0 -232" fill="none" stroke="#fff" stroke-width="7" opacity=".75"/>`).join('')}</g>
  <rect x="${x - 240}" y="402" width="480" height="14" rx="5" fill="#fff" stroke="#c7d3e6" stroke-width="2"/><rect x="${x - 240}" y="416" width="480" height="58" fill="#f0e2c2"/>
  <path d="M${x - 240} 416 ${Array.from({ length: 16 }, () => 'q15 22 30 0').join(' ')}" fill="#2e6b3f"/>
  <g transform="translate(${x - 60} 404) scale(.82)">${cake()}</g>
  <g transform="translate(${x + 110} 404) scale(.7)">${cake()}</g>
  <g transform="translate(${x + 220} 404) scale(.7)">${teapot()}</g>
  ${bush(x - 270, 474, 1)}${bush(x + 270, 476, 0.9)}
  ${[x - 190, x - 120, x - 60].map((bx, i) => `<g transform="translate(${bx} 474)"><rect x="-14" y="-26" width="28" height="22" rx="5" fill="${['#E3A72F', '#1f5fa8', '#d4533b'][i]}"/><rect x="-12" y="-4" width="4" height="8" fill="#12294d"/><rect x="8" y="-4" width="4" height="8" fill="#12294d"/></g>`).join('')}
 </g>`;

const defs = `<defs>
  <radialGradient id="pa-glow"><stop offset="0" stop-color="#ffd978" stop-opacity=".85"/><stop offset="1" stop-color="#ffd978" stop-opacity="0"/></radialGradient>
</defs>`;

/** Le contenu des cinq calques, du plus lointain au plus proche. */
export function layerMarkups(): string[] {
  const stars = `<g class="pa-stars">${Array.from({ length: 40 }, (_, i) => `<circle cx="${-500 + i * 113}" cy="${((i * 53) % 260) + 10}" r="${(1.2 + (i % 3) * 0.7).toFixed(1)}" fill="#fff"/>`).join('')}</g>`;
  const clouds = Array.from({ length: 6 }, (_, i) => `<g class="pa-cloud" style="animation-duration:${70 + i * 9}s"><ellipse cx="${i * 620 - 200}" cy="${90 + (i % 3) * 40}" rx="80" ry="18" fill="#fff" opacity=".7"/><ellipse cx="${i * 620 - 150}" cy="${80 + (i % 3) * 40}" rx="44" ry="15" fill="#fff" opacity=".7"/></g>`).join('');
  const sea = `<rect x="-600" y="300" width="5000" height="300" class="pa-sea"/><rect x="-600" y="300" width="5000" height="8" fill="#fff" opacity=".5"/>${Array.from({ length: 26 }, (_, i) => `<path d="M${-500 + i * 190} ${330 + (i % 4) * 22} q30 -9 60 0" stroke="#fff" stroke-opacity=".5" stroke-width="3" fill="none"/>`).join('')}${Array.from({ length: 14 }, (_, i) => {
    const x = -400 + i * 360;
    return `<path d="M${x} 330 v-${40 + (i % 3) * 18} h62 v${40 + (i % 3) * 18}Z" class="pa-wall"/><path d="M${x + 4} ${290 - (i % 3) * 18} a27 27 0 0 1 54 0Z" fill="#1f5fa8"/>`;
  }).join('')}<g transform="translate(1500 318)"><path d="M0 0 h60 l-8 16 h-44z" fill="#fff"/><path d="M30 0 v-46 l24 38z" fill="#E3A72F"/></g>`;
  const hills = `<path d="M-600 420 Q100 330 600 400 Q1200 340 1800 410 Q2500 330 3200 405 Q3700 350 4200 400 V600 H-600Z" class="pa-wall" stroke="#c7d3e6" stroke-width="2"/>${Array.from({ length: 18 }, (_, i) => {
    const x = -500 + i * 250;
    const hh = 50 + (i % 4) * 20;
    const y = 420 - hh - (i % 3) * 14;
    return `<rect x="${x}" y="${y}" width="${70 + (i % 2) * 30}" height="${hh}" class="pa-wall" stroke="#c7d3e6" stroke-width="2"/><rect x="${x + 14}" y="${y + 14}" width="16" height="22" rx="3" fill="#1f5fa8"/><rect x="${x + 14}" y="${y + 14}" width="16" height="22" rx="3" class="pa-window"/>`;
  }).join('')}`;
  const ground = `<rect x="-600" y="470" width="5000" height="200" class="pa-floor"/><rect x="-600" y="470" width="5000" height="8" fill="#d6c395"/>${Array.from({ length: 60 }, (_, i) => `<ellipse cx="${-560 + i * 76}" cy="${520 + ((i * 37) % 70)}" rx="${14 + (i % 3) * 6}" ry="3" fill="#d6c395" opacity=".6"/>`).join('')}`;
  const shadows = [1, 2, 3].map((i) => `<ellipse class="pa-shadow" cx="${STOPS[i].x}" cy="480" rx="270" ry="14" fill="#12294d" opacity=".18"/>`).join('');
  const mid = defs + ground + shadows + place(STOPS[0].x) + gouters(STOPS[1].x) + cuites(STOPS[2].x) + frais(STOPS[3].x);
  const front = Array.from({ length: 18 }, (_, i) => `<g transform="translate(${-450 + i * 270} 580)"><path d="M0 20 q-4 -30 -14 -40 M0 20 q2 -34 4 -50 M0 20 q8 -26 20 -34" stroke="#5f8a36" stroke-width="5" fill="none" stroke-linecap="round"/>${i % 3 === 0 ? '<circle cx="4" cy="-32" r="6" fill="#d4533b"/>' : ''}</g>`).join('');
  // Mouettes du port : deux ailes en « M » qui battent doucement, elles disparaissent la nuit. Les proches vont dans le
  // calque de la mer (elles défilent avec le chemin), les lointaines, plus petites et plus pâles, dans le calque du ciel.
  const gull = (x: number, y: number, k: number, delay: number, far: boolean) => {
    const ink = far ? '#a9b8cb' : '#6b7c93';
    const white = far ? '#f4f8fc' : '#fff';
    const wing = 'M-22 4 Q-11 -10 0 2 Q11 -10 22 4';
    const wings = `<path d="${wing}" fill="none" stroke="${white}" stroke-width="${far ? 4 : 5}" stroke-linecap="round" stroke-linejoin="round"/><path d="${wing}" fill="none" stroke="${ink}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" opacity="${far ? 0.7 : 0.85}"/>`;
    return `<g transform="translate(${x} ${y}) scale(${k.toFixed(2)})"><g class="pa-gull" style="animation-delay:-${delay}s;animation-duration:${34 + k * 7}s"><g class="pa-wings" style="animation-delay:-${delay / 3}s">${wings}</g></g></g>`;
  };
  const gullGroup = (list: number[][], far: boolean) => `<g class="pa-gulls">${list.map(([x, y, k, d]) => gull(x, y, k * (far ? 1 : 1.35), d, far)).join('')}</g>`;
  const farGulls = gullGroup(
    [[-170, 120, 0.5, 2], [-110, 190, 0.42, 8], [-40, 95, 0.55, 13], [20, 165, 0.45, 5], [75, 230, 0.4, 17], [140, 110, 0.5, 21], [190, 175, 0.42, 10], [260, 100, 0.48, 3], [320, 210, 0.4, 14], [380, 135, 0.45, 19], [470, 185, 0.4, 6]],
    true,
  );
  const nearGulls = gullGroup(
    [[-100, 170, 1.0, 0], [40, 110, 1.2, 9], [170, 205, 0.8, 4], [300, 140, 1.1, 15], [430, 235, 0.75, 7], [560, 120, 1.1, 20], [700, 195, 0.9, 11], [830, 130, 1.0, 16], [980, 215, 0.8, 2]],
    false,
  );
  return [stars + clouds + farGulls, nearGulls + sea, hills, mid, front];
}
