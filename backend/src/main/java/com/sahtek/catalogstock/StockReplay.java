package com.sahtek.catalogstock;

import com.sahtek.catalogstock.CatalogProperties.PortionConfig;
import com.sahtek.catalogstock.StockSnapshot.Bac;
import com.sahtek.catalogstock.StockSnapshot.OpenBatch;
import com.sahtek.catalogstock.StockSnapshot.SalesSample;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reconstruction pure du stock depuis le journal (ADR 0002), sans base de données : testable seul.
 * Les commandes et les retraits consomment les bacs dans l'ordre d'arrivée (FIFO), sauf retrait d'un bac précis.
 */
public final class StockReplay {

    public static final String INITIAL_BAC_PREFIX = "initial-";

    private StockReplay() {}

    /** Bac en cours de rejeu : {@code remaining} diminue à chaque vente ou retrait. */
    private static final class MutableBac {
        final String bacId;
        final String portionId;
        final Instant readyAt;
        int remaining;
        /** Portions retirées par la cuisine (pas vendues) : ce que « Annuler » peut rendre. */
        int discarded;

        MutableBac(String bacId, String portionId, int remaining, Instant readyAt) {
            this.bacId = bacId;
            this.portionId = portionId;
            this.remaining = remaining;
            this.readyAt = readyAt;
        }
    }

