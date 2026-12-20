package com.sahtek.orders;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Réglages techniques du flux SSE de la vitrine (ADR 0007), pas des seuils métier.
 *
 * @param timeout   durée de vie d'une connexion ; le navigateur se reconnecte tout seul ensuite
 * @param heartbeat intervalle du commentaire « ping » qui garde la connexion ouverte derrière un proxy
 */
@ConfigurationProperties(prefix = "sahtek.stream")
public record StreamProperties(Duration timeout, Duration heartbeat) {}
