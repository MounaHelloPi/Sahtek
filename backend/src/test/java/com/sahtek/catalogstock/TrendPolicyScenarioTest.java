package com.sahtek.catalogstock;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** La politique de lancement se change par configuration, sans toucher au reste (`sahtek.engine.policy=trend`). */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "sahtek.engine.policy=trend")
class TrendPolicyScenarioTest extends PostgresTestBase {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-04T11:30:00Z"), ZoneOffset.UTC); // 12 h 30 à Tunis
        }
    }

    @Autowired MockMvc mvc;
    @Autowired Clock clock;
    private org.springframework.mock.web.MockHttpSession staff;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void viderLeJournal() {
        staff = com.sahtek.access.Sessions.cuisine(clock);
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    @Test
    void lAlerteProposeUnPalierDeLotEtLeCycleResteLeMeme() throws Exception {
        mvc.perform(get("/api/kitchen/alerts").session(staff)).andExpect(jsonPath("$.length()").value(0)); // profil seul : 30 en stock suffisent

        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"portionId\":\"escalope\",\"quantity\":24}]}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/kitchen/alerts").session(staff))
                .andExpect(jsonPath("$[0].portionId").value("escalope"))
                .andExpect(jsonPath("$[0].suggestedBatch").value(12)); // plus grand palier, le manque est important
    }
}
