package com.sahtek.config;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.PortionPlans;
import com.sahtek.engine.EngineParams;
import com.sahtek.engine.LaunchPolicy;
import com.sahtek.engine.LinearTrendDemand;
import com.sahtek.engine.RateLaunchPolicy;
import com.sahtek.engine.TrendLaunchPolicy;
import com.sahtek.engine.TrendParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Choisit la politique de lancement par configuration : `sahtek.engine.policy` = rate ou trend. */
@Configuration
public class LaunchPolicyConfig {

    @Bean
    public LaunchPolicy launchPolicy(@Value("${sahtek.engine.policy:trend}") String policy, CatalogProperties catalog,
                                     EngineParams engine, TrendParams trend) {
        return switch (policy) {
            case "rate" -> new RateLaunchPolicy(engine, PortionPlans.rate(catalog));
            case "trend" -> new TrendLaunchPolicy(trend, PortionPlans.trend(catalog),
                    new LinearTrendDemand(trend.slopeWeight()));
            default -> throw new IllegalArgumentException(
                    "sahtek.engine.policy inconnue : " + policy + " (rate ou trend)");
        };
    }
}
