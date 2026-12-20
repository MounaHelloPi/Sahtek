package com.sahtek.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.catalogstock.PostgresTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Vitrine en direct (FR-3, ADR 0007) : état complet à l'abonnement, puis chaque changement, sans quantité. */
@SpringBootTest
@AutoConfigureMockMvc
class CatalogStreamTest extends PostgresTestBase {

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
