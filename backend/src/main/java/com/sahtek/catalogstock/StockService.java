package com.sahtek.catalogstock;

import com.sahtek.journal.EventJournal;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Le stock n'est jamais stocké : il est reconstruit depuis le journal (ADR 0002). Le rejeu est dans {@link StockReplay}. */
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
        return StockReplay.replay(catalog.catalog(), journal.readAll());
    }
}
