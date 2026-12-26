package com.sahtek.kitchen;

import java.time.Instant;
import java.util.List;

/** Vues des commandes à préparer, réservées au personnel (CLAUDE.md règle 8 : le client ne voit jamais de stock). */
public final class KitchenViews {

    private KitchenViews() {}

    public record ItemView(String portionId, String name, int quantity, String variant) {
        public ItemView(String portionId, String name, int quantity) {
            this(portionId, name, quantity, "");
        }
    }

    public record BoxView(String name, List<ItemView> items) {}

    /**
     * Commande à préparer. {@code mode} : DELIVERY ou PICKUP ; {@code action} : libellé de l'action « Prête ».
     */
    public record OrderView(String orderId, Instant placedAt, String mode, String modeLabel, String address,
                            int boxCount, int portionCount, List<BoxView> boxes, String action,
                            List<CartLineView> cart, int cartCount, String phoneMasked, String areaPosition,
                            String position, String step, String stepLabel, boolean readyTomorrow,
                            String source) {}

    /** Ligne du chariot (repas prêt à cuire) ; {@code storage} vaut FRAIS ou SURGELE. */
    public record CartLineView(String mealId, String name, int quantity, String storage, String variant, boolean onDemand) {}
}
