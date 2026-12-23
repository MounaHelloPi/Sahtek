package com.sahtek.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.catalogstock.PostgresTestBase;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Règle 1 : sans fournisseur (NONE, valeur par défaut), le cœur fonctionne et aucun appel n'est jamais tenté. */
@SpringBootTest
@AutoConfigureMockMvc
class SamiNoProviderTest extends PostgresTestBase {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired EventJournal journal;

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    @Test
    void sansFournisseurLeMotInconnuRestePourLesReglesEtAucunAppelNEstJournalise() throws Exception {
        mvc.perform(post("/api/assistant/parse").contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"2 boîtes avec zorglub\",\"boxCount\":0,\"activeBox\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions.length()").value(0))
                .andExpect(jsonPath("$.stats.unresolved").value(1))
                .andExpect(jsonPath("$.messages[*]").value(org.hamcrest.Matchers.hasItem(
                        org.hamcrest.Matchers.containsString("choisis dans la liste"))));

        assertThat(journal.readByTypes(List.of(EventTypes.SAMI_LLM_CALLED))).isEmpty();
        assertThat(journal.readByTypes(List.of(EventTypes.SAMI_PHRASE_INTERPRETED))).hasSize(1);
    }
}
