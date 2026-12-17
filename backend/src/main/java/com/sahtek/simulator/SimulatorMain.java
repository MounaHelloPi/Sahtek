package com.sahtek.simulator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Lance le simulateur : {@code mvn -q compile exec:java -Dexec.args="--seed=42 --runs=30 --out=target/simulator"}.
 * Sans argument, la graine et le nombre de simulations viennent de {@code application.yml}.
 */
public final class SimulatorMain {

    private SimulatorMain() {}

    public static void main(String[] args) throws IOException {
        Scenario scenario = ScenarioLoader.fromClasspath("application.yml");
        long seed = scenario.simulator().seed();
        int runs = scenario.simulator().runs();
        Path out = Path.of("target/simulator");
        for (String arg : args) {
            if (arg.startsWith("--seed=")) seed = Long.parseLong(arg.substring(7));
            else if (arg.startsWith("--runs=")) runs = Integer.parseInt(arg.substring(7));
            else if (arg.startsWith("--out=")) out = Path.of(arg.substring(6));
            else throw new IllegalArgumentException("Argument inconnu : " + arg);
        }
        Report report = Report.build(scenario, seed, runs);
        Files.createDirectories(out);
        Files.writeString(out.resolve("report.json"), ReportWriter.toJson(report), StandardCharsets.UTF_8);
        String markdown = ReportWriter.toMarkdown(report);
        Files.writeString(out.resolve("rapport.md"), markdown, StandardCharsets.UTF_8);
        new java.io.PrintStream(System.out, true, StandardCharsets.UTF_8).println(markdown);
    }
}
