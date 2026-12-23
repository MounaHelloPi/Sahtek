package com.sahtek.config;

import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.PortionPlans;
import com.sahtek.engine.EngineParams;
import com.sahtek.engine.Launch;
import com.sahtek.engine.LaunchInput;
import com.sahtek.engine.LaunchPolicy;
import com.sahtek.engine.LinearTrendDemand;
import com.sahtek.engine.RateLaunchPolicy;
import com.sahtek.engine.TrendLaunchPolicy;
import com.sahtek.engine.TrendParams;
import com.sahtek.settings.SettingKeys;
import com.sahtek.settings.SettingsService;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Choisit la politique de lancement : `sahtek.engine.policy` = rate ou trend, avec les valeurs du fichier,
 * surchargées par les réglages à chaud (ADR 0021). La politique est reconstruite quand un réglage change.
 */
@Configuration
public class LaunchPolicyConfig {

    @Bean
    public LaunchPolicy launchPolicy(SettingsService settings, EffectiveCatalog catalog, EngineParams engineFile,
                                     TrendParams trend) {
        return new HotLaunchPolicy(settings, catalog, engineFile, trend);
    }

    /** Délègue à la politique construite pour la version courante des réglages. Le moteur reste un calcul pur. */
    static final class HotLaunchPolicy implements LaunchPolicy {
        private final SettingsService settings;
        private final EffectiveCatalog catalog;
        private final EngineParams engineFile;
        private final TrendParams trend;
        private volatile String builtFor;
        private volatile LaunchPolicy current;

        HotLaunchPolicy(SettingsService settings, EffectiveCatalog catalog, EngineParams engineFile,
                        TrendParams trend) {
            this.settings = settings;
            this.catalog = catalog;
            this.engineFile = engineFile;
            this.trend = trend;
        }

        @Override
        public Optional<Launch> decide(LaunchInput input) {
            return policy().decide(input);
        }

        private LaunchPolicy policy() {
            String version = settings.version() + "/" + catalog.version();
            if (!version.equals(builtFor)) {
                synchronized (this) {
                    if (!version.equals(builtFor)) {
                        current = build();
                        builtFor = version;
                    }
                }
            }
            return current;
        }

        private LaunchPolicy build() {
            String policy = settings.value(SettingKeys.ENGINE_POLICY);
            return switch (policy) {
                case "rate" -> new RateLaunchPolicy(new EngineParams(
                        settings.intValue(SettingKeys.ENGINE_RATE_WINDOW), engineFile.rateMinWindowMinutes(),
                        settings.intValue(SettingKeys.ENGINE_SAFETY_MARGIN),
                        settings.intValue(SettingKeys.ENGINE_BATCH_HORIZON)), PortionPlans.rate(catalog.catalog()));
                case "trend" -> new TrendLaunchPolicy(trend, PortionPlans.trend(catalog.catalog()),
                        new LinearTrendDemand(trend.slopeWeight()));
                default -> throw new IllegalArgumentException(
                        "sahtek.engine.policy inconnue : " + policy + " (rate ou trend)");
            };
        }
    }
}
