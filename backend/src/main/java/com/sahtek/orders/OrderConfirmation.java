package com.sahtek.orders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Réponse au client : jamais de quantité en stock (ADR 0010). */
public record OrderConfirmation(String orderId, BigDecimal total, Instant placedAt, OrderRequest.Mode mode,
                                String address, int estimatedMinutes, BigDecimal deliveryFee,
                                List<BoxSummary> boxes, CartSummary cart, boolean readyTomorrow) {

    /** Sans indicateur « prêt demain » (aucune ligne sur commande). */
    public OrderConfirmation(String orderId, BigDecimal total, Instant placedAt, OrderRequest.Mode mode,
                             String address, int estimatedMinutes, BigDecimal deliveryFee,
                             List<BoxSummary> boxes, CartSummary cart) {
        this(orderId, total, placedAt, mode, address, estimatedMinutes, deliveryFee, boxes, cart, false);
    }

    /** Commande de boîtes seules : pas de chariot. */
    public OrderConfirmation(String orderId, BigDecimal total, Instant placedAt, OrderRequest.Mode mode,
                             String address, int estimatedMinutes, BigDecimal deliveryFee, List<BoxSummary> boxes) {
        this(orderId, total, placedAt, mode, address, estimatedMinutes, deliveryFee, boxes, null);
    }

    /** Le chariot de repas prêts à cuire : lignes, sous-total et part de livraison (si aucune boîte ne la porte). */
    public record CartSummary(List<CartLine> lines, BigDecimal items, BigDecimal delivery, BigDecimal subtotal) {}

    public record CartLine(String mealId, String name, int quantity, BigDecimal total, String variant) {
        public CartLine(String mealId, String name, int quantity, BigDecimal total) {
            this(mealId, name, quantity, total, null);
        }
    }

    /** « Qui paie quoi » : sous-total de chaque boîte, emballage et part de livraison compris. */
    public record BoxSummary(String name, BigDecimal portions, BigDecimal packaging, BigDecimal delivery,
                             BigDecimal subtotal) {}
}
