package com.sahtek.orders;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Limite de messages à Sami par visiteur (session), pour un test avec des proches : évite qu'un visiteur épuise
 * les plafonds. HYPOTHÈSES en configuration (règle 4), à régler avant l'ouverture.
 *
 * @param maxMessagesPerMinute plafond par session et par minute
 * @param maxMessagesPerDay    plafond par session et par 24 h
 */
@ConfigurationProperties(prefix = "sahtek.recommendation.sami.chat")
public record SamiChatProperties(int maxMessagesPerMinute, int maxMessagesPerDay) {

    public SamiChatProperties {
        if (maxMessagesPerMinute <= 0 || maxMessagesPerDay <= 0) {
            throw new IllegalArgumentException("Les plafonds de messages de Sami doivent être strictement positifs");
        }
    }
}
