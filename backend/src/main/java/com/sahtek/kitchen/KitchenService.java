package com.sahtek.kitchen;

import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.CatalogProperties.PortionConfig;
import com.sahtek.access.SessionUser;
import com.sahtek.catalogstock.CarteService;
import com.sahtek.catalogstock.ReadyMealProperties;
import com.sahtek.catalogstock.StockService;
import com.sahtek.catalogstock.StockSnapshot;
import com.sahtek.catalogstock.StockSnapshot.Bac;
import com.sahtek.settings.SettingsService;
import com.sahtek.engine.Launch;
import com.sahtek.engine.LaunchInput;
import com.sahtek.engine.LaunchGuard;
import com.sahtek.recommendation.Proposal;
import com.sahtek.recommendation.Recommender;
import com.sahtek.recommendation.RulesRecommender;
import com.sahtek.engine.Sale;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import com.sahtek.kitchen.KitchenViews.Alert;
import com.sahtek.kitchen.KitchenViews.BacView;
import com.sahtek.kitchen.KitchenViews.BatchView;
import com.sahtek.kitchen.KitchenViews.BoxView;
import com.sahtek.kitchen.KitchenViews.CartLineView;
import com.sahtek.kitchen.KitchenViews.ComponentView;
import com.sahtek.kitchen.KitchenViews.ItemView;
import com.sahtek.kitchen.KitchenViews.OrderView;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Logique de la cuisine : alertes, lots, bacs, commandes à préparer. Les écritures passent par le journal. */
@Service
public class KitchenService {

    private static final int PRIORITY_NONE = 9;
    private static final String ASSISTANT_MODE = KitchenControl.ASSISTANT;

    private final StockService stock;
    private final EffectiveCatalog catalog;
    private final Recommender rules;
    private final Recommender assistant;
    private final boolean assistantEnabled;
    private final EventJournal journal;
    private final KitchenProperties propsFile;
    private final SettingsService settings;
    private final Clock clock;
    private final CarteService readyMeals;
    private final KitchenControl control;
    private final UnconfirmedAlerts unconfirmed = new UnconfirmedAlerts();

    public KitchenService(StockService stock, EffectiveCatalog catalog, RulesRecommender rules,
                          @org.springframework.beans.factory.annotation.Qualifier("assistantRecommender") Recommender assistant,
                          EventJournal journal,
                          KitchenProperties propsFile, SettingsService settings, KitchenControl control, Clock clock,
                          CarteService readyMeals,
                          @org.springframework.beans.factory.annotation.Value("${sahtek.recommendation.assistant.enabled:false}")
                          boolean assistantEnabled) {
        this.assistantEnabled = assistantEnabled;
        this.readyMeals = readyMeals;
        this.control = control;
        this.stock = stock;
        this.catalog = catalog;
        this.rules = rules;
        this.assistant = assistant;
        this.journal = journal;
        this.propsFile = propsFile;
        this.settings = settings;
        this.clock = clock;
    }

    /** Réglages en vigueur : fichier, surchargé par les réglages à chaud (ADR 0021). */
    private KitchenProperties props() {
        return propsFile.live(settings);
    }

    /** Alertes actionnables, les plus urgentes d'abord, puis escalade des alertes non confirmées (FR-12, FR-14). */
    public List<Alert> alerts() {
        StockSnapshot snap = stock.snapshot();
        Instant now = clock.instant();
        Instant historyStart = snap.firstEventAt() == null ? now : snap.firstEventAt();
        record Found(PortionConfig portion, int remaining, Proposal proposal) {}
        Recommender recommender = activeRecommender();
        List<Found> found = new ArrayList<>();
        double factor = control.demand().multiplier();
        var closed = control.closed();
        for (PortionConfig p : catalog.catalog()) {
            if (closed.containsKey(p.id())) {
                continue; // fermée en vitrine : pas d'alerte « à lancer » tant que la cuisine ne l'a pas rouverte
            }
            proposal(recommender, p, snap, now, historyStart, factor).ifPresent(pr -> found.add(
                    new Found(p, snap.ready().getOrDefault(p.id(), 0), pr)));
        }
        int escalation = props().escalationMinutes();
        Set<String> alerting = found.stream().map(f -> f.portion().id()).collect(Collectors.toSet());
        Map<String, Instant> since = unconfirmed.update(alerting, now);
        return found.stream().map(f -> {
            long waited = UnconfirmedAlerts.minutesSince(since.get(f.portion().id()), now);
            Launch l = f.proposal().launch();
            return new Alert(f.portion().id(), f.portion().name(), f.remaining(), l.level().name(), l.level().label(),
                    Double.isInfinite(l.minutesUntilRupture()) ? null : Math.round(l.minutesUntilRupture()),
                    l.quantity(), "Lancer " + l.quantity() + " portions", waited,
                    waited >= escalation, f.proposal().explanation());
        }).sorted(Comparator.comparing((Alert a) -> a.level().equals("OUT") ? 0 : a.level().equals("URGENT") ? 1 : 2)
                .thenComparing(Alert::name)).toList();
    }

