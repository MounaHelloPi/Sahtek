package com.sahtek.orders;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Prix d'une commande (FR-32, FR-34, FR-41), calcul pur en millimes : aucune erreur d'arrondi.
 * Emballage par boîte remplie ; frais de livraison comptés une fois et partagés à parts égales,
 * le reste allant aux premières boîtes. La somme des sous-totaux égale toujours le total.
 */
final class Pricing {

    record Box(String name, List<Line> lines) {}

    /** Ligne d'une boîte ; {@code variantId} est vide pour un produit sans variante. */
    record Line(String portionId, int quantity, String variantId) {
        Line(String portionId, int quantity) {
            this(portionId, quantity, null);
        }
    }

    record BoxPrice(String name, BigDecimal portions, BigDecimal packaging, BigDecimal delivery, BigDecimal subtotal) {}

    record Result(List<BoxPrice> boxes, BigDecimal deliveryTotal, BigDecimal total) {}

    private Pricing() {}

    /** Les boîtes vides ne sont pas facturées : l'appelant les a déjà écartées. */
    static Result price(List<Box> boxes, Function<Line, BigDecimal> priceOf, BigDecimal packaging,
                        BigDecimal deliveryFee, boolean delivery) {
        long packagingMillimes = millimes(packaging);
        long deliveryMillimes = delivery && !boxes.isEmpty() ? millimes(deliveryFee) : 0;
        int n = Math.max(boxes.size(), 1);
        long baseShare = deliveryMillimes / n;
        long remainder = deliveryMillimes % n;

        List<BoxPrice> prices = new ArrayList<>();
        long total = 0;
        for (int i = 0; i < boxes.size(); i++) {
            long portions = 0;
            for (Line line : boxes.get(i).lines()) {
                portions += millimes(priceOf.apply(line)) * line.quantity();
            }
            long share = baseShare + (i < remainder ? 1 : 0);
            long subtotal = portions + packagingMillimes + share;
            total += subtotal;
            prices.add(new BoxPrice(boxes.get(i).name(), amount(portions), amount(packagingMillimes),
                    amount(share), amount(subtotal)));
        }
        return new Result(List.copyOf(prices), amount(deliveryMillimes), amount(total));
    }

    private static long millimes(BigDecimal value) {
        return value.movePointRight(3).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
    }

    private static BigDecimal amount(long millimes) {
        return BigDecimal.valueOf(millimes, 3);
    }
}
