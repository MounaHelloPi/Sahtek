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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
@org.springframework.test.context.TestPropertySource(properties = {"sahtek.engine.policy=rate", "sahtek.engine.rate-min-window-minutes=30"})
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
    @Autowired Clock clock;
    private org.springframework.mock.web.MockHttpSession staff;
    @Autowired JdbcTemplate jdbc;
    @Autowired EventJournal journal;
    @Autowired StockService stock;

    @BeforeEach
    void viderLeJournal() {
        staff = com.sahtek.access.Sessions.cuisine(clock);
        jdbc.execute("TRUNCATE events RESTART IDENTITY"); // TRUNCATE ne déclenche pas le trigger ligne par ligne
    }

    private void commander(String portionId, int quantity) throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content(com.sahtek.orders.OrderJson.of(portionId, quantity)))
                .andExpect(status().isCreated());
    }

    @Test
    void lAlerteDependDuRythmeDeVenteEtLeCycleLancePuisPretFermeLeBesoin() throws Exception {
        mvc.perform(get("/api/kitchen/alerts").session(staff)).andExpect(jsonPath("$.length()").value(0));

        commander("escalope", 22); // 8 restants, rythme 22/30 par minute : rupture dans ~11 min <= 10 + 5
        mvc.perform(get("/api/kitchen/alerts").session(staff))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].portionId").value("escalope"))
                .andExpect(jsonPath("$[0].level").value("SOON"))
                .andExpect(jsonPath("$[0].levelLabel").value("Bientôt"))
                .andExpect(jsonPath("$[0].minutesUntilRupture").value(11))
                .andExpect(jsonPath("$[0].suggestedBatch").value(24)) // ceil(22/30*30)=22, arrondi à 6
                .andExpect(jsonPath("$[0].action").value("Lancer 24 portions"));

        commander("escalope", 4); // 4 restants, rythme 26/30 : le lot arriverait après la rupture
        mvc.perform(get("/api/kitchen/alerts").session(staff))
                .andExpect(jsonPath("$[0].level").value("URGENT"))
                .andExpect(jsonPath("$[0].suggestedBatch").value(30));

        // Un lot trop petit ne couvre pas le besoin : l'alerte reste.
        String petit = lancer("escalope", 6);
        mvc.perform(get("/api/kitchen/alerts").session(staff)).andExpect(jsonPath("$.length()").value(1));
        marquerPret(petit);
        assertThat(stock.currentStock()).containsEntry("escalope", 10);

        // Un lot qui couvre l'horizon fait disparaître l'alerte tant qu'il n'est pas prêt (pas de 2e alerte).
        commander("escalope", 6); // 4 restants, rythme 32/30 : besoin 32
        mvc.perform(get("/api/kitchen/alerts").session(staff)).andExpect(jsonPath("$[0].suggestedBatch").value(36));
        String lot = lancer("escalope", 36);
        mvc.perform(get("/api/kitchen/alerts").session(staff)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/kitchen/batches").session(staff))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].quantity").value(36));
        assertThat(stock.currentStock()).containsEntry("escalope", 4); // en cuisson : pas encore vendable

        marquerPret(lot);
        assertThat(stock.currentStock()).containsEntry("escalope", 40);
        mvc.perform(get("/api/kitchen/alerts").session(staff)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/kitchen/batches").session(staff)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void lotInconnuOuDejaPretRefuse() throws Exception {
        mvc.perform(post("/api/kitchen/batches/inconnu/ready").session(staff)).andExpect(status().isNotFound());
        String lot = lancer("boulgour", 10);
        marquerPret(lot);
        mvc.perform(post("/api/kitchen/batches/" + lot + "/ready").session(staff)).andExpect(status().isNotFound());
        assertThat(stock.currentStock()).containsEntry("boulgour", 50); // compté une seule fois
    }

    @Test
    void rythmeEleveDeclencheLAlerteSurUnStockModeste() throws Exception {
        commander("mechouia", 20); // 5 restants mais rythme 20/30 : rupture dans 7,5 min <= 5 + 5
        mvc.perform(get("/api/kitchen/alerts").session(staff)).andExpect(jsonPath("$[0].portionId").value("mechouia"));
    }

    private String lancer(String portionId, int quantity) throws Exception {
        var body = mvc.perform(post("/api/kitchen/batches").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"portionId\":\"%s\",\"quantity\":%d}".formatted(portionId, quantity)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"batchId\":\"([^\"]+)\".*", "$1");
    }

    private void marquerPret(String batchId) throws Exception {
        mvc.perform(post("/api/kitchen/batches/" + batchId + "/ready").session(staff)).andExpect(status().isCreated());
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
    void commandeSurUnePortionIndisponibleRefuseeSansReveler(/* règle 8 */) throws Exception {
        com.sahtek.orders.CarteSupport.setAvailable(mvc, clock, "escalope", false);
        commander("boulgour", 1);
        var result = mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"portionId\":\"escalope\",\"quantity\":1}]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bientôt de retour"))
                .andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContainPattern("\\d");
        assertThat(journal.readAll().stream().filter(e -> "ORDER_PLACED".equals(e.type()))).hasSize(1); // la commande refusée n'a rien écrit
    }

    @Test
    void lApiPubliqueNExposeAucuneQuantite() throws Exception {
        com.sahtek.orders.CarteSupport.setAvailable(mvc, clock, "escalope", false);
        var body = mvc.perform(get("/api/catalog")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("escalope"))
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[1].available").value(true))
                .andReturn().getResponse().getContentAsString();
        // « quantity » est le grammage de catalogue (FR-25), pas le stock : seul le stock doit rester absent.
        assertThat(body).doesNotContain("stock", "remaining");
        assertThat(body).contains("\"quantity\":120");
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
