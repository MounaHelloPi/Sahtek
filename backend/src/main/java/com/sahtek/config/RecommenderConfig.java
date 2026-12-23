package com.sahtek.config;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.PortionPlans;
import com.sahtek.engine.LaunchPolicy;
import com.sahtek.engine.LinearTrendDemand;
import com.sahtek.engine.TrendParams;
import com.sahtek.recommendation.AssistantParams;
import com.sahtek.recommendation.AssistantRecommender;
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
    public AssistantRecommender assistantRecommender(AssistantParams params, TrendParams trend,
                                                     CatalogProperties catalog) {
        return new AssistantRecommender(params, trend, PortionPlans.trend(catalog),
                new LinearTrendDemand(trend.slopeWeight()));
    }
}
