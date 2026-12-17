package com.sahtek.orders;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.StockService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API publique (client). Elle n'expose aucune quantité de stock (CLAUDE.md règle 8, FR-24). */
@RestController
@RequestMapping("/api")
public class OrderController {

    public record CatalogEntry(String id, String name, String category, BigDecimal price, boolean available) {}

    private final OrderService orders;
    private final CatalogProperties catalog;
    private final StockService stock;

    public OrderController(OrderService orders, CatalogProperties catalog, StockService stock) {
        this.orders = orders;
        this.catalog = catalog;
        this.stock = stock;
    }

    @GetMapping("/catalog")
    public List<CatalogEntry> catalog() {
        var current = stock.currentStock();
        return catalog.catalog().stream()
                .map(p -> new CatalogEntry(p.id(), p.name(), p.category(), p.price(),
                        current.getOrDefault(p.id(), 0) > 0))
                .toList();
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderConfirmation place(@Valid @RequestBody OrderRequest request) {
        return orders.place(request);
    }
}
