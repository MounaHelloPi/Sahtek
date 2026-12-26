package com.sahtek.kitchen;

import com.sahtek.catalogstock.CarteService;
import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.ReadyMealProperties;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import com.sahtek.kitchen.KitchenViews.BoxView;
import com.sahtek.kitchen.KitchenViews.CartLineView;
import com.sahtek.kitchen.KitchenViews.ItemView;
import com.sahtek.kitchen.KitchenViews.OrderView;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

/**
 * Les commandes à préparer : contenu exact (boîtes, chariot, variantes) et quatre étapes : reçue, en préparation,
 * prête, remise. Le journal en ajout seul fait foi. Plus de lots, de stock ni de propositions du moteur.
 */
@Service
public class KitchenService {

    private final EffectiveCatalog catalog;
    private final EventJournal journal;
    private final Clock clock;
    private final CarteService readyMeals;

    public KitchenService(EffectiveCatalog catalog, EventJournal journal, Clock clock, CarteService readyMeals) {
        this.catalog = catalog;
        this.journal = journal;
        this.clock = clock;
        this.readyMeals = readyMeals;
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
                        meal == null ? "FRAIS" : meal.storage(), c.path("variantLabel").asText(""),
                        c.path("onDemand").asBoolean(false)));
            }
        }
        int cartCount = cart.stream().mapToInt(CartLineView::quantity).sum();
        int portions = boxes.stream().flatMap(b -> b.items().stream()).mapToInt(ItemView::quantity).sum();
        return new OrderView(p.get("orderId").asText(), e.occurredAt(), mode,
                delivery ? "Livraison" : "À emporter", address, boxes.size(), portions, boxes,
                delivery ? "Prête · remettre au livreur" : "Prête · appeler le client",
                cart, cartCount, p.hasNonNull("phoneMasked") ? p.get("phoneMasked").asText() : "",
                p.hasNonNull("areaPosition") ? p.get("areaPosition").asText() : "",
                p.hasNonNull("position") ? p.get("position").asText() : "", step, STEP_LABEL.get(step),
                p.path("readyTomorrow").asBoolean(false), p.path("source").asText("SITE"));
    }

    private static List<ItemView> items(JsonNode array, Map<String, String> names) {
        List<ItemView> items = new ArrayList<>();
        if (array != null) {
            for (JsonNode it : array) {
                String id = it.get("portionId").asText();
                items.add(new ItemView(id, names.getOrDefault(id, id), it.get("quantity").asInt(), it.path("variantLabel").asText("")));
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
}
