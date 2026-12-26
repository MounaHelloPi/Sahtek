/**
 * Fond sonore de l'entrée : vrais enregistrements, bouclés, déposés dans `frontend/public/sounds/`
 * (`mouettes.mp3` pour le matin, `cigales.mp3` pour le soir ; sources et licences dans `design/CREDITS.md`).
 * Fichier absent : silence, jamais un son de remplacement.
 * Les navigateurs interdisent le son avant un premier geste : `start()` doit être appelé depuis un geste du visiteur.
 */

const smooth = (a: number, b: number, x: number) => {
  const t = Math.max(0, Math.min(1, (x - a) / (b - a)));
  return t * t * (3 - 2 * t);
};

/** Part de mouettes (matin seulement) et de cigales (soir seulement) selon la progression (0 = goûters, 1 = prêt à cuisiner). */
export function soundMix(progress: number): { gulls: number; cicadas: number } {
  return { gulls: 1 - smooth(0.12, 0.4, progress), cicadas: smooth(0.6, 0.9, progress) };
}

/** Part de mouettes dessinées dans le ciel : les mêmes que pour le son. */
export const gullsAt = (progress: number) => soundMix(progress).gulls;

export interface Ambience {
  /** À appeler depuis un geste du visiteur (toucher, clic, touche). */
  start: () => void;
  /** Progression du trajet, de 0 à 1 : règle le fondu mouettes ↔ cigales. */
  setProgress: (progress: number) => void;
  /** Son audible ou non (entrée visible et pas coupé par le visiteur). */
  setActive: (active: boolean) => void;
  dispose: () => void;
}

const GULL_LEVEL = 0.7;
const CICADA_LEVEL = 0.5;
const base = () => (import.meta.env.BASE_URL ?? './');

/** Vrai si l'enregistrement des mouettes est bien présent (un hébergeur peut répondre 200 avec une page HTML à la place). */
export async function soundFilesPresent(): Promise<boolean> {
  try {
    const res = await fetch(`${base()}sounds/mouettes.mp3`, { method: 'HEAD' });
    return res.ok && (res.headers.get('content-type') ?? '').startsWith('audio');
  } catch {
    return false;
  }
}

export const soundSupported = () => typeof AudioContext === 'function';

export function createAmbience(): Ambience | null {
  if (!soundSupported()) return null;
  let ctx: AudioContext;
  try {
    ctx = new AudioContext();
  } catch {
    return null;
  }
  const master = ctx.createGain();
  master.gain.value = 0;
  master.connect(ctx.destination);
  const gullBus = ctx.createGain();
  gullBus.gain.value = 0;
  gullBus.connect(master);
  const cicadaBus = ctx.createGain();
  cicadaBus.gain.value = 0;
  cicadaBus.connect(master);

  let progress = 0;
  let active = false;
  let started = false;
  const sources: AudioBufferSourceNode[] = [];

  const mix = () => {
    const m = soundMix(progress);
    const now = ctx.currentTime;
    master.gain.setTargetAtTime(active ? 1 : 0, now, 0.5);
    gullBus.gain.setTargetAtTime(m.gulls * GULL_LEVEL, now, 0.8);
    cicadaBus.gain.setTargetAtTime(m.cicadas * CICADA_LEVEL, now, 0.8);
  };

  const loop = async (file: string, bus: GainNode) => {
    try {
      const res = await fetch(`${base()}sounds/${file}`);
      if (!res.ok) return;
      const buffer = await ctx.decodeAudioData(await res.arrayBuffer());
      const source = ctx.createBufferSource();
      source.buffer = buffer;
      source.loop = true;
      source.connect(bus);
      source.start();
      sources.push(source);
    } catch {
      // fichier absent ou illisible : silence
    }
  };

  return {
    start() {
      if (!started) {
        started = true;
        void loop('mouettes.mp3', gullBus);
        void loop('cigales.mp3', cicadaBus);
      }
      void ctx.resume?.();
      mix();
    },
    setProgress(value) {
      progress = value;
      if (started) mix();
    },
    setActive(value) {
      active = value;
      if (started) mix();
    },
    dispose() {
      for (const node of sources) {
        try {
          node.stop();
        } catch {
          // déjà arrêté
        }
      }
      void ctx.close?.();
    },
  };
}
