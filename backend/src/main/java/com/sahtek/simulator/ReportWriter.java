package com.sahtek.simulator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.Locale;

/** Écrit un rapport en JSON (exploitable) et en Markdown (lisible). */
public final class ReportWriter {

    private static final ObjectMapper JSON = JsonMapper.builder().findAndAddModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.INDENT_OUTPUT).build();

    private ReportWriter() {}

    public static String toJson(Report report) {
        try {
            return JSON.writeValueAsString(report);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String toMarkdown(Report r) {
        var sim = r.scenario().simulator();
        var eng = r.scenario().engine();
        var sb = new StringBuilder();
        sb.append("# Rapport du simulateur\n\n> ").append(Report.NOTICE).append("\n\n");
        sb.append(String.format(Locale.ROOT, "Pour reproduire : `cd backend && mvn -q compile exec:java -Dexec.args=\"--seed=%d --runs=%d\"` avec la configuration de `application.yml` au moment de la génération.%n%n", r.firstSeed(), r.runs()));
        sb.append("- Graines : ").append(r.firstSeed()).append(" à ").append(r.firstSeed() + r.runs() - 1)
                .append(" (").append(r.runs()).append(" simulations par mode, moyennes ci-dessous)\n");
        sb.append(String.format(Locale.ROOT, "- Service : %d min à partir de %s ; %.0f commandes/h hors rush, %.0f/h entre les minutes %d et %d ; %d portions par commande ; réaction de la cuisine %d min%n",
                sim.durationMinutes(), sim.serviceStart(), sim.baseOrdersPerHour(), sim.rushOrdersPerHour(),
                sim.rushStartMinute(), sim.rushEndMinute(), sim.itemsPerOrder(), sim.kitchenReactionMinutes()));
        sb.append("- Popularité : ").append(sim.popularity()).append("\n");
        sb.append(String.format(Locale.ROOT, "- Moteur : fenêtre de rythme %d min, marge %d min, horizon de lot %d min%n%n",
                eng.rateWindowMinutes(), eng.safetyMarginMinutes(), eng.batchHorizonMinutes()));

        sb.append("## Portions\n\n| Portion | Stock initial | Seuil baseline | Lot baseline | Délai de production (min) | Capacité de lot | Lot max |\n|---|---|---|---|---|---|---|\n");
        r.scenario().catalog().catalog().forEach(p -> sb.append(String.format(Locale.ROOT, "| %s | %d | %d | %d | %d | %d | %d |%n",
                p.id(), p.initialStock(), p.alertThreshold(), p.batchSize(), p.productionDelayMinutes(),
                p.batchCapacity(), p.maxBatch())));

        sb.append("\n## Résultats (moyennes par service)\n\n| Mode | Portions demandées | Vendues | Manquées | Part manquée | Ruptures | Minutes à zéro | Lots lancés | Portions produites | Stock prêt en fin de service |\n|---|---|---|---|---|---|---|---|---|---|\n");
        for (Report.ModeSummary m : r.modes()) {
            sb.append(String.format(Locale.ROOT, "| %s | %.1f | %.1f | %.1f | %.1f %% | %.1f | %.1f | %.1f | %.1f | %.1f |%n",
                    m.mode(), m.demanded(), m.sold(), m.unmet(), 100 * m.unmetRate(), m.ruptureEvents(),
                    m.ruptureMinutes(), m.batches(), m.produced(), m.surplusAtEnd()));
        }
        var c = r.engineVsBaseline();
        sb.append(String.format(Locale.ROOT, "%nComparaison appariée sur les portions manquées, même demande pour chaque graine : le moteur fait mieux sur %d graines, à égalité sur %d, moins bien sur %d.%n",
                c.seedsEngineBetter(), c.seedsEqual(), c.seedsEngineWorse()));
        sb.append("\n## Limites\n\n- Mode « moteur + assistant à règles » : pas encore simulé (tranche 5).\n"
                + "- Gaspillage : non mesuré (durée de qualité en vitrine pas encore simulée) ; « stock prêt en fin de service » n'est qu'un indicateur de surproduction.\n"
                + "- Temps d'attente de préparation : non mesuré.\n"
                + "- Les volumes, la popularité et les délais sont des hypothèses, pas des mesures.\n");
        return sb.toString();
    }
}
