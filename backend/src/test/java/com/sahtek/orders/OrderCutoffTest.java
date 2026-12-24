package com.sahtek.orders;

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

/** Heure limite de commande (FR-5), activée pour ce test (désactivée par défaut) : à 13 h 30 à Tunis, la caisse refuse, et les réglages le disent. */
@SpringBootTest(properties = "sahtek.checkout.order-cutoff-enabled=true")
@AutoConfigureMockMvc
class OrderCutoffTest extends PostgresTestBase {

    @TestConfiguration
    static class AtCutoff {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-04T12:30:00Z"), ZoneOffset.UTC); // 13 h 30 à Tunis
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void viderLeJournal() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    @Test
    void apresLHeureLimiteLaCommandeEstRefuseeEtLeStockIntact() throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Les commandes sont closes pour aujourd’hui (heure limite : 13:30)"));
        Integer orders = jdbc.queryForObject("SELECT count(*) FROM events", Integer.class);
        org.assertj.core.api.Assertions.assertThat(orders).isZero();
    }

    @Test
    void lesReglagesAnnoncentQueLesCommandesSontClosesSansDevoilerLeStock() throws Exception {
        mvc.perform(get("/api/checkout/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderCutoff").value("13:30"))
                .andExpect(jsonPath("$.ordersOpen").value(false));
    }
}
