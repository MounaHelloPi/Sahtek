package com.sahtek.kitchen;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.catalogstock.PostgresTestBase;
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

/** L'écran cuisine voit le chariot (repas prêts à cuire) : commande mixte, et chariot seul sans aucune boîte. */
@SpringBootTest
@AutoConfigureMockMvc
class KitchenCartOrderTest extends PostgresTestBase {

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
    @Autowired JdbcTemplate jdbc;
    private org.springframework.mock.web.MockHttpSession staff;

    @BeforeEach
    void init() {
        staff = com.sahtek.access.Sessions.cuisine(clock);
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    private void commander(String json) throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isCreated());
    }

    @Test
    void unChariotSeulApparaitSansBoiteAvecSesRepasEtSonTelephoneMasque() throws Exception {
        commander("{\"mode\":\"DELIVERY\",\"address\":\"Rue des Jasmins\",\"phone\":\"20 123 456\","
                + "\"cart\":[{\"mealId\":\"merguez-crues\",\"quantity\":2},{\"mealId\":\"chakchouka\",\"quantity\":1}]}");
        mvc.perform(get("/api/kitchen/orders").session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].boxCount").value(0))
                .andExpect(jsonPath("$[0].boxes.length()").value(0))
                .andExpect(jsonPath("$[0].cartCount").value(3))
                .andExpect(jsonPath("$[0].cart[0].name").value("Merguez crues (6)"))
                .andExpect(jsonPath("$[0].cart[0].storage").value("SURGELE"))
                .andExpect(jsonPath("$[0].cart[1].storage").value("FRAIS"))
                .andExpect(jsonPath("$[0].phoneMasked").value("••••••56"));
    }

    @Test
    void uneCommandeMixteGardeSesBoitesEtSonChariot() throws Exception {
        commander("{\"mode\":\"PICKUP\",\"items\":[{\"portionId\":\"escalope\",\"quantity\":1}],"
                + "\"cart\":[{\"mealId\":\"poulet-harissa\",\"quantity\":1}]}");
        mvc.perform(get("/api/kitchen/orders").session(staff))
                .andExpect(jsonPath("$[0].boxCount").value(1))
                .andExpect(jsonPath("$[0].cartCount").value(1))
                .andExpect(jsonPath("$[0].cart[0].mealId").value("poulet-harissa"));
    }

    @Test
    void uneCommandeAvanceDeRecueAEnPreparationAPreteAFinalementRemise() throws Exception {
        commander("{\"mode\":\"PICKUP\",\"items\":[{\"portionId\":\"escalope\",\"quantity\":1}]}");
        String id = com.jayway.jsonpath.JsonPath.read(mvc.perform(get("/api/kitchen/orders").session(staff)).andReturn()
                .getResponse().getContentAsString(), "$[0].orderId");
        mvc.perform(get("/api/kitchen/orders").session(staff)).andExpect(jsonPath("$[0].step").value("RECEIVED"));
        mvc.perform(post("/api/kitchen/orders/" + id + "/start").session(staff)).andExpect(status().isCreated());
        mvc.perform(post("/api/kitchen/orders/" + id + "/start").session(staff)).andExpect(status().isConflict());
        mvc.perform(get("/api/kitchen/orders").session(staff)).andExpect(jsonPath("$[0].step").value("PREPARING"));
        mvc.perform(post("/api/kitchen/orders/" + id + "/ready").session(staff)).andExpect(status().isCreated());
        mvc.perform(get("/api/kitchen/orders").session(staff)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/kitchen/orders?scope=all").session(staff)).andExpect(jsonPath("$[0].step").value("READY"))
                .andExpect(jsonPath("$[0].stepLabel").value("Prête"));
        mvc.perform(post("/api/kitchen/orders/" + id + "/handed").session(staff)).andExpect(status().isCreated());
        mvc.perform(get("/api/kitchen/orders?scope=all").session(staff)).andExpect(jsonPath("$[0].step").value("HANDED"));
    }
}
