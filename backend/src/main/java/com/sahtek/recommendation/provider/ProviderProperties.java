package com.sahtek.recommendation.provider;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Fournisseur de langage optionnel (ADR 0013, 0014, 0015). `NONE` par défaut : aucun appel, l'assistant
 * reste à règles. Tous les budgets sont des hypothèses à valider sur le simulateur, pas des valeurs
 * inventées : sans budget configuré pour un fournisseur actif, l'application ne démarre pas.
 *
 * @param kind           fournisseur actif
 * @param maxInputTokens budget d'entrée par appel (estimé à 4 caractères par token)
 * @param maxOutputTokens budget de sortie par appel
 * @param dailyCallCap   nombre maximal d'appels par jour UTC, tentatives comprises (ADR 0005)
 * @param anthropic      réglages de l'adaptateur Anthropic (utilisé si kind = ANTHROPIC)
 * @param ollama         réglages de l'adaptateur Ollama (utilisé si kind = OLLAMA)
 */
@ConfigurationProperties(prefix = "sahtek.recommendation.provider")
public record ProviderProperties(Kind kind, int maxInputTokens, int maxOutputTokens, int dailyCallCap,
                                 Anthropic anthropic, Ollama ollama) {

    /** FAKE : faux fournisseur déterministe, sans réseau, pour les essais et le simulateur. */
    public enum Kind { NONE, ANTHROPIC, OLLAMA, FAKE }

    /** La clé est masquée dans {@code toString()} : elle ne doit jamais finir dans un journal. */
    public record Anthropic(String baseUrl, String model, String apiKey) {
        @Override
        public String toString() {
            return "Anthropic[baseUrl=" + baseUrl + ", model=" + model + ", apiKey=***]";
        }
    }

    public record Ollama(String baseUrl, String model) {}

    public ProviderProperties {
        if (kind == null) {
            kind = Kind.NONE;
        }
        if (kind != Kind.NONE) {
            checkActive(kind, maxInputTokens, maxOutputTokens, dailyCallCap, anthropic, ollama);
        }
    }

    private static void checkActive(Kind kind, int maxInputTokens, int maxOutputTokens, int dailyCallCap,
                                    Anthropic anthropic, Ollama ollama) {
        if (maxInputTokens <= 0 || maxOutputTokens <= 0 || dailyCallCap <= 0) {
            throw new IllegalArgumentException(
                    "Fournisseur « " + kind + " » : budgets de tokens et plafond quotidien à configurer (ADR 0015)");
        }
        if (kind == Kind.ANTHROPIC && (anthropic == null || blank(anthropic.apiKey()) || blank(anthropic.model()))) {
            throw new IllegalArgumentException("Fournisseur Anthropic : clé d'API (ANTHROPIC_API_KEY) et modèle requis");
        }
        if (kind == Kind.OLLAMA && (ollama == null || blank(ollama.model()))) {
            throw new IllegalArgumentException("Fournisseur Ollama : modèle requis");
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
