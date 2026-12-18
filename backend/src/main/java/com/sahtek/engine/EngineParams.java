package com.sahtek.engine;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Paramètres globaux de la politique « rythme », en configuration (CLAUDE.md règle 4). Valeurs simulées, à valider.
 *
 * @param rateWindowMinutes    fenêtre de la moyenne glissante du rythme
 * @param rateMinWindowMinutes plancher de la fenêtre en début de service : tant que moins de temps s'est écoulé
 *                             que la fenêtre, on divise par le temps écoulé, sans descendre sous ce plancher
 *                             (une valeur égale ou supérieure à la fenêtre désactive cette correction)
 */
@ConfigurationProperties(prefix = "sahtek.engine")
public record EngineParams(int rateWindowMinutes, int rateMinWindowMinutes, int safetyMarginMinutes,
                           int batchHorizonMinutes) {
    public EngineParams {
        if (rateWindowMinutes <= 0 || rateMinWindowMinutes <= 0 || safetyMarginMinutes < 0
                || batchHorizonMinutes <= 0) {
            throw new IllegalArgumentException("Paramètres du moteur invalides");
        }
    }

    public EngineParams with(int rateWindowMinutes, int rateMinWindowMinutes, int safetyMarginMinutes) {
        return new EngineParams(rateWindowMinutes, rateMinWindowMinutes, safetyMarginMinutes, batchHorizonMinutes);
    }
}
