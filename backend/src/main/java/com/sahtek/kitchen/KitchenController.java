package com.sahtek.kitchen;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.StockService;
import com.sahtek.engine.AlertRule;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API cuisine : seul endroit où les quantités de stock sont visibles (CLAUDE.md règle 8). */
@RestController
@RequestMapping("/api/kitchen")
public class KitchenController {

    public record Alert(String portionId, String name, int remaining, String level, String levelLabel,
                        int suggestedBatch, String action) {}

    public record BatchRequest(@NotBlank String portionId, @Min(1) int quantity) {}

    private final StockService stock;
    private final CatalogProperties catalog;
    private final EventJournal journal;

    public KitchenController(StockService stock, CatalogProperties catalog, EventJournal journal) {
        this.stock = stock;
        this.catalog = catalog;
        this.journal = journal;
    }

    /** Alertes actionnables, les plus urgentes d'abord (SPEC § 6b). */
    @GetMapping("/alerts")
    public List<Alert> alerts() {
        var current = stock.currentStock();
        return catalog.catalog().stream()
                .flatMap(p -> {
                    int remaining = current.getOrDefault(p.id(), 0);
                    return AlertRule.evaluate(remaining, p.alertThreshold()).stream()
                            .map(level -> new Alert(p.id(), p.name(), remaining, level.name(), level.label(),
                                    p.batchSize(), "Lancer " + p.batchSize() + " portions"));
                })
                .sorted(Comparator.comparing((Alert a) -> a.level().equals("OUT") ? 0 : a.level().equals("URGENT") ? 1 : 2)
                        .thenComparing(Alert::name))
                .toList();
    }

    @GetMapping("/stock")
    public Map<String, Integer> stock() {
        return stock.currentStock();
    }

    /** Tranche 1 : « lot prêt » directement. Le cycle lancé puis prêt vient avec FR-13. */
    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public void batchReady(@Valid @RequestBody BatchRequest request) {
        catalog.require(request.portionId());
        journal.lockForWrite();
        journal.append(EventTypes.BATCH_READY, 1,
                Map.of("portionId", request.portionId(), "quantity", request.quantity()));
    }
}
