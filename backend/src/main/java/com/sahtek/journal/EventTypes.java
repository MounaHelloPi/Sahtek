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

    /** Réglage modifié à chaud (ADR 0021) : clé, avant, après, compte, rôle, raison. La valeur en vigueur se rejoue d'ici. */
    public static final String SETTING_CHANGED = "SETTING_CHANGED";
    /** Compte créé, rôle changé, compte désactivé ou réactivé (ADR 0021). */
    public static final String ACCOUNT_CHANGED = "ACCOUNT_CHANGED";
    public static final String LOGIN_SUCCEEDED = "LOGIN_SUCCEEDED";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";

    private EventTypes() {}
}
