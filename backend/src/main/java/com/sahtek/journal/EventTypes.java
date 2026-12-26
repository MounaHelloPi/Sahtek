package com.sahtek.journal;

/** Types d'événements. Les noms sont stables : ils sont écrits dans le journal. */
public final class EventTypes {
    public static final String ORDER_PLACED = "ORDER_PLACED";
    /** Lot lancé en cuisine (en cuisson, pas encore vendable). */
    public static final String BATCH_STARTED = "BATCH_STARTED";
    /** Lot prêt : les portions rejoignent la vitrine. */
    public static final String BATCH_READY = "BATCH_READY";
    /** Portions retirées ou jetées par la cuisine (FR-15, FR-10) : d'une quantité, ou un bac entier si {@code bacId} est fourni. */
    public static final String STOCK_DISCARDED = "STOCK_DISCARDED";
    /** Commande préparée en cuisine (« Prête » : remise au livreur ou appel du client). Ne touche pas le stock. */
    public static final String ORDER_READY = "ORDER_READY";
    /** Préparation d'une commande commencée en cuisine (étape « En préparation »). */
    public static final String ORDER_STARTED = "ORDER_STARTED";
    /** Commande remise au livreur ou au client (dernière étape). */
    public static final String ORDER_HANDED = "ORDER_HANDED";

    /** Lot lancé annulé dans les secondes qui suivent (événement compensatoire ; {@code undoes} = id de l'événement annulé). */
    public static final String BATCH_CANCELLED = "BATCH_CANCELLED";
    /** « Prête » annulé : le lot redevient en cuisson, seulement si ses portions n'ont pas déjà été vendues ou retirées. */
    public static final String BATCH_REOPENED = "BATCH_REOPENED";
    /** Retrait annulé : les portions retirées reviennent en vitrine (compensatoire, {@code undoes}). */
    public static final String STOCK_RESTORED = "STOCK_RESTORED";
    /** Mode de la cuisine : MANUAL ou ASSISTANT (FR-20). Le dernier événement fait foi ; défaut MANUAL. */
    public static final String KITCHEN_MODE_CHANGED = "KITCHEN_MODE_CHANGED";
    /** Rythme attendu corrigé (×0,5 à ×2,0) jusqu'à une heure de fin, puis retour automatique à ×1 (FR-20). */
    public static final String DEMAND_ADJUSTED = "DEMAND_ADJUSTED";
    /** Portion fermée en vitrine, avec ou sans portion de remplacement : le client voit « Bientôt de retour » (FR-20). */
    public static final String PORTION_CLOSED = "PORTION_CLOSED";
    public static final String PORTION_REOPENED = "PORTION_REOPENED";
    /** Raison facultative ajoutée après un geste de cuisine : {@code eventId}, {@code reason}, compte. */
    public static final String DECISION_REASON_ADDED = "DECISION_REASON_ADDED";

    /** Réglage modifié à chaud (ADR 0021) : clé, avant, après, compte, rôle, raison. La valeur en vigueur se rejoue d'ici. */
    public static final String SETTING_CHANGED = "SETTING_CHANGED";
    /**
     * Réglage d'une portion modifié à chaud : {@code portionId}, {@code field} (low, lot, prep, life), avant, après
     * ({@code to} vide pour « durée max » = réglage général), compte, rôle, raison. La valeur en vigueur se rejoue d'ici.
     */
    public static final String PORTION_SETTING_CHANGED = "PORTION_SETTING_CHANGED";
    /** Stock en vitrine recompté à la main : {@code portionId}, avant, après (total), compte, rôle, raison. */
    public static final String STOCK_ADJUSTED = "STOCK_ADJUSTED";
    /** Valeurs d'une portion relues et acceptées telles quelles (même sans changement) : {@code portionId}, compte, rôle. */
    public static final String PORTION_VALIDATED = "PORTION_VALIDATED";
    /** Carte d'une boutique enregistrée (catégories, éléments, ordre, états) : {@code shop}, listes complètes, compte, raison. Le dernier fait foi. */
    public static final String CARTE_SAVED = "CARTE_SAVED";
    /** Compte créé, rôle changé, compte désactivé ou réactivé (ADR 0021). */
    public static final String ACCOUNT_CHANGED = "ACCOUNT_CHANGED";
    public static final String LOGIN_SUCCEEDED = "LOGIN_SUCCEEDED";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";

    /** Réponse d'un client à une question de Sami (ADR 0019) : mot isolé, portion proposée, réponse. Jamais la phrase. */
    public static final String SAMI_QUESTION_ANSWERED = "SAMI_QUESTION_ANSWERED";
    /** Première candidate d'un couple (mot, portion) dans le lexique de Sami. */
    public static final String LEXICON_CANDIDATE_RECORDED = "LEXICON_CANDIDATE_RECORDED";
    /** Entrée promue au lexique appris après relecture : mot, portion, relecteur. {@code id} de l'événement = version. */
    public static final String LEXICON_ENTRY_PROMOTED = "LEXICON_ENTRY_PROMOTED";
    public static final String LEXICON_ENTRY_REJECTED = "LEXICON_ENTRY_REJECTED";
    public static final String LEXICON_ENTRY_REVOKED = "LEXICON_ENTRY_REVOKED";

    /**
     * Phrase lue par Sami : seulement des comptes (mentions résolues, à confirmer, non résolues, mots confiés au repli
     * LLM) et la version du lexique. Jamais le texte du client (ADR 0019 § 4.3).
     */
    public static final String SAMI_PHRASE_INTERPRETED = "SAMI_PHRASE_INTERPRETED";
    /** Passage par le repli LLM de Sami : mots, coups de cache, tokens en entrée et en sortie, issue. Aucun mot. */
    public static final String SAMI_LLM_CALLED = "SAMI_LLM_CALLED";

    private EventTypes() {}
}
