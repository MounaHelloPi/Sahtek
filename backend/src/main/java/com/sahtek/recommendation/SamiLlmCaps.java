package com.sahtek.recommendation;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Budget d'entrée et plafond quotidien du fournisseur, lus par les modules qui ne doivent pas connaître le package
 * du client LLM (règle 1 de CLAUDE.md), comme le simulateur. Mêmes clés que {@code ProviderProperties}.
 */
@ConfigurationProperties(prefix = "sahtek.recommendation.provider")
public record SamiLlmCaps(int maxInputTokens, int dailyCallCap) {}
