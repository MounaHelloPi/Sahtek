package com.sahtek.journal;

/** Types d'événements de la tranche 1. Les noms sont stables : ils sont écrits dans le journal. */
public final class EventTypes {
    public static final String ORDER_PLACED = "ORDER_PLACED";
    public static final String BATCH_READY = "BATCH_READY";

    private EventTypes() {}
}
