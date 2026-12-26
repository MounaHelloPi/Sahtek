package com.sahtek.catalogstock;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Vitrine « Goûters healthy » (3e boutique, l'open buffet) : produits, prix et allergènes lus dans la configuration
 * (CLAUDE.md règle 4). Valeurs SIMULÉES, à valider. Aucun stock : un produit est disponible ou « Bientôt de retour »
 * (règle 8). Les allergènes viennent d'ici et d'ici seulement : le backoffice ne peut pas ajouter un goûter sans les
 * déclarer, il ne fait que masquer, retirer, ordonner ou rendre indisponible.
 */
@ConfigurationProperties(prefix = "sahtek.gouters")
public record GouterProperties(List<Aisle> aisles, List<Meal> meals) {

    public record Aisle(String id, String name) {}

    /** @param allergens allergènes déclarés (liste vide : aucun allergène majeur déclaré) */
    public record Meal(String id, String aisle, String name, String description, BigDecimal price, int shelfLifeDays,
                       boolean available, List<String> allergens) {
        public Meal {
            allergens = allergens == null ? List.of() : List.copyOf(allergens);
        }
    }

    public GouterProperties {
        aisles = aisles == null ? List.of() : List.copyOf(aisles);
        meals = meals == null ? List.of() : List.copyOf(meals);
    }

    /** Allergènes d'un produit, ou {@code null} s'il n'est pas dans la configuration. */
    public List<String> allergensOf(String id) {
        return meals.stream().filter(m -> m.id().equals(id)).findFirst().map(Meal::allergens).orElse(null);
    }
}
