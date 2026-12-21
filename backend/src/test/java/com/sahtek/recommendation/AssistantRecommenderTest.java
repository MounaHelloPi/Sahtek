package com.sahtek.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.engine.LinearTrendDemand;
import com.sahtek.engine.LaunchInput;
import com.sahtek.engine.Sale;
import com.sahtek.engine.TrendParams;
import com.sahtek.engine.TrendPortion;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AssistantRecommenderTest {

    // 12:00 à Tunis (UTC+1 en hiver) = 11:00 UTC
    private static final Instant NOW = Instant.parse("2027-01-04T11:00:00Z");
    private static final Instant LONG_AGO = NOW.minusSeconds(6 * 3600);
    private static final TrendParams TREND = new TrendParams("Africa/Tunis", 5, 30, 0.5, 1.0, 2,
            List.of(4, 6, 8, 12), 4, 12, 1.0);
    // profil de 12 h : 1 portion/min ; cuisson 10 min ; stock minimum 4
    private static final TrendPortion ESCALOPE = new TrendPortion(10, 4, Map.of(12, 1.0));
    private static final AssistantRecommender ASSISTANT = new AssistantRecommender(new AssistantParams(0.5), TREND,
            Map.of("escalope", ESCALOPE), new LinearTrendDemand(1.0));

    /** {@code perMinute} portions par minute pendant les {@code minutes} dernières minutes. */
    private static List<Sale> steady(int perMinute, int minutes) {
        List<Sale> sales = new ArrayList<>();
        for (int m = 0; m < minutes; m++) {
            sales.add(new Sale(NOW.minusSeconds(m * 60L), perMinute));
        }
        return sales;
    }

    private static LaunchInput input(int ready, List<Sale> sales) {
        return new LaunchInput("escalope", ready, 0, sales, NOW, LONG_AGO);
    }

    @Test
    void sansRuptureImminenteAucuneProposition() {
        assertThat(ASSISTANT.propose(input(50, steady(1, 30)))).isEmpty();
    }

    @Test
    void ventesConformesAuProfilGardentLExplicationParDefaut() {
        var proposal = ASSISTANT.propose(input(0, steady(1, 30)));

        assertThat(proposal).isPresent();
        assertThat(proposal.get().explanation()).isEqualTo(AssistantRecommender.DEFAULT_EXPLANATION);
    }

    @Test
    void ventesTropDifferentesDuProfilBasculentSurLesVentesObservees() {
        var proposal = ASSISTANT.propose(input(0, steady(3, 30)));

        assertThat(proposal).isPresent();
        assertThat(proposal.get().explanation())
                .contains("base sur les ventes observées")
                .contains("200 %");
        // Base observée : 3 portions/min, horizon 15 min : le lot est au plus grand palier.
        assertThat(proposal.get().launch().quantity()).isEqualTo(12);
    }

    @Test
    void sansProfilPourLHeureLExplicationParDefaut() {
        var noProfile = new AssistantRecommender(new AssistantParams(0.5), TREND,
                Map.of("escalope", new TrendPortion(10, 4, Map.of())), new LinearTrendDemand(1.0));

        var proposal = noProfile.propose(input(0, steady(3, 30)));

        assertThat(proposal).isPresent();
        assertThat(proposal.get().explanation()).isEqualTo(AssistantRecommender.DEFAULT_EXPLANATION);
    }

    @Test
    void unSeuilTropHautNeBasculeJamais() {
        var never = new AssistantRecommender(new AssistantParams(Double.MAX_VALUE), TREND,
                Map.of("escalope", ESCALOPE), new LinearTrendDemand(1.0));

        assertThat(never.propose(input(0, steady(3, 30))).get().explanation())
                .isEqualTo(AssistantRecommender.DEFAULT_EXPLANATION);
    }
}
