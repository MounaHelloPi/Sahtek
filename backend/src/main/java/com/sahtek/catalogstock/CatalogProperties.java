package com.sahtek.catalogstock;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Catalogue et seuils métier, lus dans la configuration (CLAUDE.md règle 4). Valeurs simulées. */
@ConfigurationProperties(prefix = "sahtek")
public record CatalogProperties(List<PortionConfig> catalog) {

    public record PortionConfig(String id, String name, String category, BigDecimal price,
                                int initialStock, int alertThreshold, int batchSize,
                                int productionDelayMinutes, int batchCapacity, int maxBatch,
                                int minStock, Map<Integer, Double> hourlyProfile) {}

    public PortionConfig require(String portionId) {
        return catalog.stream().filter(p -> p.id().equals(portionId)).findFirst()
                .orElseThrow(() -> new UnknownPortionException(portionId));
    }
}
