package com.sahtek.engine;

/** Taille de lot : {@code ceil(rythme × horizon)}, arrondie au multiple de capacité, plafonnée (FR-9). */
public final class BatchSizer {

    private BatchSizer() {}

    /** Besoin brut sur l'horizon, sans arrondi de capacité ni plafond. */
    public static int need(double ratePerMinute, int horizonMinutes) {
        return (int) Math.ceil(ratePerMinute * horizonMinutes);
    }

    /** Toujours au moins une capacité de grill : lancer moins qu'un tour n'a pas de sens. */
    public static int size(double ratePerMinute, int horizonMinutes, PortionParams portion) {
        int need = need(ratePerMinute, horizonMinutes);
        int rounded = Math.max(1, (need + portion.batchCapacity() - 1) / portion.batchCapacity()) * portion.batchCapacity();
        return Math.min(rounded, portion.maxBatch());
    }
}
