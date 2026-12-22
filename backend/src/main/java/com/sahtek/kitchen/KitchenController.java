package com.sahtek.kitchen;

import com.sahtek.access.RequiresRole;
import com.sahtek.access.Role;
import com.sahtek.kitchen.KitchenViews.Alert;
import com.sahtek.kitchen.KitchenViews.BatchView;
import com.sahtek.kitchen.KitchenViews.ComponentView;
import com.sahtek.kitchen.KitchenViews.OrderView;
import com.sahtek.catalogstock.StockService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API cuisine : seul endroit où les quantités de stock sont visibles (CLAUDE.md règle 8). */
@RestController
@RequestMapping("/api/kitchen")
@RequiresRole(Role.CUISINE)
public class KitchenController {

    public record BatchRequest(@NotBlank String portionId, @Min(1) int quantity) {}

    public record DiscardRequest(@NotBlank String portionId, @Min(1) int quantity) {}

    private final KitchenService kitchen;
    private final StockService stock;

    public KitchenController(KitchenService kitchen, StockService stock) {
        this.kitchen = kitchen;
        this.stock = stock;
    }

    /** Alertes actionnables (FR-12), avec suivi d'attente et escalade (FR-14). */
    @GetMapping("/alerts")
    public List<Alert> alerts() {
        return kitchen.alerts();
    }

    @GetMapping("/stock")
    public Map<String, Integer> stock() {
        return stock.currentStock();
    }

    /** Vitrine vue par la cuisine : bacs, âge, fraîcheur, ce qui demande l'attention (FR-10, FR-43). */
    @GetMapping("/components")
    public List<ComponentView> components() {
        return kitchen.components();
    }

    /** Lots lancés et pas encore prêts : chacun a une action « Prêt ». */
    @GetMapping("/batches")
    public List<BatchView> openBatches() {
        return kitchen.openBatches();
    }

    /** « Lancé » (FR-13). */
    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> startBatch(@Valid @RequestBody BatchRequest request) {
        return Map.of("batchId", kitchen.startBatch(request.portionId(), request.quantity()));
    }

    /** « Prêt » (FR-13). */
    @PostMapping("/batches/{batchId}/ready")
    @ResponseStatus(HttpStatus.CREATED)
    public void batchReady(@PathVariable String batchId) {
        kitchen.batchReady(batchId);
    }

    /** « Retiré / jeté » (FR-15) : corrige le stock d'une quantité de portions. */
    @PostMapping("/stock/discard")
    @ResponseStatus(HttpStatus.CREATED)
    public void discard(@Valid @RequestBody DiscardRequest request) {
        kitchen.discard(request.portionId(), request.quantity());
    }

    /** « Retirer le bac » (FR-10, FR-43) : le bac entier sort de la vitrine. */
    @PostMapping("/bacs/{bacId}/discard")
    @ResponseStatus(HttpStatus.CREATED)
    public void discardBac(@PathVariable String bacId) {
        kitchen.discardBac(bacId);
    }

    /** Commandes à préparer, de la plus ancienne à la plus récente (FR-43). */
    @GetMapping("/orders")
    public List<OrderView> orders() {
        return kitchen.orders();
    }

    /** « Prête » : remise au livreur ou appel du client. La commande quitte la liste. */
    @PostMapping("/orders/{orderId}/ready")
    @ResponseStatus(HttpStatus.CREATED)
    public void orderReady(@PathVariable String orderId) {
        kitchen.orderReady(orderId);
    }
}
