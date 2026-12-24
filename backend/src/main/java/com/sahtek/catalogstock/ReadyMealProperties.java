package com.sahtek.catalogstock;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Repas préparés « prêts à cuire » (2e vitrine, le rayon frigo) : rayons et plats lus dans la configuration
 * (CLAUDE.md règle 4). Prix, durées de conservation et choix des plats sont des valeurs SIMULÉES, à valider.
 * Aucun stock : un plat est disponible ou « Bientôt de retour » (règle 8, rien d'autre n'est exposé au client).
 *
 * @param maxItemsInCart plafond d'articles dans un chariot (somme des quantités)
 * @param aisles         rayons, dans l'ordre d'affichage (un rayon par écran)
 * @param meals          plats ; {@code storage} vaut FRAIS ou SURGELE
 */
@ConfigurationProperties(prefix = "sahtek.ready-meals")
public record ReadyMealProperties(int maxItemsInCart, List<Aisle> aisles, List<Meal> meals) {

    public record Aisle(String id, String name) {}

    /**
     * @param shelfLifeDays durée de conservation annoncée, en jours, au froid (FRAIS) ou au congélateur (SURGELE)
     * @param cookMinutes   durée de cuisson chez le client, en minutes
     */
    public record Meal(String id, String aisle, String name, String description, BigDecimal price, String storage,
                       int shelfLifeDays, int cookMinutes, boolean available) {}

    public ReadyMealProperties {
        aisles = aisles == null ? List.of() : List.copyOf(aisles);
        meals = meals == null ? List.of() : List.copyOf(meals);
    }

    /** Un plat par identifiant, ou {@code null} s'il n'existe pas. */
    public Meal find(String id) {
        return meals.stream().filter(m -> m.id().equals(id)).findFirst().orElse(null);
    }
}
