package com.sahtek.kitchen;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.StockService;
import com.sahtek.catalogstock.StockSnapshot;
import com.sahtek.engine.AlertPolicy;
import com.sahtek.engine.EngineParams;
import com.sahtek.engine.PortionParams;
import com.sahtek.engine.RateEstimator;
import com.sahtek.engine.Sale;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** API cuisine : seul endroit où les quantités de stock sont visibles (CLAUDE.md règle 8). */
@RestController
@RequestMapping("/api/kitchen")
public class KitchenController {

    public record Alert(String portionId, String name, int remaining, String level, String levelLabel,
                        Long minutesUntilRupture, int suggestedBatch, String action) {}

    public record BatchRequest(@NotBlank String portionId, @Min(1) int quantity) {}

    public record BatchView(String batchId, String portionId, String name, int quantity, Instant startedAt,
                            Instant expectedReadyAt) {}

    private final StockService stock;
    private final CatalogProperties catalog;
    private final EngineParams engine;
    private final EventJournal journal;
    private final Clock clock;

    public KitchenController(StockService stock, CatalogProperties catalog, EngineParams engine,
                             EventJournal journal, Clock clock) {
        this.stock = stock;
        this.catalog = catalog;
        this.engine = engine;
        this.journal = journal;
        this.clock = clock;
    }

    /** Alertes actionnables, les plus urgentes d'abord (SPEC § 6b). Le rythme vient des ventes récentes. */
    @GetMapping("/alerts")
    public List<Alert> alerts() {
        StockSnapshot snap = stock.snapshot();
        Instant now = clock.instant();
        return catalog.catalog().stream()
                .flatMap(p -> {
                    int remaining = snap.ready().getOrDefault(p.id(), 0);
                    List<Sale> sales = snap.sales().getOrDefault(p.id(), List.of()).stream()
                            .map(s -> new Sale(s.at(), s.quantity())).toList();
                    double rate = RateEstimator.perMinute(sales, now, engine.rateWindowMinutes());
                    var params = new PortionParams(p.productionDelayMinutes(), p.batchCapacity(), p.maxBatch());
                    return AlertPolicy.evaluate(remaining, rate, snap.inProgress().getOrDefault(p.id(), 0), params, engine)
                            .stream().map(a -> new Alert(p.id(), p.name(), remaining, a.level().name(),
                                    a.level().label(),
                                    Double.isInfinite(a.minutesUntilRupture()) ? null : Math.round(a.minutesUntilRupture()),
                                    a.suggestedBatch(), "Lancer " + a.suggestedBatch() + " portions"));
                })
                .sorted(Comparator.comparing((Alert a) -> a.level().equals("OUT") ? 0 : a.level().equals("URGENT") ? 1 : 2)
                        .thenComparing(Alert::name))
                .toList();
    }

    @GetMapping("/stock")
    public Map<String, Integer> stock() {
        return stock.currentStock();
    }

    /** Lots lancés et pas encore prêts : chacun a une action « Prêt ». */
    @GetMapping("/batches")
    public List<BatchView> openBatches() {
        return stock.snapshot().openBatches().stream().map(b -> {
            var p = catalog.require(b.portionId());
            return new BatchView(b.batchId(), b.portionId(), p.name(), b.quantity(), b.startedAt(),
                    b.startedAt().plus(Duration.ofMinutes(p.productionDelayMinutes())));
        }).toList();
    }

    /** « Lancé » (FR-13) : les portions sont en cuisson, pas encore vendables ; plus de 2e alerte pour ce lot. */
    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, String> startBatch(@Valid @RequestBody BatchRequest request) {
        catalog.require(request.portionId());
        journal.lockForWrite();
        String batchId = UUID.randomUUID().toString();
        journal.append(EventTypes.BATCH_STARTED, 1,
                Map.of("batchId", batchId, "portionId", request.portionId(), "quantity", request.quantity()));
        return Map.of("batchId", batchId);
    }

    /** « Prêt » (FR-13) : le stock vendable augmente de la quantité du lot. */
    @PostMapping("/batches/{batchId}/ready")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public void batchReady(@PathVariable String batchId) {
        journal.lockForWrite();
        var batch = stock.snapshot().openBatches().stream().filter(b -> b.batchId().equals(batchId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lot inconnu ou déjà prêt"));
        journal.append(EventTypes.BATCH_READY, 1,
                Map.of("batchId", batchId, "portionId", batch.portionId(), "quantity", batch.quantity()));
    }
}
