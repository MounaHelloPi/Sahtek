import { useState } from 'react';
import { formatPrice, type Portion } from '../catalog';
import { normalizePhone, type Mode, type TrayPrice } from '../checkout';
import type { Position } from '../location';
import type { CartPrice } from '../readyMeals';
import { CaisseContact } from './CaisseContact';
import { boxLabel, quantityIn, type Tray } from '../tray';
import { ON_DEMAND_LABEL, describeKey, keyLabel, splitKey, variantText } from '../variants';

interface Props {
  tray: Tray;
  price: TrayPrice;
  mode: Mode;
  address: string;
  /** Téléphone du client (livraison) et position partagée : données personnelles, en mémoire seulement. */
  phone: string;
  position: Position | null;
  /** Chariot de repas prêts à cuire, déjà chiffré (sans emballage ; livraison seulement s'il n'y a aucune boîte). */
  chariot: CartPrice;
  portionsById: Map<string, Portion>;
  paying: boolean;
  error: string | null;
  /** Heure limite dépassée (FR-5) : payer est impossible. */
  closed: boolean;
  cutoff: string;
  onMode: (mode: Mode) => void;
  onAddress: (address: string) => void;
  onPhone: (phone: string) => void;
  onPosition: (position: Position | null) => void;
  onCartIncrement: (mealId: string) => void;
  onCartDecrement: (mealId: string) => void;
  onCartRemove: (mealId: string) => void;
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
  const { tray, price, mode, address, phone, position, chariot, portionsById, paying, error, closed, cutoff } = props;
  const [showSubtotals, setShowSubtotals] = useState(true);
  const many = price.boxes.length > 1;
  const delivery = mode === 'DELIVERY';
  const needsPlace = delivery && address.trim() === '' && !position;
  const needsPhone = delivery && normalizePhone(phone) === null;
  const total = formatPrice(price.total + chariot.subtotal);
  // Une ligne sur commande rend toute la commande prête demain : le client le lit avant de payer.
  const readyTomorrow =
    chariot.lines.some((l) => l.variant?.onDemand) ||
    tray.boxes.some((b) => b.lines.some((l) => describeKey(portionsById, l.portionId).variant?.onDemand));
  const hasChariot = chariot.lines.length > 0;
  const deliveryShown = price.deliveryTotal + chariot.delivery;

  if (price.boxes.length === 0 && !hasChariot) {
    return (
      <section className="caisse" aria-labelledby="caisse-title">
        <h2 id="caisse-title">Ta commande</h2>
        <p className="caisse__empty">Ton plateau et ton chariot sont vides. Retourne à la vitrine pour choisir.</p>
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
                  const name = keyLabel(portionsById, line.portionId);
                  const portion = portionsById.get(splitKey(line.portionId).id);
                  const unit = describeKey(portionsById, line.portionId).price;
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

          {hasChariot && (
            <div className="receipt__box" role="group" aria-label="Chariot">
              <div className="receipt__title">
                <b>Chariot</b>
              </div>
              {chariot.lines.map(({ meal, key, variant, unit, quantity, total: lineTotal }) => (
                <div key={key} className="receipt__row">
                  <span className="receipt__name">
                    {variant ? `${meal.name} · ${variantText(variant)}` : meal.name}
                    <span>{formatPrice(unit)} l’unité</span>
                    {variant?.onDemand && <span className="ondemand">{ON_DEMAND_LABEL}</span>}
                  </span>
                  <button type="button" className="square" aria-label={`Un de moins : ${meal.name}`} onClick={() => props.onCartDecrement(key)}>
                    −
                  </button>
                  <b className="receipt__qty">{quantity}</b>
                  <button
                    type="button"
                    className="square"
                    aria-label={`Un de plus : ${meal.name}`}
                    disabled={!meal.available}
                    title={meal.available ? undefined : 'Bientôt de retour'}
                    onClick={() => props.onCartIncrement(key)}
                  >
                    +
                  </button>
                  <b className="receipt__line">{formatPrice(lineTotal)}</b>
                  <button type="button" className="ghost-button" aria-label={`Retirer ${meal.name} du chariot`} onClick={() => props.onCartRemove(key)}>
                    Retirer
                  </button>
                </div>
              ))}
              <div className="receipt__note">
                <span>Emballage</span>
                <b>aucun frais</b>
              </div>
              <div className="receipt__note receipt__note--strong">
                <span>Sous-total du chariot</span>
                <b>{formatPrice(chariot.items)}</b>
              </div>
            </div>
          )}
          {readyTomorrow && (
            <p className="vs__note" role="status">
              <b>Prête demain.</b> Ta commande contient un article sur commande : elle sera prête demain pour tout le contenu. Tu peux le retirer avant de payer.
            </p>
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
            <CaisseContact
              address={address}
              phone={phone}
              position={position}
              needsPlace={needsPlace}
              needsPhone={needsPhone}
              onAddress={props.onAddress}
              onPhone={props.onPhone}
              onPosition={props.onPosition}
            />
          )}

          <div className="pay__recap" role="group" aria-label="Récapitulatif">
            <h3>Récapitulatif</h3>
            {delivery && !many && (
              <div className="receipt__note">
                <span>Frais de livraison</span>
                <b>{formatPrice(deliveryShown)}</b>
              </div>
            )}
            <div className="receipt__total">
              <span>Total</span>
              <span className="receipt__amount">{total}</span>
            </div>
            {delivery && many && (
              <span className="muted">
                dont livraison {formatPrice(price.deliveryTotal)}, comptée une fois et partagée entre {price.boxes.length} boîtes
              </span>
            )}
          </div>

          <button type="button" className="button button--big" disabled={needsPlace || needsPhone || paying || closed} onClick={props.onPay}>
            {paying ? 'Paiement en cours…' : `Payer ${total} (démo)`}
          </button>
          {closed && (
            <p className="pay__error" role="alert">
              Les commandes sont closes pour aujourd’hui (heure limite : {cutoff}).
            </p>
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

