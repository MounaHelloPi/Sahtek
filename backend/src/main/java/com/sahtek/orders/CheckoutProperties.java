package com.sahtek.orders;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tarifs et délais de la caisse (FR-32, FR-41, FR-42), lus dans la configuration (CLAUDE.md règle 4).
 * Valeurs simulées, à confirmer.
 *
 * @param packagingPerBox        emballage facturé par boîte remplie (boîte + sac individuel)
 * @param deliveryFee            frais de livraison, comptés une fois par commande
 * @param deliveryEstimateMinutes délai annoncé en livraison
 * @param pickupEstimateMinutes   délai annoncé à emporter
 */
@ConfigurationProperties(prefix = "sahtek.checkout")
public record CheckoutProperties(BigDecimal packagingPerBox, BigDecimal deliveryFee,
                                 int deliveryEstimateMinutes, int pickupEstimateMinutes) {}
