package com.sahtek.learning;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.access.AccessProperties;
import com.sahtek.catalogstock.PostgresTestBase;
import com.sahtek.orders.SamiChatProperties;
import com.sahtek.recommendation.SamiLearningProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Le profil « test proches » : plus de comptes publics, seuils bas, limites serrées, relecture admin toujours obligatoire. */
@SpringBootTest(properties = "SAHTEK_ADMIN_PIN=4821")
@ActiveProfiles("proches")
class ProchesProfileTest extends PostgresTestBase {

    @Autowired AccessProperties access;
    @Autowired SamiLearningProperties learning;
    @Autowired SamiChatProperties chat;

    @Test
    void seulUnCompteAdminAuCodeFourniParLEnvironnementExiste() {
        assertThat(access.demoAccounts()).hasSize(1);
        assertThat(access.demoAccounts().get(0).role()).isEqualTo("admin");
        assertThat(access.demoAccounts().get(0).pin()).isEqualTo("4821").isNotIn("1111", "2222", "3333");
    }

    @Test
    void lesSeuilsSontBasMaisLaRelectureResteObligatoire() {
        assertThat(learning.promotion().mode()).isEqualTo("REVIEW");
        assertThat(learning.promotion().minDistinctClients()).isEqualTo(2);
        assertThat(learning.promotion().minAge()).isEqualTo(Duration.ofHours(1));
        assertThat(learning.promotion().candidateTtl()).isEqualTo(Duration.ofDays(30));
        assertThat(chat.maxMessagesPerMinute()).isEqualTo(6);
    }
}
