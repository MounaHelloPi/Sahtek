package com.sahtek.engine;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Paramètres globaux du moteur, en configuration (CLAUDE.md règle 4). Valeurs simulées, à valider. */
@ConfigurationProperties(prefix = "sahtek.engine")
public record EngineParams(int rateWindowMinutes, int safetyMarginMinutes, int batchHorizonMinutes) {
    public EngineParams {
        if (rateWindowMinutes <= 0 || safetyMarginMinutes < 0 || batchHorizonMinutes <= 0) {
            throw new IllegalArgumentException("Paramètres du moteur invalides");
        }
    }
}
