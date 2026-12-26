package com.sahtek.orders;

import com.sahtek.catalogstock.CarteService;
import com.sahtek.catalogstock.GouterProperties;
import com.sahtek.catalogstock.ReadyMealProperties;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Vitrine « Goûters healthy » publique : produits et allergènes. Jamais de quantité en stock (CLAUDE.md règle 8). */
@RestController
@RequestMapping("/api")
public class GouterController {

    public record AisleView(String id, String name) {}

    public record MealView(String id, String aisle, String name, String description, BigDecimal price, String storage,
                           int shelfLifeDays, int cookMinutes, boolean available, List<String> allergens,
                           List<CarteService.PublicVariant> variants) {}

    /** {@code maxItemsInCart} : plafond d'articles du chariot (le même que le prêt à cuire, un seul chariot). */
    public record Gouters(int maxItemsInCart, List<AisleView> aisles, List<MealView> meals) {}

    private final GouterProperties config;
    private final ReadyMealProperties readyConfig;
    private final CarteService carte;

    public GouterController(GouterProperties config, ReadyMealProperties readyConfig, CarteService carte) {
        this.config = config;
        this.readyConfig = readyConfig;
        this.carte = carte;
    }

    @GetMapping("/gouters")
    public Gouters gouters() {
        var shown = carte.publicCarte(CarteService.GOUTERS);
        return new Gouters(readyConfig.maxItemsInCart(),
                shown.categories().stream().map(a -> new AisleView(a.id(), a.name())).toList(),
                shown.items().stream().map(m -> new MealView(m.id(), m.category(), m.name(), m.description(), m.price(),
                        m.storage(), m.shelfLifeDays(), m.cookMinutes(), m.available(),
                        config.allergensOf(m.id()) == null ? List.of() : config.allergensOf(m.id()),
                        CarteService.publicVariants(m))).toList());
    }
}
