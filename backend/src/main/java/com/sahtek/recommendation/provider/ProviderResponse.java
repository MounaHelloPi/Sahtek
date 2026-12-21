package com.sahtek.recommendation.provider;

/**
 * Réponse neutre : le texte produit et la consommation réelle, rapportée par le fournisseur (ADR 0015).
 * Une consommation inconnue est rapportée à 0 et ne doit pas être lue comme une économie.
 */
public record ProviderResponse(String text, int inputTokens, int outputTokens) {}