    /**
     * Les règles du moteur proposent par défaut (décision de Mouna, 23 déc. : l'assistant fait moins bien en
     * simulation). L'assistant à règles ne propose qu'en mode Assistant ET si `sahtek.recommendation.assistant.enabled`.
     */
    private Recommender activeRecommender() {
        return assistantEnabled && ASSISTANT_MODE.equals(control.mode()) ? assistant : rules;
    }

    /**
     * Proposition du recommandeur du mode en vigueur pour une portion, avec la correction de rythme en vigueur
     * (FR-20). Le moteur valide : le lot est ramené au plafond de la portion (FR-18).
     */
    private Optional<Proposal> proposal(Recommender recommender, PortionConfig p, StockSnapshot snap, Instant now, Instant historyStart,
                                      double factor) {
        List<Sale> sales = snap.sales().getOrDefault(p.id(), List.of()).stream()
                .map(s -> new Sale(s.at(), s.quantity())).toList();
        var input = new LaunchInput(p.id(), snap.ready().getOrDefault(p.id(), 0),
                snap.inProgress().getOrDefault(p.id(), 0), sales, now, historyStart, factor);
        return recommender.propose(input).flatMap(pr -> LaunchGuard.validate(pr.launch(), p.maxBatch())
                .map(l -> new Proposal(l, pr.explanation())));
    }

    /**
     * Vitrine vue par la cuisine : bacs, âge, fraîcheur et ce qui demande l'attention. Triée par priorité (FR-43).
     * Les quantités restent ici : jamais exposées au client (ADR 0010).
     */
    public List<ComponentView> components() {
        StockSnapshot snap = stock.snapshot();
        Instant now = clock.instant();
        KitchenProperties props = props();
        var closed = control.closed();
        return catalog.catalog().stream().map(p -> {
            int ready = snap.ready().getOrDefault(p.id(), 0);
            int inProgress = snap.inProgress().getOrDefault(p.id(), 0);
            Integer lifeSet = catalog.lifeOverride(p.id());
            int maxQuality = lifeSet == null ? props.maxQualityFor(p.id())
                    : lifeSet == 0 ? props.maxQualityMinutes() : lifeSet;
            List<BacView> bacs = snap.bacs().stream().filter(b -> b.portionId().equals(p.id()))
                    .map(b -> bacView(b, now, maxQuality, props.qualityWarningPercent())).toList();
            TreeMap<Integer, String> why = new TreeMap<>();
            if (ready == 0) {
                why.put(0, "Épuisé");
            }
            if (bacs.stream().anyMatch(b -> b.freshness().equals(Freshness.EXPIRED.name()))) {
                why.put(1, "À retirer");
            }
            if (ready > 0 && ready <= p.alertThreshold()) {
                why.put(2, "Presque vide");
            }
            if (bacs.stream().anyMatch(b -> b.freshness().equals(Freshness.ADVANCED.name()))) {
                why.put(3, "Fraîcheur avancée");
            }
            if (inProgress > 0) {
                why.put(4, "En cuisson");
            }
            int priority = why.isEmpty() ? PRIORITY_NONE : why.firstKey();
            var closure = closed.get(p.id());
            String substitute = closure == null || closure.substituteId() == null ? null
                    : catalog.require(closure.substituteId()).name();
            return new ComponentView(p.id(), p.name(), ready, inProgress, p.alertThreshold(), bacs,
                    List.copyOf(why.values()), priority, closure != null, substitute, p.maxBatch());
        }).sorted(Comparator.comparingInt(ComponentView::priority).thenComparing(ComponentView::name)).toList();
    }

    private static BacView bacView(Bac bac, Instant now, int maxQuality, int warningPercent) {
        Freshness f = Freshness.of(bac.readyAt(), now, maxQuality, warningPercent);
        Long age = bac.readyAt() == null ? null : Math.max(0, Duration.between(bac.readyAt(), now).toMinutes());
        return new BacView(bac.bacId(), bac.remaining(), bac.readyAt(), age, maxQuality, f.name(), f.label());
    }

