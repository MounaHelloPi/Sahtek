import { Suspense, lazy, useEffect, useRef, useState } from 'react';
import type { Position } from '../location';

const Map = lazy(() => import('./MapPickerMap'));

interface Props {
  /** Position déjà choisie, sinon la carte s'ouvre sur Tunis. */
  initial: Position | null;
  onConfirm: (p: Position) => void;
  onClose: () => void;
}

/**
 * Choisir le point de livraison sur une carte dans la page : on touche la carte ou on déplace le repère, puis
 * « Confirmer cette position » remplit le champ. Les fonds de carte viennent d'OpenStreetMap (attribution affichée) ;
 * la carte n'est chargée qu'à l'ouverture, et rien n'est envoyé tant qu'on ne confirme pas.
 */
export function MapPicker({ initial, onConfirm, onClose }: Props) {
  const ref = useRef<HTMLDialogElement>(null);
  const [picked, setPicked] = useState<Position | null>(initial);

  useEffect(() => {
    const d = ref.current;
    if (d && !d.open) {
      if (typeof d.showModal === 'function') d.showModal();
      else d.setAttribute('open', '');
    }
  }, []);

  return (
    <dialog ref={ref} className="mappick" aria-label="Choisir ma position sur la carte" onClose={onClose} onCancel={onClose}>
      <h2>Choisis où livrer</h2>
      <p className="mappick__hint">Touche la carte ou déplace le repère.</p>
      <Suspense fallback={<p role="status">Chargement de la carte…</p>}>
        <Map initial={initial} picked={picked} onPick={setPicked} />
      </Suspense>
      <div className="mappick__actions">
        <button type="button" className="button" disabled={!picked} onClick={() => picked && onConfirm(picked)}>
          Confirmer cette position
        </button>
        <button type="button" className="ghost-button" onClick={onClose}>Annuler</button>
      </div>
    </dialog>
  );
}
