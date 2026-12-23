package com.sahtek.recommendation;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Repli LLM de Sami (ADR 0019 § 6, ADR 0023). Aucun appel tant que `sahtek.recommendation.provider.kind` vaut NONE.
 * Valeurs en configuration (règle 4), HYPOTHÈSES à régler avec le simulateur (règle 5).
 *
 * @param maxCallsPerSession plafond d'appels par session et par 24 h
 * @param maxWordsPerCall    mots inconnus envoyés au plus dans un appel
 * @param cacheSize          entrées du cache exact
 * @param cacheTtl           durée de vie d'une entrée du cache
 * @param promptVersion      version du prompt : change la clé du cache quand on modifie la consigne
 * @param confidence         confiance d'une suggestion du LLM : elle reste une question au client
 */
@ConfigurationProperties(prefix = "sahtek.recommendation.sami.llm")
public record SamiLlmProperties(int maxCallsPerSession, int maxWordsPerCall, int cacheSize, Duration cacheTtl,
                                int promptVersion, double confidence) {

    public SamiLlmProperties {
        if (maxCallsPerSession <= 0 || maxWordsPerCall <= 0 || cacheSize <= 0 || cacheTtl == null
                || cacheTtl.isNegative() || cacheTtl.isZero() || confidence <= 0 || confidence > 1) {
            throw new IllegalArgumentException("Repli LLM de Sami : plafonds, cache et confiance invalides");
        }
    }

    public static SamiLlmProperties defaults() {
        return new SamiLlmProperties(2, 3, 500, Duration.ofHours(24), 1, 0.60);
    }
}