    /** Commandes pas encore prêtes (reçues ou en préparation), de la plus ancienne à la plus récente (FR-43). */
    public List<OrderView> orders() {
        return allOrders(false).stream().filter(o -> "RECEIVED".equals(o.step()) || "PREPARING".equals(o.step())).toList();
    }

    /**
     * Toutes les commandes avec leur étape (reçue, en préparation, prête, remise) : les non remises, puis les remises
     * des dernières 24 h si {@code withHanded}.
     */
    public List<OrderView> allOrders(boolean withHanded) {
        List<JournalEvent> events = journal.readAll();
        Map<String, String> step = new HashMap<>();
        for (JournalEvent e : events) {
            String id = e.payload().path("orderId").asText();
            switch (e.type()) {
                case EventTypes.ORDER_STARTED -> step.merge(id, "PREPARING", (old, n) -> "RECEIVED".equals(old) || old == null ? n : old);
                case EventTypes.ORDER_READY -> step.put(id, "READY");
                case EventTypes.ORDER_HANDED -> step.put(id, "HANDED");
                default -> { }
            }
        }
        Map<String, String> names = new HashMap<>();
        catalog.catalog().forEach(p -> names.put(p.id(), p.name()));
        Instant since = clock.instant().minus(Duration.ofHours(24));
        return events.stream()
                .filter(e -> EventTypes.ORDER_PLACED.equals(e.type()))
                .filter(e -> withHanded ? e.occurredAt().isAfter(since) || !"HANDED".equals(step.get(e.payload().get("orderId").asText()))
                        : !"HANDED".equals(step.get(e.payload().get("orderId").asText())))
                .sorted(Comparator.comparing(JournalEvent::occurredAt))
                .map(e -> orderView(e, names, readyMeals, step.getOrDefault(e.payload().get("orderId").asText(), "RECEIVED")))
                .toList();
    }

    private static final Map<String, String> STEP_LABEL = Map.of("RECEIVED", "Reçue", "PREPARING", "En préparation",
            "READY", "Prête", "HANDED", "Remise");

    private static OrderView orderView(JournalEvent e, Map<String, String> names, CarteService readyMeals, String step) {
        JsonNode p = e.payload();
        String mode = p.hasNonNull("mode") ? p.get("mode").asText() : "PICKUP";
        boolean delivery = "DELIVERY".equals(mode);
        String address = p.hasNonNull("address") ? p.get("address").asText() : "";
        List<BoxView> boxes = new ArrayList<>();
        if (p.hasNonNull("boxes")) {
            int i = 0;
            for (JsonNode b : p.get("boxes")) {
                String name = b.hasNonNull("name") ? b.get("name").asText().trim() : "";
                boxes.add(new BoxView(name.isEmpty() ? "Boîte " + (i + 1) : name, items(b.get("items"), names)));
                i++;
            }
        } else if (!p.hasNonNull("cart")) {
            // Commandes anciennes (forme « items » seule) : une seule boîte. Une commande de chariot seul n'a pas de boîte.
            boxes.add(new BoxView("Boîte 1", items(p.get("items"), names)));
        }
        List<CartLineView> cart = new ArrayList<>();
        if (p.hasNonNull("cart")) {
            for (JsonNode c : p.get("cart")) {
                String id = c.get("mealId").asText();
                ReadyMealProperties.Meal meal = readyMeals.readyMeal(id);
                cart.add(new CartLineView(id, meal == null ? id : meal.name(), c.get("quantity").asInt(),
                        meal == null ? "FRAIS" : meal.storage()));
            }
        }
        int cartCount = cart.stream().mapToInt(CartLineView::quantity).sum();
        int portions = boxes.stream().flatMap(b -> b.items().stream()).mapToInt(ItemView::quantity).sum();
        return new OrderView(p.get("orderId").asText(), e.occurredAt(), mode,
                delivery ? "Livraison" : "À emporter", address, boxes.size(), portions, boxes,
                delivery ? "Prête · remettre au livreur" : "Prête · appeler le client",
                cart, cartCount, p.hasNonNull("phoneMasked") ? p.get("phoneMasked").asText() : "",
                p.hasNonNull("areaPosition") ? p.get("areaPosition").asText() : "",
                p.hasNonNull("position") ? p.get("position").asText() : "", step, STEP_LABEL.get(step));
    }

    private static List<ItemView> items(JsonNode array, Map<String, String> names) {
        List<ItemView> items = new ArrayList<>();
        if (array != null) {
            for (JsonNode it : array) {
                String id = it.get("portionId").asText();
                items.add(new ItemView(id, names.getOrDefault(id, id), it.get("quantity").asInt()));
            }
        }
        return items;
    }

