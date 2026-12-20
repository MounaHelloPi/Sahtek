package com.sahtek.kitchen;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UnconfirmedAlertsTest {

    private static final Instant T0 = Instant.parse("2027-01-04T11:00:00Z");

    @Test
    void lAttenteCommenceALaPremiereApparitionEtSEffaceQuandLAlerteDisparaît() {
        var tracker = new UnconfirmedAlerts();

        assertThat(tracker.update(Set.of("escalope"), T0)).containsEntry("escalope", T0);
        // Toujours là 4 min plus tard : l'attente continue depuis T0.
        var later = tracker.update(Set.of("escalope"), T0.plusSeconds(240));
        assertThat(later).containsEntry("escalope", T0);
        assertThat(UnconfirmedAlerts.minutesSince(later.get("escalope"), T0.plusSeconds(240))).isEqualTo(4);

        // Un lot la couvre : l'alerte disparaît, la suivante repart de zéro.
        assertThat(tracker.update(Set.of(), T0.plusSeconds(300))).isEmpty();
        assertThat(tracker.update(Set.of("escalope"), T0.plusSeconds(360)))
                .containsEntry("escalope", T0.plusSeconds(360));
    }

    @Test
    void lesAlertesSontSuiviesPortionParPortion() {
        var tracker = new UnconfirmedAlerts();
        tracker.update(Set.of("escalope"), T0);
        var both = tracker.update(Set.of("escalope", "boulgour"), T0.plusSeconds(120));

        assertThat(both).containsEntry("escalope", T0).containsEntry("boulgour", T0.plusSeconds(120));
    }
}
