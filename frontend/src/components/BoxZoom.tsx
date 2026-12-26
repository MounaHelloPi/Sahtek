import { useEffect, useRef, type KeyboardEvent } from 'react';
import { formatPrice, type Portion } from '../catalog';
import { boxTotal, portionCount, type Box } from '../tray';
import { describeKey, keyLabel, splitKey } from '../variants';

interface Destination {
  id: number;
  label: string;
}

interface Props {
  box: Box;
  label: string;
  portionsById: Map<string, Portion>;
  destinations: Destination[];
  onIncrement: (portionId: string) => void;
  onDecrement: (portionId: string) => void;
  onRemove: (portionId: string) => void;
  onMove: (portionId: string, toBoxId: number) => void;
  onClear: () => void;
  onClose: () => void;
}

const FOCUSABLE = 'button:not([disabled]), select, input, [tabindex]:not([tabindex="-1"])';

/**
 * Gros plan d'une boîte (FR-46d) : − quantité +, prix de la ligne, déplacer, retirer, vider.
 * Fenêtre modale : le focus y entre, Tab y reste, Échap ou un clic à côté la ferme ; l'appelant
 * rend le focus à la boîte. Pas de grammage ni de nutrition (décision du 20 décembre).
 */
export function BoxZoom(props: Props) {
  const { box, label, portionsById, destinations, onIncrement, onDecrement, onRemove, onMove, onClear, onClose } = props;
  const dialog = useRef<HTMLDivElement>(null);
  const priceOf = (key: string) => describeKey(portionsById, key).price;
  const count = portionCount(box);

  useEffect(() => {
    dialog.current?.focus();
  }, []);

  // Une ligne retirée emporte le bouton qui avait le focus : on le ramène dans le gros plan,
  // sinon Échap et Tab ne s'appliqueraient plus à la fenêtre.
  useEffect(() => {
    const node = dialog.current;
    if (node && !node.contains(document.activeElement)) node.focus();
  }, [box.lines.length]);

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
      <div className="zoom__backdrop" aria-hidden="true" onClick={onClose} />
      <div
        ref={dialog}
        className="zoom"
        role="dialog"
        aria-modal="true"
        aria-labelledby="zoom-title"
        tabIndex={-1}
        onKeyDown={onKeyDown}
      >
        <div className="zoom__head">
          <span className="zoom__title">
            <b id="zoom-title">{label}</b>
            <span>
              {count} {count > 1 ? 'portions' : 'portion'} · {formatPrice(boxTotal(box, priceOf))} hors emballage et
              livraison
            </span>
          </span>
          <button type="button" className="zoom__close" aria-label="Fermer le gros plan" onClick={onClose}>
            ×
          </button>
        </div>

        <div className="zoom__inside">
          {box.lines.length === 0 && (
            <p className="zoom__empty">La boîte est vide. Clique sur une portion de la vitrine pour la remplir.</p>
          )}
          {box.lines.map((line) => {
            const name = keyLabel(portionsById, line.portionId);
            const portion = portionsById.get(splitKey(line.portionId).id);
            return (
              <div key={line.portionId} className="zoom__row">
                <span className="zoom__name">
                  <b>{name}</b>
                  <span>{formatPrice(priceOf(line.portionId))} la portion</span>
                </span>
                <span className="zoom__qty">
                  <button
                    type="button"
                    className="square"
                    aria-label={`Une portion de moins : ${name}`}
                    onClick={() => onDecrement(line.portionId)}
                  >
                    −
                  </button>
                  <span className="zoom__n">{line.quantity}</span>
                  <button
                    type="button"
                    className="square"
                    aria-label={`Une portion de plus : ${name}`}
                    disabled={!portion?.available}
                    title={portion?.available ? undefined : 'Bientôt de retour'}
                    onClick={() => onIncrement(line.portionId)}
                  >
                    +
                  </button>
                </span>
                <span className="zoom__line">{formatPrice(priceOf(line.portionId) * line.quantity)}</span>
                {destinations.length > 0 && (
                  <select
                    className="zoom__move"
                    aria-label={`Déplacer une portion de ${name} vers une autre boîte`}
                    value=""
                    onChange={(e) => {
                      const to = Number(e.target.value);
                      if (to) onMove(line.portionId, to);
                    }}
                  >
                    <option value="">Déplacer…</option>
                    {destinations.map((d) => (
                      <option key={d.id} value={d.id}>
                        vers {d.label}
                      </option>
                    ))}
                  </select>
                )}
                <button
                  type="button"
                  className="zoom__remove"
                  aria-label={`Retirer ${name} de la boîte`}
                  onClick={() => onRemove(line.portionId)}
                >
                  Retirer
                </button>
              </div>
            );
          })}
        </div>

        <div className="zoom__foot">
          <button type="button" className="zoom__clear" disabled={box.lines.length === 0} onClick={onClear}>
            Vider la boîte
          </button>
          <button type="button" className="button" onClick={onClose}>
            Terminé
          </button>
        </div>
      </div>
    </>
  );
}
