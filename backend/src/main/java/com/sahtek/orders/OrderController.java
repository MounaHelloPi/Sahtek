package com.sahtek.orders;

import com.sahtek.catalogstock.CatalogProperties;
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

    public record CatalogEntry(String id, String name, String category, BigDecimal price, boolean available) {}

    private final OrderService orders;
    private final CatalogProperties catalog;
    private final PublicAvailability availability;
    private final CatalogStream stream;
    private final CheckoutProperties checkout;

    public OrderController(OrderService orders, CatalogProperties catalog, PublicAvailability availability,
                           CatalogStream stream, CheckoutProperties checkout) {
        this.checkout = checkout;
        this.orders = orders;
        this.catalog = catalog;
        this.availability = availability;
        this.stream = stream;
    }

    @GetMapping("/catalog")
    public List<CatalogEntry> catalog() {
        Map<String, Boolean> available = availability.current().stream()
                .collect(Collectors.toMap(PortionAvailability::id, PortionAvailability::available));
        return catalog.catalog().stream()
                .map(p -> new CatalogEntry(p.id(), p.name(), p.category(), p.price(), available.get(p.id())))
                .toList();
    }

    /** Vitrine en direct (SSE, ADR 0007) : disponibilité de chaque portion, puis chaque changement. */
    @GetMapping(value = "/catalog/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter catalogStream() {
        return stream.subscribe();
    }

    /** Tarifs et délais de la caisse (emballage par boîte, livraison), pour afficher le total avant de payer. */
    @GetMapping("/checkout/settings")
    public CheckoutProperties checkoutSettings() {
        return checkout;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderConfirmation place(@Valid @RequestBody OrderRequest request) {
        return orders.place(request);
    }
}
