package com.sahtek.orders;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Commande du client. Deux formes :
 * <ul>
 *   <li>{@code boxes} : une liste de boîtes, chacune avec son nom et ses portions (caisse, FR-31) ;</li>
 *   <li>{@code items} seul : une boîte unique, sans nom (forme historique).</li>
 * </ul>
 * {@code cart} : le chariot de repas prêts à cuire, facturé à part des boîtes (pas d'emballage).
 * {@code phone} (obligatoire en livraison) et {@code latitude}/{@code longitude} (position partagée, facultative)
 * sont des données personnelles : jamais journalisées en clair.
 * {@code mode} vaut DELIVERY ou PICKUP (PICKUP si absent) ; l'adresse est obligatoire en livraison.
 */
public record OrderRequest(List<@Valid Item> items, List<@Valid BoxRequest> boxes, Mode mode,
                           @Size(max = 80) String address, List<@Valid CartItem> cart,
                           @Size(max = 24) String phone, @DecimalMin("-90") @DecimalMax("90") Double latitude,
                           @DecimalMin("-180") @DecimalMax("180") Double longitude) {

    /** Forme sans chariot ni coordonnées : boîtes seules (commande des portions cuites). */
    public OrderRequest(List<Item> items, List<BoxRequest> boxes, Mode mode, String address) {
        this(items, boxes, mode, address, null, null, null, null);
    }

    public enum Mode { DELIVERY, PICKUP }

    /** {@code variantId} : variante choisie (taille, format) ; absent pour un produit sans variante ou la variante principale. */
    public record Item(@NotBlank String portionId, @Min(1) int quantity, @Size(max = 40) String variantId) {
        public Item(String portionId, int quantity) {
            this(portionId, quantity, null);
        }
    }

    /** Plat prêt à cuire du chariot (2e vitrine). */
    public record CartItem(@NotBlank String mealId, @Min(1) int quantity, @Size(max = 40) String variantId) {
        public CartItem(String mealId, int quantity) {
            this(mealId, quantity, null);
        }
    }

    public record BoxRequest(@Size(max = 18) String name, List<@Valid Item> items) {}
}
