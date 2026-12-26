package com.sahtek.orders;

import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.PortionClosures;
import com.sahtek.catalogstock.CarteService;
import com.sahtek.catalogstock.ReadyMealProperties;
import com.sahtek.catalogstock.StockService;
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
    private final StockService stock;
    private final PortionClosures closures;
    private final EffectiveCatalog catalog;
    private final CheckoutProperties checkoutFile;
    private final SettingsService settings;
    private final ReadyMealProperties readyMeals;
    private final CarteService carte;
    private final Clock clock;
    private final boolean cutoffEnabled;

    public OrderService(EventJournal journal, StockService stock, PortionClosures closures, EffectiveCatalog catalog,
                        CheckoutProperties checkoutFile, SettingsService settings, ReadyMealProperties readyMeals,
                        CarteService carte, Clock clock, @Value("${sahtek.checkout.order-cutoff-enabled:false}") boolean cutoffEnabled) {
        this.cutoffEnabled = cutoffEnabled;
        this.readyMeals = readyMeals;
        this.carte = carte;
        this.journal = journal;
        this.stock = stock;
        this.closures = closures;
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

    @Transactional
    public OrderConfirmation place(OrderRequest request) {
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
        Map<String, Integer> cart = mergedCart(request);
        if (boxes.isEmpty() && cart.isEmpty()) {
            throw new InvalidOrderException("La commande ne contient aucune portion");
        }
        if (cart.values().stream().mapToInt(Integer::intValue).sum() > readyMeals.maxItemsInCart()) {
            throw new InvalidOrderException("Un chariot est limité à " + readyMeals.maxItemsInCart()
                    + " articles. Pour plus, appelle le restaurant.");
        }
        for (String mealId : cart.keySet()) {
            var meal = carte.readyMeal(mealId);
            if (meal == null) {
                throw new InvalidOrderException("Plat inconnu : " + mealId);
            }
            if (!carte.orderable(mealId)) {
                throw new PortionUnavailableException(mealId);
            }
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

        // Le stock se joue sur le total par portion, toutes boîtes confondues.
        Map<String, Integer> wanted = new LinkedHashMap<>();
        boxes.forEach(b -> b.lines().forEach(l -> wanted.merge(l.portionId(), l.quantity(), Integer::sum)));
        Map<String, Integer> available = stock.currentStock();
        var closed = closures.current();
        for (var entry : wanted.entrySet()) {
            var portion = catalog.require(entry.getKey());
            if (closed.containsKey(portion.id()) || available.getOrDefault(portion.id(), 0) < entry.getValue()) {
                throw new PortionUnavailableException(portion.id());
            }
        }

        Pricing.Result price = Pricing.price(boxes, id -> catalog.require(id).price(), checkout.packagingPerBox(),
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
        journal.append(EventTypes.ORDER_PLACED, 1, Map.of(
                "orderId", orderId,
                "items", wanted.entrySet().stream()
                        .map(e -> Map.<String, Object>of("portionId", e.getKey(), "quantity", e.getValue())).toList(),
                "boxes", journalBoxes,
                "mode", mode.name(),
                "address", address,
                "cart", cart.entrySet().stream()
                        .map(e -> Map.<String, Object>of("mealId", e.getKey(), "quantity", e.getValue())).toList(),
                // Données personnelles : numéro masqué. Position : quartier (~1 km) et position exacte, pour la livraison
                // (Mouna, 24 déc.) ; le journal est interne, la position n'est lue que par la cuisine et l'admin.
                "phoneMasked", mask(phone),
                "areaPosition", hasPosition ? coarse(request.latitude(), request.longitude()) : "",
                "position", hasPosition ? exact(request.latitude(), request.longitude()) : "",
                "total", total));
        int minutes = mode == Mode.DELIVERY ? checkout.deliveryEstimateMinutes() : checkout.pickupEstimateMinutes();
        return new OrderConfirmation(orderId, total, clock.instant(), mode, address, minutes,
                deliveryTotal, summaries, cartSummary);
    }

    /** Plats du chariot, fusionnés par identifiant. */
    private static Map<String, Integer> mergedCart(OrderRequest request) {
        Map<String, Integer> merged = new LinkedHashMap<>();
        if (request.cart() != null) {
            request.cart().forEach(i -> merged.merge(i.mealId(), i.quantity(), Integer::sum));
        }
        return merged;
    }

    /** Prix du chariot en millimes, comme {@link Pricing} : pas d'emballage, livraison éventuelle une fois. */
    private OrderConfirmation.CartSummary priceCart(Map<String, Integer> cart, BigDecimal delivery) {
        List<OrderConfirmation.CartLine> lines = new ArrayList<>();
        long items = 0;
        for (var entry : cart.entrySet()) {
            var meal = carte.readyMeal(entry.getKey());
            long line = meal.price().movePointRight(3).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                    * entry.getValue();
            items += line;
            lines.add(new OrderConfirmation.CartLine(meal.id(), meal.name(), entry.getValue(),
                    BigDecimal.valueOf(line, 3)));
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
            Map<String, Integer> merged = new LinkedHashMap<>();
            if (box.items() != null) {
                box.items().forEach(i -> merged.merge(i.portionId(), i.quantity(), Integer::sum));
            }
            if (!merged.isEmpty()) {
                boxes.add(new Pricing.Box(box.name() == null ? "" : box.name().trim(),
                        merged.entrySet().stream().map(e -> new Pricing.Line(e.getKey(), e.getValue())).toList()));
            }
        }
        return boxes;
    }

    private static List<Map<String, Object>> itemsOf(Pricing.Box box) {
        return box.lines().stream()
                .map(l -> Map.<String, Object>of("portionId", l.portionId(), "quantity", l.quantity())).toList();
    }
}
