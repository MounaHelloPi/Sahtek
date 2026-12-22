import { useEffect, useRef, type KeyboardEvent, type ReactNode } from 'react';
import { formatPrice } from '../catalog';

interface Props {
  /** Boîtes déjà rendues, de la plus récente (près de la pile) à la plus ancienne (près de la caisse), comme sur le tapis. */
  boxes: ReactNode;
  total: number;
  totalLabel: string;
  empty: boolean;
  onTake: () => void;
  onCheckout: () => void;
  onClose: () => void;
}

const FOCUSABLE = 'button:not([disabled]), input, select, textarea, [tabindex]:not([tabindex="-1"])';

/**
 * Feuille « Mon plateau » (< 600 px, FR-36, FR-46) : le tapis tourné pour le pouce. La pile à gauche, puis les
 * boîtes qu'on fait défiler de côté ; même boîte que sur le bureau. Fenêtre modale : le focus y entre, Tab y reste,
 * Échap ou un clic à côté la ferme. Le tapis ne roule que sur « Aller à la caisse ».
 */
export function TraySheet({ boxes, total, totalLabel, empty, onTake, onCheckout, onClose }: Props) {
  const dialog = useRef<HTMLDivElement>(null);

  useEffect(() => {
    dialog.current?.focus();
  }, []);

  function onKeyDown(e: KeyboardEvent<HTMLDivElement>) {
    if (e.key === 'Escape') {
      e.preventDefault();
      onClose();
      return;
    }
    if (e.key !== 'Tab' || !dialog.current) return;
    const items = [...dialog.current.querySelectorAll<HTMLElement>(FOCUSABLE)];
    if (items.length === 0) return;
    const first = items[0];
    const last = items[items.length - 1];
    if (e.shiftKey && (document.activeElement === first || document.activeElement === dialog.current)) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && document.activeElement === last) {
      e.preventDefault();
      first.focus();
    }
  }

  return (
    <>
      <div className="sheet-veil" aria-hidden="true" onClick={onClose} />
      <div
        ref={dialog}
        className="sheet sheet--tray"
        role="dialog"
        aria-modal="true"
        aria-labelledby="sheet-tray-title"
        tabIndex={-1}
        onKeyDown={onKeyDown}
      >
        <div className="sheet__grab" aria-hidden="true" />
        <div className="sheet__head">
          <h2 id="sheet-tray-title">Mon plateau</h2>
          <button type="button" className="sheet__close" onClick={onClose}>
            Fermer
          </button>
        </div>
        <div className="sheet__body">
          <div className="sheet__belt">
            <div className="sheet__band" aria-hidden="true" />
            <div className="sheet__pile">
              <div className="sheet__stack" aria-hidden="true">
                <i />
                <i />
                <i />
                <i />
              </div>
              <button type="button" className="button" onClick={onTake} aria-label="Prendre une boîte vide sur la pile">
                Prendre une boîte
              </button>
            </div>
            {boxes}
            <span className="sheet__end" aria-hidden="true">
              vers la caisse →
            </span>
          </div>
          <p className="sheet__note">
            La boîte au bord bleu est celle que tu remplis. Fais défiler le tapis de côté pour voir les autres.
          </p>
        </div>
        <div className="sheet__foot">
          <div>
            <span className="sheet__total-label">{totalLabel}</span>
            <b className="sheet__total">{formatPrice(total)}</b>
          </div>
          <button type="button" className="button" disabled={empty} onClick={onCheckout}>
            Aller à la caisse
          </button>
        </div>
      </div>
    </>
  );
}
