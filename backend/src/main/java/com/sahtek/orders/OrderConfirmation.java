package com.sahtek.orders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Réponse au client : jamais de quantité en stock (ADR 0010). */
public record OrderConfirmation(String orderId, BigDecimal total, Instant placedAt, OrderRequest.Mode mode,
                                String address, int estimatedMinutes, BigDecimal deliveryFee,
                                List<BoxSummary> boxes) {

    /** « Qui paie quoi » : sous-total de chaque boîte, emballage et part de livraison compris. */
    public record BoxSummary(String name, BigDecimal portions, BigDecimal packaging, BigDecimal delivery,
                             BigDecimal subtotal) {}
}
