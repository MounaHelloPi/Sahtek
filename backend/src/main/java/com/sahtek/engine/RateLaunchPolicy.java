package com.sahtek.engine;

import java.util.Map;
import java.util.Optional;

/** Politique « rythme » : temps avant rupture sur le rythme récent, lot = rythme × horizon (FR-7 à FR-9). */
public final class RateLaunchPolicy implements LaunchPolicy {

    private final EngineParams params;
    private final Map<String, PortionParams> portions;

    public RateLaunchPolicy(EngineParams params, Map<String, PortionParams> portions) {
        this.params = params;
        this.portions = Map.copyOf(portions);
    }

    @Override
    public Optional<Launch> decide(LaunchInput in) {
        PortionParams portion = portions.get(in.portionId());
        if (portion == null) {
            throw new IllegalArgumentException("Portion inconnue de la politique : " + in.portionId());
        }
        double rate = RateEstimator.perMinute(in.sales(), in.now(), in.historyStart(), params.rateWindowMinutes(),
                params.rateMinWindowMinutes()) * in.demandFactor();
        return AlertPolicy.evaluate(in.ready(), rate, in.inProgress(), portion, params)
                .map(a -> new Launch(a.level(), a.minutesUntilRupture(), a.suggestedBatch()));
    }
}
