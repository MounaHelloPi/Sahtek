package com.sahtek.orders;

import com.sahtek.settings.SettingKeys;
import com.sahtek.settings.SettingsService;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tarifs, délais et heure limite de la caisse (FR-5, FR-32, FR-41, FR-42), lus dans la configuration
 * (CLAUDE.md règle 4). Valeurs simulées, à confirmer.
 *
 * @param packagingPerBox        emballage facturé par boîte remplie (boîte + sac individuel)
 * @param deliveryFee            frais de livraison, comptés une fois par commande
 * @param deliveryEstimateMinutes délai annoncé en livraison
 * @param pickupEstimateMinutes   délai annoncé à emporter
 * @param orderCutoff            heure limite de commande, heure locale de {@code timeZone}
 * @param timeZone               fuseau de l'heure limite
 * @param maxBoxesPerOrder       plafond de boîtes remplies par commande
 * @param maxItemsPerBox         plafond d'éléments (somme des quantités) dans une boîte
 */
@ConfigurationProperties(prefix = "sahtek.checkout")
public record CheckoutProperties(BigDecimal packagingPerBox, BigDecimal deliveryFee,
                                 int deliveryEstimateMinutes, int pickupEstimateMinutes,
                                 LocalTime orderCutoff, ZoneId timeZone, int maxBoxesPerOrder,
                                 int maxItemsPerBox) {

    /** Valeurs en vigueur : celles du fichier, surchargées par les réglages à chaud (ADR 0021). */
    public CheckoutProperties live(SettingsService s) {
        return new CheckoutProperties(s.decimalValue(SettingKeys.CHECKOUT_PACKAGING),
                s.decimalValue(SettingKeys.CHECKOUT_DELIVERY_FEE),
                s.intValue(SettingKeys.CHECKOUT_DELIVERY_ESTIMATE), s.intValue(SettingKeys.CHECKOUT_PICKUP_ESTIMATE),
                s.timeValue(SettingKeys.CHECKOUT_CUTOFF), timeZone, s.intValue(SettingKeys.CHECKOUT_MAX_BOXES),
                s.intValue(SettingKeys.CHECKOUT_MAX_ITEMS));
    }
}
