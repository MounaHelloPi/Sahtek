package com.sahtek.orders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.catalogstock.PostgresTestBase;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;

/** Par défaut (démo), l'heure limite est désactivée : à 15 h à Tunis, la caisse reste ouverte. */
@SpringBootTest
@AutoConfigureMockMvc
class OrderCutoffDisabledTest extends PostgresTestBase {

    @TestConfiguration
    static class AfterCutoff {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-04T14:00:00Z"), ZoneOffset.UTC); // 15 h à Tunis
        }
    }

    @Autowired MockMvc mvc;

    @Test
    void lesCommandesRestentOuvertesApresLHeureLimiteConfiguree() throws Exception {
        mvc.perform(get("/api/checkout/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ordersOpen").value(true));
    }
}
