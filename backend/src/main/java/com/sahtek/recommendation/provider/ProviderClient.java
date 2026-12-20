package com.sahtek.recommendation.provider;

/**
 * Interface de fournisseur de langage (ADR 0014) : une demande neutre, une réponse structurée ou une erreur
 * typée. Aucun type ni nom de modèle propre à un fournisseur ne sort de son adaptateur. Hors de ce package,
 * seul le code de {@code recommendation} la connaît ; rien ne l'appelle par défaut (ADR 0013).
 */
public interface ProviderClient {

    ProviderResponse complete(ProviderRequest request);
}
