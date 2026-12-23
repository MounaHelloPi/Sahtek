package com.sahtek.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.recommendation.SamiReply.Action;
import com.sahtek.recommendation.SamiReply.Item;
import com.sahtek.recommendation.SamiReply.Kind;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SamiParserTest {

    private static final List<SamiPortion> CATALOG = List.of(
            new SamiPortion("escalope", "Escalope grillée"),
            new SamiPortion("mechouia", "Salade méchouia"),
            new SamiPortion("boulgour", "Boulgour"),
            new SamiPortion("riz", "Riz"),
            new SamiPortion("poulet", "Poulet mariné"),
            new SamiPortion("brochpoulet", "Brochette de poulet"),
            new SamiPortion("complet", "Pain complet"),
            new SamiPortion("sans", "Pain sans gluten"),
            new SamiPortion("grecque", "Salade grecque"),
            new SamiPortion("saltun", "Salade tunisienne"),
            new SamiPortion("salrouge", "Salade rouge"),
            new SamiPortion("sallentilles", "Salade de lentilles"),
            new SamiPortion("omek", "Omek houria"));

    private static final SamiContext EMPTY = new SamiContext(0, 0, List.of(), List.of());
    private static final SamiProperties LIMITS = new SamiProperties(10, 20);
    private final SamiParser parser = new SamiParser(LIMITS);

    private SamiReply parse(String text) {
        return parse(text, EMPTY, Set.of(), LIMITS);
    }

    private SamiReply parse(String text, SamiContext ctx, Set<String> unavailable, SamiProperties limits) {
        return new SamiParser(limits).parse(text, CATALOG, unavailable, ctx);
    }

    private static Item item(String id, int qty) {
        return new Item(id, qty);
    }

    @Test
    void deuxBoitesAvecEscalopeEtMechouiaDonnentDeuxBoitesIdentiques() {
        SamiReply r = parse("2 boîtes avec escalope et méchouia");

        assertThat(r.messages()).isEmpty();
        assertThat(r.actions()).hasSize(1);
        Action a = r.actions().get(0);
        assertThat(a.kind()).isEqualTo(Kind.NEW_BOXES);
        assertThat(a.boxes()).hasSize(2);
        assertThat(a.boxes()).allSatisfy(b -> assertThat(b.items())
                .containsExactly(item("escalope", 1), item("mechouia", 1)));
    }

    @Test
    void darijaZouzBoitesCreeDeuxBoites() {
        SamiReply r = parse("zouz boites escalope");

        assertThat(r.actions()).singleElement().satisfies(a -> {
            assertThat(a.kind()).isEqualTo(Kind.NEW_BOXES);
            assertThat(a.boxes()).hasSize(2);
        });
    }

    @Test
    void darijaWehedEtTletaSontLusCommeNombres() {
        assertThat(SamiText.cardinal("wehed")).isEqualTo(1);
        assertThat(SamiText.cardinal("zouz")).isEqualTo(2);
        assertThat(SamiText.cardinal("tleta")).isEqualTo(3);
    }

    @Test
    void lesNombresAuDelaDeSixSontLus() {
        assertThat(SamiText.cardinal("10")).isEqualTo(10);
        assertThat(SamiText.cardinal("dix")).isEqualTo(10);
        assertThat(SamiText.cardinal("0")).isNull();
        SamiReply r = parse("ajoute 10 escalopes");
        assertThat(r.actions()).singleElement().satisfies(a -> assertThat(a.item()).isEqualTo(item("escalope", 10)));
    }

    @Test
    void uneQuantiteAuDessusDuPlafondEstRefuseAvecUneExplication() {
        SamiReply r = parse("ajoute 99 escalopes");

        assertThat(r.actions()).isEmpty();
        assertThat(r.messages()).singleElement().asString().contains("20");
    }

    @Test
    void thninEstLuCommeDeux() {
        assertThat(SamiText.cardinal("thnin")).isEqualTo(2);
        assertThat(SamiText.cardinal("tnin")).isNull();
    }

    @Test
    void sansNombreDeBoitesLaPortionVaDansLaBoiteActive() {
        SamiReply r = parse("escalope");

        assertThat(r.actions()).containsExactly(new Action(Kind.ADD_ITEM, null, item("escalope", 1), List.of()));
    }

    @Test
    void laQuantiteEstLueAvantLaPortion() {
        assertThat(parse("deux escalopes").actions())
                .containsExactly(new Action(Kind.ADD_ITEM, null, item("escalope", 2), List.of()));
        assertThat(parse("une escalope").actions())
                .containsExactly(new Action(Kind.ADD_ITEM, null, item("escalope", 1), List.of()));
    }

    @Test
    void lesAliasLesPlusLongsGagnent() {
        // « salade méchouia » ne doit pas devenir une question sur « salade »
        assertThat(parse("salade méchouia").actions())
                .containsExactly(new Action(Kind.ADD_ITEM, null, item("mechouia", 1), List.of()));
        assertThat(parse("pain sans gluten").actions())
                .containsExactly(new Action(Kind.ADD_ITEM, null, item("sans", 1), List.of()));
    }

    @Test
    void unMotGeneriqueAmbiguDemandeLaquelle() {
        SamiReply r = parse("salade");

        assertThat(r.actions()).isEmpty();
        assertThat(r.messages()).singleElement().satisfies(m -> {
            assertThat(m).contains("lequel").contains("Salade grecque").contains("Salade rouge");
        });
    }

    @Test
    void enleveLePainDeLaBoite2RetireLePainDejaDansCetteBoite() {
        SamiContext ctx = new SamiContext(2, 2, List.of(), List.of(List.of("escalope"), List.of("complet")));

        SamiReply r = parse("enlève le pain de la boîte 2", ctx, Set.of(), LIMITS);

        assertThat(r.messages()).isEmpty();
        assertThat(r.actions()).containsExactly(new Action(Kind.REMOVE_ITEM, 2, item("complet", 1), List.of()));
    }

    @Test
    void supprimeLaBoite1SupprimeLaBoite() {
        SamiContext ctx = new SamiContext(2, 1, List.of(), List.of());

        assertThat(parse("supprime la boîte 1", ctx, Set.of(), LIMITS).actions())
                .containsExactly(new Action(Kind.DELETE_BOX, 1, null, List.of()));
    }

    @Test
    void videLePlateauVideTout() {
        assertThat(parse("vide le plateau").actions())
                .containsExactly(new Action(Kind.CLEAR, null, null, List.of()));
    }

    @Test
    void remplaceRetireLAncienEtAjouteLeNouveauDansLaBoiteDemandee() {
        SamiContext ctx = new SamiContext(2, 1, List.of(), List.of(List.of("riz"), List.of()));

        SamiReply r = parse("remplace le riz par du boulgour dans la boîte 1", ctx, Set.of(), LIMITS);

        assertThat(r.actions()).containsExactly(
                new Action(Kind.REMOVE_ITEM, 1, item("riz", 1), List.of()),
                new Action(Kind.ADD_ITEM, 1, item("boulgour", 1), List.of()));
    }

    @Test
    void laDerniereBoiteEtUneBoiteNommeeSontResolues() {
        SamiContext ctx = new SamiContext(3, 1, List.of("Sonia", "Karim", "Leila"), List.of());

        assertThat(parse("enlève l'escalope de la dernière boîte", ctx, Set.of(), LIMITS).actions())
                .containsExactly(new Action(Kind.REMOVE_ITEM, 3, item("escalope", 1), List.of()));
        assertThat(parse("enlève le riz de la boîte Karim", ctx, Set.of(), LIMITS).actions())
                .containsExactly(new Action(Kind.REMOVE_ITEM, 2, item("riz", 1), List.of()));
    }

    @Test
    void uneBoiteInexistanteNeChangeRien() {
        SamiContext ctx = new SamiContext(2, 1, List.of(), List.of());

        SamiReply r = parse("enlève le riz de la boîte 5", ctx, Set.of(), LIMITS);

        assertThat(r.actions()).isEmpty();
        assertThat(r.messages()).containsExactly("Je ne trouve pas la boîte 5. Tu en as 2.");
    }

    @Test
    void uneRupturePasDAjoutEtOnLeDitSansChiffre() {
        SamiReply r = parse("2 boîtes avec escalope", EMPTY, Set.of("escalope"), LIMITS);

        assertThat(r.actions()).isEmpty();
        assertThat(r.messages()).singleElement().satisfies(m -> {
            assertThat(m).contains("bientôt de retour");
            assertThat(m).doesNotContainPattern("\\d");
        });
    }

    @Test
    void lesExceptionsDemandentUneReformulationBoiteParBoite() {
        SamiReply r = parse("2 boites, chacune avec escalope sauf une avec pain complet");

        assertThat(r.actions()).isEmpty();
        assertThat(r.messages()).containsExactly(SamiParser.EXCEPTION);
    }

    @Test
    void laLimiteDeBoitesEstAppliqueeSansRien() {
        SamiReply r = parse("6 boites avec escalope", EMPTY, Set.of(), new SamiProperties(5, 20));

        assertThat(r.actions()).isEmpty();
        assertThat(r.messages()).containsExactly("Je peux préparer jusqu'à 5 boîtes à la fois.");
    }

    @Test
    void laLimiteDePortionsPorteSurToutesLesBoites() {
        // 3 boîtes × (1 escalope + 1 méchouia) = 6 portions > 5
        SamiReply r = parse("3 boîtes avec escalope et méchouia", EMPTY, Set.of(), new SamiProperties(10, 5));

        assertThat(r.actions()).isEmpty();
        assertThat(r.messages()).singleElement().satisfies(m -> assertThat(m).contains("au plus 5 portions"));
    }

    @Test
    void unTexteIncomprisNAjouteRienEtRepondAvecLeGabarit() {
        SamiReply r = parse("licorne arc-en-ciel");

        assertThat(r.actions()).isEmpty();
        assertThat(r.messages()).containsExactly(SamiParser.NOT_UNDERSTOOD);
    }

    @Test
    void lesMajusculesSontAcceptees() {
        // « BOULGOUR » en majuscules
        assertThat(parse("BOULGOUR").actions())
                .containsExactly(new Action(Kind.ADD_ITEM, null, item("boulgour", 1), List.of()));
    }
}
