package com.sahtek.catalogstock;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.catalogstock.CatalogProperties.PortionConfig;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

/** Rejeu pur du stock : FIFO, bacs, retraits. Sans base de données. */
class StockReplayTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Instant T0 = Instant.parse("2027-01-04T11:00:00Z");

    private static PortionConfig portion(String id, int initialStock) {
        return new PortionConfig(id, id, "PROTEIN", BigDecimal.ONE, initialStock, 2, 5, 8, 5, 30, 3,
                Map.of(), "GRAM", 120, null, null);
    }

    private static JournalEvent event(long id, String type, Instant at, String json) {
        return new JournalEvent(id, type, 1, at, JSON.readTree(json));
    }

    private static JournalEvent order(long id, Instant at, String portionId, int quantity) {
        return event(id, EventTypes.ORDER_PLACED, at,
                "{\"items\":[{\"portionId\":\"%s\",\"quantity\":%d}]}".formatted(portionId, quantity));
    }

    private static JournalEvent ready(long id, Instant at, String batchId, String portionId, int quantity) {
        return event(id, EventTypes.BATCH_READY, at,
                "{\"batchId\":\"%s\",\"portionId\":\"%s\",\"quantity\":%d}".formatted(batchId, portionId, quantity));
    }

    @Test
    void lesVentesConsommentLeStockDOuvertureEtLeStockEstLaSommeDesBacs() {
        var snap = StockReplay.replay(List.of(portion("escalope", 10)),
                List.of(order(1, T0, "escalope", 3)));

        assertThat(snap.ready()).containsEntry("escalope", 7);
        assertThat(snap.bacs()).singleElement().satisfies(b -> {
            assertThat(b.bacId()).isEqualTo("initial-escalope");
            assertThat(b.remaining()).isEqualTo(7);
            assertThat(b.readyAt()).isEqualTo(T0); // âge compté depuis le premier événement du journal
        });
    }

    @Test
    void lesVentesPrennentLesBacsLesPlusAnciensEnPremier() {
        Instant t1 = T0.plusSeconds(600);
        var snap = StockReplay.replay(List.of(portion("escalope", 4)), List.of(
                ready(1, t1, "lot-1", "escalope", 6),
                order(2, t1.plusSeconds(60), "escalope", 6)));

        // 4 du stock d'ouverture puis 2 du lot-1 : il reste 4 dans le lot-1.
        assertThat(snap.ready()).containsEntry("escalope", 4);
        assertThat(snap.bacs()).hasSize(1);
        assertThat(snap.bacs().get(0).bacId()).isEqualTo("lot-1");
        assertThat(snap.bacs().get(0).remaining()).isEqualTo(4);
    }

    @Test
    void unLotLancéNeCompteDansLeStockQuÀsaFinDeCuisson() {
        var snap = StockReplay.replay(List.of(portion("escalope", 0)), List.of(
                event(1, EventTypes.BATCH_STARTED, T0,
                        "{\"batchId\":\"lot-1\",\"portionId\":\"escalope\",\"quantity\":12}")));

        assertThat(snap.ready()).containsEntry("escalope", 0);
        assertThat(snap.inProgress()).containsEntry("escalope", 12);
        assertThat(snap.openBatches()).singleElement().satisfies(b -> assertThat(b.batchId()).isEqualTo("lot-1"));
        assertThat(snap.bacs()).isEmpty();
    }

    @Test
    void leRetraitDUneQuantitéConsommeLesBacsLesPlusAnciens() {
        var snap = StockReplay.replay(List.of(portion("escalope", 5)), List.of(
                event(1, EventTypes.STOCK_DISCARDED, T0.plusSeconds(60),
                        "{\"portionId\":\"escalope\",\"quantity\":3}")));

        assertThat(snap.ready()).containsEntry("escalope", 2);
        assertThat(snap.bacs()).singleElement().satisfies(b -> assertThat(b.remaining()).isEqualTo(2));
    }

    @Test
    void leRetraitDUnBacEntierLeFaitDisparaîtreDeLaVitrine() {
        var snap = StockReplay.replay(List.of(portion("escalope", 5)), List.of(
                ready(1, T0, "lot-1", "escalope", 4),
                event(2, EventTypes.STOCK_DISCARDED, T0.plusSeconds(3600),
                        "{\"portionId\":\"escalope\",\"quantity\":4,\"bacId\":\"lot-1\"}")));

        assertThat(snap.ready()).containsEntry("escalope", 5); // le stock d'ouverture reste
        assertThat(snap.bacs()).extracting(StockSnapshot.Bac::bacId).containsExactly("initial-escalope");
    }

    @Test
    void lesEvenementsSansEffetSurLeStockNeLeModifientPas() {
        var snap = StockReplay.replay(List.of(portion("escalope", 5)), List.of(
                event(1, EventTypes.ORDER_READY, T0, "{\"orderId\":\"o-1\"}")));

        assertThat(snap.ready()).containsEntry("escalope", 5);
    }
}
