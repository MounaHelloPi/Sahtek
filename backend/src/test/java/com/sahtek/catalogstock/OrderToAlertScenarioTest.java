package com.sahtek.catalogstock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.journal.EventJournal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

/** Scénario de bout en bout de la tranche 1 : commande → journal → stock → alerte cuisine. */
@SpringBootTest
@AutoConfigureMockMvc
class OrderToAlertScenarioTest extends PostgresTestBase {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-04T11:30:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired EventJournal journal;
    @Autowired StockService stock;

    @BeforeEach
    void viderLeJournal() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY"); // TRUNCATE ne déclenche pas le trigger ligne par ligne
    }

    private void commander(String portionId, int quantity) throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"portionId\":\"%s\",\"quantity\":%d}]}".formatted(portionId, quantity)))
                .andExpect(status().isCreated());
    }

    @Test
    void commandesFontMonterLAlertePuisLeLotLaFaitDisparaitre() throws Exception {
        mvc.perform(get("/api/kitchen/alerts")).andExpect(jsonPath("$.length()").value(0));

        commander("escalope", 22); // 30 - 22 = 8 : seuil atteint
        mvc.perform(get("/api/kitchen/alerts"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].portionId").value("escalope"))
                .andExpect(jsonPath("$[0].level").value("SOON"))
                .andExpect(jsonPath("$[0].levelLabel").value("Bientôt"))
                .andExpect(jsonPath("$[0].action").value("Lancer 12 portions"));

        commander("escalope", 4); // reste 4 : moins de la moitié du seuil
        mvc.perform(get("/api/kitchen/alerts")).andExpect(jsonPath("$[0].level").value("URGENT"));

        mvc.perform(post("/api/kitchen/batches").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"portionId\":\"escalope\",\"quantity\":12}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/kitchen/alerts")).andExpect(jsonPath("$.length()").value(0));
        assertThat(stock.currentStock()).containsEntry("escalope", 16);
    }

    @Test
    void leStockSeReconstruitDepuisLeJournalSeul() throws Exception {
        commander("boulgour", 5);
        commander("mechouia", 2);
        assertThat(stock.currentStock()).containsEntry("boulgour", 35).containsEntry("mechouia", 23);
        assertThat(journal.readAll()).hasSize(2)
                .allSatisfy(e -> assertThat(e.occurredAt()).isEqualTo(Instant.parse("2027-01-04T11:30:00Z")));
    }

    @Test
    void commandeAuDelaDuStockRefuseeSansReveler(/* règle 8 */) throws Exception {
        commander("escalope", 30);
        var result = mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"portionId\":\"escalope\",\"quantity\":1}]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bientôt de retour"))
                .andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContainPattern("\\d");
        assertThat(journal.readAll()).hasSize(1); // la commande refusée n'a rien écrit
    }

    @Test
    void lApiPubliqueNExposeAucuneQuantite() throws Exception {
        commander("escalope", 30);
        var body = mvc.perform(get("/api/catalog")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("escalope"))
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[1].available").value(true))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("stock", "remaining", "quantity");
    }

    @Test
    void portionInconnueEtCommandeInvalide() throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"portionId\":\"licorne\",\"quantity\":1}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"portionId\":\"escalope\",\"quantity\":0}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void leJournalRefuseModificationEtSuppression() throws Exception {
        commander("boulgour", 1);
        assertThatThrownBy(() -> jdbc.update("UPDATE events SET type = 'X'")).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM events")).isInstanceOf(DataAccessException.class);
        assertThat(journal.readAll()).hasSize(1);
    }
}
