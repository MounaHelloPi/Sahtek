package com.sahtek.recommendation.provider;

/** Erreur typée d'un fournisseur : le repli vers les règles (ADR 0016) se décide sur {@link Kind}. */
public class ProviderException extends RuntimeException {

    public enum Kind {
        /** Injoignable, erreur serveur, délai dépassé : repli vers les règles. */
        UNAVAILABLE,
        /** Quota du fournisseur ou plafond quotidien atteint : repli vers les règles. */
        QUOTA,
        /** Réponse sans texte exploitable. */
        INVALID_RESPONSE,
        /** Demande plus grande que le budget d'entrée : rien n'est envoyé. */
        BUDGET_EXCEEDED
    }

    private final Kind kind;

    public ProviderException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }
}
