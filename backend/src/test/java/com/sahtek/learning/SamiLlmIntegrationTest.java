package com.sahtek.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.catalogstock.PostgresTestBase;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/** Le repli LLM de bout en bout avec le faux fournisseur : question au client, journal sans texte, cache, plafond de session. */
@SpringBootTest(properties = {
        "sahtek.recommendation.provider.kind=FAKE",
        "sahtek.recommendation.provider.max-input-tokens=2000",
        "sahtek.recommendation.provider.max-output-tokens=200",
        "sahtek.recommendation.provider.daily-call-cap=50",
        "sahtek.recommendation.provider.fake.answers.zorglub=patate",
        "sahtek.recommendation.provider.fake.answers.krabouf=riz",
        "sahtek.recommendation.sami.chat.max-messages-per-minute=100"})
@AutoConfigureMockMvc
class SamiLlmIntegrationTest extends PostgresTestBase {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired EventJournal journal;

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    private String phrase(String word) {
        return "{\"text\":\"2 boîtes avec %s\",\"boxCount\":0,\"activeBox\":0}".formatted(word);
    }

    @Test
    void unMotInconnuPasseParLeFauxFournisseurPuisParUneQuestionAuClient() throws Exception {
        mvc.perform(post("/api/assistant/parse").session(new MockHttpSession()).contentType(MediaType.APPLICATION_JSON)
                .content(phrase("zorglub")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actions.length()").value(0))
                .andExpect(jsonPath("$.questions[0].source").value("LLM"))
                .andExpect(jsonPath("$.questions[0].options[0].portionId").value("patate"))
                .andExpect(jsonPath("$.stats.llmWords").value(1));

        List<JournalEvent> calls = journal.readByTypes(List.of(EventTypes.SAMI_LLM_CALLED));
        assertThat(calls).hasSize(1);
        assertThat(calls.get(0).payload().get("provider").asBoolean()).isTrue();
        assertThat(calls.get(0).payload().get("inputTokens").asInt()).isPositive();
        List<JournalEvent> phrases = journal.readByTypes(List.of(EventTypes.SAMI_PHRASE_INTERPRETED));
        assertThat(phrases).hasSize(1);
        assertThat(phrases.get(0).payload().get("source").asText()).isEqualTo("LLM");
        for (JournalEvent e : journal.readAll()) {
            assertThat(e.payload().toString()).doesNotContain("zorglub").doesNotContain("boîtes");
        }
    }

    @Test
    void leMemeMotDUneAutreSessionVientDuCacheSansNouvelAppel() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/assistant/parse").session(new MockHttpSession()).contentType(MediaType.APPLICATION_JSON)
                    .content(phrase("krabouf"))).andExpect(status().isOk());
        }

        List<JournalEvent> calls = journal.readByTypes(List.of(EventTypes.SAMI_LLM_CALLED));
        assertThat(calls).extracting(e -> e.payload().get("outcome").asText()).containsExactly("OK", "CACHE", "CACHE");
    }

    @Test
    void lePlafondDeSessionCoupeLesAppelsMaisLeChatRepondToujours() throws Exception {
        MockHttpSession session = new MockHttpSession();
        for (String w : List.of("aaaa", "bbbb", "cccc")) {
            mvc.perform(post("/api/assistant/parse").session(session).contentType(MediaType.APPLICATION_JSON)
                    .content(phrase(w))).andExpect(status().isOk());
        }

        List<JournalEvent> calls = journal.readByTypes(List.of(EventTypes.SAMI_LLM_CALLED));
        assertThat(calls).extracting(e -> e.payload().get("outcome").asText()).containsExactly("OK", "OK", "SESSION_CAP");
    }
}
