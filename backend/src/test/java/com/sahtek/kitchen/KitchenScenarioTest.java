package com.sahtek.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.catalogstock.PostgresTestBase;
import com.sahtek.catalogstock.StockService;
import com.sahtek.journal.EventJournal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Scénario cuisine de bout en bout : bacs, retrait, commandes « Prête ». Tourne en CI (PostgreSQL embarqué). */
@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.test.context.TestPropertySource(properties = {"sahtek.engine.policy=rate"})
class KitchenScenarioTest extends PostgresTestBase {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-04T11:30:00Z"), ZoneOffset.UTC);
        }
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired MockMvc mvc;
    @Autowired Clock clock;
    private org.springframework.mock.web.MockHttpSession staff;
    @Autowired JdbcTemplate jdbc;
    @Autowired EventJournal journal;
    @Autowired StockService stock;

    @BeforeEach
    void viderLeJournal() {
        staff = com.sahtek.access.Sessions.cuisine(clock);
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    private void commander(String portionId, int quantity) throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"portionId\":\"%s\",\"quantity\":%d}]}".formatted(portionId, quantity)))
                .andExpect(status().isCreated());
    }

    @Test
    void retraitEtBacsSuiventLeFifoEtLesRetraitsCorrigentLeStock() throws Exception {
        commander("escalope", 2); // 30 - 2 : le bac d'ouverture est daté du premier événement (11 h 30)
        assertThat(stock.currentStock()).containsEntry("escalope", 28);

        mvc.perform(post("/api/kitchen/stock/discard").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"portionId\":\"escalope\",\"quantity\":3}"))
                .andExpect(status().isCreated());
        assertThat(stock.currentStock()).containsEntry("escalope", 25);

        mvc.perform(post("/api/kitchen/stock/discard").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"portionId\":\"escalope\",\"quantity\":999}"))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/kitchen/bacs/initial-escalope/discard").session(staff)).andExpect(status().isCreated());
        assertThat(stock.currentStock()).containsEntry("escalope", 0);
        JsonNode components = JSON.readTree(mvc.perform(get("/api/kitchen/components").session(staff))
                .andReturn().getResponse().getContentAsString());
        JsonNode escalope = null;
        for (JsonNode c : components) {
            if (c.get("portionId").asText().equals("escalope")) {
                escalope = c;
            }
        }
        assertThat(escalope).isNotNull();
        assertThat(escalope.get("reasons").get(0).asText()).isEqualTo("Épuisé");
        assertThat(escalope.get("bacs").isEmpty()).isTrue();
        mvc.perform(post("/api/kitchen/bacs/initial-escalope/discard").session(staff)).andExpect(status().isNotFound());
    }

    @Test
    void lesCommandesAPreparerDisparaissentQuandEllesSontPretes() throws Exception {
        commander("boulgour", 1);
        commander("mechouia", 1);

        var orders = JSON.readTree(mvc.perform(get("/api/kitchen/orders").session(staff))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].action").value("Prête · appeler le client"))
                .andReturn().getResponse().getContentAsString());
        String first = orders.get(0).get("orderId").asText();

        mvc.perform(post("/api/kitchen/orders/" + first + "/ready").session(staff)).andExpect(status().isCreated());
        mvc.perform(get("/api/kitchen/orders").session(staff)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(post("/api/kitchen/orders/" + first + "/ready").session(staff)).andExpect(status().isNotFound());
    }
}
