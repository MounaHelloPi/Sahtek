package com.sahtek.recommendation;

import com.sahtek.engine.DemandForecast;
import com.sahtek.engine.LaunchInput;
import com.sahtek.engine.SalesTrend;
import com.sahtek.engine.TrendLaunchPolicy;
import com.sahtek.engine.TrendParams;
import com.sahtek.engine.TrendPortion;
import java.time.temporal.ChronoField;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Assistant à règles (ADR 0013) : la politique « profil horaire + tendance » avec une règle en plus.
 * Si les ventes récentes s'écartent du profil de l'heure au-delà de {@code divergenceRatio}, le profil
 * n'est plus fiable (c'est le cas mesuré par les tests de robustesse du simulateur) : la base devient les
 * ventes observées seules. Sinon, la décision est celle de la politique tendance. Chaque proposition est
 * accompagnée de son explication. Aucun appel externe : zéro token.
 */
public final class AssistantRecommender implements Recommender {

    static final String DEFAULT_EXPLANATION = "Profil horaire corrigé par les ventes récentes et la tendance.";

    private final AssistantParams params;
    private final TrendParams trend;
    private final Map<String, TrendPortion> portions;
    private final TrendLaunchPolicy profilePolicy;
    private final TrendLaunchPolicy observedPolicy;

    public AssistantRecommender(AssistantParams params, TrendParams trend, Map<String, TrendPortion> portions,
                                DemandForecast forecast) {
        this.params = params;
        this.trend = trend;
        this.portions = Map.copyOf(portions);
        this.profilePolicy = new TrendLaunchPolicy(trend, this.portions, forecast);
        this.observedPolicy = new TrendLaunchPolicy(trend.withObservationWeight(1.0), this.portions, forecast);
    }

    @Override
    public Optional<Proposal> propose(LaunchInput in) {
        TrendPortion portion = portions.get(in.portionId());
        if (portion == null) {
            throw new IllegalArgumentException("Portion inconnue de l'assistant : " + in.portionId());
        }
        int hour = in.now().atZone(trend.zone()).get(ChronoField.HOUR_OF_DAY);
        Double profile = portion.hourlyProfile().get(hour);
        double base = profile == null ? 0 : profile * trend.profileScale();
        if (base > 0) {
            double observed = SalesTrend.estimate(in.sales(), in.now(), in.historyStart(),
                    trend.rateWindowMinutes()).speed();
            double divergence = Math.abs(observed - base) / base;
            if (divergence > params.divergenceRatio()) {
                String why = String.format(Locale.ROOT,
                        "Ventes récentes à %.2f portion(s)/min, soit %.0f %% d'écart avec le profil de l'heure (%.2f) : "
                                + "base sur les ventes observées.",
                        observed, 100 * divergence, base);
                return observedPolicy.decide(in).map(l -> new Proposal(l, why));
            }
        }
        return profilePolicy.decide(in).map(l -> new Proposal(l, DEFAULT_EXPLANATION));
    }
}
