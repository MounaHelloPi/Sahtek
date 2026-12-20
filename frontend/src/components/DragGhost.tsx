import type { DragState } from '../hooks/usePortionDrag';
import { PortionIcon } from './PortionIcon';

/** L'icône de la portion suit le pointeur pendant le glisser (FR-46c). Décorative. */
export function DragGhost({ drag }: { drag: DragState }) {
  return (
    <span className="ghost" aria-hidden="true" style={{ left: drag.x, top: drag.y }}>
      <PortionIcon id={drag.portion.id} category={drag.portion.category} size={52} />
    </span>
  );
}
