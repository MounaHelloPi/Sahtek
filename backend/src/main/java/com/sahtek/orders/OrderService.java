package com.sahtek.orders;

import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.CarteService;
import com.sahtek.catalogstock.ReadyMealProperties;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.orders.OrderConfirmation.BoxSummary;
import com.sahtek.settings.SettingKeys;
import com.sahtek.settings.SettingsService;
import com.sahtek.orders.OrderRequest.Mode;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final EventJournal journal;
    private final EffectiveCatalog catalog;
    private final CheckoutProperties checkoutFile;
    private final SettingsService settings;
    private final ReadyMealProperties readyMeals;
    private final CarteService carte;
    private final Clock clock;
    private final boolean cutoffEnabled;

    public OrderService(EventJournal journal, EffectiveCatalog catalog,
                        CheckoutProperties checkoutFile, SettingsService settings, ReadyMealProperties readyMeals,
                        CarteService carte, Clock clock, @Value("${sahtek.checkout.order-cutoff-enabled:false}") boolean cutoffEnabled) {
        this.cutoffEnabled = cutoffEnabled;
        this.readyMeals = readyMeals;
        this.carte = carte;
        this.journal = journal;
        this.catalog = catalog;
        this.checkoutFile = checkoutFile;
        this.settings = settings;
        this.clock = clock;
    }

    /** Tarifs, délais et heure limite en vigueur : fichier, surchargé par les réglages à chaud. */
    private CheckoutProperties checkout() {
        return checkoutFile.live(settings);
    }

    /** Heure limite (FR-5), seulement si {@code sahtek.checkout.order-cutoff-enabled} est vrai : comparée à l'heure locale du fuseau configuré, avec l'horloge injectée. */
    public boolean ordersOpen() {
        if (!cutoffEnabled) {
            return true; // limite désactivée par réglage (démo : on peut commander à toute heure)
        }
        CheckoutProperties checkout = checkout();
        return clock.instant().atZone(checkout.timeZone()).toLocalTime().isBefore(checkout.orderCutoff());
    }

    public CheckoutSettings settings() {
        return CheckoutSettings.of(checkout(), ordersOpen(), settings.value(SettingKeys.RESTAURANT_PHONE));
    }

    /** Origine d'une commande : le site du client, ou la saisie par téléphone en cuisine. */
    public static final String SOURCE_SITE = "SITE";
    public static final String SOURCE_PHONE = "PHONE";

    public OrderConfirmation place(OrderRequest request) {
        return place(request, SOURCE_SITE);
    }

    /** Même chemin et mêmes contrôles pour toutes les origines ; {@code source} est seulement écrite au journal. */
    @Transactional
    public OrderConfirmation place(OrderRequest request, String source) {
        if (!ordersOpen()) {
            throw new OrdersClosedException(settings().orderCutoff());
        }
        CheckoutProperties checkout = checkout();
        Mode mode = request.mode() == null ? Mode.PICKUP : request.mode();
        String address = request.address() == null ? "" : request.address().trim();
        boolean hasPosition = request.latitude() != null && request.longitude() != null;
        if (mode == Mode.DELIVERY && address.isEmpty() && !hasPosition) {
            throw new InvalidOrderException("Indique où livrer");
        }
        String phone = normalizePhone(request.phone());
        if (mode == Mode.DELIVERY && phone == null) {
            throw new InvalidOrderException("Indique un numéro de téléphone : le livreur t’appelle à l’arrivée");
        }
        List<Pricing.Box> boxes = filledBoxes(request);
        Map<Key, Integer> cart = mergedCart(request);
        if (boxes.isEmpty() && cart.isEmpty()) {
            throw new InvalidOrderException("La commande ne contient aucune portion");
        }
        if (cart.values().stream().mapToInt(Integer::intValue).sum() > readyMeals.maxItemsInCart()) {
            throw new InvalidOrderException("Un chariot est limité à " + readyMeals.maxItemsInCart()
                    + " articles. Pour plus, appelle le restaurant.");
        }
        boolean readyTomorrow = false;
        for (Key key : cart.keySet()) {
            var meal = carte.readyMeal(key.id());
            if (meal == null) {
                throw new InvalidOrderException("Plat inconnu : " + key.id());
            }
            if (!carte.orderable(key.id())) {
                throw new PortionUnavailableException(key.id());
            }
            var chosen = carte.choose(carte.shopOfMeal(key.id()), key.id(), key.variantId());
            if (chosen == null) {
                throw new InvalidOrderException("Choix indisponible pour : " + meal.name());
            }
            readyTomorrow |= chosen.onDemand();
        }

        if (boxes.size() > checkout.maxBoxesPerOrder()) {
            throw new InvalidOrderException("Une commande est limitée à " + checkout.maxBoxesPerOrder()
                    + " boîtes. Pour plus, appelle le restaurant.");
        }
        for (var box : boxes) {
            if (box.lines().stream().mapToInt(Pricing.Line::quantity).sum() > checkout.maxItemsPerBox()) {
                throw new InvalidOrderException("Une boîte est limitée à " + checkout.maxItemsPerBox()
                        + " éléments.");
            }
        }

        journal.lockForWrite();

        // La disponibilité se joue sur le catalogue (état réglé à la main), plus sur un stock de lots.
        Map<String, Integer> wanted = new LinkedHashMap<>();
        boxes.forEach(b -> b.lines().forEach(l -> wanted.merge(l.portionId(), l.quantity(), Integer::sum)));
        for (var entry : wanted.entrySet()) {
            var portion = catalog.require(entry.getKey());
            if (!carte.cuitesOrderable(portion.id())) {
                throw new PortionUnavailableException(portion.id());
            }
        }
        for (var box : boxes) {
            for (var line : box.lines()) {
                var chosen = carte.choose(CarteService.CUITES, line.portionId(), line.variantId());
                if (chosen == null) {
                    throw new InvalidOrderException("Choix indisponible pour : " + catalog.require(line.portionId()).name());
                }
                readyTomorrow |= chosen.onDemand();
            }
        }

        Pricing.Result price = Pricing.price(boxes, line -> {
            var chosen = carte.choose(CarteService.CUITES, line.portionId(), line.variantId());
            return chosen.price() != null ? chosen.price() : catalog.require(line.portionId()).price();
        }, checkout.packagingPerBox(),
                checkout.deliveryFee(), mode == Mode.DELIVERY);
        // Livraison facturée une seule fois : portée par les boîtes, ou par le chariot s'il n'y a aucune boîte.
        boolean cartCarriesDelivery = boxes.isEmpty() && mode == Mode.DELIVERY;
        OrderConfirmation.CartSummary cartSummary = cart.isEmpty() ? null
                : priceCart(cart, cartCarriesDelivery ? checkout.deliveryFee() : BigDecimal.ZERO);
        BigDecimal total = cartSummary == null ? price.total() : price.total().add(cartSummary.subtotal());
        BigDecimal deliveryTotal = cartCarriesDelivery ? checkout.deliveryFee() : price.deliveryTotal();
        List<BoxSummary> summaries = new ArrayList<>();
        List<Map<String, Object>> journalBoxes = new ArrayList<>();
        for (int i = 0; i < boxes.size(); i++) {
            var p = price.boxes().get(i);
            summaries.add(new BoxSummary(p.name(), p.portions(), p.packaging(), p.delivery(), p.subtotal()));
            journalBoxes.add(Map.of("name", p.name(), "items", itemsOf(boxes.get(i)), "subtotal", p.subtotal()));
        }

        String orderId = UUID.randomUUID().toString();
        // « items » (total par portion) reste la seule donnée lue pour reconstruire le stock.
        Map<String, Object> placed = new LinkedHashMap<>();
        placed.put("orderId", orderId);
        placed.put("source", source);
        placed.put("items", wanted.entrySet().stream()
                .map(e -> Map.<String, Object>of("portionId", e.getKey(), "quantity", e.getValue())).toList());
        placed.put("boxes", journalBoxes);
        placed.put("mode", mode.name());
        placed.put("address", address);
        placed.put("cart", cart.entrySet().stream().map(e -> cartLine(e.getKey(), e.getValue())).toList());
        // Une ligne sur commande rend toute la commande « prête demain » (affiché au client avant de valider).
        placed.put("readyTomorrow", readyTomorrow);
        // Données personnelles : numéro masqué. Position : quartier (~1 km) et position exacte, pour la livraison
        // (Mouna, 24 déc.) ; le journal est interne, la position n'est lue que par la cuisine et l'admin.
        placed.put("phoneMasked", mask(phone));
        placed.put("areaPosition", hasPosition ? coarse(request.latitude(), request.longitude()) : "");
        placed.put("position", hasPosition ? exact(request.latitude(), request.longitude()) : "");
        placed.put("total", total);
        journal.append(EventTypes.ORDER_PLACED, 1, placed);
        int minutes = mode == Mode.DELIVERY ? checkout.deliveryEstimateMinutes() : checkout.pickupEstimateMinutes();
        return new OrderConfirmation(orderId, total, clock.instant(), mode, address, minutes,
                deliveryTotal, summaries, cartSummary, readyTomorrow);
    }

    /** Ligne de chariot du journal : la variante n'y figure que si le client en a choisi une. */
    private Map<String, Object> cartLine(Key key, int quantity) {
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("mealId", key.id());
        line.put("quantity", quantity);
        var chosen = carte.choose(carte.shopOfMeal(key.id()), key.id(), key.variantId());
        if (chosen != null && chosen.variantId() != null) {
            line.put("variantId", chosen.variantId());
            line.put("variantLabel", chosen.label());
            line.put("onDemand", chosen.onDemand());
        }
        return line;
    }

    /** Un produit et, s'il en a, la variante choisie (vide = la variante principale). */
    private record Key(String id, String variantId) {}

    /** Plats du chariot, fusionnés par identifiant. */
    private static Map<Key, Integer> mergedCart(OrderRequest request) {
        Map<Key, Integer> merged = new LinkedHashMap<>();
        if (request.cart() != null) {
            request.cart().forEach(i -> merged.merge(new Key(i.mealId(), blankToNull(i.variantId())), i.quantity(), Integer::sum));
        }
        return merged;
    }

    /** Prix du chariot en millimes, comme {@link Pricing} : pas d'emballage, livraison éventuelle une fois. */
    private OrderConfirmation.CartSummary priceCart(Map<Key, Integer> cart, BigDecimal delivery) {
        List<OrderConfirmation.CartLine> lines = new ArrayList<>();
        long items = 0;
        for (var entry : cart.entrySet()) {
            var meal = carte.readyMeal(entry.getKey().id());
            var chosen = carte.choose(carte.shopOfMeal(meal.id()), meal.id(), entry.getKey().variantId());
            long line = chosen.price().movePointRight(3).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                    * entry.getValue();
            items += line;
            lines.add(new OrderConfirmation.CartLine(meal.id(), meal.name(), entry.getValue(),
                    BigDecimal.valueOf(line, 3), chosen.label()));
        }
        long deliveryMillimes = delivery.movePointRight(3).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
        return new OrderConfirmation.CartSummary(List.copyOf(lines), BigDecimal.valueOf(items, 3),
                BigDecimal.valueOf(deliveryMillimes, 3), BigDecimal.valueOf(items + deliveryMillimes, 3));
    }

    /** Numéro tunisien à 8 chiffres, avec ou sans indicatif ; {@code null} s'il est absent. */
    static String normalizePhone(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String digits = raw.replaceAll("[\\s.\\-()]", "");
        if (digits.startsWith("+216")) {
            digits = digits.substring(4);
        } else if (digits.startsWith("00216")) {
            digits = digits.substring(5);
        }
        if (!digits.matches("\\d{8}")) {
            throw new InvalidOrderException("Le numéro de téléphone doit avoir 8 chiffres (ex. 20 123 456)");
        }
        return digits;
    }

    private static String mask(String phone) {
        return phone == null ? "" : "••••••" + phone.substring(6);
    }

    private static String exact(double latitude, double longitude) {
        return String.format(java.util.Locale.ROOT, "%.5f,%.5f", latitude, longitude);
    }

    private static String coarse(double latitude, double longitude) {
        return String.format(java.util.Locale.ROOT, "%.2f,%.2f", latitude, longitude);
    }

    /** Boîtes à facturer : celles qui contiennent au moins une portion (les vides sont écartées). */
    private static List<Pricing.Box> filledBoxes(OrderRequest request) {
        List<OrderRequest.BoxRequest> requested = request.boxes() != null
                ? request.boxes()
                : List.of(new OrderRequest.BoxRequest("", request.items()));
        List<Pricing.Box> boxes = new ArrayList<>();
        for (var box : requested) {
            Map<Key, Integer> merged = new LinkedHashMap<>();
            if (box.items() != null) {
                box.items().forEach(i -> merged.merge(new Key(i.portionId(), blankToNull(i.variantId())), i.quantity(), Integer::sum));
            }
            if (!merged.isEmpty()) {
                boxes.add(new Pricing.Box(box.name() == null ? "" : box.name().trim(),
                        merged.entrySet().stream().map(e -> new Pricing.Line(e.getKey().id(), e.getValue(), e.getKey().variantId())).toList()));
            }
        }
        return boxes;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private List<Map<String, Object>> itemsOf(Pricing.Box box) {
        return box.lines().stream().map(l -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("portionId", l.portionId());
            m.put("quantity", l.quantity());
            var chosen = carte.choose(CarteService.CUITES, l.portionId(), l.variantId());
            if (chosen != null && chosen.variantId() != null) {
                m.put("variantId", chosen.variantId());
                m.put("variantLabel", chosen.label());
                m.put("onDemand", chosen.onDemand());
            }
            return m;
        }).toList();
    }
}
