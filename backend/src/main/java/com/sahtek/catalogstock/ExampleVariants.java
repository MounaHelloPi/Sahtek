package com.sahtek.catalogstock;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Variantes d'exemple (tailles, formats) lues dans la configuration, par boutique puis par produit : le point de départ
 * du catalogue, que le backoffice modifie ensuite (CLAUDE.md règle 4). Prix, formats et états sont des valeurs SIMULÉES.
 * Un identifiant de variante est fixé ici pour rester stable entre deux démarrages.
 *
 * @param shops boutique (cuites, frigo, gouters) puis identifiant du produit, puis ses variantes
 */
@ConfigurationProperties(prefix = "sahtek.example-variants")
public record ExampleVariants(Map<String, Map<String, List<Seed>>> shops) {

    /** {@code state} vaut EN_VENTE (par défaut), SUR_COMMANDE ou MASQUEE ; {@code allergens} est facultatif (catalogue seulement). */
    public record Seed(String id, String reference, String label, String format, BigDecimal price,
                       BigDecimal pricePerKg, String state, String allergens) {}

    public ExampleVariants {
        shops = shops == null ? Map.of() : Map.copyOf(shops);
    }

    /** Variantes d'un produit, ou liste vide. */
    public List<CarteService.Variant> of(String shop, String itemId) {
        return shops.getOrDefault(shop, Map.of()).getOrDefault(itemId, List.of()).stream()
                .map(s -> new CarteService.Variant(s.id(), s.reference(), s.label(), s.format() == null ? "" : s.format(),
                        s.price(), s.pricePerKg(), s.allergens() == null ? "" : s.allergens(), "".equals(s.state()) || s.state() == null ? CarteService.EN_VENTE : s.state()))
                .toList();
    }
}
