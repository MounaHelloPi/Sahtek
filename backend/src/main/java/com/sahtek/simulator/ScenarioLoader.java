package com.sahtek.simulator;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.engine.EngineParams;
import com.sahtek.engine.TrendParams;
import com.sahtek.recommendation.AssistantParams;
import java.io.IOException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

/** Lit le même fichier de configuration que l'application, sans démarrer Spring ni la base de données. */
public final class ScenarioLoader {

    private ScenarioLoader() {}

    public static Scenario fromClasspath(String yamlFile) {
        return fromResource(new ClassPathResource(yamlFile));
    }

    public static Scenario fromResource(Resource yaml) {
        try {
            var sources = new YamlPropertySourceLoader().load("scenario", yaml);
            var binder = new Binder(ConfigurationPropertySources.from(sources));
            return new Scenario(
                    binder.bind("sahtek", CatalogProperties.class).get(),
                    binder.bind("sahtek.engine", EngineParams.class).get(),
                    binder.bind("sahtek.engine.trend", TrendParams.class).get(),
                    binder.bind("sahtek.recommendation.assistant", AssistantParams.class).get(),
                    binder.bind("sahtek.simulator", SimulatorProperties.class).get(),
                    binder.bind("sahtek.kitchen", ShowcaseQuality.class).get());
        } catch (IOException e) {
            throw new IllegalStateException("Configuration illisible : " + yaml, e);
        }
    }
}
