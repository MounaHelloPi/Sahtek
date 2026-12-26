import { formatPrice } from '../catalog';
import type { OrderConfirmation } from '../api';

/** Fin de parcours (FR-42) : n° de commande, total, lieu et délai, et le détail du total (boîtes, plats prêts à cuire, livraison). */
export function Confirmation({ order, portions, articles = 0, onNew }: { order: OrderConfirmation; portions: number; articles?: number; onNew: () => void }) {
  const where = order.readyTomorrow
    ? order.mode === 'DELIVERY'
      ? `Livraison à : ${order.address} · prête demain (commande sur commande)`
      : 'À emporter · prête demain (commande sur commande)'
    : order.mode === 'DELIVERY'
      ? `Livraison à : ${order.address} · environ ${order.estimatedMinutes} min`
      : `À emporter · prête dans environ ${order.estimatedMinutes} min`;
  return (
    <section className="caisse" aria-labelledby="merci-title">
      <h2 id="merci-title" tabIndex={-1} ref={(node) => node?.focus()}>
        Merci, ta commande est bien reçue
      </h2>
      <p className="caisse__lead">
        Commande n° {order.orderId.slice(0, 8).toUpperCase()}
        {portions > 0 && ` · ${portions} ${portions > 1 ? 'portions' : 'portion'}`}
        {articles > 0 && ` · ${articles} ${articles > 1 ? 'articles du chariot' : 'article du chariot'}`} · {formatPrice(order.total)}
        <br />
        {where}
      </p>
      {(order.boxes.length > 1 || order.cart) && (
        <div className="who-pays" role="group" aria-label="Détail du total">
          <b>{order.boxes.length > 1 ? 'Qui paie quoi' : 'Détail de la commande'}</b>
          {order.boxes.map((box, index) => (
            <div key={index} className="receipt__note receipt__note--strong">
              <span>
                {box.name.trim() ? `${box.name} (boîte ${index + 1})` : `Boîte ${index + 1}`}
                {box.delivery > 0 && <small>dont livraison {formatPrice(box.delivery)}</small>}
              </span>
              <b>{formatPrice(box.subtotal)}</b>
            </div>
          ))}
          {order.cart && (
            <>
              <div className="receipt__note receipt__note--strong">
                <span>Chariot</span>
                <b>{formatPrice(order.cart.items)}</b>
              </div>
              {order.cart.lines.map((line, index) => (
                <div key={index} className="receipt__note who-pays__meal">
                  <span>{line.name}{line.variant ? ` · ${line.variant}` : ''} ×{line.quantity}</span>
                  <span>{formatPrice(line.total)}</span>
                </div>
              ))}
              {order.cart.delivery > 0 && (
                <div className="receipt__note receipt__note--strong">
                  <span>Livraison</span>
                  <b>{formatPrice(order.cart.delivery)}</b>
                </div>
              )}
            </>
          )}
          <div className="receipt__note receipt__note--strong who-pays__total">
            <span>Total</span>
            <b>{formatPrice(order.total)}</b>
          </div>
        </div>
      )}
      <p className="muted">Démo : aucun paiement réel, cette commande est simulée.</p>
      <button type="button" className="button" onClick={onNew}>
        Nouvelle commande
      </button>
    </section>
  );
}
