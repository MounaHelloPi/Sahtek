package com.sahtek.simulator;

import java.time.Instant;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Début de service simulé, utilisé par la simulation de Sami (rapport avec graine et configuration). Valeur SIMULÉE. */
@ConfigurationProperties(prefix = "sahtek.simulator")
public record SimulatorProperties(Instant serviceStart) {}
