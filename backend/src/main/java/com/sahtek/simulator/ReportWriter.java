package com.sahtek.simulator;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;
import java.util.Locale;

/** Écrit un rapport en JSON (exploitable) et en Markdown (lisible). */
public final class ReportWriter {

    private static final ObjectMapper JSON = JsonMapper.builder().findAndAddModules()
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.INDENT_OUTPUT).build();

    private ReportWriter() {}

    public static String toJson(Object report) {
        try {
            return JSON.writeValueAsString(report);
        } catch (tools.jackson.core.JacksonException e) {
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
        sb.append(String.format(Locale.ROOT, "- Grill : portions %s, %s ; durée de qualité en vitrine %d min (surcharges %s), au-delà la portion est jetée%n",
                sim.grillPortions(), sim.grillMaxConcurrentBatches() == 0 ? "sans limite de lots simultanés"
                        : "limite de " + sim.grillMaxConcurrentBatches() + " lots simultanés",
                r.scenario().quality().maxQualityMinutes(), r.scenario().quality().qualityOverrides()));
        sb.append(String.format(Locale.ROOT, "- Moteur actuel (rythme) : fenêtre %d min (plancher de début de service %d min), marge %d min, horizon de lot %d min%n",
                eng.rateWindowMinutes(), eng.rateMinWindowMinutes(), eng.safetyMarginMinutes(), eng.batchHorizonMinutes()));
        var t = r.scenario().trend();
        sb.append(String.format(Locale.ROOT, "- Moteur profil + tendance : fuseau %s, marge %d min, fenêtre %d min, poids des ventes observées %.2f, poids de la pente %.2f, zone neutre %d portions, paliers %s%n%n",
                t.timeZone(), t.marginMinutes(), t.rateWindowMinutes(), t.observationWeight(), t.slopeWeight(),
                t.neutralZone(), t.batchSteps()));

        sb.append("## Portions\n\n| Portion | Stock initial | Seuil baseline | Lot baseline | Cuisson (min) | Capacité de lot | Lot max | Stock minimum | Profil horaire (portions/min) |\n|---|---|---|---|---|---|---|---|---|\n");
        r.scenario().catalog().catalog().forEach(p -> sb.append(String.format(Locale.ROOT, "| %s | %d | %d | %d | %d | %d | %d | %d | %s |%n",
                p.id(), p.initialStock(), p.alertThreshold(), p.batchSize(), p.productionDelayMinutes(),
                p.batchCapacity(), p.maxBatch(), p.minStock(), new java.util.TreeMap<>(p.hourlyProfile()))));

        sb.append("\n## Résultats (moyennes par service)\n\n| Variante | Demandées | Vendues | Manquées | Part manquée | Ruptures | Minutes à zéro | Lots | Produites | Stock moyen | Stock en fin de service | Jetées (qualité) | Restes à la fermeture |\n|---|---|---|---|---|---|---|---|---|---|---|---|---|\n");
        for (Report.VariantSummary m : r.variants()) {
            sb.append(String.format(Locale.ROOT, "| %s | %.1f | %.1f | %.1f | %.1f %% | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f |%n",
                    m.label(), m.demanded(), m.sold(), m.unmet(), 100 * m.unmetRate(), m.ruptureEvents(),
                    m.ruptureMinutes(), m.batches(), m.produced(), m.averageStock(), m.surplusAtEnd(),
                    m.wasteExpired(), m.leftoverAtEnd()));
        }
        sb.append("\n## Comparaisons appariées (portions manquées, même demande pour chaque graine)\n\n");
        for (Report.Comparison c : r.comparisons()) {
            sb.append(String.format(Locale.ROOT, "- **%s** contre **%s** : mieux sur %d graines, à égalité sur %d, moins bien sur %d%n",
                    c.label(), c.versus(), c.seedsBetter(), c.seedsEqual(), c.seedsWorse()));
        }
        sb.append("\n## Sensibilité de la politique « rythme » à la fenêtre et à la marge\n\n"
                + "Plancher de début de service fixé à la valeur de la configuration ; mêmes graines que ci-dessus.\n\n"
                + "| Fenêtre (min) | Marge (min) | Manquées | Part manquée | Minutes à zéro | Lots | Stock moyen | Stock en fin de service |\n|---|---|---|---|---|---|---|---|\n");
        for (Report.SensitivityRow x : r.windowMarginGrid()) {
            sb.append(String.format(Locale.ROOT, "| %d | %d | %.1f | %.1f %% | %.1f | %.1f | %.1f | %.1f |%n",
                    x.windowMinutes(), x.marginMinutes(), x.unmet(), 100 * x.unmetRate(), x.ruptureMinutes(),
                    x.batches(), x.averageStock(), x.surplusAtEnd()));
        }
        sb.append("\n## Correction de début de service (plancher de la fenêtre)\n\n"
                + "Un plancher égal à la fenêtre désactive la correction (comportement d'origine).\n\n"
                + "| Plancher (min) | Manquées | Part manquée | Minutes à zéro | Lots | Stock moyen | Stock en fin de service |\n|---|---|---|---|---|---|---|\n");
        for (Report.SensitivityRow x : r.warmupFloor()) {
            sb.append(String.format(Locale.ROOT, "| %d | %.1f | %.1f %% | %.1f | %.1f | %.1f | %.1f |%n",
                    x.minWindowMinutes(), x.unmet(), 100 * x.unmetRate(), x.ruptureMinutes(), x.batches(),
                    x.averageStock(), x.surplusAtEnd()));
        }
        var div = r.divergence();
        sb.append("\n## Sensibilité de l'assistant au seuil d'écart\n\n"
                + "Portions manquées moyennes par service, selon le facteur appliqué au profil horaire (× 1.0 = profil juste). "
                + "Référence : politique profil + tendance sans règle.\n\n");
        sb.append("| Seuil d'écart | ");
        for (double scale : div.profileScales()) {
            sb.append(String.format(Locale.ROOT, "Profil × %.1f | ", scale));
        }
        sb.append("\n|---|").append("---|".repeat(div.profileScales().size())).append("\n");
        sb.append("| Référence : profil + tendance | ");
        for (double u : div.trendUnmet()) {
            sb.append(String.format(Locale.ROOT, "%.1f | ", u));
        }
        sb.append("\n");
        for (Report.DivergenceRow row : div.rows()) {
            sb.append(String.format(Locale.ROOT, "| %.0f %% | ", 100 * row.divergenceRatio()));
            for (double u : row.unmet()) {
                sb.append(String.format(Locale.ROOT, "%.1f | ", u));
            }
            sb.append("\n");
        }
        sb.append("\n## Limite de lots simultanés au grill, gaspillage et attente\n\n"
                + "Limite = nombre de lots que le grill cuit en même temps (« illimité » : comportement d'origine). "
                + "Un lot qui trouve le grill plein attend une place ; le moteur ne connaît pas cette file et "
                + "compte la cuisson nominale. Gaspillage = portions jetées en cours de service (durée de qualité "
                + "dépassée) et restes à la fermeture, pour les portions vendues. Attente = minutes que les lots "
                + "passent à attendre le grill (moyenne par lot lancé). Mêmes graines que ci-dessus.\n\n"
                + "| Limite | Politique | Manquées | Part manquée | Minutes à zéro | Jetées (qualité) | Restes à la fermeture | Lots | Lots retardés | Attente moyenne par lot (min) | Plus longue attente (min) |\n"
                + "|---|---|---|---|---|---|---|---|---|---|---|\n");
        for (Report.GrillRow g : r.grillSweep()) {
            sb.append(String.format(Locale.ROOT, "| %s | %s | %.1f | %.1f %% | %.1f | %.1f | %.1f | %.1f | %.1f | %.2f | %.1f |%n",
                    g.limit() == 0 ? "illimité" : String.valueOf(g.limit()), g.label(), g.unmet(), 100 * g.unmetRate(),
                    g.ruptureMinutes(), g.wasteExpired(), g.leftoverAtEnd(), g.batches(), g.delayedBatches(),
                    g.grillWaitPerBatch(), g.maxGrillWait()));
        }
        sb.append(String.format(Locale.ROOT, "%n## Limites%n%n"
                + "- Assistant à règles (ADR 0013) : base observée si l'écart au profil dépasse %.0f %% (hypothèse à valider). Appels à un LLM : 0 ; tokens : 0 ; part des décisions prises sans LLM : 100 %% (ADR 0015).%n",
                100 * r.scenario().assistant().divergenceRatio()));
        sb.append("- Les colonnes « Stock moyen » et « Stock en fin de service » additionnent aussi les portions du catalogue que le simulateur ne tire pas (stock par défaut simulé, jamais vendu) : comparer les variantes entre elles, pas ces chiffres à ceux des anciens rapports.\n");
        sb.append("- Gaspillage : mesuré seulement pour les portions vendues par le scénario ; tout reste à la fermeture est compté comme jeté (hypothèse), et une portion plus vieille que la durée de qualité est retirée de la vitrine (elle ne se vend plus). « Stock en fin de service » reste un indicateur de surproduction sur tout le catalogue.\n"
                + "- Attente : seule l'attente d'un lot pour une place au grill est mesurée ; l'attente d'un client n'est pas simulée (le client voit « Bientôt de retour », minutes à zéro).\n"
                + "- Grill : les portions qui l'utilisent et la limite sont des hypothèses, pas des mesures du restaurant.\n"
                + "- Les profils horaires configurés reproduisent la demande simulée : la variante profil + tendance les connaît à l'avance. Les lignes « profil faussé » mesurent ce que devient la politique quand ce profil est faux.\n"
                + "- Les volumes, la popularité et les délais sont des hypothèses, pas des mesures.\n");
        return sb.toString();
    }
}
