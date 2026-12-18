package com.sahtek.catalogstock;

import com.fasterxml.jackson.databind.JsonNode;
import com.sahtek.catalogstock.StockSnapshot.OpenBatch;
import com.sahtek.catalogstock.StockSnapshot.SalesSample;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Le stock n'est jamais stocké : il est reconstruit depuis le journal (ADR 0002). */
@Service
public class StockService {

    private final EventJournal journal;
    private final CatalogProperties catalog;

    public StockService(EventJournal journal, CatalogProperties catalog) {
        this.journal = journal;
        this.catalog = catalog;
    }

    /** Stock prêt à vendre par portion. Réservé à la cuisine : ne jamais l'exposer au client (ADR 0010). */
    public Map<String, Integer> currentStock() {
        return snapshot().ready();
    }

    public StockSnapshot snapshot() {
        Map<String, Integer> ready = new LinkedHashMap<>();
        Map<String, Integer> inProgress = new LinkedHashMap<>();
        Map<String, List<SalesSample>> sales = new LinkedHashMap<>();
        Map<String, OpenBatch> open = new LinkedHashMap<>();
        catalog.catalog().forEach(p -> {
            ready.put(p.id(), p.initialStock());
            inProgress.put(p.id(), 0);
            sales.put(p.id(), new ArrayList<>());
        });

        Instant first = null;
        for (JournalEvent e : journal.readAll()) {
            if (first == null) {
                first = e.occurredAt();
            }
            JsonNode payload = e.payload();
            switch (e.type()) {
                case EventTypes.ORDER_PLACED -> payload.get("items").forEach(item -> {
                    String id = item.get("portionId").asText();
                    int quantity = item.get("quantity").asInt();
                    ready.merge(id, -quantity, Integer::sum);
                    sales.computeIfAbsent(id, k -> new ArrayList<>()).add(new SalesSample(e.occurredAt(), quantity));
                });
                case EventTypes.BATCH_STARTED -> {
                    String id = payload.get("portionId").asText();
                    int quantity = payload.get("quantity").asInt();
                    inProgress.merge(id, quantity, Integer::sum);
                    String batchId = payload.get("batchId").asText();
                    open.put(batchId, new OpenBatch(batchId, id, quantity, e.occurredAt()));
                }
                case EventTypes.BATCH_READY -> {
                    String id = payload.get("portionId").asText();
                    int quantity = payload.get("quantity").asInt();
                    ready.merge(id, quantity, Integer::sum);
                    if (payload.hasNonNull("batchId") && open.remove(payload.get("batchId").asText()) != null) {
                        inProgress.merge(id, -quantity, Integer::sum);
                    }
                }
                default -> { /* événement d'une autre tranche : ignoré */ }
            }
        }
        return new StockSnapshot(ready, inProgress, List.copyOf(open.values()), sales, first);
    }
}
