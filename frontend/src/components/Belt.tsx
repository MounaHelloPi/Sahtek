import type { ReactNode } from 'react';

interface Props {
  pile: ReactNode;
  /** Boîtes déjà rendues, de la plus récente (près de la pile) à la plus ancienne (près de la caisse). */
  boxes: ReactNode;
  /** Le tapis part vers la caisse : les boîtes glissent à droite (FR-36). */
  running: boolean;
}

/**
 * Tapis roulant en carreaux crème à motif bleu (FR-36, FR-46b), avec la pile à gauche. Il reste immobile
 * pendant le choix et ne roule qu'au clic sur « Commander ce chariot » (dans le chariot, à gauche côté portions cuites).
 * Pas de total sur le tapis : le total est dans le chariot.
 */
export function Belt({ pile, boxes, running }: Props) {
  return (
    <section className={running ? 'floor floor--running' : 'floor'} aria-label="Ton plateau">
      <div className="floor__row">
        {pile}
        <div className="belt">
          <div className="belt__band" aria-hidden="true" />
          <div className="belt__boxes">{boxes}</div>
        </div>
      </div>
    </section>
  );
}
