package com.sahtek.recommendation.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.sahtek.recommendation.provider.ProviderException.Kind;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AnthropicProviderClientTest {

    private static final String OK = """
            {"content":[{"type":"text","text":"{\\"items\\":[]}"}],
             "usage":{"input_tokens":120,"output_tokens":15}}""";

    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://api.test");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final AnthropicProviderClient client = new AnthropicProviderClient(
            builder.defaultHeader("x-api-key", "clé-de-test").defaultHeader("anthropic-version", "2023-06-01").build(), "claude-haiku-5-5", 200);

    @Test
    void envoieLaDemandeAvecLaCleLeModeleEtLeBudgetDeSortie() {
        server.expect(requestTo("https://api.test/v1/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-api-key", "clé-de-test"))
                .andExpect(header("anthropic-version", "2023-06-01"))
                .andExpect(jsonPath("$.model").value("claude-haiku-5-5"))
                .andExpect(jsonPath("$.max_tokens").value(200))
                .andExpect(jsonPath("$.system").value("Consigne"))
                .andExpect(jsonPath("$.messages[0].content").value("Contexte"))
                .andRespond(withSuccess(OK, MediaType.APPLICATION_JSON));

        ProviderResponse response = client.complete(new ProviderRequest("Consigne", "Contexte"));

        assertThat(response.text()).isEqualTo("{\"items\":[]}");
        assertThat(response.inputTokens()).isEqualTo(120);
        assertThat(response.outputTokens()).isEqualTo(15);
        server.verify();
    }

    @Test
    void un_429_est_un_quota() {
        server.expect(requestTo("https://api.test/v1/messages")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> client.complete(new ProviderRequest("c", "x")))
                .isInstanceOfSatisfying(ProviderException.class, e -> assertThat(e.kind()).isEqualTo(Kind.QUOTA));
    }

    @Test
    void une_erreur_serveur_est_indisponible() {
        server.expect(requestTo("https://api.test/v1/messages")).andRespond(withServerError());

        assertThatThrownBy(() -> client.complete(new ProviderRequest("c", "x")))
                .isInstanceOfSatisfying(ProviderException.class,
                        e -> assertThat(e.kind()).isEqualTo(Kind.UNAVAILABLE));
    }

    @Test
    void une_reponse_sans_texte_est_invalide() {
        server.expect(requestTo("https://api.test/v1/messages"))
                .andRespond(withSuccess("{\"content\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.complete(new ProviderRequest("c", "x")))
                .isInstanceOfSatisfying(ProviderException.class,
                        e -> assertThat(e.kind()).isEqualTo(Kind.INVALID_RESPONSE));
    }
}
