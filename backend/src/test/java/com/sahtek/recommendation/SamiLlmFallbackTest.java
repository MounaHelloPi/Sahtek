package com.sahtek.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.recommendation.provider.ProviderClient;
import com.sahtek.recommendation.provider.ProviderException;
import com.sahtek.recommendation.provider.ProviderProperties;
import com.sahtek.recommendation.provider.ProviderProperties.Kind;
import com.sahtek.recommendation.provider.ProviderRequest;
import com.sahtek.recommendation.provider.ProviderResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Repli LLM de Sami : cascade, cache exact, plafonds, validation contre le catalogue, repli sans fournisseur. Faux fournisseur seulement. */
class SamiLlmFallbackTest {

    private static final List<SamiPortion> CATALOG = List.of(
            new SamiPortion("riz", "Riz"), new SamiPortion("quinoa", "Quinoa"), new SamiPortion("saumon", "Saumon"));
    private static final SamiContext EMPTY = new SamiContext(0, 0, List.of(), List.of());

    static final class Clk extends Clock {
        Instant now = Instant.parse("2027-01-04T10:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId z) { return this; }
        @Override public Instant instant() { return now; }
    }

    /** Fournisseur compté : répond selon une table, sans réseau. */
    static final class Counting implements ProviderClient {
        final AtomicInteger calls = new AtomicInteger();
        final List<ProviderRequest> seen = new ArrayList<>();
        Map<String, String> answers = Map.of("zorglub", "quinoa", "blorp", "inconnu");
        ProviderException failure;

        @Override
        public ProviderResponse complete(ProviderRequest request) {
            calls.incrementAndGet();
            seen.add(request);
            if (failure != null) {
                throw failure;
            }
            String words = request.context().lines().filter(l -> l.startsWith("Mots : ")).findFirst().orElse("").substring(7);
            String text = String.join("\n", java.util.Arrays.stream(words.split(", "))
                    .map(w -> w + "=" + answers.getOrDefault(w, "aucune")).toList());
            return new ProviderResponse(text, 100, 10);
        }
    }

    private final Clk clock = new Clk();
    private final Counting provider = new Counting();
    private final List<SamiLlmFallback.Call> log = new ArrayList<>();

    private SamiLlmFallback fallback(Kind kind) {
        SamiLlmFallback f = new SamiLlmFallback(provider, new ProviderProperties(kind, 800, 200, 100, null, null),
                SamiLlmProperties.defaults(), clock);
        f.onCall(log::add);
        return f;
    }

    @Test
    void sansFournisseurAucunAppelEtLesReglesRestentSeules() {
        SamiLlmFallback f = fallback(Kind.NONE);

        assertThat(f.resolve("s1", List.of("zorglub"), CATALOG)).isEmpty();
        assertThat(provider.calls).hasValue(0);
        assertThat(log).isEmpty();
    }

    @Test
    void laSortieEstValideeContreLeCatalogueEtAucuneEstAcceptee() {
        SamiLlmFallback f = fallback(Kind.FAKE);

        Map<String, String> r = f.resolve("s1", List.of("zorglub", "blorp", "inconnu"), CATALOG);

        assertThat(r).containsExactly(Map.entry("zorglub", "quinoa")); // « blorp=inconnu » : portion hors catalogue, ignorée
        assertThat(provider.calls).hasValue(1);
    }

    @Test
    void leContexteEnvoyeNeContientQueLeCatalogueEtLesMotsInconnus() {
        SamiLlmFallback f = fallback(Kind.FAKE);
        SamiParser parser = new SamiParser(new SamiProperties(10, 20));

        parser.parse("bonjour, 2 boîtes avec zorglub pour Sonia", CATALOG, Set.of("riz"), EMPTY, List.of(),
                f.forSession("s1", CATALOG));

        String sent = provider.seen.get(0).instructions() + provider.seen.get(0).context();
        assertThat(sent).contains("Mots : zorglub").contains("riz=Riz");
        assertThat(sent).doesNotContain("bonjour").doesNotContain("Sonia").doesNotContain("boîtes").doesNotContain("stock");
    }

    @Test
    void uneSuggestionDuLlmDevientUneQuestionJamaisUnAjout() {
        SamiLlmFallback f = fallback(Kind.FAKE);

        SamiReply r = new SamiParser(new SamiProperties(10, 20)).parse("2 boîtes avec zorglub", CATALOG, Set.of(), EMPTY,
                List.of(), f.forSession("s1", CATALOG));

        assertThat(r.actions()).isEmpty();
        assertThat(r.questions()).hasSize(1);
        assertThat(r.questions().get(0).source()).isEqualTo("LLM");
        assertThat(r.questions().get(0).confidence()).isEqualTo(0.60);
        assertThat(r.questions().get(0).options()).extracting(SamiReply.Option::portionId).containsExactly("quinoa");
        assertThat(r.messages()).noneMatch(m -> m.contains("je ne connais pas"));
        assertThat(r.stats().llmWords()).isEqualTo(1);
    }

