package com.sahtek.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.access.MutableClock;
import com.sahtek.access.Role;
import com.sahtek.access.SessionUser;
import com.sahtek.access.Sessions;
import com.sahtek.catalogstock.PostgresTestBase;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.recommendation.SamiLearningProperties;
import com.sahtek.settings.InvalidSettingException;
import com.sahtek.settings.SettingKeys;
import com.sahtek.settings.SettingsService;
import java.time.Instant;
import java.util.Map;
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

/** Backoffice d'entraînement de Sami : accès admin, essai à blanc, consommation depuis le journal, seuils à chaud. */
@SpringBootTest
@AutoConfigureMockMvc
class SamiTrainingTest extends PostgresTestBase {

    @TestConfiguration
    static class TestClock {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2027-01-04T10:00:00Z"));
        }
    }

    private static final String BASE = "/api/admin/sami/training/";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired MutableClock clock;
    @Autowired EventJournal journal;
    @Autowired LexiconService lexicon;
    @Autowired SettingsService settings;
    @Autowired com.sahtek.orders.SamiLearningSettings learning;

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
        jdbc.execute("TRUNCATE sami_votes, sami_lexicon_candidates, sami_lexicon_entries");
        clock.set(Instant.parse("2027-01-04T10:00:00Z"));
    }

    @Test
    void toutEstReserveALAdministrateurCoteServeur() throws Exception {
        for (String path : new String[] {"dictionary", "context", "consumption", "steps"}) {
            mvc.perform(get(BASE + path)).andExpect(status().isUnauthorized());
            mvc.perform(get(BASE + path).session(Sessions.cuisine(clock))).andExpect(status().isForbidden());
            mvc.perform(get(BASE + path).session(Sessions.operateur(clock))).andExpect(status().isForbidden());
            mvc.perform(get(BASE + path).session(Sessions.admin(clock))).andExpect(status().isOk());
        }
        mvc.perform(post(BASE + "explain").session(Sessions.operateur(clock)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"escalope\"}")).andExpect(status().isForbidden());
        mvc.perform(post(BASE + "correct").session(Sessions.operateur(clock)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"a\",\"oldPortionId\":\"b\",\"newPortionId\":\"c\"}")).andExpect(status().isForbidden());
    }

    @Test
    void l_essaiEstABlancEtNeJournaliseRien() throws Exception {
        long before = journal.readAll().size();
        mvc.perform(post(BASE + "explain").session(Sessions.admin(clock)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"2 boites avec escalope et kosksi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boxes").value(1))
                .andExpect(jsonPath("$.recognized").value(1))
                .andExpect(jsonPath("$.unresolved").value(1));
        assertThat(journal.readAll()).hasSize((int) before);
    }

    @Test
    void sansFournisseurLaConsommationEstNulleEtLEcranLeDit() throws Exception {
        mvc.perform(get(BASE + "consumption").session(Sessions.admin(clock)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providerConfigured").value(false))
                .andExpect(jsonPath("$.calls").value(0))
                .andExpect(jsonPath("$.inputTokens").value(0));
    }

    @Test
    void laConsommationVientDuJournal() throws Exception {
        journal.append(EventTypes.SAMI_LLM_CALLED, 1, Map.of("words", 2, "cacheHits", 1, "provider", true,
                "inputTokens", 300, "outputTokens", 12, "outcome", "OK"));
        journal.append(EventTypes.SAMI_LLM_CALLED, 1, Map.of("words", 1, "cacheHits", 1, "provider", false,
                "inputTokens", 0, "outputTokens", 0, "outcome", "CACHE"));
        mvc.perform(get(BASE + "consumption?days=7").session(Sessions.admin(clock)))
                .andExpect(jsonPath("$.calls").value(1))
                .andExpect(jsonPath("$.inputTokens").value(300))
                .andExpect(jsonPath("$.outputTokens").value(12))
                .andExpect(jsonPath("$.cacheHits").value(2))
                .andExpect(jsonPath("$.perDay.length()").value(7))
                .andExpect(jsonPath("$.outcomes.CACHE").value(1));
    }

    @Test
    void leContexteNeContientNiPhraseNiStock() throws Exception {
        String body = mvc.perform(get(BASE + "context").session(Sessions.admin(clock))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).contains("Catalogue").doesNotContain("stock");
    }

    @Test
    void corrigerUnMotAppris_retireLAncienSensEtPoseLeNouveau() throws Exception {
        jdbc.update("INSERT INTO sami_lexicon_entries(word, portion_id, status, version, reviewer, reviewed_at) "
                + "VALUES ('kosksi', 'escalope', 'ACTIVE', 1, 'mouna', now())");
        var admin = Sessions.admin(clock);
        mvc.perform(post(BASE + "correct").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"kosksi\",\"oldPortionId\":\"escalope\",\"newPortionId\":\"boulgour\"}"))
                .andExpect(status().isOk());
        assertThat(lexicon.activeEntries()).extracting(e -> e.word() + ">" + e.portionId()).containsExactly("kosksi>boulgour");
        assertThat(journal.readByTypes(java.util.List.of(EventTypes.LEXICON_ENTRY_REVOKED, EventTypes.LEXICON_ENTRY_PROMOTED)))
                .hasSize(2);
        mvc.perform(post(BASE + "correct").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"kosksi\",\"oldPortionId\":\"boulgour\",\"newPortionId\":\"inconnue\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void lesSeuilsDeSamiSeReglentAChaudEtRestentCoherents() {
        SessionUser admin = new SessionUser("acc-admin", "Admin", Role.ADMIN, clock.instant());
        assertThat(learning.current().acceptThreshold()).isEqualTo(0.85);
        settings.change(admin, Map.of(SettingKeys.SAMI_ACCEPT, "0.9", SettingKeys.SAMI_MAX_QUESTIONS, "1"), "");
        SamiLearningProperties now = learning.current();
        assertThat(now.acceptThreshold()).isEqualTo(0.9);
        assertThat(now.maxQuestionsPerSentence()).isEqualTo(1);
        assertThatThrownBy(() -> settings.change(admin, Map.of(SettingKeys.SAMI_CONFIRM, "0.95"), "x"))
                .isInstanceOf(InvalidSettingException.class);
        assertThat(journal.readByTypes(java.util.List.of(EventTypes.SETTING_CHANGED))).hasSize(2);
    }
}
