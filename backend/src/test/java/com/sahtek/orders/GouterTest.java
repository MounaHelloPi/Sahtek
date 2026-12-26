package com.sahtek.orders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.catalogstock.PostgresTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Vitrine « Goûters healthy » : la liste publique (allergènes, jamais de stock) et la commande avec le chariot unique. */
@SpringBootTest
@AutoConfigureMockMvc
class GouterTest extends PostgresTestBase {

    @Autowired MockMvc mvc;

    @Test
    void laVitrineListeLesSeptProduitsAvecLeursAllergenesEtSansStock() throws Exception {
        mvc.perform(get("/api/gouters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meals.length()").value(7))
                .andExpect(jsonPath("$.aisles.length()").value(1))
                .andExpect(jsonPath("$.maxItemsInCart").value(12))
                .andExpect(jsonPath("$.meals[?(@.id=='g-barre-datte-cacao')].allergens[0]").value(org.hamcrest.Matchers.hasItem("arachide")))
                .andExpect(jsonPath("$.meals[0].stock").doesNotExist())
                .andExpect(jsonPath("$.meals[0].quantity").doesNotExist());
    }

    @Test
    void ungouterSeCommandeDansLeChariotAvecUnPlatPretACuire() throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"g-donuts\",\"quantity\":2},{\"mealId\":\"chakchouka\",\"quantity\":1}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cart.subtotal").value(12.5));
    }

    @Test
    void unGouterInconnuEstRefuse() throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"g-inconnu\",\"quantity\":1}]}"))
                .andExpect(status().isBadRequest());
    }
}
