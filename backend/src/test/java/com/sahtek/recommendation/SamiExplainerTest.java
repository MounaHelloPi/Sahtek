package com.sahtek.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.recommendation.SamiExplainer.Word;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Explication mot par mot pour l'administrateur : mêmes règles que le parseur, aucune écriture. */
class SamiExplainerTest {

    private static final List<SamiPortion> CATALOG = List.of(
            new SamiPortion("escalope", "Escalope grillée"),
            new SamiPortion("boulgour", "Boulgour"),
            new SamiPortion("mechouia", "Salade méchouia"),
            new SamiPortion("riz", "Riz"));

    private final SamiExplainer explainer = new SamiExplainer(SamiLearningProperties.defaults());

    private static Word word(SamiExplainer.Result r, String w) {
        return r.words().stream().filter(x -> x.word().equals(w)).findFirst().orElseThrow();
    }

    @Test
    void ditLeRoleDeChaqueMotEtComptePortionsEtBoites() {
        var r = explainer.explain("ahla, 2 boites avec escalope et riz, behi", CATALOG, List.of());
        assertThat(word(r, "ahla").role()).isEqualTo("Mot de liaison ou politesse");
        assertThat(word(r, "2").role()).isEqualTo("Quantité");
        assertThat(word(r, "boites").role()).isEqualTo("Mot de boîte");
        assertThat(word(r, "escalope").meaning()).isEqualTo("Escalope grillée");
        assertThat(word(r, "escalope").why()).contains("Lexique de base");
        assertThat(r.boxes()).isEqualTo(1);
        assertThat(r.recognized()).isEqualTo(2);
        assertThat(r.unresolved()).isZero();
    }

    @Test
    void uneFauteProcheDevientUneQuestionPasUneCertitude() {
        var r = explainer.explain("1 boite avec boulgor", CATALOG, List.of());
        Word w = word(r, "boulgor");
        assertThat(w.role()).isEqualTo("Portion ?");
        assertThat(w.meaning()).isEqualTo("Boulgour");
        assertThat(r.toConfirm()).isEqualTo(1);
    }

    @Test
    void unMotInconnuEstNonResolu() {
        var r = explainer.explain("1 boite avec kosksi", CATALOG, List.of());
        assertThat(word(r, "kosksi").role()).isEqualTo("Mot inconnu");
        assertThat(r.unresolved()).isEqualTo(1);
    }

    @Test
    void unMotAppris_estDitAppris() {
        var r = explainer.explain("kosksi", CATALOG, List.of(new LearnedEntry("kosksi", "boulgour")));
        assertThat(word(r, "kosksi").why()).contains("Lexique appris");
        assertThat(word(r, "kosksi").meaning()).isEqualTo("Boulgour");
    }

    @Test
    void ledictionnaireDeBaseNeContientPasLesMotsAppris() {
        assertThat(SamiExplainer.baseEntries(CATALOG)).isNotEmpty().noneMatch(SamiExplainer.Entry::learned);
    }
}
