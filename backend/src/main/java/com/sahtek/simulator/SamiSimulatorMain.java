package com.sahtek.simulator;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.recommendation.SamiLearningProperties;
import com.sahtek.recommendation.SamiLlmProperties;
import com.sahtek.recommendation.SamiProperties;
import com.sahtek.recommendation.SamiLlmCaps;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

/**
 * Lance le simulateur de Sami : {@code mvn -q compile exec:java@sami
 * -Dexec.args="--seed=42 --runs=30 --out=target/simulator-sami"}. Lit {@code application.yml} sans démarrer Spring.
 */
public final class SamiSimulatorMain {

    private SamiSimulatorMain() {}

    private static Binder binder() throws IOException {
        var sources = new YamlPropertySourceLoader().load("scenario", new ClassPathResource("application.yml"));
        return new Binder(ConfigurationPropertySources.from(sources));
    }

    /** Rapport avec la configuration de {@code application.yml} ; {@code seed} et {@code runs} null : valeurs du fichier. */
    static SamiReport fromClasspath(Long seed, Integer runs) throws IOException {
        Binder binder = binder();
        SamiSimProperties sim = binder.bind("sahtek.simulator.sami", SamiSimProperties.class).get();
        return run(binder, sim, seed == null ? sim.seed() : seed, runs == null ? sim.runs() : runs);
    }

    public static void main(String[] args) throws IOException {
        Binder binder = binder();
        SamiSimProperties sim = binder.bind("sahtek.simulator.sami", SamiSimProperties.class).get();
        long seed = sim.seed();
        int runs = sim.runs();
        Path out = Path.of("target/simulator-sami");
        for (String arg : args) {
            if (arg.startsWith("--seed=")) seed = Long.parseLong(arg.substring(7));
            else if (arg.startsWith("--runs=")) runs = Integer.parseInt(arg.substring(7));
            else if (arg.startsWith("--out=")) out = Path.of(arg.substring(6));
            else throw new IllegalArgumentException("Argument inconnu : " + arg);
        }
        SamiReport report = run(binder, sim, seed, runs);
        Files.createDirectories(out);
        Files.writeString(out.resolve("rapport-sami.json"), ReportWriter.toJson(report), StandardCharsets.UTF_8);
        String markdown = report.toMarkdown();
        Files.writeString(out.resolve("rapport-sami.md"), markdown, StandardCharsets.UTF_8);
        new java.io.PrintStream(System.out, true, StandardCharsets.UTF_8).println(markdown);
    }

    static SamiReport run(Binder binder, SamiSimProperties sim, long seed, int runs) {
        CatalogProperties catalog = binder.bind("sahtek", CatalogProperties.class).get();
        SamiProperties limits = binder.bind("sahtek.recommendation.sami", SamiProperties.class).get();
        SamiLearningProperties learning = binder.bind("sahtek.recommendation.sami.learning", SamiLearningProperties.class).get();
        SamiLlmProperties llm = binder.bind("sahtek.recommendation.sami.llm", SamiLlmProperties.class).get();
        SamiLlmCaps provider = binder.bind("sahtek.recommendation.provider", SamiLlmCaps.class).get();
        var scenario = binder.bind("sahtek.simulator", SimulatorProperties.class).get();
        SamiSimulation simulation = new SamiSimulation(catalog, limits, learning, llm, sim, provider.maxInputTokens(),
                provider.dailyCallCap(), scenario.serviceStart());
        return SamiReport.build(simulation, sim, learning, llm, provider.maxInputTokens(), provider.dailyCallCap(), seed, runs);
    }
}
