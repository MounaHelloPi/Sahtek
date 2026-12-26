package com.sahtek.orders;

import com.sahtek.catalogstock.BestSellers;
import com.sahtek.catalogstock.CarteService;
import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.PublicAvailability;
import com.sahtek.catalogstock.PublicAvailability.PortionAvailability;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** API publique (client). Elle n'expose aucune quantité de stock (CLAUDE.md règle 8, FR-24). */
@RestController
@RequestMapping("/api")
public class OrderController {

    /** {@code bestSellerRank} : 1 = le plus vendu, {@code null} si la portion n'est pas dans le top (FR-30). */
    /** Grammage ou nombre de pièces, protéines et IG : valeurs de la configuration, jamais de stock (FR-24, FR-25). */
    public record CatalogEntry(String id, String name, String category, BigDecimal price, boolean available,
                               Integer bestSellerRank, String unit, int quantity, Integer proteinGrams,
                               Integer glycemicIndex, List<CarteService.PublicVariant> variants) {}

    private final OrderService orders;
    private final EffectiveCatalog catalog;
    private final PublicAvailability availability;
    private final CatalogStream stream;
    private final BestSellers bestSellers;
    private final CarteService carte;

    public OrderController(OrderService orders, EffectiveCatalog catalog, PublicAvailability availability,
                           CatalogStream stream, BestSellers bestSellers, CarteService carte) {
        this.orders = orders;
        this.catalog = catalog;
        this.availability = availability;
        this.stream = stream;
        this.bestSellers = bestSellers;
        this.carte = carte;
    }

    @GetMapping("/catalog")
    public List<CatalogEntry> catalog() {
        Map<String, Boolean> available = availability.current().stream()
                .collect(Collectors.toMap(PortionAvailability::id, PortionAvailability::available));
        Map<String, Integer> ranks = bestSellers.ranks();
        // Ordre, noms et visibilité viennent de la Carte (éléments retirés ou masqués : absents). Une catégorie ajoutée
        // dans le backoffice est identifiée par son nom, que le front affiche tel quel.
        var shown = carte.publicCarte(CarteService.CUITES);
        Map<String, String> catLabel = new java.util.HashMap<>();
        shown.categories().forEach(c -> catLabel.put(c.id(), c.custom() ? c.name() : c.id()));
        Map<String, com.sahtek.catalogstock.CatalogProperties.PortionConfig> byId = new java.util.HashMap<>();
        catalog.catalog().forEach(p -> byId.put(p.id(), p));
        return shown.items().stream().filter(i -> byId.containsKey(i.id()))
                .map(i -> {
                    var p = byId.get(i.id());
                    var variants = CarteService.publicVariants(i);
                    // Avec variantes : le prix affiché est celui de la variante principale (le catalogue du backoffice fait foi).
                    return new CatalogEntry(p.id(), i.name(), catLabel.get(i.category()),
                            variants.isEmpty() ? p.price() : i.price(), available.get(p.id()),
                            ranks.get(p.id()), p.unit(), p.quantity(), p.proteinGrams(), p.glycemicIndex(), variants);
                })
                .toList();
    }

    /** Vitrine en direct (SSE, ADR 0007) : disponibilité de chaque portion, puis chaque changement. */
    @GetMapping(value = "/catalog/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter catalogStream() {
        return stream.subscribe();
    }

    /** Tarifs et délais de la caisse (emballage par boîte, livraison), pour afficher le total avant de payer. */
    @GetMapping("/checkout/settings")
    public CheckoutSettings checkoutSettings() {
        return orders.settings();
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderConfirmation place(@Valid @RequestBody OrderRequest request) {
        return orders.place(request);
    }
}
