package com.sahtek.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.engine.AlertLevel;
import com.sahtek.engine.Launch;
import com.sahtek.engine.LaunchInput;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RulesRecommenderTest {

    private static final LaunchInput INPUT = new LaunchInput("escalope", 3, 0, List.of(),
            Instant.parse("2027-01-04T11:00:00Z"), Instant.parse("2027-01-04T10:00:00Z"));

    @Test
    void reprendLaDecisionDeLaPolitiqueEtLExpliqueParSesChiffres() {
        var launch = new Launch(AlertLevel.URGENT, 7.4, 6);
        var proposal = new RulesRecommender(in -> Optional.of(launch)).propose(INPUT);

        assertThat(proposal).isPresent();
        assertThat(proposal.get().launch()).isEqualTo(launch);
        assertThat(proposal.get().explanation()).isEqualTo(
                "Au rythme de vente récent, rupture dans 7 min : lot de 6 portions.");
    }

    @Test
    void sansProductionNiStockLExplicationLeDit() {
        var proposal = new RulesRecommender(in -> Optional.of(
                new Launch(AlertLevel.OUT, Double.POSITIVE_INFINITY, 4))).propose(INPUT);

        assertThat(proposal.get().explanation()).startsWith("Rien en vitrine");
    }

    @Test
    void sansDecisionAucuneProposition() {
        assertThat(new RulesRecommender(in -> Optional.empty()).propose(INPUT)).isEmpty();
    }
}
