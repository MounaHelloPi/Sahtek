package com.sahtek.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.catalogstock.PostgresTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Hébergement gratuit (ADR 0022) : le front d'une autre origine lit la vitrine ; le backoffice reste fermé aux autres origines. */
@SpringBootTest(properties = "sahtek.cors.allowed-origins=https://sahtek.pages.dev")
@AutoConfigureMockMvc
class CorsConfigTest extends PostgresTestBase {

    @Autowired MockMvc mvc;

    @Test
    void theConfiguredFrontCanReadTheCatalogue() throws Exception {
        mvc.perform(get("/api/catalog").header("Origin", "https://sahtek.pages.dev"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://sahtek.pages.dev"));
    }

    @Test
    void theConfiguredFrontCanReadTheReadyMealsShelf() throws Exception {
        mvc.perform(get("/api/ready-meals").header("Origin", "https://sahtek.pages.dev"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://sahtek.pages.dev"));
    }

    @Test
    void anotherOriginIsRefused() throws Exception {
        mvc.perform(get("/api/catalog").header("Origin", "https://autre.example"))
                .andExpect(status().isForbidden());
    }

    @Test
    void thePreflightOfAnOrderIsAnswered() throws Exception {
        mvc.perform(options("/api/orders")
                        .header("Origin", "https://sahtek.pages.dev")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://sahtek.pages.dev"));
    }

    @Test
    void theBackofficeIsNotOpenedToTheFront() throws Exception {
        mvc.perform(options("/api/auth/login")
                        .header("Origin", "https://sahtek.pages.dev")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
