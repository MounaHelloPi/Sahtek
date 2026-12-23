package com.sahtek.config;

import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.PortionPlans;
import com.sahtek.engine.LaunchPolicy;
import com.sahtek.engine.LinearTrendDemand;
import com.sahtek.engine.TrendParams;
import com.sahtek.recommendation.AssistantParams;
import com.sahtek.recommendation.AssistantRecommender;
import com.sahtek.recommendation.Recommender;
import com.sahtek.recommendation.RulesRecommender;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Les deux recommandeurs (ADR 0003). Les règles du moteur sont le défaut et le repli ; l'assistant à règles est
 * choisi par la cuisine avec le mode « Assistant » (FR-20). Aucun appel externe, donc aucun token (ADR 0013).
 */
@Configuration
public class RecommenderConfig {

    @Bean
    public RulesRecommender rulesRecommender(LaunchPolicy policy) {
        return new RulesRecommender(policy);
    }

    @Bean
    public Recommender assistantRecommender(AssistantParams params, TrendParams trend, EffectiveCatalog catalog) {
        return new HotAssistant(params, trend, catalog);
    }

    /** Reconstruit l'assistant quand un réglage de portion change (délai de production, par exemple). */
    static final class HotAssistant implements Recommender {
        private final AssistantParams params;
        private final TrendParams trend;
        private final EffectiveCatalog catalog;
        private volatile String builtFor;
        private volatile AssistantRecommender current;

        HotAssistant(AssistantParams params, TrendParams trend, EffectiveCatalog catalog) {
            this.params = params;
            this.trend = trend;
            this.catalog = catalog;
        }

        @Override
        public java.util.Optional<com.sahtek.recommendation.Proposal> propose(com.sahtek.engine.LaunchInput input) {
            String version = catalog.version();
            if (!version.equals(builtFor)) {
                synchronized (this) {
                    if (!version.equals(builtFor)) {
                        current = new AssistantRecommender(params, trend, PortionPlans.trend(catalog.catalog()),
                                new LinearTrendDemand(trend.slopeWeight()));
                        builtFor = version;
                    }
                }
            }
            return current.propose(input);
        }
    }
}
