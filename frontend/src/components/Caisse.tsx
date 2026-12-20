import { useState } from 'react';
import { formatPrice, type Portion } from '../catalog';
import type { Mode, TrayPrice } from '../checkout';
import { boxLabel, quantityIn, type Tray } from '../tray';

interface Props {
  tray: Tray;
  price: TrayPrice;
  mode: Mode;
  address: string;
  portionsById: Map<string, Portion>;
  paying: boolean;
  error: string | null;
  /** Heure limite dépassée (FR-5) : payer est impossible. */
  closed: boolean;
  cutoff: string;
  onMode: (mode: Mode) => void;
  onAddress: (address: string) => void;
  onIncrement: (boxId: number, portionId: string) => void;
  onDecrement: (boxId: number, portionId: string) => void;
  onRemove: (boxId: number, portionId: string) => void;
  onDeleteBox: (boxId: number) => void;
  onBack: () => void;
  onPay: () => void;
}

/**
 * Caisse (FR-29, FR-32, FR-34, FR-41, FR-42) : le reçu à gauche (une section par boîte, avec son
 * emballage et sa part de livraison), le retrait et le paiement à droite. Paiement simulé.
 */
export function Caisse(props: Props) {
  const { tray, price, mode, address, portionsById, paying, error, closed, cutoff } = props;
  const [showSubtotals, setShowSubtotals] = useState(true);
  const many = price.boxes.length > 1;
  const delivery = mode === 'DELIVERY';
  const needsAddress = delivery && address.trim() === '';
  const total = formatPrice(price.total);

  if (price.boxes.length === 0) {
    return (
      <section className="caisse" aria-labelledby="caisse-title">
        <h2 id="caisse-title">Ta commande</h2>
        <p className="caisse__empty">Ton plateau est vide. Retourne à la vitrine pour choisir tes portions.</p>
        <button type="button" className="button" onClick={props.onBack}>
          ← Retour à la vitrine
        </button>
      </section>
    );
  }

  return (
    <section className="caisse" aria-labelledby="caisse-title">
      <div className="caisse__head">
        <h2 id="caisse-title">Ta commande</h2>
        <button type="button" className="ghost-button" onClick={props.onBack}>
          ← Modifier mes boîtes
        </button>
      </div>

      <div className="caisse__cols">
        <div className="receipt" aria-label="Reçu">
          {many && (
            <button
              type="button"
              className="toggle"
              aria-pressed={showSubtotals}
              onClick={() => setShowSubtotals((on) => !on)}
            >
              Afficher le sous-total par boîte : {showSubtotals ? 'oui' : 'non'}
            </button>
          )}

          {price.boxes.map((boxPrice) => {
            const { box } = boxPrice;
            const title = boxLabel(tray, box.id);
            return (
              <div key={box.id} className="receipt__box" role="group" aria-label={title}>
                <div className="receipt__title">
                  <b>{title}</b>
                  <button
                    type="button"
                    className="ghost-button"
                    aria-label={`Supprimer ${title}`}
                    onClick={() => props.onDeleteBox(box.id)}
                  >
                    Supprimer la boîte
                  </button>
                </div>

                {box.lines.map((line) => {
                  const portion = portionsById.get(line.portionId);
                  const name = portion?.name ?? line.portionId;
                  const unit = portion?.price ?? 0;
                  return (
                    <div key={line.portionId} className="receipt__row">
                      <span className="receipt__name">
                        {name}
                        <span>{formatPrice(unit)} la portion</span>
                      </span>
                      <button
                        type="button"
                        className="square"
                        aria-label={`Une portion de moins : ${name}`}
                        onClick={() => props.onDecrement(box.id, line.portionId)}
                      >
                        −
                      </button>
                      <b className="receipt__qty">{quantityIn(box, line.portionId)}</b>
                      <button
                        type="button"
                        className="square"
                        aria-label={`Une portion de plus : ${name}`}
                        disabled={!portion?.available}
                        title={portion?.available ? undefined : 'Bientôt de retour'}
                        onClick={() => props.onIncrement(box.id, line.portionId)}
                      >
                        +
                      </button>
                      <b className="receipt__line">{formatPrice(unit * line.quantity)}</b>
                      <button
                        type="button"
                        className="ghost-button"
                        aria-label={`Retirer ${name} du plateau`}
                        onClick={() => props.onRemove(box.id, line.portionId)}
                      >
                        Retirer
                      </button>
                    </div>
                  );
                })}

                <div className="receipt__note">
                  <span>Emballage de la boîte</span>
                  <b>{formatPrice(boxPrice.packaging)}</b>
                </div>
                {delivery && many && (
                  <div className="receipt__note">
                    <span>Livraison · ta part (1/{price.boxes.length})</span>
                    <b>{formatPrice(boxPrice.delivery)}</b>
                  </div>
                )}
                {many && showSubtotals && (
                  <div className="receipt__note receipt__note--strong">
                    <span>
                      Sous-total <span className="muted">(emballage compris)</span>
                    </span>
                    <b>{formatPrice(boxPrice.subtotal)}</b>
                  </div>
                )}
              </div>
            );
          })}

          {delivery && !many && (
            <div className="receipt__note">
              <span>Frais de livraison</span>
              <b>{formatPrice(price.deliveryTotal)}</b>
            </div>
          )}
          <div className="receipt__total">
            <span>Total</span>
            <span className="receipt__amount">{total}</span>
          </div>
          {delivery && many && (
            <span className="muted">
              dont livraison {formatPrice(price.deliveryTotal)}, partagée entre {price.boxes.length} boîtes
            </span>
          )}
        </div>

        <div className="pay" aria-label="Retrait et paiement">
          <div className="modes" role="radiogroup" aria-label="Mode de retrait">
            <button type="button" role="radio" aria-checked={delivery} onClick={() => props.onMode('DELIVERY')}>
              Livraison <span>(frais)</span>
            </button>
            <button type="button" role="radio" aria-checked={!delivery} onClick={() => props.onMode('PICKUP')}>
              À emporter <span>(gratuit)</span>
            </button>
          </div>

          {delivery && (
            <label className="field">
              Où livrer ?
              <input
                value={address}
                maxLength={80}
                placeholder="Bureau, étage, rue…"
                aria-invalid={needsAddress}
                aria-describedby={needsAddress ? 'address-hint' : undefined}
                onChange={(e) => props.onAddress(e.target.value)}
              />
            </label>
          )}

          <button type="button" className="button button--big" disabled={needsAddress || paying || closed} onClick={props.onPay}>
            {paying ? 'Paiement en cours…' : `Payer ${total} (démo)`}
          </button>
          {closed && (
            <p className="pay__error" role="alert">
              Les commandes sont closes pour aujourd’hui (heure limite : {cutoff}).
            </p>
          )}
          {needsAddress && (
            <span id="address-hint" className="pay__hint">
              Indique où livrer pour payer.
            </span>
          )}
          {error && (
            <p className="pay__error" role="alert">
              {error}
            </p>
          )}
          <span className="muted">Paiement simulé. Aucune donnée bancaire n’est demandée. Prix d’exemple.</span>
        </div>
      </div>
    </section>
  );
}

