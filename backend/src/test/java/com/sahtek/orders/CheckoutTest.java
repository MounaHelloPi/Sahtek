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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Caisse (FR-32, FR-34, FR-41, FR-42) : commande par boîtes, mode, adresse, « qui paie quoi ». */
@SpringBootTest
@AutoConfigureMockMvc
class CheckoutTest extends PostgresTestBase {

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

    private ResultActions commander(String json) throws Exception {
        return mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void lesReglagesDeLaCaisseViennentDeLaConfiguration() throws Exception {
        mvc.perform(get("/api/checkout/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.packagingPerBox").value(0.6))
                .andExpect(jsonPath("$.deliveryFee").value(4.0))
                .andExpect(jsonPath("$.deliveryEstimateMinutes").value(30))
                .andExpect(jsonPath("$.pickupEstimateMinutes").value(12))
                .andExpect(jsonPath("$.orderCutoff").value("13:30"))
                .andExpect(jsonPath("$.ordersOpen").value(true));
    }

    @Test
    void deuxBoitesEnLivraisonPartagentLesFraisEtDonnentQuiPaieQuoi() throws Exception {
        commander("""
                {"mode":"DELIVERY","address":"  Bureau 3, 2e étage ","boxes":[
                  {"name":"Sonia","items":[{"portionId":"escalope","quantity":1}]},
                  {"name":"Karim","items":[{"portionId":"boulgour","quantity":2}]}]}""")
                .andExpect(status().isCreated())
                // Sonia : 4,5 + 0,6 + 2,0 = 7,1 ; Karim : 4,0 + 0,6 + 2,0 = 6,6 ; total 13,7
                .andExpect(jsonPath("$.total").value(13.7))
                .andExpect(jsonPath("$.address").value("Bureau 3, 2e étage"))
                .andExpect(jsonPath("$.estimatedMinutes").value(30))
                .andExpect(jsonPath("$.deliveryFee").value(4.0))
                .andExpect(jsonPath("$.boxes[0].name").value("Sonia"))
                .andExpect(jsonPath("$.boxes[0].subtotal").value(7.1))
                .andExpect(jsonPath("$.boxes[1].subtotal").value(6.6));
    }

    @Test
    void aEmporterEstGratuitEtPlusRapideEtSansAdresse() throws Exception {
        commander("{\"mode\":\"PICKUP\",\"boxes\":[{\"name\":\"\",\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(2.6))
                .andExpect(jsonPath("$.deliveryFee").value(0))
                .andExpect(jsonPath("$.estimatedMinutes").value(12));
    }

    @Test
    void laLivraisonSansAdresseEstRefusee() throws Exception {
        commander("{\"mode\":\"DELIVERY\",\"address\":\"  \",\"boxes\":[{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Indique où livrer"));
    }

    @Test
    void uneBoiteVideNEstPasFactureeEtUneCommandeSansPortionEstRefusee() throws Exception {
        commander("{\"boxes\":[{\"name\":\"vide\",\"items\":[]},{\"name\":\"x\",\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.boxes.length()").value(1))
                .andExpect(jsonPath("$.total").value(2.6));
        commander("{\"boxes\":[{\"name\":\"vide\",\"items\":[]}]}").andExpect(status().isBadRequest());
    }

    private static String boites(int nombre, int quantite) {
        String boite = "{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":" + quantite + "}]}";
        return "{\"boxes\":[" + String.join(",", java.util.Collections.nCopies(nombre, boite)) + "]}";
    }

    @Test
    void leStockEstRetireSurLeTotalDesBoitesEtLaCommandeSeRefuseSansRevelerLeStock() throws Exception {
        // 40 boulgour au départ : 5 boîtes de 10 dépassent le stock, aucune ne passe seule.
        commander(boites(5, 10))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bientôt de retour"));
        commander(boites(4, 10)).andExpect(status().isCreated());
        mvc.perform(get("/api/catalog")).andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void lePlafondDeBoitesParCommandeEstAppliqueEtNeRevelePasLeStock() throws Exception {
        commander(boites(21, 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Une commande est limitée à 20 boîtes. Pour plus, appelle le restaurant."));
        commander(boites(20, 1)).andExpect(status().isCreated());
    }

    @Test
    void lePlafondDElementsParBoiteCompteLesQuantitesDeToutesLesLignes() throws Exception {
        commander(boites(1, 61))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Une boîte est limitée à 10 éléments. Ajoute une autre boîte."));
        commander("{\"boxes\":[{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":6},"
                + "{\"portionId\":\"escalope\",\"quantity\":5}]}]}").andExpect(status().isBadRequest());
        commander(boites(1, 10)).andExpect(status().isCreated());
    }

    @Test
    void lesPlafondsSontExposesAuFront() throws Exception {
        mvc.perform(get("/api/checkout/settings"))
                .andExpect(jsonPath("$.maxBoxesPerOrder").value(20))
                .andExpect(jsonPath("$.maxItemsPerBox").value(10));
    }
}
