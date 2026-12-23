package com.sahtek.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.access.MutableClock;
import com.sahtek.access.Sessions;
import com.sahtek.catalogstock.PostgresTestBase;
import com.sahtek.catalogstock.StockService;
import com.sahtek.orders.OrderJson;
import java.time.Duration;
import java.time.Instant;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/** Mode manuel de la cuisine (FR-20) : mode, rythme attendu, fermeture, annulation, raison facultative, rôles. */
@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.test.context.TestPropertySource(properties = {"sahtek.engine.policy=rate",
        "sahtek.engine.rate-min-window-minutes=30"})
class KitchenControlTest extends PostgresTestBase {

    @TestConfiguration
    static class TestClock {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2027-01-04T11:30:00Z"));
        }
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired MockMvc mvc;
    @Autowired MutableClock clock;
    @Autowired JdbcTemplate jdbc;
    @Autowired StockService stock;
    private MockHttpSession cuisine;
    private MockHttpSession operateur;

    @BeforeEach
    void reset() {
        clock.set(Instant.parse("2027-01-04T11:30:00Z"));
        cuisine = Sessions.cuisine(clock);
        operateur = Sessions.operateur(clock);
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    private void commander(String portionId, int quantity) throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(OrderJson.of(portionId, quantity)))
                .andExpect(status().isCreated());
    }

    private long eventId(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString()).get("eventId").asLong();
    }

    private org.springframework.test.web.servlet.ResultActions envoyer(MockHttpSession who, String method, String url,
                                                                       String body) throws Exception {
        var req = method.equals("PUT") ? put(url) : post(url);
        return mvc.perform(req.session(who).contentType(MediaType.APPLICATION_JSON).content(body == null ? "" : body));
    }

    private org.springframework.test.web.servlet.ResultActions annuler(MockHttpSession who, long id) throws Exception {
        return envoyer(who, "POST", "/api/kitchen/undo", "{\"eventId\":" + id + "}");
    }

    @Test
    void leModeEstManuelParDefautEtSeChangeSeulementParUnOperateur() throws Exception {
        mvc.perform(get("/api/kitchen/state").session(cuisine)).andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("MANUAL")).andExpect(jsonPath("$.demand.multiplier").value(1.0));
        envoyer(cuisine, "PUT", "/api/kitchen/mode", "{\"mode\":\"ASSISTANT\"}").andExpect(status().isForbidden());
        envoyer(operateur, "PUT", "/api/kitchen/mode", "{\"mode\":\"PIRATE\"}").andExpect(status().isBadRequest());
        envoyer(operateur, "PUT", "/api/kitchen/mode", "{\"mode\":\"ASSISTANT\"}").andExpect(status().isOk());
        mvc.perform(get("/api/kitchen/state").session(cuisine)).andExpect(jsonPath("$.mode").value("ASSISTANT"));
    }

    @Test
    void chaqueAlerteSAccompagneDeSonExplicationQuelQueSoitLeMode() throws Exception {
        commander("escalope", 29); // 1 restant : alerte dans les deux modes
        mvc.perform(get("/api/kitchen/alerts").session(cuisine))
                .andExpect(jsonPath("$[0].explanation").value(org.hamcrest.Matchers.startsWith("Au rythme de vente")));
        envoyer(operateur, "PUT", "/api/kitchen/mode", "{\"mode\":\"ASSISTANT\"}").andExpect(status().isOk());
        mvc.perform(get("/api/kitchen/alerts").session(cuisine))
                .andExpect(jsonPath("$[0].portionId").value("escalope"))
                .andExpect(jsonPath("$[0].explanation").isNotEmpty())
                .andExpect(jsonPath("$[0].suggestedBatch").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    void leRythmeAttenduChangeLAlertePuisRevientTouSeulALaFinDeLaDuree() throws Exception {
        commander("escalope", 22); // 8 restants : au rythme observé, « Bientôt », rupture dans ~11 min
        mvc.perform(get("/api/kitchen/alerts").session(cuisine)).andExpect(jsonPath("$[0].level").value("SOON"));

        envoyer(cuisine, "PUT", "/api/kitchen/demand", "{\"multiplier\":2,\"minutes\":60}")
                .andExpect(status().isForbidden());
        envoyer(operateur, "PUT", "/api/kitchen/demand", "{\"multiplier\":3,\"minutes\":60}")
                .andExpect(status().isBadRequest());
        envoyer(operateur, "PUT", "/api/kitchen/demand", "{\"multiplier\":2,\"minutes\":500}")
                .andExpect(status().isBadRequest());
        envoyer(operateur, "PUT", "/api/kitchen/demand", "{\"multiplier\":2,\"minutes\":60}").andExpect(status().isOk());

        mvc.perform(get("/api/kitchen/alerts").session(cuisine))
                .andExpect(jsonPath("$[0].level").value("URGENT"))
                .andExpect(jsonPath("$[0].minutesUntilRupture").value(5));
        mvc.perform(get("/api/kitchen/state").session(cuisine)).andExpect(jsonPath("$.demand.multiplier").value(2.0));

        envoyer(operateur, "PUT", "/api/kitchen/demand", "{\"multiplier\":0.5,\"minutes\":30}").andExpect(status().isOk());
        mvc.perform(get("/api/kitchen/alerts").session(cuisine)).andExpect(jsonPath("$.length()").value(0));

        clock.advance(Duration.ofMinutes(31)); // la correction de 30 min est finie : retour à ×1 sans geste
        mvc.perform(get("/api/kitchen/state").session(cuisine)).andExpect(jsonPath("$.demand.multiplier").value(1.0));
    }

    @Test
    void fermerUnePortionLaRendIndisponibleAuClientSansToucherAuStock() throws Exception {
        envoyer(cuisine, "POST", "/api/kitchen/portions/escalope/close", null).andExpect(status().isForbidden());
        envoyer(operateur, "POST", "/api/kitchen/portions/escalope/close", "{\"substituteId\":\"escalope\"}")
                .andExpect(status().isConflict());
        envoyer(operateur, "POST", "/api/kitchen/portions/escalope/close", "{\"substituteId\":\"boulgour\"}")
                .andExpect(status().isCreated());

        mvc.perform(get("/api/catalog")).andExpect(jsonPath("$[?(@.id=='escalope')].available").value(false));
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(OrderJson.of("escalope", 1)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("Bientôt de retour"));
        assertThat(stock.currentStock()).containsEntry("escalope", 30);
        mvc.perform(get("/api/kitchen/components").session(cuisine))
                .andExpect(jsonPath("$[?(@.portionId=='escalope')].closed").value(true));
        envoyer(operateur, "POST", "/api/kitchen/portions/escalope/close", null).andExpect(status().isConflict());

        commander("boulgour", 1); // la portion de remplacement reste commandable
        envoyer(operateur, "POST", "/api/kitchen/portions/escalope/reopen", null).andExpect(status().isCreated());
        mvc.perform(get("/api/catalog")).andExpect(jsonPath("$[?(@.id=='escalope')].available").value(true));
    }

    @Test
    void unePortionFermeeNeDonnePlusAlerteALancer() throws Exception {
        commander("escalope", 22);
        mvc.perform(get("/api/kitchen/alerts").session(cuisine)).andExpect(jsonPath("$.length()").value(1));
        envoyer(operateur, "POST", "/api/kitchen/portions/escalope/close", null).andExpect(status().isCreated());
        mvc.perform(get("/api/kitchen/alerts").session(cuisine)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unGesteDeCuisineSAnnuleUneFoisParUnEvenementCompensatoire() throws Exception {
        long lot = eventId(envoyer(cuisine, "POST", "/api/kitchen/batches", "{\"portionId\":\"escalope\",\"quantity\":6}")
                .andExpect(status().isCreated()));
        mvc.perform(get("/api/kitchen/batches").session(cuisine)).andExpect(jsonPath("$.length()").value(1));
        annuler(cuisine, lot).andExpect(status().isCreated());
        mvc.perform(get("/api/kitchen/batches").session(cuisine)).andExpect(jsonPath("$.length()").value(0));
        annuler(cuisine, lot).andExpect(status().isConflict()); // une seule fois

        long retrait = eventId(envoyer(cuisine, "POST", "/api/kitchen/stock/discard",
                "{\"portionId\":\"escalope\",\"quantity\":5}").andExpect(status().isCreated()));
        assertThat(stock.currentStock()).containsEntry("escalope", 25);
        annuler(cuisine, retrait).andExpect(status().isCreated());
        assertThat(stock.currentStock()).containsEntry("escalope", 30);

        long bac = eventId(envoyer(cuisine, "POST", "/api/kitchen/bacs/initial-escalope/discard", null)
                .andExpect(status().isCreated()));
        assertThat(stock.currentStock()).containsEntry("escalope", 0);
        annuler(cuisine, bac).andExpect(status().isCreated());
        assertThat(stock.currentStock()).containsEntry("escalope", 30);
    }

    @Test
    void preteSAnnuleTantQueLesPortionsNeSontPasVenduesEtLeDelaiEstBorne() throws Exception {
        String body = "{\"portionId\":\"escalope\",\"quantity\":6}";
        var started = envoyer(cuisine, "POST", "/api/kitchen/batches", body).andExpect(status().isCreated());
        String batchId = JSON.readTree(started.andReturn().getResponse().getContentAsString()).get("batchId").asText();
        long ready = eventId(envoyer(cuisine, "POST", "/api/kitchen/batches/" + batchId + "/ready", null)
                .andExpect(status().isCreated()));
        assertThat(stock.currentStock()).containsEntry("escalope", 36);
        annuler(cuisine, ready).andExpect(status().isCreated());
        assertThat(stock.currentStock()).containsEntry("escalope", 30);
        mvc.perform(get("/api/kitchen/batches").session(cuisine)).andExpect(jsonPath("$.length()").value(1));

        long ready2 = eventId(envoyer(cuisine, "POST", "/api/kitchen/batches/" + batchId + "/ready", null)
                .andExpect(status().isCreated()));
        commander("escalope", 33); // consomme le bac d'ouverture puis une partie du lot : plus rien d'intact
        annuler(cuisine, ready2).andExpect(status().isConflict());

        long retard = eventId(envoyer(cuisine, "POST", "/api/kitchen/stock/discard",
                "{\"portionId\":\"escalope\",\"quantity\":1}").andExpect(status().isCreated()));
        clock.advance(Duration.ofSeconds(11));
        annuler(cuisine, retard).andExpect(status().isConflict()); // délai de 10 s dépassé
    }

    @Test
    void annulerLeModeOuLeRythmeRetrouveLEtatPrecedentEtLesRolesSontVerifies() throws Exception {
        long mode = eventId(envoyer(operateur, "PUT", "/api/kitchen/mode", "{\"mode\":\"ASSISTANT\"}")
                .andExpect(status().isOk()));
        annuler(cuisine, mode).andExpect(status().isForbidden());
        annuler(operateur, mode).andExpect(status().isCreated());
        mvc.perform(get("/api/kitchen/state").session(cuisine)).andExpect(jsonPath("$.mode").value("MANUAL"));

        long rythme = eventId(envoyer(operateur, "PUT", "/api/kitchen/demand", "{\"multiplier\":1.5,\"minutes\":60}")
                .andExpect(status().isOk()));
        annuler(operateur, rythme).andExpect(status().isCreated());
        mvc.perform(get("/api/kitchen/state").session(cuisine)).andExpect(jsonPath("$.demand.multiplier").value(1.0));

        long fermee = eventId(envoyer(operateur, "POST", "/api/kitchen/portions/escalope/close", null)
                .andExpect(status().isCreated()));
        annuler(operateur, fermee).andExpect(status().isCreated());
        mvc.perform(get("/api/catalog")).andExpect(jsonPath("$[?(@.id=='escalope')].available").value(true));
    }

    @Test
    void unLotHorsProposeEstNoteAuJournalAvecSaRaisonFacultative() throws Exception {
        commander("escalope", 22); // proposition du moteur : 24 portions
        long different = eventId(envoyer(cuisine, "POST", "/api/kitchen/batches",
                "{\"portionId\":\"escalope\",\"quantity\":12}").andExpect(status().isCreated()));
        envoyer(cuisine, "POST", "/api/kitchen/events/" + different + "/reason", "{\"reason\":\"  \"}")
                .andExpect(status().isBadRequest()); // vide : refusé, mais jamais exigé
        envoyer(cuisine, "POST", "/api/kitchen/events/" + different + "/reason", "{\"reason\":\"Rush\"}")
                .andExpect(status().isCreated());
        envoyer(cuisine, "POST", "/api/kitchen/batches", "{\"portionId\":\"boulgour\",\"quantity\":6}");

        mvc.perform(get("/api/admin/journal").session(operateur))
                .andExpect(jsonPath("$[?(@.type=='BATCH_STARTED')].details.suggested").value("24"))
                .andExpect(jsonPath("$[?(@.type=='BATCH_STARTED')].details.quantity").value("12"))
                .andExpect(jsonPath("$[?(@.type=='DECISION_REASON_ADDED')].details.reason").value("Rush"));
        envoyer(cuisine, "POST", "/api/kitchen/batches", "{\"portionId\":\"escalope\",\"quantity\":5000}")
                .andExpect(status().isBadRequest());
    }
}