    /** Fait avancer une commande d'une étape : {@code start} (reçue → en préparation), {@code ready}, {@code handed}. */
    @Transactional
    public void orderStep(String orderId, String to) {
        journal.lockForWrite();
        String current = allOrders(false).stream().filter(o -> o.orderId().equals(orderId)).map(OrderView::step).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande inconnue ou déjà remise"));
        switch (to) {
            case "start" -> {
                if (!"RECEIVED".equals(current)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Commande déjà commencée");
                }
                journal.append(EventTypes.ORDER_STARTED, 1, Map.of("orderId", orderId));
            }
            case "ready" -> {
                if ("READY".equals(current)) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande inconnue ou déjà prête");
                }
                journal.append(EventTypes.ORDER_READY, 1, Map.of("orderId", orderId));
            }
            case "handed" -> journal.append(EventTypes.ORDER_HANDED, 1, Map.of("orderId", orderId));
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Étape inconnue");
        }
    }

    @Transactional
    public void orderReady(String orderId) {
        orderStep(orderId, "ready");
    }

    /** Retrait ou casse d'une quantité de portions prêtes (FR-15). Consomme les bacs les plus anciens d'abord. */
    @Transactional
    public long discard(SessionUser user, String portionId, int quantity) {
        catalog.require(portionId);
        journal.lockForWrite();
        int ready = stock.currentStock().getOrDefault(portionId, 0);
        if (ready < quantity) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Il n'y a que " + ready + " portion(s) prêtes à retirer");
        }
        return journal.append(EventTypes.STOCK_DISCARDED, 1, KitchenControl.actor(user,
                Map.of("portionId", portionId, "quantity", quantity)));
    }

    /** « Retirer le bac » : le bac entier, restant compris, sort de la vitrine (FR-10, FR-43). */
    @Transactional
    public long discardBac(SessionUser user, String bacId) {
        journal.lockForWrite();
        Bac bac = stock.snapshot().bacs().stream().filter(b -> b.bacId().equals(bacId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bac inconnu ou déjà vide"));
        return journal.append(EventTypes.STOCK_DISCARDED, 1, KitchenControl.actor(user, Map.of("portionId",
                bac.portionId(), "quantity", bac.remaining(), "bacId", bac.bacId())));
    }

    public List<BatchView> openBatches() {
        return stock.snapshot().openBatches().stream().map(b -> {
            PortionConfig p = catalog.require(b.portionId());
            return new BatchView(b.batchId(), b.portionId(), p.name(), b.quantity(), b.startedAt(),
                    b.startedAt().plus(Duration.ofMinutes(p.productionDelayMinutes())));
        }).toList();
    }

    /** Lot lancé : son identifiant, et l'événement du journal (pour « Annuler » et la raison facultative). */
    public record StartedBatch(String batchId, long eventId) {}

    /**
     * « Lancé » (FR-13) : portions en cuisson, pas encore vendables ; plus de 2e alerte pour ce lot. La taille est
     * libre de 1 au lot maximal de la portion ; un écart avec la proposition du moteur est noté (FR-20).
     */
    @Transactional
    public StartedBatch startBatch(SessionUser user, String portionId, int quantity) {
        PortionConfig p = catalog.require(portionId);
        if (quantity > p.maxBatch()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un lot de " + p.name() + " est limité à " + p.maxBatch() + " portions.");
        }
        journal.lockForWrite();
        StockSnapshot snap = stock.snapshot();
        Instant now = clock.instant();
        Instant historyStart = snap.firstEventAt() == null ? now : snap.firstEventAt();
        Optional<Launch> suggested = proposal(activeRecommender(), p, snap, now, historyStart,
                control.demand().multiplier()).map(Proposal::launch);
        String batchId = UUID.randomUUID().toString();
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("batchId", batchId);
        payload.put("portionId", portionId);
        payload.put("quantity", quantity);
        suggested.ifPresent(l -> payload.put("suggested", l.quantity()));
        long eventId = journal.append(EventTypes.BATCH_STARTED, 1, KitchenControl.actor(user, payload));
        return new StartedBatch(batchId, eventId);
    }

    /** « Prêt » (FR-13) : le stock vendable augmente de la quantité du lot. */
    @Transactional
    public long batchReady(SessionUser user, String batchId) {
        journal.lockForWrite();
        var batch = stock.snapshot().openBatches().stream().filter(b -> b.batchId().equals(batchId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lot inconnu ou déjà prêt"));
        return journal.append(EventTypes.BATCH_READY, 1, KitchenControl.actor(user,
                Map.of("batchId", batchId, "portionId", batch.portionId(), "quantity", batch.quantity())));
    }
}
