import { formatPrice } from '../catalog';
import type { OrderConfirmation } from '../api';

/** Fin de parcours (FR-42) : n° de commande, total, lieu et délai, « Qui paie quoi » s'il y a plusieurs boîtes. */
export function Confirmation({ order, portions, articles = 0, onNew }: { order: OrderConfirmation; portions: number; articles?: number; onNew: () => void }) {
  const where =
    order.mode === 'DELIVERY'
      ? `Livraison à : ${order.address} · environ ${order.estimatedMinutes} min`
      : `À emporter · prête dans environ ${order.estimatedMinutes} min`;
  return (
    <section className="caisse" aria-labelledby="merci-title">
      <h2 id="merci-title" tabIndex={-1} ref={(node) => node?.focus()}>
        Merci, c’est parti en cuisine
      </h2>
      <p className="caisse__lead">
        Commande n° {order.orderId.slice(0, 8).toUpperCase()}
        {portions > 0 && ` · ${portions} ${portions > 1 ? 'portions' : 'portion'}`}
        {articles > 0 && ` · ${articles} ${articles > 1 ? 'plats prêts à cuire' : 'plat prêt à cuire'}`} · {formatPrice(order.total)}
        <br />
        {where}
      </p>
      {order.boxes.length > 1 && (
        <div className="who-pays">
          <b>Qui paie quoi</b>
          {order.boxes.map((box, index) => (
            <div key={index} className="receipt__note receipt__note--strong">
              <span>{box.name.trim() ? `${box.name} (boîte ${index + 1})` : `Boîte ${index + 1}`}</span>
              <b>{formatPrice(box.subtotal)}</b>
            </div>
          ))}
        </div>
      )}
      <p className="muted">Démo : aucun paiement réel, cette commande est simulée.</p>
      <button type="button" className="button" onClick={onNew}>
        Nouvelle commande
      </button>
    </section>
  );
}
