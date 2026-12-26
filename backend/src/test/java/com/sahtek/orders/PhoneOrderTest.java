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

/** Commande par téléphone : Sami lit la phrase, la cuisine valide, la commande rejoint la liste commune. */
@SpringBootTest
@AutoConfigureMockMvc
class PhoneOrderTest extends PostgresTestBase {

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
    private org.springframework.mock.web.MockHttpSession staff;

    @BeforeEach
    void init() {
        staff = com.sahtek.access.Sessions.cuisine(clock);
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
    }

    private String interpret(String text) {
        return "{\"text\":\"" + text + "\"}";
    }

    @Test
    void sansConnexionLeServeurRefuse() throws Exception {
        mvc.perform(post("/api/phone-orders/interpret").contentType(MediaType.APPLICATION_JSON).content(interpret("une boite")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void samiLitUnePhraseMelangeeEtRendLeBrouillonSansRienEcrire() throws Exception {
        mvc.perform(post("/api/phone-orders/interpret").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content(interpret("2 boites avec escalope et omek houria. Livraison à Rue des Jasmins, Sidi Bou Saïd. Mon numéro 20 123 456")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boxes.length()").value(2))
                .andExpect(jsonPath("$.boxes[0].items[0].id").value("escalope"))
                .andExpect(jsonPath("$.boxes[0].items[1].id").value("omek"))
                .andExpect(jsonPath("$.phone").value("20123456"))
                .andExpect(jsonPath("$.mode").value("DELIVERY"))
                .andExpect(jsonPath("$.address").value("Rue des Jasmins, Sidi Bou Saïd"));
        mvc.perform(get("/api/kitchen/orders").session(staff)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unPlatDuFrigoVaDansLeChariot() throws Exception {
        mvc.perform(post("/api/phone-orders/interpret").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content(interpret("2 merguez crues, un hlalem et une boite avec escalope")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cart[0].id").value("merguez-crues"))
                .andExpect(jsonPath("$.cart[0].quantity").value(2))
                .andExpect(jsonPath("$.cart[1].id").value("hlalem"))
                .andExpect(jsonPath("$.boxes[0].items[0].id").value("escalope"));
    }

    @Test
    void unMotInconnuEstSignaleJamaisDevine() throws Exception {
        mvc.perform(post("/api/phone-orders/interpret").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content(interpret("une boite avec escalope et zorglub")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boxes[0].items.length()").value(1))
                .andExpect(jsonPath("$.unresolved[0]").value("zorglub"));
    }

    @Test
    void uneEnumerationSansMarqueurNePerdJamaisUnPlatEnSilence() throws Exception {
        mvc.perform(post("/api/phone-orders/interpret").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content(interpret("Allo nheb boite wahda escalope omek houria zorglub w riz")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boxes[0].items.length()").value(3))
                .andExpect(jsonPath("$.unresolved[0]").value("zorglub"));
    }

    @Test
    void unMotProcheDUnPlatEstUneQuestionJamaisUnAjout() throws Exception {
        mvc.perform(post("/api/phone-orders/interpret").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content(interpret("une boite avec escalope et boulgur")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boxes[0].items.length()").value(1))
                .andExpect(jsonPath("$.questions[0].word").value("boulgur"))
                .andExpect(jsonPath("$.questions[0].options[0].id").value("boulgour"));
    }

    @Test
    void valideeLaCommandeRejointLaListeCommuneEtroiquettePhone() throws Exception {
        mvc.perform(post("/api/phone-orders").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"DELIVERY\",\"address\":\"Rue des Jasmins\",\"phone\":\"20 123 456\","
                                + "\"items\":[{\"portionId\":\"escalope\",\"quantity\":1}]}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"PICKUP\",\"items\":[{\"portionId\":\"escalope\",\"quantity\":1}]}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/kitchen/orders").session(staff))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].source").value("PHONE"))
                .andExpect(jsonPath("$[0].phoneMasked").value("••••••56"))
                .andExpect(jsonPath("$[1].source").value("SITE"));
    }

    @Test
    void lesMemesControlesQueLeSiteS_Appliquent() throws Exception {
        mvc.perform(post("/api/phone-orders").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"DELIVERY\",\"items\":[{\"portionId\":\"escalope\",\"quantity\":1}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/phone-orders").session(staff).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"PICKUP\",\"items\":[]}"))
                .andExpect(status().isBadRequest());
    }
}
