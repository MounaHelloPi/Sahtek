import type { Portion } from '../catalog';
import { portionCount, type Box } from '../tray';
import { keyLabel } from '../variants';

/** Compartiments visibles dans une boîte (2 × 2) ; au-delà, le dernier résume le reste, le gros plan montre tout. */
const VISIBLE_CELLS = 4;

interface Props {
  box: Box;
  label: string;
  number: number;
  active: boolean;
  /** Animation à jouer : arrivée depuis la pile, ou petit écrasement quand une portion tombe dedans. */
  motion: 'arrive' | 'land' | null;
  /** Pendant un glisser : la boîte attend la portion (« Dépose ici »), ou elle est survolée. */
  drop: 'off' | 'ready' | 'over';
  portionsById: Map<string, Portion>;
  onOpen: (box: Box, opener: HTMLElement) => void;
  onSelect: (box: Box) => void;
  onRename: (box: Box, name: string) => void;
  onDelete: (box: Box) => void;
  onCart: (box: Box, from: DOMRect) => void;
  /** La boîte revient du chariot : sa place est gardée, elle apparaît à l'arrivée du vol. */
  hidden?: boolean;
}

/**
 * Boîte kraft ouverte sur le tapis (FR-46b), la même sur le bureau et sur mobile : ✓ pour la remplir, nom
 * modifiable, × pour la supprimer ; l'intérieur est séparé en compartiments où les portions s'affichent,
 * et le bouton « Modifier » ouvre le gros plan quand la boîte est remplie.
 */
export function BoxOnBelt(props: Props) {
  const { box, label, number, active, motion, drop, portionsById, onOpen, onSelect, onRename, onDelete, onCart, hidden = false } = props;
  const count = portionCount(box);
  const filled = count > 0;
  const classes = ['kbox', hidden ? 'kbox--waiting' : '', active ? 'kbox--active' : '', motion ? `kbox--${motion}` : '', drop !== 'off' ? `kbox--drop-${drop}` : '']
    .filter(Boolean)
    .join(' ');
  const overflow = box.lines.length > VISIBLE_CELLS;
  const cells = overflow ? box.lines.slice(0, VISIBLE_CELLS - 1) : box.lines;
  const rest = box.lines.length - cells.length;

  return (
    <div className={classes} data-drop={`box:${box.id}`} role="group" aria-label={`${label}${active ? ', active' : ''}`}>
      <div className="kbox__tag">
        <button
          type="button"
          className="kbox__select"
          aria-pressed={active}
          aria-label={`Remplir ${label}`}
          onClick={() => onSelect(box)}
        >
          ✓
        </button>
        <input
          aria-label={`Nom de la boîte ${number}`}
          placeholder={`Boîte ${number}`}
          value={box.name}
          maxLength={18}
          onChange={(e) => onRename(box, e.target.value)}
          onFocus={() => onSelect(box)}
        />
        <button type="button" className="kbox__delete" aria-label={`Supprimer ${label}`} onClick={() => onDelete(box)}>
          ×
        </button>
      </div>
      {filled ? (
        <div className="kbox__inside">
          {cells.map((line) => (
            <span key={line.portionId} className="kbox__chip">
              {keyLabel(portionsById, line.portionId)} ×{line.quantity}
            </span>
          ))}
          {overflow && <span className="kbox__chip kbox__chip--more">+{rest} {rest > 1 ? 'autres' : 'autre'}</span>}
        </div>
      ) : (
        <button
          type="button"
          className="kbox__inside kbox__inside--empty kbox__open"
          aria-label={`Choisir ${label}`}
          onClick={() => onSelect(box)}
        >
          <span className="kbox__hint">{active ? 'Clique sur une portion pour la mettre ici' : 'Choisir cette boîte'}</span>
        </button>
      )}
      {filled && (
        <div className="kbox__actions">
          <button
            type="button"
            className="kbox__edit kbox__open"
            aria-label={`Voir et modifier le contenu de ${label}`}
            onClick={(e) => onOpen(box, e.currentTarget)}
          >
            Modifier
          </button>
          {box.carted ? (
            <span className="kbox__carted" role="status">Au chariot ✓</span>
          ) : (
            <button type="button" className="kbox__cart" aria-label={`Mettre ${label} au chariot`} onClick={(e) => onCart(box, e.currentTarget.closest('.kbox')!.getBoundingClientRect())}>
              Mettre dans le chariot
            </button>
          )}
        </div>
      )}
      {drop !== 'off' && (
        <div className="kbox__veil" aria-hidden="true">
          <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#8A5A00" strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round">
            <path d="M12 4 V16" />
            <path d="M6 11 L12 17 L18 11" />
            <path d="M5 20 H19" />
          </svg>
          <span>{drop === 'over' ? 'Lâche, elle arrive !' : 'Dépose ici'}</span>
        </div>
      )}
    </div>
  );
}
