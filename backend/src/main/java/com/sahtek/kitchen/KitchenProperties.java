package com.sahtek.kitchen;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Réglages de la cuisine, lus dans la configuration (CLAUDE.md règle 4). Valeurs SIMULÉES, hypothèses à valider.
 *
 * @param escalationMinutes     alerte non confirmée depuis ce délai : escalade (FR-14)
 * @param maxQualityMinutes     durée max de qualité d'un bac en vitrine (FR-10), par défaut
 * @param qualityWarningPercent part de la durée max à partir de laquelle la fraîcheur est « avancée » (FR-43)
 * @param qualityOverrides      durée max propre à une portion (id → minutes), prime sur la valeur par défaut
 */
@ConfigurationProperties(prefix = "sahtek.kitchen")
public record KitchenProperties(int escalationMinutes, int maxQualityMinutes, int qualityWarningPercent,
                                Map<String, Integer> qualityOverrides) {

    public int maxQualityFor(String portionId) {
        if (qualityOverrides != null && qualityOverrides.containsKey(portionId)) {
            return qualityOverrides.get(portionId);
        }
        return maxQualityMinutes;
    }
}
