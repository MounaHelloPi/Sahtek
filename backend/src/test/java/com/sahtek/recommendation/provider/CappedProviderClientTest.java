package com.sahtek.recommendation.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sahtek.recommendation.provider.ProviderException.Kind;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CappedProviderClientTest {

    /** Horloge réglable, pour tester le passage au jour suivant. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }
    }

    private final AtomicInteger delegateCalls = new AtomicInteger();
    private final ProviderClient delegate = request -> {
        delegateCalls.incrementAndGet();
        return new ProviderResponse("ok", 1, 1);
    };

    @Test
    void uneDemandeAuDelaDuBudgetDEntreeNEstPasEnvoyee() {
        var client = new CappedProviderClient(delegate, 10, 100, new MutableClock(Instant.parse("2027-01-04T10:00:00Z")));

        // 200 caractères ≈ 50 tokens > 10
        String big = "x".repeat(200);
        assertThatThrownBy(() -> client.complete(new ProviderRequest("", big)))
                .isInstanceOfSatisfying(ProviderException.class,
                        e -> assertThat(e.kind()).isEqualTo(Kind.BUDGET_EXCEEDED));
        assertThat(delegateCalls).hasValue(0);
    }

    @Test
    void lePlafondQuotidienCoupeLesAppelsEtSeRemetAuJourSuivant() {
        MutableClock clock = new MutableClock(Instant.parse("2027-01-04T10:00:00Z"));
        var client = new CappedProviderClient(delegate, 800, 2, clock);
        ProviderRequest small = new ProviderRequest("c", "x");

        client.complete(small);
        client.complete(small);
        assertThatThrownBy(() -> client.complete(small))
                .isInstanceOfSatisfying(ProviderException.class, e -> assertThat(e.kind()).isEqualTo(Kind.QUOTA));
        assertThat(delegateCalls).hasValue(2);
        assertThat(client.callsToday()).isEqualTo(2);

        clock.advance(Duration.ofHours(15)); // jour UTC suivant
        client.complete(small);
        assertThat(delegateCalls).hasValue(3);
        assertThat(client.callsToday()).isEqualTo(1);
    }

    @Test
    void uneTentativeEchoueeCompteAussiDansLePlafond() {
        ProviderClient failing = request -> {
            delegateCalls.incrementAndGet();
            throw new ProviderException(Kind.UNAVAILABLE, "hors ligne");
        };
        var client = new CappedProviderClient(failing, 800, 1, new MutableClock(Instant.parse("2027-01-04T10:00:00Z")));
        ProviderRequest small = new ProviderRequest("c", "x");

        assertThatThrownBy(() -> client.complete(small)).isInstanceOf(ProviderException.class);
        assertThatThrownBy(() -> client.complete(small))
                .isInstanceOfSatisfying(ProviderException.class, e -> assertThat(e.kind()).isEqualTo(Kind.QUOTA));
        assertThat(delegateCalls).hasValue(1);
    }
}
