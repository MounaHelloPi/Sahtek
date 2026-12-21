package com.sahtek.recommendation;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Plafonds du chat de Sami (FR-35, docs/sami-regles-proposition.md). Aucune valeur en dur :
 * `sahtek.recommendation.sami` dans application.yml.
 *
 * @param maxBoxes          nombre maximal de boîtes créées en une phrase
 * @param maxItemsPerSentence nombre maximal de portions (quantités comprises) en une phrase
 */
@ConfigurationProperties(prefix = "sahtek.recommendation.sami")
public record SamiProperties(int maxBoxes, int maxItemsPerSentence) {

    public SamiProperties {
        if (maxBoxes <= 0 || maxItemsPerSentence <= 0) {
            throw new IllegalArgumentException("Les plafonds de Sami doivent être strictement positifs");
        }
    }
}
