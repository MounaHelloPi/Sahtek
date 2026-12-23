package com.sahtek.simulator;

/**
 * Métriques d'une simulation (SPEC § 8). {@code ruptureMinutes} compte les minutes-portions où une portion
 * est à zéro en vitrine. {@code surplusAtEnd} est le stock prêt en fin de service et {@code averageStock} le
 * stock prêt moyen par minute, toutes portions confondues : des indicateurs de surproduction.
 *
 * <p>Gaspillage (portions jetées, seulement pour les portions que le scénario vend) : {@code wasteExpired} =
 * jetées en cours de service parce que leur durée de qualité en vitrine est dépassée ; {@code leftoverAtEnd} =
 * restes à la fermeture (hypothèse : tout reste est jeté). Attente au grill : {@code grillWaitMinutes} = minutes
 * cumulées que les lots ont attendu une place libre, {@code delayedBatches} = lots qui ont attendu, {@code
 * maxGrillWait} = la plus longue attente d'un lot.
 */
public record Metrics(Mode mode, long seed, int demanded, int sold, int unmet, int ruptureEvents,
                      int ruptureMinutes, int batches, int produced, int surplusAtEnd, double averageStock,
                      int wasteExpired, int leftoverAtEnd, int grillWaitMinutes, int delayedBatches,
                      int maxGrillWait) {

    public int wasted() {
        return wasteExpired + leftoverAtEnd;
    }
}
