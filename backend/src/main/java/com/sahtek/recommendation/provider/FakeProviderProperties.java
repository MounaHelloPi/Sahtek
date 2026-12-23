package com.sahtek.recommendation.provider;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Réponses du faux fournisseur (`kind: FAKE`), pour les essais sans réseau. Vide par défaut. */
@ConfigurationProperties(prefix = "sahtek.recommendation.provider.fake")
public record FakeProviderProperties(Map<String, String> answers) {
    public FakeProviderProperties {
        answers = answers == null ? Map.of() : Map.copyOf(answers);
    }
}
