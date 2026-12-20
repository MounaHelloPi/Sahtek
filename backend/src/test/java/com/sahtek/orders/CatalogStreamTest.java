package com.sahtek.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Vitrine en direct (FR-3, ADR 0007) : état complet à l'abonnement, puis chaque changement, sans quantité. */
@SpringBootTest
@AutoConfigureMockMvc
class CatalogStreamTest extends PostgresTestBase {

    /** 12 h 30 à Tunis : avant l'heure limite (FR-5), quelle que soit l'heure où le test tourne. */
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

    @BeforeEach
    void viderLeJournal() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    private MockHttpServletResponse abonner() throws Exception {
        return mvc.perform(get("/api/catalog/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted())
                .andReturn().getResponse();
    }

    private void commander(String portionId, int quantity) throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"portionId\":\"%s\",\"quantity\":%d}]}".formatted(portionId, quantity)))
                .andExpect(status().isCreated());
    }

    @Test
    void lAbonneRecoitLEtatPuisLaPortionEpuiseeSansAucuneQuantite() throws Exception {
        MockHttpServletResponse flux = abonner();
        assertThat(flux.getContentAsString())
                .startsWith("event:availability")
                .contains("{\"id\":\"boulgour\",\"available\":true}");

        commander("boulgour", 40); // tout le stock initial simulé du boulgour

        String contenu = flux.getContentAsString();
        assertThat(contenu).contains("{\"id\":\"boulgour\",\"available\":false}");
        assertThat(contenu).doesNotContain("quantity").doesNotContain("ready").doesNotContain("stock").doesNotContain("40");
    }

    @Test
    void uneVenteQuiNeChangeRienNePousseRien() throws Exception {
        commander("escalope", 1); // fixe l'état connu avant l'abonnement
        MockHttpServletResponse flux = abonner();
        int avant = flux.getContentAsString().split("event:availability", -1).length;

        commander("escalope", 1); // toujours disponible : rien à pousser

        assertThat(flux.getContentAsString().split("event:availability", -1)).hasSize(avant);
    }
}
