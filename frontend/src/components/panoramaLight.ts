import { STOPS } from './panoramaArt';
import { gullsAt } from './panoramaSound';

/** L'ambiance aux trois moments : matin aux goûters (ciel clair et doux, soleil pâle, moins intense qu'à midi), plein jour aux portions cuites, soir au prêt à cuisiner. */
const KEYS = [
  { s1: '#cfe3f4', s2: '#fff3dc', sea: '#8dbde0', wall: '#fffaf0', floor: '#f3e7ca', sun: '#fff0c2', lamp: 0, stars: 0 },
  { s1: '#8ccbef', s2: '#e4f4fb', sea: '#3f8fc9', wall: '#ffffff', floor: '#eadcbb', sun: '#ffe08a', lamp: 0, stars: 0 },
  { s1: '#2a3566', s2: '#f08a4b', sea: '#27508a', wall: '#f3d9c6', floor: '#d9c29a', sun: '#ff6f3c', lamp: 1, stars: 0.9 },
];
type Key = (typeof KEYS)[number];

const hex = (c: string) => [1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16));
const mixColor = (a: string, b: string, t: number) =>
  '#' + hex(a).map((v, i) => Math.round(v + (hex(b)[i] - v) * t).toString(16).padStart(2, '0')).join('');
const mixNum = (a: number, b: number, t: number) => a + (b - a) * t;

export interface Light {
  /** Variables CSS posées sur la scène (ciel, mer, murs, sol, soleil, lampes, étoiles, ombres). */
  vars: Record<string, string>;
  sunX: number;
  sunY: number;
}

/** Progression de 0 (goûters) à 1 (prêt à cuisiner) ; avant les goûters, l'ambiance reste celle du matin. */
export const progressAt = (x: number) => Math.max(0, Math.min(1, (x - STOPS[1].x) / (STOPS[3].x - STOPS[1].x)));

export function lightAt(x: number): Light {
  const f = progressAt(x);
  const i = Math.min(1, Math.floor(f * 2));
  const u = f * 2 - i;
  const color = (k: 's1' | 's2' | 'sea' | 'wall' | 'floor' | 'sun') => mixColor(KEYS[i][k] as string, KEYS[i + 1][k] as string, u);
  const num = (k: keyof Pick<Key, 'lamp' | 'stars'>) => mixNum(KEYS[i][k], KEYS[i + 1][k], u);
  return {
    vars: {
      '--pa-s1': color('s1'),
      '--pa-s2': color('s2'),
      '--pa-sea': color('sea'),
      '--pa-wall': color('wall'),
      '--pa-floor': color('floor'),
      '--pa-sun': color('sun'),
      '--pa-lamp': num('lamp').toFixed(3),
      '--pa-stars': num('stars').toFixed(3),
      '--pa-gulls': gullsAt(f).toFixed(3),
      // le soleil monte puis descend : les ombres vont de droite à gauche et sont courtes à midi
      '--pa-shx': String(50 * (1 - 2 * f)),
      '--pa-shs': (1.25 - 0.5 * Math.sin(Math.PI * f)).toFixed(3),
    },
    sunX: 12 + f * 76,
    sunY: 47 - Math.sin(Math.PI * f) * 38,
  };
}
