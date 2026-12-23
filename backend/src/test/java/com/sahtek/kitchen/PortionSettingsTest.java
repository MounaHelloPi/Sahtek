package com.sahtek.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.access.MutableClock;
import com.sahtek.access.Sessions;
import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.PostgresTestBase;
import com.sahtek.catalogstock.StockService;
import com.sahtek.orders.OrderJson;
import java.time.Instant;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Réglages par portion (ADR 0025) : rôles, bornes, tout ou rien, effet immédiat, journal, relecture. */
@SpringBootTest
@AutoConfigureMockMvc
class PortionSettingsTest extends PostgresTestBase {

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
    @Autowired StockService stock;
    @Autowired EffectiveCatalog catalog;
    MockHttpSession cuisine;
    MockHttpSession operateur;

    @BeforeEach
    void reset() {
        clock.set(Instant.parse("2027-01-04T11:30:00Z"));
        cuisine = Sessions.cuisine(clock);
        operateur = Sessions.operateur(clock);
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    private ResultActions save(MockHttpSession who, String json) throws Exception {
        return mvc.perform(put("/api/portion-settings").session(who).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private int events(String type) {
        return jdbc.queryForObject("SELECT count(*) FROM events WHERE type = ?", Integer.class, type);
    }

    @Test
    void laListeMontreLes29PortionsAvecLeursValeursEnVigueur() throws Exception {
        mvc.perform(get("/api/portion-settings").session(cuisine)).andExpect(status().isOk())
                .andExpect(jsonPath("$.portions.length()").value(29))
                .andExpect(jsonPath("$.portions[?(@.id=='escalope')].stock").value(30))
                .andExpect(jsonPath("$.portions[?(@.id=='escalope')].low").value(8))
                .andExpect(jsonPath("$.portions[?(@.id=='escalope')].lot").value(48))
                .andExpect(jsonPath("$.portions[?(@.id=='escalope')].prep").value(10))
                .andExpect(jsonPath("$.portions[?(@.id=='escalope')].validated").value(false))
                .andExpect(jsonPath("$.generalLifeMinutes").value(120));
    }

    @Test
    void laListeEstReserveeAuBackofficeEtLeClientNeVoitJamaisLeStock() throws Exception {
        mvc.perform(get("/api/portion-settings")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/catalog")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stock").doesNotExist()).andExpect(jsonPath("$[0].low").doesNotExist());
    }

    @Test
    void laCuisineLitMaisNeModifiePas() throws Exception {
        save(cuisine, "{\"changes\":{\"escalope\":{\"low\":\"9\"}}}").andExpect(status().isForbidden());
        assertThat(catalog.require("escalope").alertThreshold()).isEqualTo(8);
    }

    @Test
    void lesReglagesPrennentEffetToutDeSuiteSansRaisonEtSontJournalises() throws Exception {
        save(operateur, "{\"changes\":{\"escalope\":{\"low\":\"9\",\"lot\":\"24\",\"prep\":\"12\",\"life\":\"90\"}}}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.written").value(4));
        var p = catalog.require("escalope");
        assertThat(p.alertThreshold()).isEqualTo(9);
        assertThat(p.maxBatch()).isEqualTo(24);
        assertThat(p.productionDelayMinutes()).isEqualTo(12);
        assertThat(catalog.lifeOverride("escalope")).isEqualTo(90);
        mvc.perform(get("/api/kitchen/components").session(cuisine))
                .andExpect(jsonPath("$[?(@.portionId=='escalope')].alertThreshold").value(9))
                .andExpect(jsonPath("$[?(@.portionId=='escalope')].maxBatch").value(24));
        mvc.perform(get("/api/admin/journal").session(operateur))
                .andExpect(jsonPath("$[?(@.type=='PORTION_SETTING_CHANGED' && @.details.field=='prep')].details.from").value("10"))
                .andExpect(jsonPath("$[?(@.type=='PORTION_SETTING_CHANGED' && @.details.field=='prep')].details.to").value("12"))
                .andExpect(jsonPath("$[?(@.type=='PORTION_SETTING_CHANGED' && @.details.field=='prep')].details.account").value("salma"));
        mvc.perform(get("/api/portion-settings").session(cuisine))
                .andExpect(jsonPath("$.portions[?(@.id=='escalope')].validated").value(true))
                .andExpect(jsonPath("$.portions[?(@.id=='escalope')].life").value(90));
    }

    @Test
    void laDureeMaxVideRevientAuReglageGeneral() throws Exception {
        save(operateur, "{\"changes\":{\"escalope\":{\"life\":\"90\"}}}").andExpect(status().isOk());
        save(operateur, "{\"changes\":{\"escalope\":{\"life\":\"\"}}}").andExpect(status().isOk());
        assertThat(catalog.lifeOverride("escalope")).isZero(); // 0 = réglage général
        mvc.perform(get("/api/portion-settings").session(cuisine))
                .andExpect(jsonPath("$.portions[?(@.id=='escalope')].life")
                        .value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.nullValue())));
    }

    @Test
    void leStockRecompteSeRejoueDansLeJournalSansEtreUneVenteNiUnRetrait() throws Exception {
        assertThat(stock.currentStock().get("escalope")).isEqualTo(30);
        save(operateur, "{\"changes\":{\"escalope\":{\"stock\":\"12\"}},\"reason\":\"Recomptage\"}").andExpect(status().isOk());
        assertThat(stock.currentStock().get("escalope")).isEqualTo(12);
        save(operateur, "{\"changes\":{\"escalope\":{\"stock\":\"40\"}}}").andExpect(status().isOk());
        assertThat(stock.currentStock().get("escalope")).isEqualTo(40);
        assertThat(events("STOCK_ADJUSTED")).isEqualTo(2);
        assertThat(events("STOCK_DISCARDED")).isZero();
        assertThat(events("ORDER_PLACED")).isZero();
    }

    @Test
    void leStockRecompteTientCompteDesVentesDejaFaites() throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(OrderJson.of("boulgour", 5)))
                .andExpect(status().isCreated());
        assertThat(stock.currentStock().get("boulgour")).isEqualTo(35);
        save(operateur, "{\"changes\":{\"boulgour\":{\"stock\":\"20\"}}}").andExpect(status().isOk());
        assertThat(stock.currentStock().get("boulgour")).isEqualTo(20);
    }

    @Test
    void lesBornesEtLesRegleEntreChampsSontVerifieesCoteServeurEtToutEstRefuseEnBloc() throws Exception {
        for (String bad : new String[] {"{\"escalope\":{\"low\":\"31\"}}", "{\"escalope\":{\"lot\":\"0\"}}",
                "{\"escalope\":{\"prep\":\"121\"}}", "{\"escalope\":{\"life\":\"29\"}}", "{\"escalope\":{\"stock\":\"100\"}}",
                "{\"escalope\":{\"stock\":\"abc\"}}", "{\"escalope\":{\"stock\":\"\"}}", "{\"escalope\":{\"magie\":\"1\"}}",
                "{\"inconnue\":{\"low\":\"1\"}}",
                "{\"escalope\":{\"low\":\"20\",\"lot\":\"10\"}}",   // seuil bas au-dessus du lot
                "{\"escalope\":{\"lot\":\"5\"}}"}) {               // lot sous la capacité du grill (6)
            save(operateur, "{\"changes\":" + bad + "}").andExpect(status().isBadRequest());
        }
        save(operateur, "{\"changes\":{\"boulgour\":{\"low\":\"11\"},\"escalope\":{\"low\":\"31\"}}}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors['escalope.low']").exists());
        assertThat(catalog.require("boulgour").alertThreshold()).isEqualTo(10); // rien n'a été enregistré
        assertThat(events("PORTION_SETTING_CHANGED")).isZero();
    }

    @Test
    void uneRaisonDePlusDe200CaracteresEstRefusee() throws Exception {
        save(operateur, "{\"changes\":{\"escalope\":{\"low\":\"9\"}},\"reason\":\"" + "x".repeat(201) + "\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.reason").exists());
    }

    @Test
    void uneValeurIdentiqueNeCreeAucunEvenementEtLaRelectureSeFaitSansChangement() throws Exception {
        save(operateur, "{\"changes\":{\"escalope\":{\"low\":\"8\",\"prep\":\"10\"}}}").andExpect(status().isOk())
                .andExpect(jsonPath("$.written").value(0));
        assertThat(events("PORTION_SETTING_CHANGED")).isZero();
        save(operateur, "{\"validate\":[\"escalope\",\"boulgour\"]}").andExpect(status().isOk())
                .andExpect(jsonPath("$.written").value(2));
        assertThat(events("PORTION_VALIDATED")).isEqualTo(2);
        assertThat(catalog.validated()).containsExactlyInAnyOrder("escalope", "boulgour");
        save(operateur, "{\"validate\":[\"inconnue\"]}").andExpect(status().isBadRequest());
        save(operateur, "{}").andExpect(status().isBadRequest());
    }
}
