package com.sahtek.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.recommendation.SamiReply.Kind;
import com.sahtek.recommendation.SamiReply.Question;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Confiance par mention, questions au client, mots non résolus, lexique appris (ADR 0019, tranche 1 et 3). */
class SamiLearningParserTest {

    private static final List<SamiPortion> CATALOG = List.of(
            new SamiPortion("escalope", "Escalope grillée"),
            new SamiPortion("mechouia", "Salade méchouia"),
            new SamiPortion("boulgour", "Boulgour"),
            new SamiPortion("riz", "Riz"),
            new SamiPortion("quinoa", "Quinoa"),
            new SamiPortion("saumon", "Saumon"),
            new SamiPortion("crevettes", "Crevettes"),
            new SamiPortion("complet", "Pain complet"),
            new SamiPortion("sans", "Pain sans gluten"));

    private static final SamiContext EMPTY = new SamiContext(0, 0, List.of(), List.of());
    private static final SamiProperties LIMITS = new SamiProperties(10, 20);
    private final SamiParser parser = new SamiParser(LIMITS);

    private SamiReply parse(String text) {
        return parser.parse(text, CATALOG, Set.of(), EMPTY);
    }

    private static List<String> ids(Question q) {
        return q.options().stream().map(SamiReply.Option::portionId).toList();
    }

    @Test
    void uneFauteADistanceUnPoseUneQuestionAuLieuDIgnorerLeMot() {
        SamiReply r = parse("2 boîtes avec boulgur et escalope");

        assertThat(r.questions()).hasSize(1);
        Question q = r.questions().get(0);
        assertThat(q.word()).isEqualTo("boulgur");
        assertThat(ids(q)).containsExactly("boulgour");
        assertThat(q.confidence()).isEqualTo(0.80);
        // La partie sûre est quand même lue : Sami ne perd rien, le front attend la réponse avant de proposer.
        assertThat(r.actions()).hasSize(1);
        assertThat(r.actions().get(0).kind()).isEqualTo(Kind.NEW_BOXES);
        assertThat(r.stats().resolved()).isEqualTo(1);
        assertThat(r.stats().toConfirm()).isEqualTo(1);
    }

    @Test
    void uneFauteADistanceDeuxSurUnMotLongPoseUneQuestionPlusFaible() {
        SamiReply r = parse("avec crevtes"); // « crevettes » à distance 2, mot de 7 lettres

        assertThat(r.questions()).hasSize(1);
        assertThat(r.questions().get(0).confidence()).isEqualTo(0.60);
        assertThat(ids(r.questions().get(0))).containsExactly("crevettes");
    }

    @Test
    void uneFauteADistanceDeuxSurUnMotCourtNEstPasToleree() {
        SamiReply r = parse("avec quinao"); // 6 lettres : une seule faute tolérée, « quinao » en compte deux

        assertThat(r.questions()).isEmpty();
        assertThat(r.stats().unresolved()).isEqualTo(1);
    }

    @Test
    void unMotInconnuEnPositionDePortionEstNonResoluEtJamaisAjoute() {
        SamiReply r = parse("2 boîtes avec zorglub");

        assertThat(r.questions()).isEmpty();
        assertThat(r.actions()).isEmpty();
        assertThat(r.stats().unresolved()).isEqualTo(1);
        assertThat(r.messages()).anyMatch(m -> m.contains("zorglub") && m.contains("choisis dans la liste"));
    }

    @Test
    void lesMotsDeStructureNeSontJamaisPrisPourDesPortionsInconnues() {
        for (String phrase : List.of("bonjour, je veux 2 boîtes avec escalope et riz s'il vous plaît",
                "enlève le riz de la boîte 1", "ajoute du riz dans la boîte 2 pour moi",
                "3 boîtes avec chacune escalope et quinoa")) {
            SamiReply r = parse(phrase);
            assertThat(r.questions()).as(phrase).isEmpty();
            assertThat(r.stats().unresolved()).as(phrase).isZero();
        }
    }

    @Test
    void unMotHorsDePositionDePortionEstIgnoreCommeAvant() {
        SamiReply r = parse("zorglub 2 boîtes avec escalope");

        assertThat(r.stats().unresolved()).isZero();
        assertThat(r.questions()).isEmpty();
        assertThat(r.actions()).hasSize(1);
    }

