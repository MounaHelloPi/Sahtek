package com.sahtek.engine;

/**
 * Demande = (v + pente × T/2) × T : la vitesse moyenne sur l'horizon, si la vitesse évolue linéairement
 * avec la pente observée. {@code slopeWeight} (configuration) atténue ou coupe la pente.
 */
public final class LinearTrendDemand implements DemandForecast {

    private final double slopeWeight;

    public LinearTrendDemand(double slopeWeight) {
        this.slopeWeight = slopeWeight;
    }

    @Override
    public double expectedDemand(double speed, double slope, int horizonMinutes) {
        return Math.max(0, (speed + slopeWeight * slope * horizonMinutes / 2.0) * horizonMinutes);
    }
}
