package com.sahtek.recommendation.provider;

import com.sahtek.recommendation.provider.ProviderException.Kind;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/**
 * Adaptateur Anthropic (Messages API). La clé est fournie par le {@link RestClient} (en-tête x-api-key),
 * jamais dans le code ni dans les journaux. Le modèle vient de la configuration.
 */
public final class AnthropicProviderClient implements ProviderClient {

    private static final String PATH = "/v1/messages";

    private final RestClient client;
    private final String model;
    private final int maxOutputTokens;

    public AnthropicProviderClient(RestClient client, String model, int maxOutputTokens) {
        this.client = client;
        this.model = model;
        this.maxOutputTokens = maxOutputTokens;
    }

    @Override
    public ProviderResponse complete(ProviderRequest request) {
        Map<String, Object> body = Map.of(
                "model", model,
                "max_tokens", maxOutputTokens,
                "system", request.instructions(),
                "messages", List.of(Map.of("role", "user", "content", request.context())));
        JsonNode response;
        try {
            response = client.post().uri(PATH).body(body).retrieve().body(JsonNode.class);
        } catch (RestClientResponseException e) {
            Kind kind = e.getStatusCode().value() == 429 ? Kind.QUOTA : Kind.UNAVAILABLE;
            throw new ProviderException(kind, "Anthropic a répondu HTTP " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw new ProviderException(Kind.UNAVAILABLE, "Anthropic injoignable");
        }
        return parse(response);
    }

    private static ProviderResponse parse(JsonNode response) {
        String text = null;
        if (response != null) {
            for (JsonNode block : response.path("content")) {
                if ("text".equals(block.path("type").asText())) {
                    text = block.path("text").asText();
                    break;
                }
            }
        }
        if (text == null || text.isBlank()) {
            throw new ProviderException(Kind.INVALID_RESPONSE, "Réponse Anthropic sans texte");
        }
        JsonNode usage = response.path("usage");
        return new ProviderResponse(text, usage.path("input_tokens").asInt(0), usage.path("output_tokens").asInt(0));
    }
}
