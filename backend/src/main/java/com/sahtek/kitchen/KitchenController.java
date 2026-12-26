package com.sahtek.kitchen;

import com.sahtek.access.AccessInterceptor;
import com.sahtek.access.RequiresRole;
import com.sahtek.access.Role;
import com.sahtek.access.SessionUser;
import com.sahtek.catalogstock.PortionClosures.Closure;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API cuisine : seul endroit où les quantités de stock sont visibles (CLAUDE.md règle 8). */
@RestController
@RequestMapping("/api/kitchen")
@RequiresRole(Role.CUISINE)
public class KitchenController {

    public record BatchRequest(@NotBlank String portionId, @Min(1) int quantity) {}

    public record DiscardRequest(@NotBlank String portionId, @Min(1) int quantity) {}

    public record ModeRequest(@NotBlank String mode) {}

    /** {@code multiplier} 1 rétablit le rythme normal ; sinon {@code minutes} est la durée de la correction. */
    public record DemandRequest(double multiplier, int minutes) {}

    public record CloseRequest(String substituteId) {}

    public record ReasonRequest(String reason) {}

    public record UndoRequest(long eventId) {}

    public record DemandView(double multiplier, java.time.Instant until) {}

    public record BoundsView(double demandMin, double demandMax, int demandMaxMinutes, int undoSeconds) {}

    public record ClosedView(String portionId, String substituteId) {}

    /** État du mode manuel : mode, rythme attendu, bornes, portions fermées (FR-20). */
    public record StateView(String mode, DemandView demand, BoundsView bounds, List<ClosedView> closed) {}

    private final KitchenService kitchen;
    private final KitchenControl control;
    private final StockService stock;

    public KitchenController(KitchenService kitchen, KitchenControl control, StockService stock) {
        this.kitchen = kitchen;
        this.control = control;
        this.stock = stock;
    }

    @GetMapping("/state")
    public StateView state() {
        var d = control.demand();
        var b = control.props();
        return new StateView(control.mode(), new DemandView(d.multiplier(), d.until()),
                new BoundsView(b.demandMin(), b.demandMax(), b.demandMaxMinutes(), b.undoSeconds()),
                control.closed().values().stream().map((Closure c) -> new ClosedView(c.portionId(), c.substituteId()))
                        .toList());
    }

    /** Bascule manuel / assistant (Opérateur, Administrateur). */
    @PutMapping("/mode")
    @RequiresRole(Role.OPERATEUR)
    public Map<String, Object> mode(@Valid @RequestBody ModeRequest request,
                                    @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        return Map.of("eventId", control.setMode(user, request.mode()));
    }

    /** Rythme attendu (Opérateur, Administrateur) : ×0,5 à ×2 pour une durée bornée, puis retour à ×1. */
    @PutMapping("/demand")
    @RequiresRole(Role.OPERATEUR)
    public Map<String, Object> demand(@RequestBody DemandRequest request,
                                      @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        return Map.of("eventId", control.setDemand(user, request.multiplier(), request.minutes()));
    }

    /** Ferme une portion en vitrine, éventuellement remplacée par une autre (Opérateur, Administrateur). */
    @PostMapping("/portions/{portionId}/close")
    @RequiresRole(Role.OPERATEUR)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> close(@PathVariable String portionId, @RequestBody(required = false) CloseRequest request,
                                     @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        return Map.of("eventId", control.close(user, portionId, request == null ? null : request.substituteId()));
    }

    @PostMapping("/portions/{portionId}/reopen")
    @RequiresRole(Role.OPERATEUR)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> reopen(@PathVariable String portionId,
                                      @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        return Map.of("eventId", control.reopen(user, portionId));
    }

    /** Raison facultative d'un geste, en une touche après coup. */
    @PostMapping("/events/{eventId}/reason")
    @ResponseStatus(HttpStatus.CREATED)
    public void reason(@PathVariable long eventId, @RequestBody ReasonRequest request,
                       @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        control.addReason(user, eventId, request.reason());
    }

    /** « Annuler » un geste pendant quelques secondes (événement compensatoire, le journal reste en ajout seul). */
    @PostMapping("/undo")
    @ResponseStatus(HttpStatus.CREATED)
    public void undo(@RequestBody UndoRequest request,
                     @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        control.undo(user, request.eventId());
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
    public Map<String, Object> startBatch(@Valid @RequestBody BatchRequest request,
                                          @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        var started = kitchen.startBatch(user, request.portionId(), request.quantity());
        return Map.of("batchId", started.batchId(), "eventId", started.eventId());
    }

    /** « Prêt » (FR-13). */
    @PostMapping("/batches/{batchId}/ready")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> batchReady(@PathVariable String batchId,
                                          @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        return Map.of("eventId", kitchen.batchReady(user, batchId));
    }

    /** « Retiré / jeté » (FR-15) : corrige le stock d'une quantité de portions. */
    @PostMapping("/stock/discard")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> discard(@Valid @RequestBody DiscardRequest request,
                                       @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        return Map.of("eventId", kitchen.discard(user, request.portionId(), request.quantity()));
    }

    /** « Retirer le bac » (FR-10, FR-43) : le bac entier sort de la vitrine. */
    @PostMapping("/bacs/{bacId}/discard")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> discardBac(@PathVariable String bacId,
                                          @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        return Map.of("eventId", kitchen.discardBac(user, bacId));
    }

    /** Commandes à préparer, de la plus ancienne à la plus récente (FR-43). */
    @GetMapping("/orders")
    public List<OrderView> orders(@RequestParam(defaultValue = "todo") String scope) {
        return "all".equals(scope) ? kitchen.allOrders(true) : kitchen.orders();
    }

    /** Étape suivante d'une commande : {@code start} (en préparation) ou {@code handed} (remise). {@code ready} : voir ci-dessous. */
    @PostMapping("/orders/{orderId}/{step:start|handed}")
    @ResponseStatus(HttpStatus.CREATED)
    public void orderStep(@PathVariable String orderId, @PathVariable String step) {
        kitchen.orderStep(orderId, step);
    }

    /** « Prête » : remise au livreur ou appel du client. La commande quitte la liste. */
    @PostMapping("/orders/{orderId}/ready")
    @ResponseStatus(HttpStatus.CREATED)
    public void orderReady(@PathVariable String orderId) {
        kitchen.orderReady(orderId);
    }
}
