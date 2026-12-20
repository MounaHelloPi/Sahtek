package com.sahtek.catalogstock;

import com.sahtek.catalogstock.CatalogProperties.PortionConfig;
import com.sahtek.catalogstock.StockSnapshot.SalesSample;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Classement « Les plus vendus » (FR-30), calculé depuis les ventes du journal (ADR 0002) : jamais saisi
 * à la main. Seul le rang est exposé au client, jamais la quantité vendue.
 */
@Service
public class BestSellers {

    private final StockService stock;
    private final CatalogProperties catalog;
    private final StorefrontProperties storefront;

    public BestSellers(StockService stock, CatalogProperties catalog, StorefrontProperties storefront) {
        this.stock = stock;
        this.catalog = catalog;
        this.storefront = storefront;
    }

    /**
     * Rang (1 = le plus vendu) des portions vendues, pour les {@code bestSellerCount} premières.
     * Une portion sans vente n'a pas de rang : tant que rien ne s'est vendu, le classement est vide.
     */
    public Map<String, Integer> ranks() {
        Map<String, Integer> sold = new LinkedHashMap<>();
        stock.snapshot().sales().forEach((id, samples) -> {
            int total = samples.stream().mapToInt(SalesSample::quantity).sum();
            if (total > 0) {
                sold.put(id, total);
            }
        });
        List<String> order = catalog.catalog().stream().map(PortionConfig::id).toList();
        return rank(sold, order, storefront.bestSellerCount());
    }

    /**
     * Classe les portions vendues par quantité décroissante ; à égalité, l'ordre du catalogue départage.
     * Ne garde que les {@code size} premières.
     */
    static Map<String, Integer> rank(Map<String, Integer> sold, List<String> catalogOrder, int size) {
        List<String> ordered = catalogOrder.stream()
                .filter(id -> sold.getOrDefault(id, 0) > 0)
                .sorted(Comparator.<String, Integer>comparing(sold::get).reversed()
                        .thenComparing(id -> catalogOrder.indexOf(id)))
                .limit(Math.max(0, size))
                .toList();
        Map<String, Integer> ranks = new LinkedHashMap<>();
        for (int i = 0; i < ordered.size(); i++) {
            ranks.put(ordered.get(i), i + 1);
        }
        return ranks;
    }
}
