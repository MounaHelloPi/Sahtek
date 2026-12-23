package com.sahtek.orders;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.PortionClosures;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final EventJournal journal;
    private final StockService stock;
    private final PortionClosures closures;
    private final CatalogProperties catalog;
    private final CheckoutProperties checkoutFile;
    private final SettingsService settings;
    private final Clock clock;

    public OrderService(EventJournal journal, StockService stock, PortionClosures closures, CatalogProperties catalog,
                        CheckoutProperties checkoutFile, SettingsService settings, Clock clock) {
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

    /** Heure limite (FR-5) : comparée à l'heure locale du fuseau configuré, avec l'horloge injectée. */
    public boolean ordersOpen() {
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
        if (mode == Mode.DELIVERY && address.isEmpty()) {
            throw new InvalidOrderException("Indique où livrer");
        }
        List<Pricing.Box> boxes = filledBoxes(request);
        if (boxes.isEmpty()) {
            throw new InvalidOrderException("La commande ne contient aucune portion");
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
                "total", price.total()));
        int minutes = mode == Mode.DELIVERY ? checkout.deliveryEstimateMinutes() : checkout.pickupEstimateMinutes();
        return new OrderConfirmation(orderId, price.total(), clock.instant(), mode, address, minutes,
                price.deliveryTotal(), summaries);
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
