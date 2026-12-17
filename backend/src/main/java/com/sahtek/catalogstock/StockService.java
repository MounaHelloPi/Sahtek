package com.sahtek.catalogstock;

import com.fasterxml.jackson.databind.JsonNode;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.util.LinkedHashMap;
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

    /** Stock restant par portion. Réservé à la cuisine : ne jamais l'exposer au client (ADR 0010). */
    public Map<String, Integer> currentStock() {
        Map<String, Integer> stock = new LinkedHashMap<>();
        catalog.catalog().forEach(p -> stock.put(p.id(), p.initialStock()));
        for (JournalEvent e : journal.readAll()) {
            switch (e.type()) {
                case EventTypes.ORDER_PLACED ->
                        e.payload().get("items").forEach(item -> add(stock, item, -1));
                case EventTypes.BATCH_READY -> add(stock, e.payload(), +1);
                default -> { /* événement d'une autre tranche : ignoré */ }
            }
        }
        return stock;
    }

    private static void add(Map<String, Integer> stock, JsonNode node, int sign) {
        stock.merge(node.get("portionId").asText(), sign * node.get("quantity").asInt(), Integer::sum);
    }
}
