package com.sahtek.orders;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.StockService;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import java.math.BigDecimal;
import java.time.Clock;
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
    private final CatalogProperties catalog;
    private final Clock clock;

    public OrderService(EventJournal journal, StockService stock, CatalogProperties catalog, Clock clock) {
        this.journal = journal;
        this.stock = stock;
        this.catalog = catalog;
        this.clock = clock;
    }

    @Transactional
    public OrderConfirmation place(OrderRequest request) {
        journal.lockForWrite();

        Map<String, Integer> wanted = new LinkedHashMap<>();
        request.items().forEach(i -> wanted.merge(i.portionId(), i.quantity(), Integer::sum));

        Map<String, Integer> available = stock.currentStock();
        BigDecimal total = BigDecimal.ZERO;
        for (var entry : wanted.entrySet()) {
            var portion = catalog.require(entry.getKey());
            if (available.getOrDefault(portion.id(), 0) < entry.getValue()) {
                throw new PortionUnavailableException(portion.id());
            }
            total = total.add(portion.price().multiply(BigDecimal.valueOf(entry.getValue())));
        }

        String orderId = UUID.randomUUID().toString();
        List<Map<String, Object>> items = wanted.entrySet().stream()
                .map(e -> Map.<String, Object>of("portionId", e.getKey(), "quantity", e.getValue()))
                .toList();
        journal.append(EventTypes.ORDER_PLACED, 1, Map.of("orderId", orderId, "items", items));
        return new OrderConfirmation(orderId, total, clock.instant());
    }
}
