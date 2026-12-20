import type { Portion } from '../catalog';
import { portionCount, type Box } from '../tray';

/** Pastilles visibles dans une boîte du tapis ; le reste est résumé, le gros plan montre tout. */
const VISIBLE_CHIPS = 2;

interface Props {
  box: Box;
  label: string;
  number: number;
  active: boolean;
  /** Animation à jouer : arrivée depuis la pile, ou petit écrasement quand une portion tombe dedans. */
  motion: 'arrive' | 'land' | null;
  portionsById: Map<string, Portion>;
  onOpen: (box: Box, opener: HTMLElement) => void;
  onSelect: (box: Box) => void;
  onRename: (box: Box, name: string) => void;
  onDelete: (box: Box) => void;
}

/**
 * Boîte kraft ouverte sur le tapis (FR-46b) : contenu en pastilles, nom modifiable, ✓ pour la
 * remplir, × pour la supprimer. Un clic sur l'intérieur ouvre le gros plan si elle est remplie.
 */
export function BoxOnBelt({ box, label, number, active, motion, portionsById, onOpen, onSelect, onRename, onDelete }: Props) {
  const count = portionCount(box);
  const filled = count > 0;
  const classes = ['kbox', active ? 'kbox--active' : '', motion ? `kbox--${motion}` : ''].filter(Boolean).join(' ');

  return (
    <div className={classes} role="group" aria-label={`${label}${active ? ', active' : ''}`}>
      <button
        type="button"
        className="kbox__inside"
        aria-label={filled ? `Voir et modifier le contenu de ${label}` : `Choisir ${label}`}
        onClick={(e) => (filled ? onOpen(box, e.currentTarget) : onSelect(box))}
      >
        {!filled && (
          <span className="kbox__hint">{active ? 'Clique sur une portion pour la mettre ici' : 'Choisir cette boîte'}</span>
        )}
        {box.lines.slice(0, VISIBLE_CHIPS).map((line) => (
          <span key={line.portionId} className="kbox__chip">
            {portionsById.get(line.portionId)?.name ?? line.portionId} ×{line.quantity}
          </span>
        ))}
        {filled && (
          <span className="kbox__foot">
            <span className="kbox__more">
              {box.lines.length > VISIBLE_CHIPS &&
                `+${box.lines.length - VISIBLE_CHIPS} ${box.lines.length - VISIBLE_CHIPS > 1 ? 'autres' : 'autre'}`}
            </span>
            <span className="kbox__edit" aria-hidden="true">
              Modifier
            </span>
          </span>
        )}
      </button>
      <div className="kbox__tag">
        <input
          aria-label={`Nom de la boîte ${number}`}
          placeholder={`Boîte ${number}`}
          value={box.name}
          maxLength={18}
          onChange={(e) => onRename(box, e.target.value)}
        />
        <button
          type="button"
          className="kbox__select"
          aria-pressed={active}
          aria-label={`Remplir ${label}`}
          onClick={() => onSelect(box)}
        >
          ✓
        </button>
        <button type="button" className="kbox__delete" aria-label={`Supprimer ${label}`} onClick={() => onDelete(box)}>
          ×
        </button>
      </div>
    </div>
  );
}
