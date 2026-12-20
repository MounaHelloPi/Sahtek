package com.sahtek.catalogstock;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Catalogue et seuils métier, lus dans la configuration (CLAUDE.md règle 4). Valeurs simulées. */
@ConfigurationProperties(prefix = "sahtek")
public record CatalogProperties(List<PortionConfig> catalog) {

    /**
     * {@code unit} : {@code GRAM} ou {@code PIECE} (FR-25). {@code proteinGrams} : estimation de protéines
     * par portion, pour les protéines (FR-26). {@code glycemicIndex} : IG approximatif, pour les féculents
     * et les pains (FR-27). Valeurs indicatives, à valider par un nutritionniste ; {@code null} = non affiché.
     */
    public record PortionConfig(String id, String name, String category, BigDecimal price,
                                int initialStock, int alertThreshold, int batchSize,
                                int productionDelayMinutes, int batchCapacity, int maxBatch,
                                int minStock, Map<Integer, Double> hourlyProfile,
                                String unit, int quantity, Integer proteinGrams, Integer glycemicIndex) {}

    public PortionConfig require(String portionId) {
        return catalog.stream().filter(p -> p.id().equals(portionId)).findFirst()
                .orElseThrow(() -> new UnknownPortionException(portionId));
    }
}