    @Test
    void lesQuestionsSontPlafonneesEtLesPlusIncertainesGardees() {
        // « salmon » (distance 1, 0,80) / « quinao » (distance 2, mot court → pas de tolérance) / « bouIgour »
        SamiReply r = parse("avec boulgur et saumn et crevtes");

        assertThat(r.questions()).hasSize(2);
        assertThat(r.messages()).anyMatch(m -> m.contains("autres mots"));
    }

    @Test
    void lePlafondDeQuestionsVientDeLaConfiguration() {
        SamiLearningProperties one = new SamiLearningProperties(0.85, 0.55, 1, 4, 0.9, 0.8, 0.6, 4, 7, 2, 24, 3, 10, 60,
                SamiLearningProperties.defaults().promotion());
        SamiReply r = new SamiParser(LIMITS, one).parse("avec boulgur et saumn", CATALOG, Set.of(), EMPTY);

        assertThat(r.questions()).hasSize(1);
    }

    @Test
    void lesSeuilsDeLaConfigurationChangentLeComportementSansRecompiler() {
        // Avec un seuil d'acceptation à 0,75, une faute à distance 1 (0,80) est acceptée sans question.
        SamiLearningProperties lenient = new SamiLearningProperties(0.75, 0.55, 2, 4, 0.9, 0.8, 0.6, 4, 7, 2, 24, 3, 10, 60,
                SamiLearningProperties.defaults().promotion());
        SamiReply r = new SamiParser(LIMITS, lenient).parse("2 boîtes avec boulgur", CATALOG, Set.of(), EMPTY);

        assertThat(r.questions()).isEmpty();
        assertThat(r.actions()).hasSize(1);

        // Avec un seuil de confirmation à 0,9, la même faute n'est plus qu'un mot non résolu.
        SamiLearningProperties strict = new SamiLearningProperties(0.95, 0.9, 2, 4, 0.99, 0.8, 0.6, 4, 7, 2, 24, 3, 10, 60,
                SamiLearningProperties.defaults().promotion());
        SamiReply s = new SamiParser(LIMITS, strict).parse("2 boîtes avec boulgur", CATALOG, Set.of(), EMPTY);

        assertThat(s.questions()).isEmpty();
        assertThat(s.stats().unresolved()).isEqualTo(1);
    }

    @Test
    void unMotCourtNeBeneficiePasDeLaToleranceDeFaute() {
        SamiReply r = parse("avec rix");

        assertThat(r.questions()).isEmpty();
        assertThat(r.stats().unresolved()).isEqualTo(1);
    }

    @Test
    void uneQuestionPeutProposerPlusieursPortionsDeLaPlusProcheALaPlusLointaine() {
        SamiReply r = parse("avec pain complets");

        // « complets » est un pluriel exact : aucune question. « compet » est une faute de « complet ».
        assertThat(r.questions()).isEmpty();
        SamiReply s = parse("avec compet");
        assertThat(s.questions()).hasSize(1);
        assertThat(ids(s.questions().get(0))).contains("complet");
    }

    @Test
    void uneQuestionNIndiquePasLeStockMaisSignaleUnePortionBientotDeRetour() {
        SamiReply r = parser.parse("avec boulgur", CATALOG, Set.of("boulgour"), EMPTY);

        SamiReply.Option option = r.questions().get(0).options().get(0);
        assertThat(option.available()).isFalse();
        assertThat(r.toString()).doesNotContain("stock").doesNotContain("plus que");
    }

    @Test
    void unAliasAppprisEstLuSansQuestionQuandSaConfianceDepasseLeSeuil() {
        List<LearnedEntry> learned = List.of(new LearnedEntry("boulghour", "boulgour"));

        SamiReply r = parser.parse("2 boîtes avec boulghour", CATALOG, Set.of(), EMPTY, learned);

        assertThat(r.questions()).isEmpty();
        assertThat(r.actions()).hasSize(1);
        assertThat(r.stats().learnedUsed()).isTrue();
    }

    @Test
    void unAliasAppprisSousLeSeuilDAcceptationPoseUneQuestion() {
        SamiLearningProperties low = new SamiLearningProperties(0.95, 0.55, 2, 4, 0.9, 0.8, 0.6, 4, 7, 2, 24, 3, 10, 60,
                SamiLearningProperties.defaults().promotion());
        SamiReply r = new SamiParser(LIMITS, low).parse("avec boulghour", CATALOG, Set.of(), EMPTY,
                List.of(new LearnedEntry("boulghour", "boulgour")));

        assertThat(r.questions()).hasSize(1);
    }

