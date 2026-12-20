package com.sahtek.recommendation.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.sahtek.recommendation.provider.ProviderException.Kind;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class OllamaProviderClientTest {

    private static final String OK = """
            {"message":{"role":"assistant","content":"{\\"items\\":[]}"},
             "prompt_eval_count":40,"eval_count":5}""";

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://ollama.test");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final OllamaProviderClient client = new OllamaProviderClient(builder.build(), "llama3.2", 200);

    @Test
    void envoieLaDemandeHorsFluxEtLitLesTokensRapportes() {
        server.expect(requestTo("http://ollama.test/api/chat"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.model").value("llama3.2"))
                .andExpect(jsonPath("$.stream").value(false))
                .andExpect(jsonPath("$.options.num_predict").value(200))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[0].content").value("Consigne"))
                .andExpect(jsonPath("$.messages[1].content").value("Contexte"))
                .andRespond(withSuccess(OK, MediaType.APPLICATION_JSON));

        ProviderResponse response = client.complete(new ProviderRequest("Consigne", "Contexte"));

        assertThat(response.text()).isEqualTo("{\"items\":[]}");
        assertThat(response.inputTokens()).isEqualTo(40);
        assertThat(response.outputTokens()).isEqualTo(5);
        server.verify();
    }

    @Test
    void un_serveur_hors_ligne_est_indisponible() {
        server.expect(requestTo("http://ollama.test/api/chat")).andRespond(withServerError());

        assertThatThrownBy(() -> client.complete(new ProviderRequest("c", "x")))
                .isInstanceOfSatisfying(ProviderException.class,
                        e -> assertThat(e.kind()).isEqualTo(Kind.UNAVAILABLE));
    }
}
