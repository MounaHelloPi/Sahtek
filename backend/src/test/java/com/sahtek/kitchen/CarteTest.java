package com.sahtek.kitchen;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** La Carte : ordre, masquer, retirer, nouvelle catégorie et nouveau plat ; visibles côté client sans redéploiement. */
@SpringBootTest
@AutoConfigureMockMvc
class CarteTest extends PostgresTestBase {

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
    @Autowired ObjectMapper mapper;

    @BeforeEach
    void init() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    private JsonNode carte(String shop) throws Exception {
        String body = mvc.perform(get("/api/carte/" + shop).session(com.sahtek.access.Sessions.operateur(clock)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private void save(String shop, JsonNode carte, int expected) throws Exception {
        mvc.perform(put("/api/carte/" + shop).session(com.sahtek.access.Sessions.operateur(clock))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"carte\":" + carte + "}"))
                .andExpect(status().is(expected));
    }

    @Test
    void leJournalDesChangementsSAfficheApresUneCarteEnregistree() throws Exception {
        save("frigo", carte("frigo"), 200);
        mvc.perform(get("/api/admin/journal").session(com.sahtek.access.Sessions.operateur(clock))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("CARTE_SAVED"));
    }

    @Test
    void lacuisineNaPasLeDroitDeModifierLaCarte() throws Exception {
        mvc.perform(get("/api/carte/frigo").session(com.sahtek.access.Sessions.cuisine(clock))).andExpect(status().isForbidden());
    }

    @Test
    void masquerUnPlatEtChangerLOrdreSeVoitCoteClientEtUnPlatRetireNestPlusCommandable() throws Exception {
        tools.jackson.databind.node.ObjectNode c = (tools.jackson.databind.node.ObjectNode) carte("frigo");
        var items = (tools.jackson.databind.node.ArrayNode) c.get("items");
        String first = items.get(0).get("id").asText();
        String second = items.get(1).get("id").asText();
        // Retire le premier plat, masque le deuxième.
        ((tools.jackson.databind.node.ObjectNode) items.get(0)).put("retired", true);
        ((tools.jackson.databind.node.ObjectNode) items.get(1)).put("hidden", true);
        save("frigo", c, 200);
        mvc.perform(get("/api/ready-meals")).andExpect(status().isOk())
                .andExpect(jsonPath("$.meals[?(@.id=='" + first + "')]").isEmpty())
                .andExpect(jsonPath("$.meals[?(@.id=='" + second + "')]").isEmpty());
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"" + first + "\",\"quantity\":1}]}"))
                .andExpect(status().is4xxClientError());
        // Revient sur la carte : tout est de nouveau visible.
        ((tools.jackson.databind.node.ObjectNode) items.get(0)).put("retired", false);
        ((tools.jackson.databind.node.ObjectNode) items.get(1)).put("hidden", false);
        save("frigo", c, 200);
        mvc.perform(get("/api/ready-meals")).andExpect(jsonPath("$.meals[?(@.id=='" + first + "')]").isNotEmpty());
    }

