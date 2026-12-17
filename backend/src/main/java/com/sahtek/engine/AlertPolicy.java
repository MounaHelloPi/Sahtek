package com.sahtek.engine;

import java.util.Optional;

/**
 * Politique d'alerte du moteur (FR-8). Alerte quand le temps avant rupture est inférieur ou égal au délai
 * de production plus la marge, et qu'aucun lot en cours ne couvre le besoin. Calcul pur.
 */
public final class AlertPolicy {

    public record Alert(AlertLevel level, double minutesUntilRupture, int suggestedBatch) {}

    private AlertPolicy() {}

    /**
     * @param remaining  portions prêtes à vendre
     * @param inProgress portions en cours de cuisson (lots lancés, pas encore prêts)
     */
    public static Optional<Alert> evaluate(int remaining, double ratePerMinute, int inProgress,
                                           PortionParams portion, EngineParams params) {
        // Un lot en cours couvre le besoin s'il fournit au moins ce que l'horizon demande : pas de 2e alerte (FR-13).
        if (inProgress > 0 && inProgress >= BatchSizer.need(ratePerMinute, params.batchHorizonMinutes())) {
            return Optional.empty();
        }
        double minutes = RuptureForecast.minutesUntilRupture(remaining, ratePerMinute);
        AlertLevel level;
        if (remaining <= 0) {
            level = AlertLevel.OUT;
        } else if (minutes <= portion.productionDelayMinutes()) {
            level = AlertLevel.URGENT;
        } else if (minutes <= portion.productionDelayMinutes() + params.safetyMarginMinutes()) {
            level = AlertLevel.SOON;
        } else {
            return Optional.empty();
        }
        return Optional.of(new Alert(level, minutes,
                BatchSizer.size(ratePerMinute, params.batchHorizonMinutes(), portion)));
    }
}
