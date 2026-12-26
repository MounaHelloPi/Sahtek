package com.sahtek.kitchen;

import java.time.Instant;
import java.util.List;

/** Vues renvoyées à l'écran cuisine. Elles contiennent des quantités : réservées au chef (CLAUDE.md règle 8). */
public final class KitchenViews {

    private KitchenViews() {}

    /**
     * Alerte « à lancer ». {@code unconfirmedMinutes} : minutes depuis la première apparition sans lot lancé ;
     * {@code escalated} : vrai au-delà de {@code sahtek.kitchen.escalation-minutes} (FR-14).
     */
    public record Alert(String portionId, String name, int remaining, String level, String levelLabel,
                        Long minutesUntilRupture, int suggestedBatch, String action,
                        long unconfirmedMinutes, boolean escalated, String explanation) {}


    public record BatchView(String batchId, String portionId, String name, int quantity, Instant startedAt,
                            Instant expectedReadyAt) {}

    /** Un bac en vitrine : quantité, âge et fraîcheur. {@code ageMinutes} vaut {@code null} si le moment de prêt est inconnu. */
    public record BacView(String bacId, int remaining, Instant readyAt, Long ageMinutes, int maxQualityMinutes,
                          String freshness, String freshnessLabel) {}

    /**
     * Une portion dans l'écran « vitrine » cuisine. {@code reasons} : libellés de ce qui demande l'attention,
     * dans l'ordre de priorité ; vide si rien à surveiller. {@code priority} : 0 = le plus urgent, 9 = rien.
     * {@code closed} : fermée au client (« Bientôt de retour »), {@code substituteName} : portion recommandée à la place
     * ({@code null} si aucune), {@code maxBatch} : taille maximale d'un lot (FR-20).
     */
    public record ComponentView(String portionId, String name, int ready, int inProgress, int alertThreshold,
                                List<BacView> bacs, List<String> reasons, int priority, boolean closed,
                                String substituteName, int maxBatch) {}

    public record ItemView(String portionId, String name, int quantity) {}

    public record BoxView(String name, List<ItemView> items) {}

    /**
     * Commande à préparer. {@code mode} : DELIVERY ou PICKUP ; {@code action} : libellé de l'action « Prête ».
     */
    public record OrderView(String orderId, Instant placedAt, String mode, String modeLabel, String address,
                            int boxCount, int portionCount, List<BoxView> boxes, String action,
                            List<CartLineView> cart, int cartCount, String phoneMasked, String areaPosition,
                            String position, String step, String stepLabel) {}

    /** Ligne du chariot (repas prêt à cuire) ; {@code storage} vaut FRAIS ou SURGELE. */
    public record CartLineView(String mealId, String name, int quantity, String storage) {}
}
