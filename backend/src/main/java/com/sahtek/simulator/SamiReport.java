package com.sahtek.simulator;

import com.sahtek.recommendation.SamiLearningProperties;
import com.sahtek.recommendation.SamiLlmProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Rapport du simulateur de Sami : moyennes par simulation, avec la graine et la configuration qui les ont produites. */
public record SamiReport(String notice, long firstSeed, int runs, SamiSimProperties scenario,
                         SamiLearningProperties learning, SamiLlmProperties llm, int maxInputTokens, int dailyCallCap,
                         List<Row> variants) {

    static final String NOTICE = "Données simulées. Des clients fictifs écrivent des mots fictifs ; le faux fournisseur "
            + "répond avec une exactitude fixée à la main ; l'administrateur est supposé toujours juste. Ces chiffres "
            + "mesurent la mécanique (cascade, questions, votes, promotion, cache, plafonds), pas la qualité d'un vrai "
            + "modèle ni la façon dont de vrais clients écrivent. Les tokens sont estimés à 4 caractères par token.";

    /** Moyennes par simulation pour une variante. */
    public record Row(String label, double phrases, double withoutQuestionRate, double afterQuestionRate,
                      double unresolvedRate, double questionsPerPhrase, double correctRate, double llmCalls,
                      double cacheHits, double inputTokens, double outputTokens, double tokensPerPhrase,
                      double tokensPerCorrectPhrase, double promoted, double wrongPromoted,
                      double firstQuarterWithoutQuestionRate, double lastQuarterWithoutQuestionRate) {}

    static SamiReport build(SamiSimulation simulation, SamiSimProperties sim, SamiLearningProperties learning,
                            SamiLlmProperties llm, int maxInputTokens, int dailyCallCap, long seed, int runs) {
        List<Row> rows = new ArrayList<>();
        for (SamiSimulation.Variant v : SamiSimulation.Variant.values()) {
            double phrases = 0, wq = 0, aq = 0, un = 0, qs = 0, ok = 0, calls = 0, hits = 0, in = 0, out = 0,
                    promoted = 0, wrong = 0, fq = 0, lq = 0, fn = 0;
            for (int i = 0; i < runs; i++) {
                SamiSimulation.Result r = simulation.run(seed + i, v);
                phrases += r.phrases(); wq += r.withoutQuestion(); aq += r.afterQuestion(); un += r.unresolved();
                qs += r.questions(); ok += r.correct(); calls += r.llmCalls(); hits += r.cacheHits();
                in += r.inputTokens(); out += r.outputTokens(); promoted += r.promoted(); wrong += r.wrongPromoted();
                fq += r.firstQuarterWithoutQuestion(); lq += r.lastQuarterWithoutQuestion(); fn += r.firstQuarterPhrases();
            }
            rows.add(new Row(v.label, phrases / runs, wq / phrases, aq / phrases, un / phrases, qs / phrases,
                    ok / phrases, calls / runs, hits / runs, in / runs, out / runs, (in + out) / phrases,
                    ok == 0 ? 0 : (in + out) / ok, promoted / runs, wrong / runs, fq / fn, lq / fn));
        }
        return new SamiReport(NOTICE, seed, runs, sim, learning, llm, maxInputTokens, dailyCallCap, rows);
    }

    String toMarkdown() {
        var sb = new StringBuilder("# Rapport du simulateur de Sami (auto-apprentissage)\n\n> ").append(NOTICE).append("\n\n");
        sb.append(String.format(Locale.ROOT, "Pour reproduire : `cd backend && mvn -q compile exec:java@sami -Dexec.args=\"--seed=%d --runs=%d\"` avec la configuration de `application.yml` au moment de la génération.%n%n", firstSeed, runs));
        sb.append("- Graines : ").append(firstSeed).append(" à ").append(firstSeed + runs - 1).append(" (").append(runs)
                .append(" simulations par variante, moyennes ci-dessous ; même suite de phrases pour chaque variante)\n");
        sb.append(String.format(Locale.ROOT, "- Scénario : %d phrases par simulation, %d par jour simulé, %d clients ; mot exact %.0f %%, faute à distance 1 %.0f %% (%d fautes possibles), forme éloignée %.0f %% ; clients qui se trompent %.0f %% ; faux fournisseur exact sur %.0f %% des formes éloignées ; relecture toutes les %d h%n",
                scenario.phrasesPerRun(), scenario.phrasesPerDay(), scenario.clients(), 100 * scenario.exactRate(),
                100 * scenario.typoRate(), scenario.typoPoolSize(), 100 * scenario.farRate(), 100 * scenario.clientErrorRate(),
                100 * scenario.llmAccuracy(), scenario.reviewIntervalHours()));
        var p = learning.promotion();
        sb.append(String.format(Locale.ROOT, "- Confiance : accepter %.2f, confirmer %.2f, alias appris %.2f, distance 1 %.2f, distance 2 %.2f ; promotion : %d clients distincts, accord %.2f, durée %s, mode %s%n",
                learning.acceptThreshold(), learning.confirmThreshold(), learning.learnedAliasScore(), learning.distance1Score(),
                learning.distance2Score(), p.minDistinctClients(), p.minAgreement(), p.minAge(), p.mode()));
        sb.append(String.format(Locale.ROOT, "- Repli LLM : %d appels par session et par jour, %d mots par appel, cache exact %d entrées pendant %s, budget d'entrée %d tokens, plafond %d appels par jour%n%n",
                llm.maxCallsPerSession(), llm.maxWordsPerCall(), llm.cacheSize(), llm.cacheTtl(), maxInputTokens, dailyCallCap));
        sb.append("## Résultats (moyennes par simulation)\n\n| Variante | Sans question | Après question | Non résolues | Questions par phrase | Comprises (bonne portion) | Appels LLM | Coups de cache | Tokens par phrase | Tokens par phrase comprise | Entrées promues | Promues à tort |\n|---|---|---|---|---|---|---|---|---|---|---|---|\n");
        for (Row r : variants) {
            sb.append(String.format(Locale.ROOT, "| %s | %.1f %% | %.1f %% | %.1f %% | %.2f | %.1f %% | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f |%n",
                    r.label(), 100 * r.withoutQuestionRate(), 100 * r.afterQuestionRate(), 100 * r.unresolvedRate(),
                    r.questionsPerPhrase(), 100 * r.correctRate(), r.llmCalls(), r.cacheHits(), r.tokensPerPhrase(),
                    r.tokensPerCorrectPhrase(), r.promoted(), r.wrongPromoted()));
        }
        sb.append("\n## Le coût baisse-t-il avec l'usage ? (part de phrases lues sans question)\n\n| Variante | Premier quart des phrases | Dernier quart |\n|---|---|---|\n");
        for (Row r : variants) {
            sb.append(String.format(Locale.ROOT, "| %s | %.1f %% | %.1f %% |%n", r.label(),
                    100 * r.firstQuarterWithoutQuestionRate(), 100 * r.lastQuarterWithoutQuestionRate()));
        }
        sb.append("\n## Limites\n\n- Les fautes et formes éloignées sont fabriquées par des règles simples ; de vrais clients écrivent autrement.\n- Le faux fournisseur n'est pas un modèle : son exactitude est un réglage, pas une mesure. Les tokens sont une estimation, pas une facture.\n- L'administrateur est supposé parfait ; une relecture réelle peut se tromper ou tarder.\n- Aucune de ces valeurs n'est validée : elles servent à régler les seuils, pas à promettre un résultat.\n");
        return sb.toString();
    }
}
