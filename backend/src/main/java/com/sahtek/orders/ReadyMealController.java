package com.sahtek.orders;

import com.sahtek.catalogstock.CarteService;
import com.sahtek.catalogstock.ReadyMealProperties;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Rayon frigo public : plats prêts à cuire. Jamais de quantité en stock (CLAUDE.md règle 8). */
@RestController
@RequestMapping("/api")
public class ReadyMealController {

    public record AisleView(String id, String name) {}

    public record MealView(String id, String aisle, String name, String description, BigDecimal price,
                           String storage, int shelfLifeDays, int cookMinutes, boolean available,
                           List<CarteService.PublicVariant> variants) {}

    /** {@code maxItemsInCart} : plafond de sachets par chariot (configuration, pas un stock). */
    public record ReadyMeals(int maxItemsInCart, List<AisleView> aisles, List<MealView> meals) {}

    private final ReadyMealProperties config;
    private final CarteService carte;

    public ReadyMealController(ReadyMealProperties config, CarteService carte) {
        this.config = config;
        this.carte = carte;
    }

    @GetMapping("/ready-meals")
    public ReadyMeals readyMeals() {
        // Rayons et plats dans l'ordre de la Carte ; masqués et retirés absents (la forme de la réponse ne change pas).
        var shown = carte.publicCarte(CarteService.FRIGO);
        return new ReadyMeals(config.maxItemsInCart(),
                shown.categories().stream().map(a -> new AisleView(a.id(), a.name())).toList(),
                shown.items().stream().map(m -> new MealView(m.id(), m.category(), m.name(), m.description(),
                        m.price(), m.storage(), m.shelfLifeDays(), m.cookMinutes(), m.available(),
                        CarteService.publicVariants(m))).toList());
    }
}
