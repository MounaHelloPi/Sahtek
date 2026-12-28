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
    @Autowired Clock clockBean;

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
                {"mode":"DELIVERY","address":"  Bureau 3, 2e étage ","phone":"20 123 456","boxes":[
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
    void uneCommandeSurUnePortionMiseIndisponibleSeRefuseSansRevelerDeStock() throws Exception {
        // Disponibilité réglée à la main dans le catalogue : plus aucun lien avec un stock de lots.
        commander(boites(4, 10)).andExpect(status().isCreated());
        CarteSupport.setAvailable(mvc, clockBean, "boulgour", false);
        commander(boites(1, 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bientôt de retour"));
        mvc.perform(get("/api/catalog")).andExpect(jsonPath("$[?(@.id=='boulgour')].available").value(false));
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
                .andExpect(jsonPath("$.message").value("Une boîte est limitée à 10 éléments."));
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

    @Test
    void laLivraisonExigeUnTelephoneALHuitChiffres() throws Exception {
        commander("{\"mode\":\"DELIVERY\",\"address\":\"Rue 1\",\"boxes\":[{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}]}")
                .andExpect(status().isBadRequest());
        commander("{\"mode\":\"DELIVERY\",\"address\":\"Rue 1\",\"phone\":\"123\",\"boxes\":[{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}]}")
                .andExpect(status().isBadRequest());
        commander("{\"mode\":\"DELIVERY\",\"address\":\"Rue 1\",\"phone\":\"+216 20 123 456\",\"boxes\":[{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}]}")
                .andExpect(status().isCreated());
    }

    @Test
    void lePhoneEstMasqueEtLaPositionExacteEstJournaliseePourLaLivraison() throws Exception {
        commander("{\"mode\":\"DELIVERY\",\"phone\":\"20123456\",\"latitude\":37.27441,\"longitude\":9.87391,\"boxes\":[{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}]}")
                .andExpect(status().isCreated());
        String journal = jdbc.queryForObject("SELECT payload::text FROM events WHERE type = 'ORDER_PLACED'", String.class);
        org.junit.jupiter.api.Assertions.assertFalse(journal.contains("20123456"));
        // Position exacte : pour la livraison, lue par la cuisine seulement (le journal est interne).
        org.junit.jupiter.api.Assertions.assertTrue(journal.contains("37.27441,9.87391"));
        org.junit.jupiter.api.Assertions.assertTrue(journal.contains("37.27,9.87"));
    }

    @Test
    void leChariotSeFactureSansEmballageEtLaLivraisonUneSeuleFois() throws Exception {
        // Boîte : 2,0 + 0,6 + 4,0 de livraison ; chariot : 12,5 + 2 × 5,5 = 23,5 ; livraison 4,0 une fois, portée par la boîte.
        commander("{\"mode\":\"DELIVERY\",\"address\":\"Rue 1\",\"phone\":\"20123456\","
                + "\"boxes\":[{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}],"
                + "\"cart\":[{\"mealId\":\"poulet-harissa\",\"quantity\":1},{\"mealId\":\"chakchouka\",\"quantity\":2}]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(30.1))
                .andExpect(jsonPath("$.deliveryFee").value(4.0))
                .andExpect(jsonPath("$.cart.subtotal").value(23.5))
                .andExpect(jsonPath("$.cart.delivery").value(0.0));
    }

    @Test
    void unChariotSeulPorteLaLivraison() throws Exception {
        commander("{\"mode\":\"DELIVERY\",\"address\":\"Rue 1\",\"phone\":\"20123456\","
                + "\"cart\":[{\"mealId\":\"chakchouka\",\"quantity\":1}]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(9.5))
                .andExpect(jsonPath("$.cart.delivery").value(4.0));
    }

    @Test
    void unPlatIndisponibleSeCommandeSurCommandeEtUnPlatInconnuEstRefuse() throws Exception {
        // Décision de Mouna (26 déc.) : un plat prêt à cuisiner indisponible est « sur commande », prêt demain.
        commander("{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"hlalem\",\"quantity\":1}]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.readyTomorrow").value(true));
        commander("{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"inconnu\",\"quantity\":1}]}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void leChariotEstPlafonne() throws Exception {
        commander("{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"chakchouka\",\"quantity\":13}]}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void lePublicVoitLesRayonsSansAucunStock() throws Exception {
        mvc.perform(get("/api/ready-meals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxItemsInCart").value(12))
                .andExpect(jsonPath("$.aisles[0].id").value("ramadan"))
                .andExpect(jsonPath("$.aisles[1].id").value("poulet"))
                .andExpect(jsonPath("$.meals[0].storage").value("FRAIS"))
                .andExpect(jsonPath("$.meals[6].storage").value("SURGELE"))
                .andExpect(jsonPath("$.meals[0].stock").doesNotExist())
                .andExpect(jsonPath("$.meals[0].quantity").doesNotExist());
    }
}
