package com.sahtek.orders;

import jakarta.validation.Valid;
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
 * {@code mode} vaut DELIVERY ou PICKUP (PICKUP si absent) ; l'adresse est obligatoire en livraison.
 */
public record OrderRequest(List<@Valid Item> items, List<@Valid BoxRequest> boxes, Mode mode,
                           @Size(max = 80) String address) {

    public enum Mode { DELIVERY, PICKUP }

    public record Item(@NotBlank String portionId, @Min(1) int quantity) {}

    public record BoxRequest(@Size(max = 18) String name, List<@Valid Item> items) {}
}
