package com.sahtek.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.catalogstock.PostgresTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import com.sahtek.access.AccessProperties;
import org.springframework.test.context.ActiveProfiles;

/** Profil « production » (ADR 0022) : un seul compte, l'admin, jamais les codes de démonstration 1111, 2222, 3333. */
@SpringBootTest(properties = {"SAHTEK_ADMIN_PIN=48201937", "sahtek.cors.allowed-origins=https://sahtek.pages.dev"})
@ActiveProfiles("production")
class ProductionProfileTest extends PostgresTestBase {

    @Autowired AccessProperties access;

    @Test
    void onlyTheAdminAccountExists() {
        assertThat(access.demoAccounts()).extracting(AccessProperties.DemoAccount::name).containsExactly("Mouna");
        assertThat(access.demoAccounts()).extracting(AccessProperties.DemoAccount::role).containsExactly("admin");
        assertThat(access.demoAccounts().get(0).pin()).isEqualTo("48201937");
    }
}
