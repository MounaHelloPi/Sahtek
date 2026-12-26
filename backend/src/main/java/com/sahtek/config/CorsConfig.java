package com.sahtek.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Autorise le front hébergé ailleurs (Cloudflare Pages, ADR 0022) à appeler les routes PUBLIQUES de la vitrine et de la caisse.
 * Inactif tant que {@code sahtek.cors.allowed-origins} est vide (défaut : même origine, comme en local).
 * Jamais de cookies ni d'identifiants entre origines : le backoffice ({@code /api/kitchen}, {@code /api/auth}, {@code /api/admin})
 * reste servi par le backend lui-même et n'est pas ouvert ici.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final List<String> allowedOrigins;

    public CorsConfig(@Value("${sahtek.cors.allowed-origins:}") List<String> allowedOrigins) {
        this.allowedOrigins = allowedOrigins.stream().map(String::trim).filter(o -> !o.isEmpty()).toList();
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (allowedOrigins.isEmpty()) {
            return;
        }
        String[] origins = allowedOrigins.toArray(String[]::new);
        for (String path : new String[] {"/api/catalog", "/api/catalog/stream", "/api/ready-meals", "/api/gouters", "/api/checkout/**", "/api/orders", "/api/assistant/**"}) {
            registry.addMapping(path)
                    .allowedOrigins(origins)
                    .allowedMethods("GET", "POST", "OPTIONS")
                    .allowedHeaders("Content-Type", "Accept")
                    .allowCredentials(false)
                    .maxAge(3600);
        }
    }
}