    @Test
    void unAliasAppprisNeRemplaceJamaisUnAliasDeBase() {
        SamiReply r = parser.parse("2 boîtes avec riz", CATALOG, Set.of(), EMPTY,
                List.of(new LearnedEntry("riz", "quinoa")));

        assertThat(r.actions().get(0).boxes().get(0).items()).extracting(SamiReply.Item::portionId).containsExactly("riz");
    }

    @Test
    void unMotAppprisPourDeuxPortionsDeclencheLaQuestionLequel() {
        SamiReply r = parser.parse("avec truc", CATALOG, Set.of(), EMPTY,
                List.of(new LearnedEntry("truc", "riz"), new LearnedEntry("truc", "quinoa")));

        assertThat(r.actions()).isEmpty();
        assertThat(r.messages()).anyMatch(m -> m.startsWith("Tu veux lequel"));
    }

    @Test
    void memeEntreeEtMemeLexiqueDonnentMemeSortie() {
        List<LearnedEntry> learned = List.of(new LearnedEntry("boulghour", "boulgour"));
        SamiReply a = parser.parse("2 boîtes avec boulghour et zorglub et saumn", CATALOG, Set.of(), EMPTY, learned);
        SamiReply b = parser.parse("2 boîtes avec boulghour et zorglub et saumn", CATALOG, Set.of(), EMPTY, learned);

        assertThat(a).isEqualTo(b);
    }

    @Test
    void validationDeFormeRefuseChiffresArabeMotsReservesEtPhrasesEntieres() {
        SamiLearningProperties p = SamiLearningProperties.defaults();
        Set<String> boxes = SamiWordRules.boxTokens(List.of("Sami", "Maman"));

        assertThat(SamiWordRules.check("Boulgur", p, boxes).word()).isEqualTo("boulgur");
        assertThat(SamiWordRules.check("riz complet", p, boxes).ok()).isTrue();
        assertThat(SamiWordRules.check("boulgur2", p, boxes).ok()).isFalse();
        assertThat(SamiWordRules.check("bulgur!", p, boxes).ok()).isFalse();
        assertThat(SamiWordRules.check("برغل", p, boxes).reason()).contains("arabe");
        assertThat(SamiWordRules.check("deux", p, boxes).ok()).isFalse();
        assertThat(SamiWordRules.check("enleve", p, boxes).ok()).isFalse();
        assertThat(SamiWordRules.check("boite", p, boxes).ok()).isFalse();
        assertThat(SamiWordRules.check("sami", p, boxes).reason()).contains("boîte");
        assertThat(SamiWordRules.check("a", p, boxes).ok()).isFalse();
        assertThat("x".repeat(25)).hasSize(25);
        assertThat(SamiWordRules.check("x".repeat(25), p, boxes).ok()).isFalse();
        assertThat(SamiWordRules.check("je veux deux boites avec du riz", p, boxes).ok()).isFalse();
    }

    @Test
    void politiqueDePromotionSousLesSeuilsRienEtSeuilsAtteintsPretALire() {
        SamiLearningProperties.Promotion p = SamiLearningProperties.defaults().promotion();
        java.time.Instant first = java.time.Instant.parse("2027-01-01T10:00:00Z");
        java.time.Instant later = first.plus(Duration.ofDays(2));

        var few = new LexiconPromotionPolicy.Votes(4, 0, 4, first);
        var split = new LexiconPromotionPolicy.Votes(5, 2, 5, first);
        var good = new LexiconPromotionPolicy.Votes(5, 1, 5, first);

        assertThat(LexiconPromotionPolicy.evaluate(few, later, p)).isEqualTo(LexiconPromotionPolicy.Verdict.TOO_FEW_CLIENTS);
        assertThat(LexiconPromotionPolicy.evaluate(split, later, p)).isEqualTo(LexiconPromotionPolicy.Verdict.LOW_AGREEMENT);
        assertThat(LexiconPromotionPolicy.evaluate(good, first.plus(Duration.ofHours(47)), p))
                .isEqualTo(LexiconPromotionPolicy.Verdict.TOO_RECENT);
        assertThat(LexiconPromotionPolicy.evaluate(good, later, p)).isEqualTo(LexiconPromotionPolicy.Verdict.READY);
        assertThat(LexiconPromotionPolicy.inConflict(5, 6, 0.25)).isFalse();
        assertThat(LexiconPromotionPolicy.inConflict(5, 8, 0.25)).isTrue();
    }
}
