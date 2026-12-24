package com.sahtek.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.access.Sessions;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/** Réglages à chaud : bornes, rôles, raison facultative, journal, effet immédiat sur la caisse et le moteur. */
@SpringBootTest(properties = "sahtek.checkout.order-cutoff-enabled=true")
@AutoConfigureMockMvc
class SettingsTest extends PostgresTestBase {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-04T12:45:00Z"), ZoneOffset.UTC); // 13 h 45 à Tunis
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired SettingsService settings;

    MockHttpSession operateur;
    MockHttpSession admin;

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
        operateur = Sessions.operateur(clock);
        admin = Sessions.admin(clock);
    }

    private String body(String key, String value, String reason) {
        return "{\"changes\":{\"%s\":\"%s\"},\"reason\":\"%s\"}".formatted(key, value, reason);
    }

    private void change(MockHttpSession s, String key, String value) throws Exception {
        mvc.perform(put("/api/settings").session(s).contentType(MediaType.APPLICATION_JSON)
                .content(body(key, value, "Raison de test"))).andExpect(status().isOk());
    }

    @Test
    void sansChangementLaValeurDuFichierFaitFoi() {
        assertThat(settings.value(SettingKeys.CHECKOUT_CUTOFF)).isEqualTo("13:30");
        assertThat(settings.decimalValue(SettingKeys.CHECKOUT_PACKAGING)).isEqualByComparingTo("0.6");
        assertThat(settings.value(SettingKeys.ENGINE_POLICY)).isEqualTo("rate");
    }

    @Test
    void laRaisonEstFacultativeEtRienNEstPerduSansElle() throws Exception {
        mvc.perform(put("/api/settings").session(operateur).contentType(MediaType.APPLICATION_JSON)
                .content(body(SettingKeys.ENGINE_SAFETY_MARGIN, "12", "  ")))
                .andExpect(status().isOk());
        assertThat(settings.intValue(SettingKeys.ENGINE_SAFETY_MARGIN)).isEqualTo(12);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE type = 'SETTING_CHANGED'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void uneRaisonDePlusDe200CaracteresEstRefusee() throws Exception {
        mvc.perform(put("/api/settings").session(operateur).contentType(MediaType.APPLICATION_JSON)
                .content(body(SettingKeys.ENGINE_SAFETY_MARGIN, "12", "x".repeat(201))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.reason").exists());
        assertThat(settings.intValue(SettingKeys.ENGINE_SAFETY_MARGIN)).isEqualTo(10);
    }

    @Test
    void lesBornesSontVerifieesCoteServeur() throws Exception {
        for (String[] bad : new String[][] {
                {SettingKeys.ENGINE_SAFETY_MARGIN, "31"}, {SettingKeys.ENGINE_SAFETY_MARGIN, "-1"},
                {SettingKeys.ENGINE_SAFETY_MARGIN, "abc"}, {SettingKeys.CHECKOUT_CUTOFF, "25:00"},
                {SettingKeys.CHECKOUT_DELIVERY_FEE, "16"}, {SettingKeys.RESTAURANT_PHONE, "71 000 000"},
                {SettingKeys.ENGINE_POLICY, "magie"}, {"sahtek.database.url", "x"}}) {
            mvc.perform(put("/api/settings").session(admin).contentType(MediaType.APPLICATION_JSON)
                    .content(body(bad[0], bad[1], "Essai"))).andExpect(status().isBadRequest());
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE type = 'SETTING_CHANGED'", Integer.class))
                .isZero();
    }

    @Test
    void laPolitiqueDuMoteurEstReserveeALAdministrateur() throws Exception {
        mvc.perform(put("/api/settings").session(operateur).contentType(MediaType.APPLICATION_JSON)
                .content(body(SettingKeys.ENGINE_POLICY, "trend", "Essai"))).andExpect(status().isForbidden());
        assertThat(settings.value(SettingKeys.ENGINE_POLICY)).isEqualTo("rate");
        change(admin, SettingKeys.ENGINE_POLICY, "trend");
        assertThat(settings.value(SettingKeys.ENGINE_POLICY)).isEqualTo("trend");
    }

    @Test
    void unChangementEstToutOuRien() throws Exception {
        mvc.perform(put("/api/settings").session(operateur).contentType(MediaType.APPLICATION_JSON)
                .content("{\"changes\":{\"sahtek.engine.safety-margin-minutes\":\"12\","
                        + "\"sahtek.engine.policy\":\"trend\"},\"reason\":\"Essai\"}")).andExpect(status().isForbidden());
        assertThat(settings.intValue(SettingKeys.ENGINE_SAFETY_MARGIN)).isEqualTo(10);
    }

    @Test
    void lHeureLimiteChangeALaCaisseToutDeSuiteEtLeJournalGardeQuiPourquoi() throws Exception {
        mvc.perform(get("/api/checkout/settings")).andExpect(jsonPath("$.ordersOpen").value(false))
                .andExpect(jsonPath("$.orderCutoff").value("13:30"));
        change(operateur, SettingKeys.CHECKOUT_CUTOFF, "14:00");
        mvc.perform(get("/api/checkout/settings")).andExpect(jsonPath("$.ordersOpen").value(true))
                .andExpect(jsonPath("$.orderCutoff").value("14:00"));
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}")).andExpect(status().isCreated());

        mvc.perform(get("/api/admin/journal").session(operateur))
                .andExpect(jsonPath("$[?(@.type=='SETTING_CHANGED')].details.key").value("sahtek.checkout.order-cutoff"))
                .andExpect(jsonPath("$[?(@.type=='SETTING_CHANGED')].details.from").value("13:30"))
                .andExpect(jsonPath("$[?(@.type=='SETTING_CHANGED')].details.to").value("14:00"))
                .andExpect(jsonPath("$[?(@.type=='SETTING_CHANGED')].details.account").value("salma"))
                .andExpect(jsonPath("$[?(@.type=='SETTING_CHANGED')].details.reason").value("Raison de test"));
    }

    @Test
    void lesTarifsEtLeTelephoneSontRelusALaCaisse() throws Exception {
        change(operateur, SettingKeys.CHECKOUT_DELIVERY_FEE, "5");
        change(operateur, SettingKeys.CHECKOUT_PACKAGING, "0.8");
        change(operateur, SettingKeys.RESTAURANT_PHONE, "+216 71 111 222");
        mvc.perform(get("/api/checkout/settings")).andExpect(jsonPath("$.deliveryFee").value(5))
                .andExpect(jsonPath("$.packagingPerBox").value(0.8))
                .andExpect(jsonPath("$.restaurantPhone").value("+216 71 111 222"));
    }

    @Test
    void lePrixEstRecalculeAvecLesTarifsEnVigueur() throws Exception {
        change(operateur, SettingKeys.CHECKOUT_CUTOFF, "14:00");
        change(operateur, SettingKeys.CHECKOUT_PACKAGING, "1");
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"PICKUP\",\"items\":[{\"portionId\":\"boulgour\",\"quantity\":1}]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(3.0)); // 2,000 + 1 emballage
    }

    @Test
    void retablirLaValeurDuFichierEstUnChangementJournalise() throws Exception {
        change(operateur, SettingKeys.ENGINE_RATE_WINDOW, "45");
        mvc.perform(get("/api/settings").session(operateur))
                .andExpect(jsonPath("$[?(@.key=='sahtek.engine.rate-window-minutes')].differsFromFile").value(true));
        change(operateur, SettingKeys.ENGINE_RATE_WINDOW, "30");
        mvc.perform(get("/api/settings").session(operateur))
                .andExpect(jsonPath("$[?(@.key=='sahtek.engine.rate-window-minutes')].differsFromFile").value(false));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE type = 'SETTING_CHANGED'", Integer.class))
                .isEqualTo(2);
    }

    @Test
    void laCuisineConsulteSansPouvoirModifier() throws Exception {
        mvc.perform(get("/api/settings").session(Sessions.cuisine(clock)))
                .andExpect(jsonPath("$[?(@.key=='sahtek.engine.safety-margin-minutes')].editable").value(false));
        mvc.perform(get("/api/settings").session(admin))
                .andExpect(jsonPath("$[?(@.key=='sahtek.engine.policy')].editable").value(true));
    }

    @Test
    void laValeurEnVigueurSeRejoueDepuisLeJournal() throws Exception {
        change(operateur, SettingKeys.KITCHEN_ESCALATION, "7");
        assertThat(settings.intValue(SettingKeys.KITCHEN_ESCALATION)).isEqualTo(7);
        jdbc.execute("TRUNCATE events RESTART IDENTITY"); // journal vide : retour à la valeur du fichier
        assertThat(settings.intValue(SettingKeys.KITCHEN_ESCALATION)).isEqualTo(5);
    }
}
