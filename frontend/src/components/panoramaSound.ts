/**
 * Fond sonore de l'entrée, généré par le code (Web Audio) : aucun fichier, donc aucune licence à citer.
 * Cris de mouettes le matin et le jour, chant de cigales le soir, avec un fondu entre les deux pendant le trajet.
 * Les navigateurs interdisent le son avant un premier geste : `start()` doit être appelé depuis un geste du visiteur.
 */

/** Part de mouettes et de cigales selon la progression du trajet (0 = goûters, 1 = prêt à cuisiner). */
export function soundMix(progress: number): { gulls: number; cicadas: number } {
  const t = Math.max(0, Math.min(1, (progress - 0.55) / 0.35));
  const smooth = t * t * (3 - 2 * t);
  return { gulls: 1 - smooth, cicadas: smooth };
}

export interface Ambience {
  /** À appeler depuis un geste du visiteur (toucher, clic, touche). */
  start: () => void;
  /** Progression du trajet, de 0 à 1 : règle le fondu mouettes ↔ cigales. */
  setProgress: (progress: number) => void;
  /** Son audible ou non (entrée visible et pas coupé par le visiteur). */
  setActive: (active: boolean) => void;
  dispose: () => void;
}

const GULL_LEVEL = 0.55;
const CICADA_LEVEL = 0.4;
const rand = (min: number, max: number) => min + Math.random() * (max - min);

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
  let timer: ReturnType<typeof setTimeout> | undefined;
  let nodes: AudioScheduledSourceNode[] = [];

  const mix = () => {
    const m = soundMix(progress);
    const now = ctx.currentTime;
    master.gain.setTargetAtTime(active ? 1 : 0, now, 0.5);
    gullBus.gain.setTargetAtTime(m.gulls * GULL_LEVEL, now, 0.8);
    cicadaBus.gain.setTargetAtTime(m.cicadas * CICADA_LEVEL, now, 0.8);
  };

  /** Un appel de mouette : 2 à 4 « kiou » qui montent puis retombent, avec un léger vibrato. */
  const cry = () => {
    const calls = 2 + Math.floor(Math.random() * 3);
    const base = rand(950, 1250);
    for (let i = 0; i < calls; i++) {
      const t = ctx.currentTime + 0.05 + i * rand(0.36, 0.5);
      const osc = ctx.createOscillator();
      osc.type = 'sawtooth';
      osc.frequency.setValueAtTime(base * 0.8, t);
      osc.frequency.linearRampToValueAtTime(base * 1.75, t + 0.12);
      osc.frequency.exponentialRampToValueAtTime(base * 1.05, t + 0.34);
      const vibrato = ctx.createOscillator();
      vibrato.frequency.value = rand(24, 34);
      const depth = ctx.createGain();
      depth.gain.value = 45;
      vibrato.connect(depth);
      depth.connect(osc.frequency);
      const band = ctx.createBiquadFilter();
      band.type = 'bandpass';
      band.frequency.value = 1900;
      band.Q.value = 2.2;
      const env = ctx.createGain();
      env.gain.setValueAtTime(0, t);
      env.gain.linearRampToValueAtTime(0.16, t + 0.05);
      env.gain.exponentialRampToValueAtTime(0.001, t + 0.38);
      osc.connect(band);
      band.connect(env);
      env.connect(gullBus);
      osc.start(t);
      vibrato.start(t);
      osc.stop(t + 0.42);
      vibrato.stop(t + 0.42);
    }
  };

  const scheduleCry = () => {
    if (active && soundMix(progress).gulls > 0.05) cry();
    timer = setTimeout(scheduleCry, rand(2500, 7000));
  };

  /** Cigales : du bruit filtré autour de 4,3 kHz, haché à 40 Hz, qui enfle et retombe lentement. */
  const startCicadas = () => {
    const length = ctx.sampleRate * 2;
    const buffer = ctx.createBuffer(1, length, ctx.sampleRate);
    const data = buffer.getChannelData(0);
    for (let i = 0; i < length; i++) data[i] = Math.random() * 2 - 1;
    const noise = ctx.createBufferSource();
    noise.buffer = buffer;
    noise.loop = true;
    const band = ctx.createBiquadFilter();
    band.type = 'bandpass';
    band.frequency.value = 4300;
    band.Q.value = 6;
    const chop = ctx.createGain();
    chop.gain.value = 0.5;
    const chopLfo = ctx.createOscillator();
    chopLfo.frequency.value = 40;
    const chopDepth = ctx.createGain();
    chopDepth.gain.value = 0.5;
    chopLfo.connect(chopDepth);
    chopDepth.connect(chop.gain);
    const swell = ctx.createGain();
    swell.gain.value = 0.6;
    const swellLfo = ctx.createOscillator();
    swellLfo.frequency.value = 0.18;
    const swellDepth = ctx.createGain();
    swellDepth.gain.value = 0.4;
    swellLfo.connect(swellDepth);
    swellDepth.connect(swell.gain);
    noise.connect(band);
    band.connect(chop);
    chop.connect(swell);
    swell.connect(cicadaBus);
    noise.start();
    chopLfo.start();
    swellLfo.start();
    nodes = [noise, chopLfo, swellLfo];
  };

  return {
    start() {
      if (!started) {
        started = true;
        startCicadas();
        timer = setTimeout(scheduleCry, 800);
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
      clearTimeout(timer);
      for (const node of nodes) {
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