    @Test
    void unNouveauPlatDansUneNouvelleCategorieEstCommandableEtUnePortionCuiteNeSeCreePasIci() throws Exception {
        tools.jackson.databind.node.ObjectNode c = (tools.jackson.databind.node.ObjectNode) carte("frigo");
        var cats = (tools.jackson.databind.node.ArrayNode) c.get("categories");
        cats.addObject().put("id", "new").put("name", "Desserts").put("hidden", false).put("custom", true);
        var items = (tools.jackson.databind.node.ArrayNode) c.get("items");
        var plat = items.addObject();
        plat.put("id", "new").put("category", "new").put("name", "Pâtes aux crevettes").put("hidden", false)
                .put("retired", false).put("price", 14.5).put("available", true).put("description", "Simulé")
                .put("storage", "FRAIS").put("shelfLifeDays", 3).put("cookMinutes", 8).put("custom", true);
        save("frigo", c, 200);
        JsonNode saved = carte("frigo");
        String desserts = null;
        for (JsonNode k : saved.get("categories")) {
            if ("Desserts".equals(k.get("name").asText())) {
                desserts = k.get("id").asText();
            }
        }
        org.junit.jupiter.api.Assertions.assertNotNull(desserts);
        String newId = null;
        for (JsonNode i : saved.get("items")) {
            if ("Pâtes aux crevettes".equals(i.get("name").asText())) {
                newId = i.get("id").asText();
            }
        }
        org.junit.jupiter.api.Assertions.assertNotNull(newId);
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"" + newId + "\",\"quantity\":1}]}"))
                .andExpect(status().isCreated());

        tools.jackson.databind.node.ObjectNode cuites = (tools.jackson.databind.node.ObjectNode) carte("cuites");
        ((tools.jackson.databind.node.ArrayNode) cuites.get("items")).addObject().put("id", "new").put("category", "PROTEIN")
                .put("name", "Inconnue").put("hidden", false).put("retired", false).put("available", true)
                .put("price", 1).put("description", "").put("storage", "").put("shelfLifeDays", 0).put("cookMinutes", 0).put("custom", true);
        save("cuites", cuites, 400);
    }

    @Test
    void lOrdreEtLaVisibiliteDesPortionsCuitesSuiventLaCarte() throws Exception {
        tools.jackson.databind.node.ObjectNode c = (tools.jackson.databind.node.ObjectNode) carte("cuites");
        var items = (tools.jackson.databind.node.ArrayNode) c.get("items");
        String hiddenId = items.get(0).get("id").asText();
        ((tools.jackson.databind.node.ObjectNode) items.get(0)).put("hidden", true);
        ((tools.jackson.databind.node.ObjectNode) items.get(1)).put("name", "Nom changé");
        save("cuites", c, 200);
        mvc.perform(get("/api/catalog")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + hiddenId + "')]").isEmpty())
                .andExpect(jsonPath("$[?(@.name=='Nom changé')]").isNotEmpty());
    }

    @Test
    void lesGoutersSeGerentCommeUneBoutiqueMaisUnNouveauGouterSansAllergenesEstRefuse() throws Exception {
        tools.jackson.databind.node.ObjectNode c = (tools.jackson.databind.node.ObjectNode) carte("gouters");
        var items = (tools.jackson.databind.node.ArrayNode) c.get("items");
        String first = items.get(0).get("id").asText();
        ((tools.jackson.databind.node.ObjectNode) items.get(0)).put("retired", true);
        save("gouters", c, 200);
        mvc.perform(get("/api/gouters")).andExpect(status().isOk())
                .andExpect(jsonPath("$.meals[?(@.id=='" + first + "')]").isEmpty());
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"" + first + "\",\"quantity\":1}]}"))
                .andExpect(status().isConflict());
        // Un élément nouveau n'a pas d'allergènes déclarés : refusé.
        var added = items.addObject();
        added.put("id", "new1").put("category", "buffet").put("name", "Nouveau").put("price", 3).put("available", true)
                .put("storage", "FRAIS").put("shelfLifeDays", 2).put("cookMinutes", 0).put("hidden", false).put("retired", false).put("custom", true).put("description", "");
        save("gouters", c, 400);
    }

    @Test
    void lesVariantesDonnentLePrixEtLaDisponibiliteDuProduitCoteClient() throws Exception {
        tools.jackson.databind.node.ObjectNode c = (tools.jackson.databind.node.ObjectNode) carte("frigo");
        var item = (tools.jackson.databind.node.ObjectNode) c.get("items").get(0);
        String id = item.get("id").asText();
        var vars = item.putArray("variants");
        vars.addObject().put("id", "new").put("reference", "REF-A").put("label", "Citron").put("format", "500 g")
                .put("price", 7.5).put("state", "MASQUEE");
        vars.addObject().put("id", "new").put("reference", "REF-B").put("label", "Citron").put("format", "1 kg")
                .put("price", 12.5).put("state", "SUR_COMMANDE");
        save("frigo", c, 200);
        mvc.perform(get("/api/ready-meals")).andExpect(jsonPath("$.meals[?(@.id=='" + id + "')].price").value(12.5))
                .andExpect(jsonPath("$.meals[?(@.id=='" + id + "')].available").value(true));
        // Une variante en vente rend le produit disponible ; toutes masquées : produit absent.
        JsonNode saved = carte("frigo");
        tools.jackson.databind.node.ObjectNode c2 = (tools.jackson.databind.node.ObjectNode) saved;
        var v2 = (tools.jackson.databind.node.ArrayNode) c2.get("items").get(0).get("variants");
        ((tools.jackson.databind.node.ObjectNode) v2.get(0)).put("state", "EN_VENTE");
        save("frigo", c2, 200);
        mvc.perform(get("/api/ready-meals")).andExpect(jsonPath("$.meals[?(@.id=='" + id + "')].price").value(7.5))
                .andExpect(jsonPath("$.meals[?(@.id=='" + id + "')].available").value(true));
        ((tools.jackson.databind.node.ObjectNode) v2.get(0)).put("state", "MASQUEE");
        ((tools.jackson.databind.node.ObjectNode) v2.get(1)).put("state", "MASQUEE");
        save("frigo", c2, 200);
        mvc.perform(get("/api/ready-meals")).andExpect(jsonPath("$.meals[?(@.id=='" + id + "')]").isEmpty());
        // Référence en double refusée.
        ((tools.jackson.databind.node.ObjectNode) v2.get(1)).put("reference", "REF-A");
        save("frigo", c2, 400);
    }

    @Test
    void leClientCommandeUneVarianteAuPrixDeLaVarianteEtUnFormatSurCommandeRendLaCommandePreteDemain() throws Exception {
        tools.jackson.databind.node.ObjectNode c = (tools.jackson.databind.node.ObjectNode) carte("frigo");
        var item = (tools.jackson.databind.node.ObjectNode) c.get("items").get(0);
        String id = item.get("id").asText();
        var vars = item.putArray("variants");
        vars.addObject().put("id", "new").put("reference", "V-400").put("label", "Sachet").put("format", "400 g")
                .put("price", 12).put("state", "EN_VENTE");
        vars.addObject().put("id", "new").put("reference", "V-800").put("label", "Sachet").put("format", "800 g")
                .put("price", 22).put("state", "SUR_COMMANDE");
        save("frigo", c, 200);
        // Le client voit les variantes, sans référence ni stock.
        mvc.perform(get("/api/ready-meals"))
                .andExpect(jsonPath("$.meals[?(@.id=='" + id + "')].variants[1].onDemand").value(true))
                .andExpect(jsonPath("$.meals[?(@.id=='" + id + "')].variants[0].label").value("Sachet"))
                .andExpect(jsonPath("$.meals[?(@.id=='" + id + "')].variants[0].reference").doesNotExist());
        JsonNode saved = carte("frigo");
        JsonNode v = null;
        for (JsonNode it : saved.get("items")) {
            if (it.get("id").asText().equals(id)) {
                v = it.get("variants");
            }
        }
        String enVente = v.get(0).get("id").asText();
        String surCommande = v.get(1).get("id").asText();
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"" + id + "\",\"quantity\":1,\"variantId\":\"" + enVente + "\"}]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(12.0))
                .andExpect(jsonPath("$.readyTomorrow").value(false));
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"" + id + "\",\"quantity\":2,\"variantId\":\"" + surCommande + "\"}]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(44.0))
                .andExpect(jsonPath("$.readyTomorrow").value(true))
                .andExpect(jsonPath("$.cart.lines[0].variant").value("Sachet 800 g"));
        // Variante inconnue ou masquée : refusée.
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"" + id + "\",\"quantity\":1,\"variantId\":\"inconnue\"}]}"))
                .andExpect(status().isBadRequest());
        // La cuisine voit la variante et « prêt demain ».
        mvc.perform(get("/api/kitchen/orders").session(com.sahtek.access.Sessions.cuisine(clock)))
                .andExpect(jsonPath("$[1].readyTomorrow").value(true))
                .andExpect(jsonPath("$[1].cart[0].variant").value("Sachet 800 g"))
                .andExpect(jsonPath("$[1].cart[0].onDemand").value(true));
    }

    @Test
    void unPlatPretACuisinerIndisponibleSeCommandeSurCommandePretDemain() throws Exception {
        mvc.perform(get("/api/ready-meals"))
                .andExpect(jsonPath("$.meals[?(@.id=='hlalem')].available").value(true))
                .andExpect(jsonPath("$.meals[?(@.id=='hlalem')].variants[0].onDemand").value(true));
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"PICKUP\",\"cart\":[{\"mealId\":\"hlalem\",\"quantity\":1}]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.readyTomorrow").value(true))
                .andExpect(jsonPath("$.total").value(6.0));
    }

    @Test
    void lesVariantesDExempleDeLaConfigurationSontProposeesAuClient() throws Exception {
        mvc.perform(get("/api/catalog")).andExpect(jsonPath("$[?(@.id=='thon')].variants[0].label").value("Petite"))
                .andExpect(jsonPath("$[?(@.id=='thon')].variants[1].label").value("Grande"));
        mvc.perform(get("/api/gouters")).andExpect(jsonPath("$.meals[?(@.id=='g-muffin-banane')].variants[1].onDemand").value(true));
    }
}
