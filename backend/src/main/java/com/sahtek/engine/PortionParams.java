package com.sahtek.engine;

/** Paramètres d'une portion : délai de production, capacité du grill (multiple de lot) et plafond de lot. */
public record PortionParams(int productionDelayMinutes, int batchCapacity, int maxBatch) {
    public PortionParams {
        if (productionDelayMinutes < 0 || batchCapacity <= 0 || maxBatch < batchCapacity) {
            throw new IllegalArgumentException("Paramètres de portion invalides");
        }
    }
}
