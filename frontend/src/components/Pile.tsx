/** Kraft d'une boîte vide vue de trois quarts, pour la pile (reprise de la maquette). */
function StackedBox({ x, y, width, top = false }: { x: number; y: number; width: number; top?: boolean }) {
  const w = width;
  return (
    <g transform={`translate(${x} ${y})`}>
      <path d={`M0 0 L12 -9 L${w + 12} -9 L${w} 0Z`} fill={top ? '#F1E3C8' : '#EAD7B4'} stroke="#8E6A33" strokeWidth="1.5" strokeLinejoin="round" />
      <path d={`M${w} 0 L${w + 12} -9 L${w + 12} 9 L${w} 20Z`} fill="#C9A36D" fillOpacity=".75" stroke="#8E6A33" strokeWidth="1.5" strokeLinejoin="round" />
      <path d={`M0 0 H${w} V16 Q${w} 20 ${w - 4} 20 H4 Q0 20 0 16Z`} fill="#E6CFA6" fillOpacity=".8" stroke="#8E6A33" strokeWidth="1.5" />
      <path d={`M4 3 H${w / 2}`} stroke="#FFFFFF" strokeWidth="2" opacity=".45" strokeLinecap="round" />
    </g>
  );
}

/**
 * Pile de boîtes vides sur un guéridon en fer forgé bleu (FR-46a). Un clic en prend une ; une portion
 * lâchée dessus crée une boîte qui la contient (FR-46c).
 */
export function Pile({ onTake, lifting, drop }: { onTake: () => void; lifting: boolean; drop: 'off' | 'ready' | 'over' }) {
  const label = drop === 'over' ? 'Lâche : nouvelle boîte' : drop === 'ready' ? 'Dépose ici : nouvelle boîte' : '+ Nouvelle boîte';
  return (
    <button
      type="button"
      className={drop === 'off' ? 'pile' : `pile pile--drop-${drop}`}
      data-drop="pile"
      aria-label="Prendre une boîte vide sur la pile"
      onClick={onTake}
    >
      <span className="pile__label">{label}</span>
      <svg width="120" height="140" viewBox="0 0 120 140" aria-hidden="true">
        <ellipse cx="60" cy="136" rx="46" ry="4" fill="#08142C" opacity=".3" />
        <path
          d="M60 104 V128 M60 128 C48 128 34 130 26 136 M60 128 C72 128 86 130 94 136"
          stroke="#1F4E9C"
          strokeWidth="4"
          fill="none"
          strokeLinecap="round"
        />
        <path d="M40 104 C44 112 52 116 60 116 C68 116 76 112 80 104" stroke="#1F4E9C" strokeWidth="3" fill="none" />
        <ellipse cx="60" cy="100" rx="54" ry="8" fill="#FFFFFF" stroke="#1F4E9C" strokeWidth="3" />
        <StackedBox x={16} y={79} width={82} />
        <StackedBox x={18} y={59} width={80} />
        <StackedBox x={15} y={39} width={82} />
        <g className={lifting ? 'pile__top pile__top--lift' : 'pile__top'}>
          <StackedBox x={17} y={19} width={80} top />
        </g>
      </svg>
    </button>
  );
}
