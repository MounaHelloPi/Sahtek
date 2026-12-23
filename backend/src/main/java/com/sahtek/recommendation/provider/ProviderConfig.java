package com.sahtek.recommendation.provider;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** Choisit le fournisseur actif selon `sahtek.recommendation.provider.kind`. `NONE` : aucun appel. */
@Configuration
public class ProviderConfig {

    @Bean
    public ProviderClient providerClient(ProviderProperties properties, FakeProviderProperties fake, Clock clock) {
        RestClient.Builder builder = RestClient.builder();
        return switch (properties.kind()) {
            case NONE -> request -> {
                throw new ProviderException(ProviderException.Kind.UNAVAILABLE, "Aucun fournisseur configuré");
            };
            case FAKE -> new CappedProviderClient(new FakeProviderClient(fake.answers()),
                    properties.maxInputTokens(), properties.dailyCallCap(), clock);
            case ANTHROPIC -> {
                ProviderProperties.Anthropic settings = properties.anthropic();
                RestClient client = builder.clone()
                        .baseUrl(settings.baseUrl())
                        .defaultHeader("x-api-key", settings.apiKey())
                        .defaultHeader("anthropic-version", "2023-06-01")
                        .build();
                yield new CappedProviderClient(
                        new AnthropicProviderClient(client, settings.model(), properties.maxOutputTokens()),
                        properties.maxInputTokens(), properties.dailyCallCap(), clock);
            }
            case OLLAMA -> {
                ProviderProperties.Ollama settings = properties.ollama();
                RestClient client = builder.clone().baseUrl(settings.baseUrl()).build();
                yield new CappedProviderClient(
                        new OllamaProviderClient(client, settings.model(), properties.maxOutputTokens()),
                        properties.maxInputTokens(), properties.dailyCallCap(), clock);
            }
        };
    }
}
