package com.sahtek.kitchen;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.access.MutableClock;
import com.sahtek.access.Sessions;
import com.sahtek.catalogstock.PostgresTestBase;
import com.sahtek.orders.OrderJson;
import java.time.Instant;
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

/** Assistant à règles activé par configuration : en mode Assistant, c'est lui qui explique la proposition. */
@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.test.context.TestPropertySource(properties = {"sahtek.recommendation.assistant.enabled=true"})
class AssistantEnabledTest extends PostgresTestBase {

    @TestConfiguration
    static class TestClock {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2027-01-04T11:30:00Z"));
        }
    }

    @Autowired MockMvc mvc;
    @Autowired MutableClock clock;
    @Autowired JdbcTemplate jdbc;

    @Test
    void activeEnModeAssistantLExplicationVientDeLAssistant() throws Exception {
        clock.set(Instant.parse("2027-01-04T11:30:00Z"));
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
        var operateur = Sessions.operateur(clock);
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(OrderJson.of("escalope", 29)))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/kitchen/mode").session(operateur).contentType(MediaType.APPLICATION_JSON)
                .content("{\"mode\":\"ASSISTANT\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/kitchen/alerts").session(operateur))
                .andExpect(jsonPath("$[0].portionId").value("escalope"))
                .andExpect(jsonPath("$[0].explanation").value(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.startsWith("Au rythme de vente"))));
    }
}
