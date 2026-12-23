package com.sahtek.orders;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/**
 * Réglages de la caisse envoyés au front (FR-5, FR-32). {@code ordersOpen} est calculé par le serveur avec son
 * horloge : le front n'a pas à comparer l'heure lui-même.
 */
public record CheckoutSettings(BigDecimal packagingPerBox, BigDecimal deliveryFee, int deliveryEstimateMinutes,
                               int pickupEstimateMinutes, String orderCutoff, boolean ordersOpen,
                               String restaurantPhone, int maxBoxesPerOrder, int maxItemsPerBox) {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    static CheckoutSettings of(CheckoutProperties p, boolean ordersOpen, String restaurantPhone) {
        return new CheckoutSettings(p.packagingPerBox(), p.deliveryFee(), p.deliveryEstimateMinutes(),
                p.pickupEstimateMinutes(), p.orderCutoff().format(HH_MM), ordersOpen,
                restaurantPhone, p.maxBoxesPerOrder(), p.maxItemsPerBox());
    }
}
