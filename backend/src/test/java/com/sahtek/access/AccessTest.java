package com.sahtek.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.catalogstock.PostgresTestBase;
import java.time.Duration;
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
import org.springframework.test.web.servlet.MvcResult;

/** Connexion, rôles vérifiés côté serveur, blocage après des codes faux, garde-fous sur les comptes. */
@SpringBootTest
@AutoConfigureMockMvc
class AccessTest extends PostgresTestBase {

    @TestConfiguration
    static class TestClock {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2027-01-04T10:00:00Z"));
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired MutableClock clock;
    @Autowired AccountService accounts;

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE events RESTART IDENTITY");
        jdbc.update("DELETE FROM accounts WHERE id NOT IN ('karim', 'salma', 'mouna')");
        jdbc.update("UPDATE accounts SET active = TRUE");
        jdbc.update("UPDATE accounts SET role = 'cuisine' WHERE id = 'karim'");
        jdbc.update("UPDATE accounts SET role = 'operateur' WHERE id = 'salma'");
        jdbc.update("UPDATE accounts SET role = 'admin' WHERE id = 'mouna'");
        clock.set(Instant.parse("2027-01-04T10:00:00Z"));
    }

    private MvcResult login(String name, String pin) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"%s\",\"pin\":\"%s\"}".formatted(name, pin))).andReturn();
    }

    private MockHttpSession loggedIn(String name, String pin) throws Exception {
        MvcResult r = login(name, pin);
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        return (MockHttpSession) r.getRequest().getSession(false);
    }

    @Test
    void sansConnexionLeBackofficeEstFerme() throws Exception {
        mvc.perform(get("/api/kitchen/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/kitchen/orders?scope=all")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/settings")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/accounts")).andExpect(status().isUnauthorized());
    }

    @Test
    void laVitrineEtLaCaisseResteOuvertesAuClientSansStock() throws Exception {
        mvc.perform(get("/api/catalog")).andExpect(status().isOk());
        mvc.perform(get("/api/checkout/settings")).andExpect(status().isOk());
    }

    @Test
    void connexionParPrenomEtCodeEtSessionDeLaBonneIdentite() throws Exception {
        MockHttpSession s = loggedIn("Salma", "2222");
        mvc.perform(get("/api/auth/me").session(s)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Salma")).andExpect(jsonPath("$.role").value("operateur"));
        mvc.perform(get("/api/kitchen/orders").session(s)).andExpect(status().isOk());
        mvc.perform(post("/api/auth/logout").session(s)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").session(s)).andExpect(status().isUnauthorized());
    }

    @Test
    void lePrenomSeTapeSansCasseNiEspaces() throws Exception {
        assertThat(login("  mouna ", "3333").getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void unAdminDoitAvoirUnVraiMotDePasse() {
        org.junit.jupiter.api.Assertions.assertThrows(InvalidAccountException.class,
                () -> accounts.create("test", "Rim", Role.ADMIN, "12345678"));
        org.junit.jupiter.api.Assertions.assertThrows(InvalidAccountException.class,
                () -> accounts.create("test", "Rim", Role.ADMIN, "motdepasselong"));
        accounts.create("test", "Rim", Role.ADMIN, "Olive-Citron-2027");
        accounts.setPin("rim", "rim", "Figue-Menthe-2028");
        // Un code à chiffres reste permis hors administrateur, et les mots de passe longs aussi.
        accounts.create("test", "Samir", Role.CUISINE, "4321");
        accounts.setPin("rim", "samir", "Grenade-Thym-2029");
    }

    @Test
    void unCodeFauxEstRefuseEtJournalise() throws Exception {
        assertThat(login("Karim", "9999").getResponse().getStatus()).isEqualTo(401);
        assertThat(login("Inconnu", "1111").getResponse().getStatus()).isEqualTo(401);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE type = 'LOGIN_FAILED'", Integer.class))
                .isEqualTo(2);
        // Le code n'est jamais écrit dans le journal.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE payload::text LIKE '%9999%'", Integer.class))
                .isZero();
    }

    @Test
    void cinqCodesFauxBloquentLeCompteCinqMinutes() throws Exception {
        accounts.create("test", "Lina", Role.CUISINE, "4444");
        for (int i = 0; i < 4; i++) {
            assertThat(login("Lina", "0000").getResponse().getStatus()).isEqualTo(401);
        }
        assertThat(login("Lina", "0000").getResponse().getStatus()).isEqualTo(429);
        // Même avec le bon code, tant que le blocage dure.
        assertThat(login("Lina", "4444").getResponse().getStatus()).isEqualTo(429);
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));
        assertThat(login("Lina", "4444").getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void laSessionExpireApresHuitHeures() throws Exception {
        MockHttpSession s = loggedIn("Karim", "1111");
        clock.advance(Duration.ofHours(7));
        mvc.perform(get("/api/kitchen/orders").session(s)).andExpect(status().isOk());
        clock.advance(Duration.ofHours(1));
        mvc.perform(get("/api/kitchen/orders").session(s)).andExpect(status().isUnauthorized());
    }

    @Test
    void lesDroitsSontVerifiesCoteServeurPourChaqueRole() throws Exception {
        MockHttpSession cuisine = loggedIn("Karim", "1111");
        MockHttpSession operateur = loggedIn("Salma", "2222");
        MockHttpSession admin = loggedIn("Mouna", "3333");
        String change = "{\"changes\":{\"sahtek.checkout.max-items-per-box\":\"12\"},\"reason\":\"Rush plus long\"}";

        mvc.perform(get("/api/settings").session(cuisine)).andExpect(status().isOk());
        mvc.perform(put("/api/settings").session(cuisine).contentType(MediaType.APPLICATION_JSON).content(change))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/journal").session(cuisine)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/accounts").session(cuisine)).andExpect(status().isForbidden());

        mvc.perform(put("/api/settings").session(operateur).contentType(MediaType.APPLICATION_JSON).content(change))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/journal").session(operateur)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/accounts").session(operateur)).andExpect(status().isForbidden());

        mvc.perform(get("/api/admin/accounts").session(admin)).andExpect(status().isOk());
    }

    @Test
    void unChangementDeRoleJoueToutDeSuiteSurLaSessionEnCours() throws Exception {
        accounts.create("test", "Nour", Role.OPERATEUR, "5555");
        MockHttpSession nour = loggedIn("Nour", "5555");
        mvc.perform(get("/api/admin/journal").session(nour)).andExpect(status().isOk());
        accounts.setRole("mouna", "nour", Role.CUISINE);
        mvc.perform(get("/api/admin/journal").session(nour)).andExpect(status().isForbidden());
        accounts.setActive("mouna", "nour", false);
        mvc.perform(get("/api/kitchen/orders").session(nour)).andExpect(status().isUnauthorized());
    }

    @Test
    void gardeFousSurLesComptes() throws Exception {
        MockHttpSession admin = loggedIn("Mouna", "3333");
        // On ne change ni son propre rôle ni son propre statut.
        mvc.perform(put("/api/admin/accounts/mouna").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"cuisine\"}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/accounts/mouna").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}")).andExpect(status().isBadRequest());
        // Code invalide, prénom existant.
        mvc.perform(post("/api/admin/accounts").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Rim\",\"role\":\"cuisine\",\"pin\":\"12\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/accounts").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"karim\",\"role\":\"cuisine\",\"pin\":\"1234\"}")).andExpect(status().isBadRequest());
        // Création et désactivation.
        mvc.perform(post("/api/admin/accounts").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Rim\",\"role\":\"cuisine\",\"pin\":\"1234\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value("rim"));
        mvc.perform(put("/api/admin/accounts/rim").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}")).andExpect(jsonPath("$.active").value(false));
        assertThat(login("Rim", "1234").getResponse().getStatus()).isEqualTo(401);
        // Le journal garde la trace, sans le code.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE type = 'ACCOUNT_CHANGED'", Integer.class))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE payload::text LIKE '%1234%'", Integer.class))
                .isZero();
    }

    @Test
    void ilResteToujoursUnAdministrateurActif() {
        accounts.create("test", "Yasmine", Role.ADMIN, "Cafe-Menthe-2027");
        accounts.setRole("yasmine", "mouna", Role.CUISINE); // Yasmine reste admin : accepté
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> accounts.setActive("mouna", "yasmine", false))
                .isInstanceOf(InvalidAccountException.class).hasMessageContaining("administrateur");
        assertThat(accounts.find("yasmine").orElseThrow().active()).isTrue();
    }

    @Test
    void leCodeEstStockeEnBcryptJamaisEnClair() {
        String hash = jdbc.queryForObject("SELECT pin_hash FROM accounts WHERE id = 'karim'", String.class);
        assertThat(hash).startsWith("$2").doesNotContain("1111");
    }
}
