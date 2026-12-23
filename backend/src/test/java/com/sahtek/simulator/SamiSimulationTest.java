package com.sahtek.simulator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;

/** Le simulateur de Sami sert de test d'intégration de la cascade (règle 5) : graine fixée, aucun réseau, aucune base. */
class SamiSimulationTest {

    private static SamiReport report() throws IOException {
        return SamiSimulatorMain.fromClasspath(42L, 4);
    }

    private static SamiReport.Row row(SamiReport r, int i) {
        return r.variants().get(i);
    }

    @Test
    void memeGraineMemeConfigurationMemeRapport() throws IOException {
        assertThat(report()).isEqualTo(report());
    }

    @Test
    void sansFournisseurNiApprentissageAucunTokenNiEntreePromue() throws IOException {
        SamiReport r = report();

        for (int i = 0; i < 2; i++) { // règles seules, règles + apprentissage
            assertThat(row(r, i).llmCalls()).isZero();
            assertThat(row(r, i).inputTokens()).isZero();
            assertThat(row(r, i).outputTokens()).isZero();
            assertThat(row(r, i).tokensPerPhrase()).isZero();
        }
        assertThat(row(r, 0).promoted()).isZero();
        assertThat(row(r, 1).promoted()).isPositive();
    }

    @Test
    void lApprentissageFaitBaisserLesQuestionsAuFilDuTemps() throws IOException {
        SamiReport.Row learning = row(report(), 1);

        assertThat(learning.lastQuarterWithoutQuestionRate()).isGreaterThan(learning.firstQuarterWithoutQuestionRate());
    }

    @Test
    void leRepliLlmResoutDesMotsQueLesReglesNeLisentPasEtLeCacheLimiteLesAppels() throws IOException {
        SamiReport r = report();
        SamiReport.Row rules = row(r, 1);
        SamiReport.Row llm = row(r, 2);

        assertThat(llm.unresolvedRate()).isLessThan(rules.unresolvedRate());
        assertThat(llm.correctRate()).isGreaterThan(rules.correctRate());
        assertThat(llm.llmCalls()).isPositive();
        assertThat(llm.cacheHits()).isPositive();
        assertThat(llm.tokensPerPhrase()).isPositive();
        assertThat(llm.llmCalls()).isLessThan(llm.phrases() * r.scenario().farRate()); // bien moins d'appels que de mots éloignés
        assertThat(llm.wrongPromoted()).isZero();
    }

    @Test
    void leRapportDitQueLesDonneesSontSimuleesEtDonneLaGraine() throws IOException {
        String md = report().toMarkdown();

        assertThat(md).contains("Données simulées").contains("Graines : 42 à 45").contains("exec:java@sami");
    }
}
