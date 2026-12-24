package com.sahtek.orders;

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
                           String storage, int shelfLifeDays, int cookMinutes, boolean available) {}

    /** {@code maxItemsInCart} : plafond de sachets par chariot (configuration, pas un stock). */
    public record ReadyMeals(int maxItemsInCart, List<AisleView> aisles, List<MealView> meals) {}

    private final ReadyMealProperties config;

    public ReadyMealController(ReadyMealProperties config) {
        this.config = config;
    }

    @GetMapping("/ready-meals")
    public ReadyMeals readyMeals() {
        return new ReadyMeals(config.maxItemsInCart(),
                config.aisles().stream().map(a -> new AisleView(a.id(), a.name())).toList(),
                config.meals().stream().map(m -> new MealView(m.id(), m.aisle(), m.name(), m.description(),
                        m.price(), m.storage(), m.shelfLifeDays(), m.cookMinutes(), m.available())).toList());
    }
}
