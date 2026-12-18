package com.sahtek.catalogstock;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Vue du stock reconstruite depuis le journal (ADR 0002). Réservée à la cuisine et au moteur : jamais
 * exposée au client (ADR 0010).
 *
 * @param ready      portions prêtes à vendre par portion
 * @param inProgress portions en cuisson par portion (lots lancés, pas encore prêts)
 * @param firstEventAt date du premier événement du journal, {@code null} si le journal est vide
 */
public record StockSnapshot(Map<String, Integer> ready, Map<String, Integer> inProgress,
                            List<OpenBatch> openBatches, Map<String, List<SalesSample>> sales,
                            Instant firstEventAt) {

    public record OpenBatch(String batchId, String portionId, int quantity, Instant startedAt) {}

    public record SalesSample(Instant at, int quantity) {}
}
