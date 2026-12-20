/**
 * Petit « toc » de vaisselle quand une portion tombe dans une boîte (FR-46c). Synthétisé avec
 * Web Audio, volume bas, aucun fichier ni licence. Repris tel quel de la maquette (plop()).
 * Ne récompense rien : il confirme seulement que la portion est posée.
 */
let context: AudioContext | null = null;

type AudioWindow = Window & { webkitAudioContext?: typeof AudioContext };

export function playToc(): void {
  try {
    const Ctor = window.AudioContext ?? (window as AudioWindow).webkitAudioContext;
    if (!Ctor) return;
    context ??= new Ctor();
    const ac = context;
    if (ac.state === 'suspended') void ac.resume();

    const t = ac.currentTime + 0.01;
    const out = ac.createGain();
    out.gain.value = 0.22;
    out.connect(ac.destination);

    // Corps du son : une note qui descend vite.
    const body = ac.createOscillator();
    const bodyGain = ac.createGain();
    body.type = 'sine';
    body.frequency.setValueAtTime(560, t);
    body.frequency.exponentialRampToValueAtTime(240, t + 0.09);
    bodyGain.gain.setValueAtTime(0.0001, t);
    bodyGain.gain.exponentialRampToValueAtTime(1, t + 0.006);
    bodyGain.gain.exponentialRampToValueAtTime(0.0001, t + 0.16);
    body.connect(bodyGain).connect(out);
    body.start(t);
    body.stop(t + 0.18);

    // Résonance de la porcelaine.
    const ring = ac.createOscillator();
    const ringGain = ac.createGain();
    ring.type = 'sine';
    ring.frequency.setValueAtTime(1870, t);
    ringGain.gain.setValueAtTime(0.0001, t);
    ringGain.gain.exponentialRampToValueAtTime(0.18, t + 0.004);
    ringGain.gain.exponentialRampToValueAtTime(0.0001, t + 0.12);
    ring.connect(ringGain).connect(out);
    ring.start(t);
    ring.stop(t + 0.14);
  } catch {
    // Pas de son possible (navigateur, politique d'autoplay) : la commande continue sans.
  }
}
