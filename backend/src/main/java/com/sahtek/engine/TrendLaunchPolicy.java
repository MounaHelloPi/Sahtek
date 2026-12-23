package com.sahtek.engine;

import java.util.Map;
import java.util.Optional;

/**
 * Politique « profil horaire + tendance ». Le profil de l'heure donne la base ; les ventes observées la
 * corrigent ({@code v = profil + poids × (observé − profil)}) ; la pente prolonge la tendance sur l'horizon
 * T = cuisson + marge. On lance quand le stock prévu à l'arrivée du lot passe sous le stock minimum du plat,
 * avec une zone neutre contre les bascules, et le lot est arrondi à un palier.
 */
public final class TrendLaunchPolicy implements LaunchPolicy {

    private final TrendParams params;
    private final Map<String, TrendPortion> portions;
    private final DemandForecast forecast;

    public TrendLaunchPolicy(TrendParams params, Map<String, TrendPortion> portions, DemandForecast forecast) {
        this.params = params;
        this.portions = Map.copyOf(portions);
        this.forecast = forecast;
    }

    @Override
    public Optional<Launch> decide(LaunchInput in) {
        TrendPortion portion = portions.get(in.portionId());
        if (portion == null) {
            throw new IllegalArgumentException("Portion inconnue de la politique : " + in.portionId());
        }
        var trend = SalesTrend.estimate(in.sales(), in.now(), in.historyStart(), params.rateWindowMinutes());
        double speed = Math.max(0, blend(portion, in, trend.speed())) * in.demandFactor();
        int horizon = portion.productionDelayMinutes() + params.marginMinutes();
        double demand = forecast.expectedDemand(speed, trend.slope() * in.demandFactor(), horizon);
        double projected = in.ready() + in.inProgress() - demand;

        if (projected >= portion.minStock()) {
            return Optional.empty();
        }
        // Zone neutre : un lot est déjà en route et le manque reste léger, on ne relance pas.
        if (in.inProgress() > 0 && projected >= portion.minStock() - params.neutralZone()) {
            return Optional.empty();
        }
        int shortfall = (int) Math.ceil(portion.minStock() - projected);
        double minutes = RuptureForecast.minutesUntilRupture(in.ready(), speed);
        AlertLevel level = in.ready() <= 0 ? AlertLevel.OUT
                : minutes <= portion.productionDelayMinutes() ? AlertLevel.URGENT : AlertLevel.SOON;
        return Optional.of(new Launch(level, minutes, step(shortfall)));
    }

    /** Profil de l'heure locale corrigé par l'observé ; sans profil pour cette heure, l'observé seul. */
    private double blend(TrendPortion portion, LaunchInput in, double observed) {
        int hour = in.now().atZone(params.zone()).get(java.time.temporal.ChronoField.HOUR_OF_DAY);
        Double profile = portion.hourlyProfile().get(hour);
        if (profile == null) {
            return observed;
        }
        double base = profile * params.profileScale();
        return base + params.observationWeight() * (observed - base);
    }

    /** Plus petit palier qui couvre le manque ; au-delà du plus grand palier, le plus grand (le suivant viendra). */
    private int step(int shortfall) {
        return params.batchSteps().stream().filter(s -> s >= shortfall).findFirst()
                .orElse(params.batchSteps().get(params.batchSteps().size() - 1));
    }
}
