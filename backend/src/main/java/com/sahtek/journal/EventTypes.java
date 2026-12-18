package com.sahtek.journal;

/** Types d'événements. Les noms sont stables : ils sont écrits dans le journal. */
public final class EventTypes {
    public static final String ORDER_PLACED = "ORDER_PLACED";
    /** Lot lancé en cuisine (en cuisson, pas encore vendable). */
    public static final String BATCH_STARTED = "BATCH_STARTED";
    /** Lot prêt : les portions rejoignent la vitrine. */
    public static final String BATCH_READY = "BATCH_READY";

    private EventTypes() {}
}
