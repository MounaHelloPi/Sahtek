import { formatPrice } from '../catalog';
import { boxLabel, portionCount, type Tray } from '../tray';
import { Logo } from './Logo';

interface Props {
  tray: Tray;
  /** Total à payer (emballage et livraison inclus, comme sur le tapis). */
  total: number;
  samiOpen: boolean;
  samiDown?: boolean;
  running: boolean;
  onPick: (boxId: number) => void;
  onNewBox: () => void;
  onOpenTray: () => void;
  onOpenSami: () => void;
  onCheckout: () => void;
}

const portionsText = (n: number) => (n === 0 ? 'vide' : `${n} portion${n > 1 ? 's' : ''}`);

/** Nom court d'une boîte pour sa puce : le nom donné, sinon « Boîte N ». */
function shortName(tray: Tray, boxId: number): string {
  const box = tray.boxes.find((b) => b.id === boxId)!;
  return box.name.trim() || `Boîte ${tray.boxes.indexOf(box) + 1}`;
}

/**
 * Plateau du bas, sous la vitrine (< 600 px, FR-31, FR-46) : Sami à gauche, le plateau au centre, « Caisse »
 * à droite, et au-dessus la barre de boîtes. « Tu remplis : Boîte N » dit où va chaque ajout ; une puce par boîte
 * avec son nombre de portions dessous ; « + Nouvelle boîte » en prend une autre. Tant que rien n'est posé, il n'y a
 * pas encore de boîte : le premier « + Ajouter » crée la Boîte 1 et l'annonce.
 */
export function MobileDock(props: Props) {
  const { tray, total, samiOpen, samiDown = false, running, onPick, onNewBox, onOpenTray, onOpenSami, onCheckout } = props;
  const portions = tray.boxes.reduce((n, b) => n + portionCount(b), 0);
  const fresh = portions === 0 && tray.boxes.length <= 1;
  const activeName = tray.activeId === null ? null : shortName(tray, tray.activeId);

  return (
    <div className="dock" role="region" aria-label="Ton plateau">
      <div className="dock__lab">{fresh || !activeName ? 'Pas encore de boîte' : `Tu remplis : ${activeName}`}</div>
      <div className="dock__pills" role="group" aria-label="Mes boîtes">
        {!fresh &&
          tray.boxes.map((box) => {
            const on = box.id === tray.activeId;
            const n = portionCount(box);
            return (
              <button
                key={box.id}
                type="button"
                className="dock__pill"
                aria-pressed={on}
                aria-label={`${boxLabel(tray, box.id)}, ${portionsText(n)}${on ? ', boîte active' : ''}`}
                onClick={() => onPick(box.id)}
              >
                <b>
                  {on ? '✓ ' : ''}
                  {shortName(tray, box.id)}
                </b>
                <span>{portionsText(n)}</span>
              </button>
            );
          })}
        <button type="button" className="dock__pill dock__pill--new" onClick={onNewBox}>
          + Nouvelle boîte
        </button>
      </div>
      <div className="dock__row">
        <button
          type="button"
          className={samiDown ? 'dock__sami dock__sami--down' : 'dock__sami'}
          aria-expanded={samiOpen}
          aria-label={`Sami, assistant de commande : ouvrir la discussion${samiDown ? ' (indisponible pour le moment)' : ''}`}
          onClick={onOpenSami}
        >
          <Logo size={38} />
          {samiDown ? 'Sami (indisponible)' : 'Sami'}
        </button>
        <button type="button" className="dock__tray" aria-label="Ouvrir mon plateau" onClick={onOpenTray}>
          {fresh ? (
            <>
              <span className="dock__l1">Plateau vide</span>
              <span className="dock__l2">Touche « + Ajouter »</span>
            </>
          ) : (
            <>
              <span className="dock__l1">
                {tray.boxes.length} boîte{tray.boxes.length > 1 ? 's' : ''} · {portionsText(portions)}
              </span>
              <span className="dock__l2">{activeName ? `${activeName} active` : ''}</span>
            </>
          )}
        </button>
        <button
          type="button"
          className="dock__go"
          disabled={portions === 0 || running}
          aria-label={portions === 0 ? 'Caisse : plateau vide' : `Aller à la caisse, total ${formatPrice(total)}`}
          onClick={onCheckout}
        >
          Caisse →<small>{formatPrice(total)}</small>
        </button>
      </div>
    </div>
  );
}
