package com.sahtek.catalogstock;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Vue du stock reconstruite depuis le journal (ADR 0002). Réservée à la cuisine et au moteur : jamais
 * exposée au client (ADR 0010).
 *
 * @param ready      portions prêtes à vendre par portion (= somme des bacs restants)
 * @param inProgress portions en cuisson par portion (lots lancés, pas encore prêts)
 * @param bacs       bacs de stock prêt, du plus ancien au plus récent (FIFO) ; un bac vide n'est pas listé
 * @param firstEventAt date du premier événement du journal, {@code null} si le journal est vide
 */
public record StockSnapshot(Map<String, Integer> ready, Map<String, Integer> inProgress,
                            List<OpenBatch> openBatches, Map<String, List<SalesSample>> sales,
                            List<Bac> bacs, Instant firstEventAt) {

    public record OpenBatch(String batchId, String portionId, int quantity, Instant startedAt) {}

    public record SalesSample(Instant at, int quantity) {}

    /**
     * Un bac = un lot prêt (ou le stock d'ouverture) qui se consomme dans l'ordre d'arrivée (FIFO).
     *
     * @param bacId    identifiant stable : l'identifiant du lot, ou {@code initial-<portionId>} pour le stock d'ouverture
     * @param readyAt  moment où le bac est prêt (premier événement du journal pour le stock d'ouverture),
     *                 {@code null} si inconnu : l'âge n'est alors pas suivi
     */
    public record Bac(String bacId, String portionId, int remaining, Instant readyAt) {}
}
