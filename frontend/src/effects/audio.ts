import { HEELS_MP3_BASE64 } from './heels';

/**
 * Sons de la scène, tous en Web Audio : aucun son n'est joué avant un geste du client (politique
 * d'autoplay), et l'absence d'audio ne bloque jamais la commande.
 *
 * - les quatre pas de talons de l'entrée (FR-38), décodés une fois depuis la base64 de la maquette ;
 * - l'ambiance sonore optionnelle, coupée par défaut (FR-1f), synthétisée : aucun fichier ni licence.
 */

type AudioWindow = Window & { webkitAudioContext?: typeof AudioContext };

let context: AudioContext | null = null;

/** Contexte audio partagé, créé au premier son. Null si le navigateur n'a pas d'audio. */
export function audioContext(): AudioContext | null {
  try {
    const Ctor = window.AudioContext ?? (window as AudioWindow).webkitAudioContext;
    if (!Ctor) return null;
    context ??= new Ctor();
    if (context.state === 'suspended') void context.resume();
    return context;
  } catch {
    return null;
  }
}

let heels: Promise<AudioBuffer | null> | null = null;

async function decodeHeels(ac: AudioContext): Promise<AudioBuffer | null> {
  try {
    const bin = atob(HEELS_MP3_BASE64);
    const bytes = Uint8Array.from(bin, (c) => c.charCodeAt(0));
    return await ac.decodeAudioData(bytes.buffer as ArrayBuffer);
  } catch {
    return null;
  }
}

/** Les quatre pas de l'entrée vers la vitrine (FR-38). Repli : pas synthétisés si le décodage échoue. */
export function playHeelSteps(): void {
  const ac = audioContext();
  if (!ac) return;
  heels ??= decodeHeels(ac);
  void heels.then((buffer) => {
    if (buffer) {
      const source = ac.createBufferSource();
      const gain = ac.createGain();
      source.buffer = buffer;
      gain.gain.value = 0.95;
      source.connect(gain).connect(ac.destination);
      source.start(ac.currentTime + 0.18);
      return;
    }
    const t = ac.currentTime + 0.03;
    [0.22, 0.71, 1.18, 1.66].forEach((delay, k) => heelHit(ac, t + delay, k % 2 ? 0.25 : -0.25));
  });
}

let cashRegister: Promise<AudioBuffer | null> | null = null;

/** Charge le son de la caisse ; null si le fichier est absent ou illisible (la commande n'en dépend pas). */
async function loadCashRegister(ac: AudioContext): Promise<AudioBuffer | null> {
  try {
    const response = await fetch(`${import.meta.env.BASE_URL}sounds/cash-register.mp3`);
    if (!response.ok) return null;
    return await ac.decodeAudioData(await response.arrayBuffer());
  } catch {
    return null;
  }
}

/**
 * « Cash Register Purchase », jouée une fois quand la commande est confirmée (après le paiement simulé).
 * Source et licence : design/CREDITS.md. Sans fichier ou sans audio, rien ne se joue.
 */
export function playCashRegister(): void {
  const ac = audioContext();
  if (!ac) return;
  cashRegister ??= loadCashRegister(ac);
  void cashRegister.then((buffer) => {
    if (!buffer) return;
    const source = ac.createBufferSource();
    const gain = ac.createGain();
    source.buffer = buffer;
    gain.gain.value = 0.7;
    source.connect(gain).connect(ac.destination);
    source.start();
  });
}

/** Repli synthétisé : un claquement aigu de talon, un petit appui de semelle, placé à gauche ou à droite. */
function heelHit(ac: AudioContext, t0: number, pan: number): void {
  const out = ac.createStereoPanner();
  out.pan.value = pan;
  const master = ac.createGain();
  master.gain.value = 0.9;
  out.connect(master).connect(ac.destination);

  const len = Math.floor(ac.sampleRate * 0.008);
  const burst = ac.createBuffer(1, len, ac.sampleRate);
  const data = burst.getChannelData(0);
  for (let i = 0; i < len; i++) data[i] = (Math.random() * 2 - 1) * (1 - i / len) ** 8;
  const noise = ac.createBufferSource();
  noise.buffer = burst;
  const highpass = ac.createBiquadFilter();
  highpass.type = 'highpass';
  highpass.frequency.value = 2200;
  const noiseGain = ac.createGain();
  noiseGain.gain.value = 1.5;
  noise.connect(highpass).connect(noiseGain).connect(out);
  noise.start(t0);

  for (const [freq, peak, decay] of [
    [1750, 0.6, 0.035],
    [2900, 0.22, 0.02],
    [620, 0.35, 0.03],
  ] as const) {
    const osc = ac.createOscillator();
    const gain = ac.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(freq, t0);
    gain.gain.setValueAtTime(0.0001, t0);
    gain.gain.exponentialRampToValueAtTime(peak, t0 + 0.0015);
    gain.gain.exponentialRampToValueAtTime(0.0001, t0 + decay);
    osc.connect(gain).connect(out);
    osc.start(t0);
    osc.stop(t0 + decay + 0.02);
  }
}

/** Bruit brun en boucle, un peu étouffé : une salle qui bruisse à peine. */
function roomTone(ac: AudioContext): AudioBuffer {
  const seconds = 4;
  const buffer = ac.createBuffer(1, ac.sampleRate * seconds, ac.sampleRate);
  const data = buffer.getChannelData(0);
  let last = 0;
  for (let i = 0; i < data.length; i++) {
    last = (last + 0.02 * (Math.random() * 2 - 1)) / 1.02;
    data[i] = last * 3.5;
  }
  return buffer;
}

let tone: { source: AudioBufferSourceNode; gain: GainNode } | null = null;

/** Ambiance sonore (FR-1f) : coupée par défaut, activée et coupée par le client, en fondu. */
export function setAmbience(on: boolean): void {
  if (!on) {
    if (!tone) return;
    const { source, gain } = tone;
    tone = null;
    const now = gain.context.currentTime;
    gain.gain.setTargetAtTime(0, now, 0.2);
    source.stop(now + 1);
    return;
  }
  if (tone) return;
  const ac = audioContext();
  if (!ac) return;
  const source = ac.createBufferSource();
  source.buffer = roomTone(ac);
  source.loop = true;
  const lowpass = ac.createBiquadFilter();
  lowpass.type = 'lowpass';
  lowpass.frequency.value = 700;
  const gain = ac.createGain();
  gain.gain.value = 0;
  gain.gain.setTargetAtTime(0.035, ac.currentTime, 0.6);
  source.connect(lowpass).connect(gain).connect(ac.destination);
  source.start();
  tone = { source, gain };
}
