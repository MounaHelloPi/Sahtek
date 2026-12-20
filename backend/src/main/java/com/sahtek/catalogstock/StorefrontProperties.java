package com.sahtek.catalogstock;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Réglages de la vitrine (CLAUDE.md règle 4). Valeurs simulées. */
@ConfigurationProperties(prefix = "sahtek.storefront")
public record StorefrontProperties(int bestSellerCount) {}
