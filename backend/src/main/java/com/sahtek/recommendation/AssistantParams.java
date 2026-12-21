package com.sahtek.recommendation;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Réglages de l'assistant à règles (ADR 0013). Aucune valeur en dur : tout vient de
 * `sahtek.recommendation.assistant` (application.yml). Valeurs simulées, à valider.
 *
 * @param divergenceRatio écart relatif entre les ventes observées et le profil horaire au-delà duquel
 *                        l'assistant se fie aux ventes observées (0.5 = 50 %)
 */
@ConfigurationProperties(prefix = "sahtek.recommendation.assistant")
public record AssistantParams(double divergenceRatio) {

    public AssistantParams {
        if (divergenceRatio < 0) {
            throw new IllegalArgumentException("Le seuil d'écart de l'assistant doit être positif ou nul");
        }
    }
}
