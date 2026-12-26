import { useEffect, useId, useRef, useState } from 'react';
import { formatPrice } from '../catalog';
import { ON_DEMAND_LABEL, mainVariant, type Variant } from '../variants';

interface Props {
  /** Rayon ou catégorie, en petit au-dessus du nom. */
  category?: string;
  name: string;
  /** Une ligne sous le nom (« ≈ 37 g de protéines »). */
  detail?: string;
  /** Question posée : « Choisis ta taille ». */
  question?: string;
  variants: Variant[];
  /** Début du libellé du bouton : « Ajouter à Boîte 1 », « Ajouter au chariot ». */
  addLabel: string;
  /** Message d'erreur (chariot plein) affiché au-dessus du bouton. */
  error?: string | null;
  /** Sur téléphone, la feuille monte du bas de l'écran. */
  sheet: boolean;
  onConfirm: (variantId: string) => void;
  onClose: () => void;
}

/**
 * Choix d'une variante (taille, format) avant l'ajout au plateau ou au chariot (maquette validée par Mouna le 26 déc.).
 * Une variante sur commande affiche « Sur commande · prêt demain » et change le bouton en « Commander pour demain » :
 * le délai se voit avant de valider. Ni stock ni allergène ici ; seulement noms, formats et prix.
 */
export function VariantSheet({ category, name, detail, question = 'Choisis ta variante', variants, addLabel, error, sheet, onConfirm, onClose }: Props) {
  const [selected, setSelected] = useState(() => mainVariant(variants)?.id ?? variants[0].id);
  const dialogRef = useRef<HTMLDivElement>(null);
  const titleId = useId();
  const chosen = variants.find((v) => v.id === selected) ?? variants[0];

  useEffect(() => {
    const previous = document.activeElement as HTMLElement | null;
    dialogRef.current?.querySelector<HTMLElement>('input:checked')?.focus();
    return () => previous?.focus?.();
  }, []);

  const keydown = (e: React.KeyboardEvent) => {
    if (e.key === 'Escape') {
      e.stopPropagation();
      onClose();
      return;
    }
    if (e.key !== 'Tab') return;
    const focusable = Array.from(dialogRef.current?.querySelectorAll<HTMLElement>('button, input:not([disabled])') ?? []);
    if (focusable.length === 0) return;
    const first = focusable[0];
    const last = focusable[focusable.length - 1];
    if (e.shiftKey && document.activeElement === first) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && document.activeElement === last) {
      e.preventDefault();
      first.focus();
    }
  };

  return (
    <div className={`vs-scrim${sheet ? ' vs-scrim--sheet' : ''}`} onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div ref={dialogRef} className="vs" role="dialog" aria-modal="true" aria-labelledby={titleId} onKeyDown={keydown}>
        <span className="vs__grab" aria-hidden="true" />
        <button type="button" className="vs__close" aria-label="Fermer" onClick={onClose}>
          ×
        </button>
        {category && <p className="vs__cat">{category}</p>}
        <h2 id={titleId} className="vs__title">
          {name}
        </h2>
        {detail && <p className="vs__detail">{detail}</p>}
        <div role="radiogroup" aria-label={question}>
          <p className="vs__q">{question}</p>
          {variants.map((v) => (
            <label key={v.id} className={`vs__opt${v.id === selected ? ' vs__opt--on' : ''}`}>
              <input type="radio" name="variant" value={v.id} checked={v.id === selected} onChange={() => setSelected(v.id)} />
              <span className="vs__dot" aria-hidden="true" />
              <span className="vs__main">
                <b>{v.label}</b>
                {v.format && v.format !== v.label && <small>{v.format}</small>}
                {v.onDemand && <span className="ondemand">{ON_DEMAND_LABEL}</span>}
              </span>
              <span className="vs__price">
                {formatPrice(v.price)}
                {v.pricePerKg != null && <small>{formatPrice(v.pricePerKg)} / kg</small>}
              </span>
            </label>
          ))}
        </div>
        {chosen.onDemand && (
          <p className="vs__note" role="status">
            <b>Sur commande.</b> Ce format est préparé pour toi : il sera <b>prêt demain</b>. Tu le sais avant de valider.
          </p>
        )}
        {error && (
          <p className="vs__error" role="alert">
            {error}
          </p>
        )}
        <button type="button" className="vs__go" onClick={() => onConfirm(chosen.id)}>
          {chosen.onDemand ? `Commander pour demain · ${formatPrice(chosen.price)}` : `${addLabel} · ${formatPrice(chosen.price)}`}
        </button>
      </div>
    </div>
  );
}