    public static StockSnapshot replay(List<PortionConfig> portions, List<JournalEvent> events) {
        Map<String, Integer> inProgress = new LinkedHashMap<>();
        Map<String, List<SalesSample>> sales = new LinkedHashMap<>();
        Map<String, OpenBatch> open = new LinkedHashMap<>();
        Map<String, MutableBac> bacs = new LinkedHashMap<>();
        portions.forEach(p -> {
            inProgress.put(p.id(), 0);
            sales.put(p.id(), new ArrayList<>());
        });

        Instant first = events.isEmpty() ? null : events.get(0).occurredAt();
        // Stock d'ouverture : un bac par portion, âge compté depuis l'ouverture du service.
        for (PortionConfig p : portions) {
            if (p.initialStock() > 0) {
                bacs.put(INITIAL_BAC_PREFIX + p.id(), new MutableBac(INITIAL_BAC_PREFIX + p.id(), p.id(),
                        p.initialStock(), first));
            }
        }

        for (JournalEvent e : events) {
            var payload = e.payload();
            switch (e.type()) {
                case EventTypes.ORDER_PLACED -> payload.get("items").forEach(item -> {
                    String id = item.get("portionId").asText();
                    int quantity = item.get("quantity").asInt();
                    consumeFifo(bacs, id, quantity);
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
                    String bacId = payload.hasNonNull("batchId") ? payload.get("batchId").asText() : "ready-" + e.id();
                    bacs.put(bacId, new MutableBac(bacId, id, quantity, e.occurredAt()));
                    if (payload.hasNonNull("batchId") && open.remove(bacId) != null) {
                        inProgress.merge(id, -quantity, Integer::sum);
                    }
                }
                case EventTypes.STOCK_DISCARDED -> {
                    String id = payload.get("portionId").asText();
                    int quantity = payload.get("quantity").asInt();
                    if (payload.hasNonNull("bacId")) {
                        MutableBac bac = bacs.get(payload.get("bacId").asText());
                        if (bac != null) {
                            int taken = Math.min(quantity, bac.remaining);
                            bac.remaining -= taken;
                            bac.discarded += taken;
                        }
                    } else {
                        discardFifo(bacs, id, quantity);
                    }
                }
                case EventTypes.BATCH_CANCELLED -> {
                    String batchId = payload.get("batchId").asText();
                    OpenBatch cancelled = open.remove(batchId);
                    if (cancelled != null) {
                        inProgress.merge(cancelled.portionId(), -cancelled.quantity(), Integer::sum);
                    }
                }
                case EventTypes.BATCH_REOPENED -> {
                    String batchId = payload.get("batchId").asText();
                    MutableBac bac = bacs.remove(batchId);
                    if (bac != null) {
                        inProgress.merge(bac.portionId, bac.remaining, Integer::sum);
                        open.put(batchId, new OpenBatch(batchId, bac.portionId, bac.remaining, e.occurredAt()));
                    }
                }
                case EventTypes.STOCK_ADJUSTED -> adjust(bacs, payload.get("portionId").asText(),
                        payload.get("to").asInt(), e);
                case EventTypes.STOCK_RESTORED -> restore(bacs, payload.get("portionId").asText(),
                        payload.get("quantity").asInt(), payload.hasNonNull("bacId") ? payload.get("bacId").asText() : null);
                default -> { /* autres événements : sans effet sur le stock */ }
            }
        }

        Map<String, Integer> ready = new LinkedHashMap<>();
        portions.forEach(p -> ready.put(p.id(), 0));
        List<Bac> visible = new ArrayList<>();
        for (MutableBac b : bacs.values()) {
            if (b.remaining > 0) {
                ready.merge(b.portionId, b.remaining, Integer::sum);
                visible.add(new Bac(b.bacId, b.portionId, b.remaining, b.readyAt));
            }
        }
        return new StockSnapshot(ready, inProgress, List.copyOf(open.values()), sales, List.copyOf(visible), first);
    }

    /**
     * Recomptage : le total de la portion devient {@code target}. En plus, un bac frais ; en moins, on retire du bac le
     * plus ancien (comme une vente). Ce n'est ni une vente ni un retrait : rien à annuler, rien dans « Les plus vendus ».
     */
    private static void adjust(Map<String, MutableBac> bacs, String portionId, int target, JournalEvent e) {
        int current = bacs.values().stream().filter(b -> b.portionId.equals(portionId)).mapToInt(b -> b.remaining).sum();
        if (target > current) {
            String bacId = "adjust-" + e.id();
            bacs.put(bacId, new MutableBac(bacId, portionId, target - current, e.occurredAt()));
        } else if (target < current) {
            consumeFifo(bacs, portionId, current - target);
        }
    }

    /** Retrait par quantité : comme une vente (FIFO), mais on retient ce qui a été retiré pour pouvoir l'annuler. */
    private static void discardFifo(Map<String, MutableBac> bacs, String portionId, int quantity) {
        int left = quantity;
        for (MutableBac bac : bacs.values()) {
            if (left > 0 && bac.portionId.equals(portionId) && bac.remaining > 0) {
                int take = Math.min(left, bac.remaining);
                bac.remaining -= take;
                bac.discarded += take;
                left -= take;
            }
        }
    }

    /** Annule un retrait : rend les portions au bac précisé, sinon aux bacs retirés, dans l'ordre FIFO. */
    private static void restore(Map<String, MutableBac> bacs, String portionId, int quantity, String bacId) {
        int left = quantity;
        for (MutableBac bac : bacs.values()) {
            boolean target = bacId != null ? bac.bacId.equals(bacId) : bac.portionId.equals(portionId);
            if (left > 0 && target && bac.discarded > 0) {
                int give = Math.min(left, bac.discarded);
                bac.remaining += give;
                bac.discarded -= give;
                left -= give;
            }
        }
    }

    /** Consomme {@code quantity} portions de la portion, du bac le plus ancien au plus récent. */
    private static void consumeFifo(Map<String, MutableBac> bacs, String portionId, int quantity) {
        int left = quantity;
        Iterator<MutableBac> it = bacs.values().iterator();
        while (left > 0 && it.hasNext()) {
            MutableBac bac = it.next();
            if (bac.portionId.equals(portionId) && bac.remaining > 0) {
                int take = Math.min(left, bac.remaining);
                bac.remaining -= take;
                left -= take;
            }
        }
    }
}
