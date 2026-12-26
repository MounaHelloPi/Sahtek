package com.sahtek.orders;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.orders.Pricing.Box;
import com.sahtek.orders.Pricing.Line;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** FR-32, FR-34, FR-41 : emballage par boîte, livraison partagée en millimes. */
class PricingTest {

    private static final Map<String, BigDecimal> PRICES = Map.of(
            "escalope", new BigDecimal("6.500"), "boulgour", new BigDecimal("2.000"), "pain", new BigDecimal("0.825"));
    private static final BigDecimal PACKAGING = new BigDecimal("0.600");
    private static final BigDecimal DELIVERY = new BigDecimal("4.000");

    private static Box box(String name, Line... lines) {
        return new Box(name, List.of(lines));
    }

    private static Pricing.Result price(boolean delivery, Box... boxes) {
        return Pricing.price(List.of(boxes), l -> PRICES.get(l.portionId()), PACKAGING, DELIVERY, delivery);
    }

    @Test
    void uneBoiteEnLivraisonPorteLEmballageEtToutesLesFrais() {
        var result = price(true, box("", new Line("escalope", 1), new Line("boulgour", 2)));

        assertThat(result.boxes().get(0).portions()).isEqualByComparingTo("10.500");
        assertThat(result.boxes().get(0).packaging()).isEqualByComparingTo("0.600");
        assertThat(result.boxes().get(0).delivery()).isEqualByComparingTo("4.000");
        assertThat(result.total()).isEqualByComparingTo("15.100");
    }

    @Test
    void aEmporterNeCompteAucuneLivraison() {
        var result = price(false, box("", new Line("boulgour", 1)));

        assertThat(result.deliveryTotal()).isEqualByComparingTo("0");
        assertThat(result.total()).isEqualByComparingTo("2.600");
    }

    @Test
    void chaqueBoiteRempliePorteSonEmballage() {
        var result = price(false, box("Sonia", new Line("boulgour", 1)), box("Karim", new Line("boulgour", 1)));

        assertThat(result.boxes()).extracting(Pricing.BoxPrice::packaging).allMatch(p -> p.compareTo(PACKAGING) == 0);
        assertThat(result.total()).isEqualByComparingTo("5.200");
    }

    @Test
    void laLivraisonSePartageEnMillimesEtLeResteVaAuxPremieresBoites() {
        // 4,000 DT entre 3 boîtes : 1,334 / 1,333 / 1,333.
        var result = price(true, box("a", new Line("boulgour", 1)), box("b", new Line("boulgour", 1)),
                box("c", new Line("boulgour", 1)));

        assertThat(result.boxes()).extracting(b -> b.delivery().toPlainString())
                .containsExactly("1.334", "1.333", "1.333");
    }

    @Test
    void laSommeDesSousTotauxEgaleToujoursLeTotal() {
        var result = price(true, box("a", new Line("pain", 3)), box("b", new Line("escalope", 1)),
                box("c", new Line("boulgour", 1), new Line("pain", 1)), box("d", new Line("pain", 7)),
                box("e", new Line("escalope", 2)), box("f", new Line("boulgour", 5)), box("g", new Line("pain", 1)));

        BigDecimal somme = result.boxes().stream().map(Pricing.BoxPrice::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(somme).isEqualByComparingTo(result.total());
        BigDecimal livraison = result.boxes().stream().map(Pricing.BoxPrice::delivery).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(livraison).isEqualByComparingTo("4.000");
    }

    @Test
    void lesPrixAvecDesMillimesNeSArrondissentPas() {
        var result = price(false, box("", new Line("pain", 3)));

        assertThat(result.boxes().get(0).portions()).isEqualByComparingTo("2.475");
    }
}
