package com.sahtek.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.access.MutableClock;
import com.sahtek.access.Sessions;
import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.PostgresTestBase;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import com.sahtek.learning.LexiconService.Answer;
import com.sahtek.recommendation.LearnedEntry;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Votes, politique de promotion, relecture admin, révocation, rétention, journal (ADR 0019). Horloge à la main,
 * aucun réseau, aucun LLM. Données simulées.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LexiconServiceTest extends PostgresTestBase {

    @TestConfiguration
    static class TestClock {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2027-01-04T10:00:00Z"));
        }
    }

    private static final Instant START = Instant.parse("2027-01-04T10:00:00Z");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired MutableClock clock;
    @Autowired LexiconService lexicon;
    @Autowired EventJournal journal;
    @Autowired CatalogProperties catalog;

    Set<String> ids;

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
        jdbc.execute("TRUNCATE sami_votes, sami_lexicon_candidates, sami_lexicon_entries");
        clock.set(START);
        ids = catalog.catalog().stream().map(CatalogProperties.PortionConfig::id).collect(Collectors.toSet());
    }

    private int yes(String session, String word, String portion) {
        return lexicon.answer(session, word, Answer.YES, portion, null, null, ids, Set.of());
    }

    private int no(String session, String word, String portion) {
        return lexicon.answer(session, word, Answer.NO, portion, null, null, ids, Set.of());
    }

    /** {@code n} clients distincts disent oui au couple. */
    private void clientsSay(int n, String word, String portion) {
        for (int i = 0; i < n; i++) {
            yes("client-" + word + portion + i, word, portion);
        }
    }

    private String candStatus(String word, String portion) {
        return jdbc.queryForObject("SELECT status FROM sami_lexicon_candidates WHERE word = ? AND portion_id = ?",
                String.class, word, portion);
    }

    private void dayTwo() {
        clock.advance(Duration.ofDays(2).plusMinutes(1));
    }

    @Test
    void unVoteSeulNeChangeRienAuLexique() {
        assertThat(yes("c1", "boulgur", "boulgour")).isEqualTo(1);

        assertThat(lexicon.activeEntries()).isEmpty();
        assertThat(candStatus("boulgur", "boulgour")).isEqualTo("CANDIDATE");
    }

    @Test
    void unClientNeVoteQuUneFoisParCouple() {
        for (int i = 0; i < 6; i++) {
            yes("meme-client", "boulgur", "boulgour");
        }

        Long votes = jdbc.queryForObject("SELECT count(*) FROM sami_votes", Long.class);
        assertThat(votes).isEqualTo(1);
        assertThat(lexicon.review().get(0).distinctClients()).isEqualTo(1);
    }

    @Test
    void unSeulClientQuiRepeteNeLaisseJamaisLaCandidatePretteALire() {
        for (int i = 0; i < 30; i++) {
            try {
                yes("spammeur", "boulgur", "boulgour");
            } catch (InvalidVoteException e) {
                assertThat(e.rateLimited()).isTrue();
            }
        }
        dayTwo();

        assertThat(lexicon.review().get(0).status()).isEqualTo("CANDIDATE");
    }

    @Test
    void desFauxClientsTresRapidesSontBloquesParLaDureeMinimale() {
        clientsSay(5, "boulgur", "boulgour"); // 5 clients en quelques secondes
        assertThat(candStatus("boulgur", "boulgour")).isEqualTo("CANDIDATE");

        clock.advance(Duration.ofHours(47));
        assertThat(lexicon.review().get(0).status()).isEqualTo("CANDIDATE");

        clock.advance(Duration.ofHours(2));
        assertThat(lexicon.review().get(0).status()).isEqualTo("READY_FOR_REVIEW");
    }

    @Test
    void sousLeSeuilDeClientsRienNEstPretALire() {
        clientsSay(4, "boulgur", "boulgour");
        dayTwo();

        assertThat(lexicon.review().get(0).status()).isEqualTo("CANDIDATE");
    }

    @Test
    void unTauxDAccordInsuffisantBloqueLaPromotion() {
        clientsSay(5, "boulgur", "boulgour");
        no("contre-1", "boulgur", "boulgour");
        no("contre-2", "boulgur", "boulgour");
        dayTwo();

        LexiconService.Candidate c = lexicon.review().get(0);
        assertThat(c.status()).isEqualTo("CANDIDATE");
        assertThat(c.agreement()).isLessThan(0.8);
    }

    @Test
    void seuleUneEntreeAccepteeChangeLeLexiqueActifEtLeJournalLeRejoue() {
        clientsSay(5, "boulgur", "boulgour");
        dayTwo();
        assertThat(lexicon.review().get(0).status()).isEqualTo("READY_FOR_REVIEW");
        assertThat(lexicon.activeEntries()).isEmpty();

        lexicon.accept("mouna", "boulgur", "boulgour");

        assertThat(lexicon.activeEntries()).containsExactly(new LearnedEntry("boulgur", "boulgour"));
        assertThat(lexicon.replayActive()).containsExactlyInAnyOrderElementsOf(lexicon.activeEntries());
        assertThat(candStatus("boulgur", "boulgour")).isEqualTo("PROMOTED");
        // La version d'une entrée est l'id de son événement de promotion.
        long version = jdbc.queryForObject("SELECT version FROM sami_lexicon_entries", Long.class);
        List<JournalEvent> promoted = journal.readByTypes(List.of(EventTypes.LEXICON_ENTRY_PROMOTED));
        assertThat(promoted).hasSize(1);
        assertThat(promoted.get(0).id()).isEqualTo(version);
        assertThat(promoted.get(0).payload().get("reviewer").asText()).isEqualTo("mouna");
    }

    @Test
    void onNeRelitPasUneCandidatePasEncorePrete() {
        clientsSay(2, "boulgur", "boulgour");

        assertThatThrownBy(() -> lexicon.accept("mouna", "boulgur", "boulgour"))
                .isInstanceOf(LexiconStateException.class);
        assertThat(lexicon.activeEntries()).isEmpty();
    }

    @Test
    void unRefusNEstJamaisReProposeEtLesVotesSuivantsSontIgnores() {
        clientsSay(5, "boulgur", "boulgour");
        dayTwo();
        lexicon.reject("mouna", "boulgur", "boulgour");

        assertThat(yes("nouveau", "boulgur", "boulgour")).isZero();
        clientsSay(8, "boulgur", "boulgour");
        dayTwo();

        assertThat(lexicon.review()).isEmpty();
        assertThat(candStatus("boulgur", "boulgour")).isEqualTo("REJECTED");
        assertThat(lexicon.activeEntries()).isEmpty();
    }

    @Test
    void unConflitBloqueLaCandidateJusquAuChoixDeLAdministrateur() {
        clientsSay(5, "truc", "riz");
        clientsSay(3, "truc", "patate");
        dayTwo();

        LexiconService.Candidate riz = lexicon.review().stream().filter(c -> c.portionId().equals("riz")).findFirst().orElseThrow();
        assertThat(riz.status()).isEqualTo("READY_FOR_REVIEW");
        assertThat(riz.conflict()).isTrue();
        assertThat(riz.rivals()).containsExactly("patate");

        lexicon.accept("mouna", "truc", "riz"); // « une seule portion »

        assertThat(lexicon.activeEntries()).containsExactly(new LearnedEntry("truc", "riz"));
        assertThat(candStatus("truc", "patate")).isEqualTo("REJECTED");
    }

    @Test
    void motAmbiguPromeutLesDeuxPortionsEtSamiDemanderaLequel() {
        clientsSay(5, "truc", "riz");
        clientsSay(5, "truc", "patate");
        dayTwo();

        lexicon.acceptAmbiguous("mouna", "truc", "riz");

        assertThat(lexicon.activeEntries()).containsExactlyInAnyOrder(
                new LearnedEntry("truc", "riz"), new LearnedEntry("truc", "patate"));
        assertThat(lexicon.replayActive()).containsExactlyInAnyOrderElementsOf(lexicon.activeEntries());
    }

    @Test
    void uneRevocationRetireLEntreeMaisLHistoriqueResteDansLeJournal() {
        clientsSay(5, "boulgur", "boulgour");
        dayTwo();
        lexicon.accept("mouna", "boulgur", "boulgour");

        lexicon.revoke("mouna", "boulgur", "boulgour");

        assertThat(lexicon.activeEntries()).isEmpty();
        assertThat(lexicon.replayActive()).isEmpty();
        assertThat(journal.readByTypes(List.of(EventTypes.LEXICON_ENTRY_PROMOTED, EventTypes.LEXICON_ENTRY_REVOKED)))
                .hasSize(2);
        assertThat(yes("autre", "boulgur", "boulgour")).isZero();
    }

    @Test
    void nonCEstYDonneUnVoteContreEtUnVotePour() {
        lexicon.answer("c1", "boulgur", Answer.OTHER, "riz", "boulgour", null, ids, Set.of());

        Long against = jdbc.queryForObject("SELECT count(*) FROM sami_votes WHERE NOT positive AND portion_id = 'riz'", Long.class);
        Long pour = jdbc.queryForObject("SELECT count(*) FROM sami_votes WHERE positive AND portion_id = 'boulgour'", Long.class);
        assertThat(against).isEqualTo(1);
        assertThat(pour).isEqualTo(1);
    }

    @Test
    void aucuneDesPortionsEstUnVoteContreChaqueOptionSansCreerDeCandidate() {
        lexicon.answer("c1", "zorglub", Answer.NONE, null, null, List.of("riz", "patate"), ids, Set.of());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM sami_votes WHERE NOT positive", Long.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sami_lexicon_candidates", Long.class)).isZero();
    }

    @Test
    void laValidationDeFormeRefuseLesMotsQuiNeDoiventJamaisEtreAppris() {
        for (String bad : List.of("boulgur2", "برغل", "deux", "enleve", "boite", "je veux 2 boites avec du riz", "a",
                "x".repeat(25), "riz!")) {
            assertThatThrownBy(() -> yes("c", bad, "boulgour")).as(bad).isInstanceOf(InvalidVoteException.class);
        }
        assertThatThrownBy(() -> lexicon.answer("c", "sami", Answer.YES, "boulgour", null, null, ids, Set.of("sami")))
                .isInstanceOf(InvalidVoteException.class);
        assertThatThrownBy(() -> yes("c", "boulgur", "portion-inconnue")).isInstanceOf(InvalidVoteException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sami_votes", Long.class)).isZero();
    }

    @Test
    void lesVotesSontPlafonnesParSessionEtParMinute() {
        for (int i = 0; i < 10; i++) {
            yes("rapide", "mot" + "abcdefghij".charAt(i), "boulgour");
        }
        assertThatThrownBy(() -> yes("rapide", "motz", "boulgour")).isInstanceOf(InvalidVoteException.class)
                .satisfies(e -> assertThat(((InvalidVoteException) e).rateLimited()).isTrue());

        clock.advance(Duration.ofMinutes(2));
        assertThat(yes("rapide", "motz", "boulgour")).isEqualTo(1);
    }

    @Test
    void lesCandidatesNonPromuesSontEffaceesApresLaRetentionMaisPasLesRefus() {
        clientsSay(5, "vieux", "riz");
        clientsSay(5, "refuse", "riz");
        dayTwo();
        lexicon.reject("mouna", "refuse", "riz");

        clock.advance(Duration.ofDays(31));
        lexicon.refresh();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM sami_lexicon_candidates WHERE word = 'vieux'", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sami_lexicon_candidates WHERE word = 'refuse'", Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sami_votes", Long.class)).isZero();
    }

    @Test
    void leJournalNeContientAucunTexteLibreNiIdentifiantDeClient() {
        yes("session-secrete-123", "boulgur", "boulgour");

        List<JournalEvent> events = journal.readByTypes(List.of(EventTypes.SAMI_QUESTION_ANSWERED,
                EventTypes.LEXICON_CANDIDATE_RECORDED));
        assertThat(events).hasSize(2);
        for (JournalEvent e : events) {
            assertThat(e.payload().toString()).doesNotContain("session").doesNotContain("secrete");
            assertThat(e.payload().propertyNames()).isSubsetOf("word", "answer", "portionId", "chosenPortionId");
        }
        assertThat(jdbc.queryForObject("SELECT voter FROM sami_votes", String.class)).hasSize(64).doesNotContain("session");
    }

    // ---------------------------------------------------------------- HTTP

    private String answerJson(String word, String answer, String portion) {
        return "{\"word\":\"%s\",\"answer\":\"%s\",\"portionId\":\"%s\"}".formatted(word, answer, portion);
    }

    @Test
    void lEcranDeRelectureEstReserveALAdministrateurCoteServeur() throws Exception {
        mvc.perform(get("/api/admin/sami/lexicon")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/sami/lexicon").session(Sessions.cuisine(clock))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/sami/lexicon").session(Sessions.operateur(clock))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/sami/lexicon/accept").session(Sessions.operateur(clock))
                .contentType(MediaType.APPLICATION_JSON).content("{\"word\":\"a\",\"portionId\":\"riz\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/sami/lexicon").session(Sessions.admin(clock))).andExpect(status().isOk());
    }

    @Test
    void deLaReponseDUnClientALaProchainePhraseDeToutLeMonde() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/assistant/answer").contentType(MediaType.APPLICATION_JSON)
                    .content(answerJson("boulghour", "YES", "boulgour")).session(new org.springframework.mock.web.MockHttpSession()))
                    .andExpect(status().isOk());
        }
        dayTwo();
        var admin = Sessions.admin(clock);
        mvc.perform(get("/api/admin/sami/lexicon").session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].word").value("boulghour"))
                .andExpect(jsonPath("$.candidates[0].status").value("READY_FOR_REVIEW"))
                .andExpect(jsonPath("$.candidates[0].distinctClients").value(5));
        // Avant relecture, le mot n'est qu'une faute à confirmer.
        String phrase = "{\"text\":\"2 boîtes avec boulghour\",\"boxCount\":0,\"activeBox\":0}";
        mvc.perform(post("/api/assistant/parse").contentType(MediaType.APPLICATION_JSON).content(phrase))
                .andExpect(status().isOk());

        mvc.perform(post("/api/admin/sami/lexicon/accept").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"boulghour\",\"portionId\":\"boulgour\"}")).andExpect(status().isOk());

        mvc.perform(post("/api/assistant/parse").contentType(MediaType.APPLICATION_JSON).content(phrase))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions.length()").value(0))
                .andExpect(jsonPath("$.actions[0].kind").value("NEW_BOXES"))
                .andExpect(jsonPath("$.stats.learnedUsed").value(true));
        // Un second refus : déjà traitée.
        mvc.perform(post("/api/admin/sami/lexicon/accept").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"boulghour\",\"portionId\":\"boulgour\"}")).andExpect(status().isConflict());
    }

    @Test
    void laQuestionDeSamiNEnvoieJamaisDeStock() throws Exception {
        String phrase = "{\"text\":\"2 boîtes avec boulgur\",\"boxCount\":0,\"activeBox\":0}";
        mvc.perform(post("/api/assistant/parse").contentType(MediaType.APPLICATION_JSON).content(phrase))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].word").value("boulgur"))
                .andExpect(jsonPath("$.questions[0].options[0].portionId").value("boulgour"))
                .andExpect(jsonPath("$.questions[0].options[0].available").isBoolean())
                .andExpect(jsonPath("$.questions[0].options[0].stock").doesNotExist())
                .andExpect(jsonPath("$.questions[0].options[0].quantity").doesNotExist());
    }

    @Test
    void unVoteInvalideDonneUne400EtLeDebitUne429() throws Exception {
        mvc.perform(post("/api/assistant/answer").contentType(MediaType.APPLICATION_JSON)
                .content(answerJson("riz2", "YES", "riz"))).andExpect(status().isBadRequest());
        var session = new org.springframework.mock.web.MockHttpSession();
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/assistant/answer").session(session).contentType(MediaType.APPLICATION_JSON)
                    .content(answerJson("mot" + "abcdefghij".charAt(i), "YES", "riz"))).andExpect(status().isOk());
        }
        mvc.perform(post("/api/assistant/answer").session(session).contentType(MediaType.APPLICATION_JSON)
                .content(answerJson("motz", "YES", "riz"))).andExpect(status().isTooManyRequests());
    }

    @Test
    void unVisiteurQuiEnvoieTropDeMessagesEstRefuseEtLaVitrineNEnSouffrePas() throws Exception {
        var session = new org.springframework.mock.web.MockHttpSession();
        String phrase = "{\"text\":\"2 boîtes avec escalope\",\"boxCount\":0,\"activeBox\":0}";
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/assistant/parse").session(session).contentType(MediaType.APPLICATION_JSON)
                    .content(phrase)).andExpect(status().isOk());
        }
        mvc.perform(post("/api/assistant/parse").session(session).contentType(MediaType.APPLICATION_JSON)
                .content(phrase)).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("vitrine")));
        // Un autre visiteur n'est pas touché, et une minute plus tard le premier repart.
        mvc.perform(post("/api/assistant/parse").session(new org.springframework.mock.web.MockHttpSession())
                .contentType(MediaType.APPLICATION_JSON).content(phrase)).andExpect(status().isOk());
        clock.advance(Duration.ofMinutes(2));
        mvc.perform(post("/api/assistant/parse").session(session).contentType(MediaType.APPLICATION_JSON)
                .content(phrase)).andExpect(status().isOk());
    }
}
