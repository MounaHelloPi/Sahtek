package com.sahtek.recommendation.provider;

import java.util.Objects;

/**
 * Demande neutre (ADR 0014, 0015) : une consigne courte et le contexte réduit au nécessaire.
 * Les budgets de tokens sont appliqués par {@link CappedProviderClient}, pas ici.
 */
public record ProviderRequest(String instructions, String context) {

    public ProviderRequest {
        Objects.requireNonNull(instructions, "instructions");
        Objects.requireNonNull(context, "context");
    }
}
