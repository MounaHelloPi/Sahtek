package com.sahtek.engine;

/** Temps avant rupture : {@code restant / rythme} (FR-7). */
public final class RuptureForecast {

    private RuptureForecast() {}

    public static double minutesUntilRupture(int remaining, double ratePerMinute) {
        if (remaining <= 0) {
            return 0;
        }
        if (ratePerMinute <= 0) {
            return Double.POSITIVE_INFINITY;
        }
        return remaining / ratePerMinute;
    }
}