    @Test
    void leCacheExactEvitePlusieursAppelsPourLeMemeMot() {
        SamiLlmFallback f = fallback(Kind.FAKE);

        f.resolve("s1", List.of("zorglub"), CATALOG);
        Map<String, String> again = f.resolve("s2", List.of("zorglub"), CATALOG);
        f.resolve("s3", List.of("blorp"), CATALOG);
        f.resolve("s4", List.of("blorp"), CATALOG); // « aucune » aussi est mis en cache

        assertThat(again).containsEntry("zorglub", "quinoa");
        assertThat(provider.calls).hasValue(2);
        assertThat(log).extracting(SamiLlmFallback.Call::outcome).containsExactly("OK", "CACHE", "OK", "CACHE");
        assertThat(log.get(1).inputTokens()).isZero();
    }

    @Test
    void leCacheExpireEtChangeAvecLaVersionDuCatalogue() {
        SamiLlmFallback f = fallback(Kind.FAKE);
        f.resolve("s1", List.of("zorglub"), CATALOG);

        f.resolve("s2", List.of("zorglub"), List.of(new SamiPortion("riz", "Riz"), new SamiPortion("quinoa", "Quinoa")));
        assertThat(provider.calls).hasValue(2); // autre catalogue : autre clé

        clock.now = clock.now.plus(Duration.ofHours(25));
        f.resolve("s3", List.of("zorglub"), CATALOG);
        assertThat(provider.calls).hasValue(3); // durée de vie dépassée
    }

    @Test
    void lePlafondParSessionStopperLesAppelsSansLesAutresSessions() {
        SamiLlmFallback f = fallback(Kind.FAKE);

        f.resolve("s1", List.of("aaa"), CATALOG);
        f.resolve("s1", List.of("bbb"), CATALOG);
        Map<String, String> third = f.resolve("s1", List.of("ccc"), CATALOG);
        f.resolve("s2", List.of("ddd"), CATALOG);

        assertThat(third).isEmpty();
        assertThat(provider.calls).hasValue(3); // s1 : 2 appels, s2 : 1
        assertThat(log).extracting(SamiLlmFallback.Call::outcome).containsExactly("OK", "OK", "SESSION_CAP", "OK");

        clock.now = clock.now.plus(Duration.ofHours(25));
        f.resolve("s1", List.of("eee"), CATALOG);
        assertThat(provider.calls).hasValue(4);
    }

    @Test
    void unNombreDeMotsParAppelBorneLaDemande() {
        SamiLlmFallback f = fallback(Kind.FAKE);

        f.resolve("s1", List.of("a1", "b2", "c3", "d4", "e5"), CATALOG);

        assertThat(provider.seen.get(0).context()).contains("Mots : a1, b2, c3").doesNotContain("d4");
    }

    @Test
    void uneErreurDuFournisseurLaisseLesReglesSeulesSansRienCacher() {
        SamiLlmFallback f = fallback(Kind.FAKE);
        provider.failure = new ProviderException(ProviderException.Kind.UNAVAILABLE, "hors ligne");

        SamiReply r = new SamiParser(new SamiProperties(10, 20)).parse("2 boîtes avec zorglub", CATALOG, Set.of(), EMPTY,
                List.of(), f.forSession("s1", CATALOG));

        assertThat(r.questions()).isEmpty();
        assertThat(r.messages()).anyMatch(m -> m.contains("zorglub") && m.contains("choisis dans la liste"));
        assertThat(log.get(0).outcome()).isEqualTo("UNAVAILABLE");

        provider.failure = null;
        assertThat(f.resolve("s2", List.of("zorglub"), CATALOG)).containsEntry("zorglub", "quinoa");
    }

    @Test
    void lePlafondQuotidienEtLeBudgetDuFournisseurFontRepliSansExceptionNiAppel() {
        SamiLlmFallback daily = SamiLlmFallback.withFake(Map.of("zorglub", "quinoa", "blorp", "riz"),
                SamiLlmProperties.defaults(), 800, 1, clock);
        List<SamiLlmFallback.Call> calls = new ArrayList<>();
        daily.onCall(calls::add);

        daily.resolve("s1", List.of("zorglub"), CATALOG);
        Map<String, String> second = daily.resolve("s2", List.of("blorp"), CATALOG);

        assertThat(second).isEmpty();
        assertThat(calls).extracting(SamiLlmFallback.Call::outcome).containsExactly("OK", "QUOTA");

        SamiLlmFallback tiny = SamiLlmFallback.withFake(Map.of(), SamiLlmProperties.defaults(), 5, 10, clock);
        List<SamiLlmFallback.Call> small = new ArrayList<>();
        tiny.onCall(small::add);
        assertThat(tiny.resolve("s1", List.of("zorglub"), CATALOG)).isEmpty();
        assertThat(small.get(0).outcome()).isEqualTo("BUDGET_EXCEEDED");
    }

    @Test
    void memeSessionMemeEntreeMemeSortieAvecLeFauxFournisseur() {
        SamiLlmFallback a = SamiLlmFallback.withFake(Map.of("zorglub", "quinoa"), SamiLlmProperties.defaults(), 800, 10, clock);
        SamiLlmFallback b = SamiLlmFallback.withFake(Map.of("zorglub", "quinoa"), SamiLlmProperties.defaults(), 800, 10, clock);
        SamiParser parser = new SamiParser(new SamiProperties(10, 20));

        SamiReply ra = parser.parse("avec zorglub", CATALOG, Set.of(), EMPTY, List.of(), a.forSession("s", CATALOG));
        SamiReply rb = parser.parse("avec zorglub", CATALOG, Set.of(), EMPTY, List.of(), b.forSession("s", CATALOG));

        assertThat(ra).isEqualTo(rb);
    }
}
