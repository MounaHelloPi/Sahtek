package com.sahtek.recommendation.provider;

import com.sahtek.recommendation.provider.ProviderException.Kind;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/**
 * Adaptateur Ollama (API /api/chat, modèle local, sans clé). Hors ligne, il répond comme les autres
 * fournisseurs ou lève une erreur typée : le repli vers les règles reste de mise.
 */
public final class OllamaProviderClient implements ProviderClient {

    private static final String PATH = "/api/chat";

    private final RestClient client;
    private final String model;
    private final int maxOutputTokens;

    public OllamaProviderClient(RestClient client, String model, int maxOutputTokens) {
        this.client = client;
        this.model = model;
        this.maxOutputTokens = maxOutputTokens;
    }

    @Override
    public ProviderResponse complete(ProviderRequest request) {
        Map<String, Object> body = Map.of(
                "model", model,
                "stream", false,
                "options", Map.of("num_predict", maxOutputTokens),
                "messages", List.of(
                        Map.of("role", "system", "content", request.instructions()),
                        Map.of("role", "user", "content", request.context())));
        JsonNode response;
        try {
            response = client.post().uri(PATH).body(body).retrieve().body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw new ProviderException(Kind.UNAVAILABLE, "Ollama a répondu HTTP " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw new ProviderException(Kind.UNAVAILABLE, "Ollama injoignable");
        }
        String text = response == null ? "" : response.path("message").path("content").asText("");
        if (text.isBlank()) {
            throw new ProviderException(Kind.INVALID_RESPONSE, "Réponse Ollama sans texte");
        }
        return new ProviderResponse(text,
                response.path("prompt_eval_count").asInt(0),
                response.path("eval_count").asInt(0));
    }
}
