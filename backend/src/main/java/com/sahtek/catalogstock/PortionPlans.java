package com.sahtek.catalogstock;

import com.sahtek.engine.PortionParams;
import com.sahtek.engine.TrendPortion;
import java.util.LinkedHashMap;
import java.util.Map;

/** Traduit la configuration du catalogue en paramètres du moteur (le moteur, lui, ne connaît pas le catalogue). */
public final class PortionPlans {

    private PortionPlans() {}

    public static Map<String, PortionParams> rate(CatalogProperties catalog) {
        return rate(catalog.catalog());
    }

    public static Map<String, TrendPortion> trend(CatalogProperties catalog) {
        return trend(catalog.catalog());
    }

    public static Map<String, PortionParams> rate(java.util.List<CatalogProperties.PortionConfig> portions) {
        Map<String, PortionParams> map = new LinkedHashMap<>();
        portions.forEach(p -> map.put(p.id(),
                new PortionParams(p.productionDelayMinutes(), p.batchCapacity(), p.maxBatch())));
        return map;
    }

    public static Map<String, TrendPortion> trend(java.util.List<CatalogProperties.PortionConfig> portions) {
        Map<String, TrendPortion> map = new LinkedHashMap<>();
        portions.forEach(p -> map.put(p.id(),
                new TrendPortion(p.productionDelayMinutes(), p.minStock(), p.hourlyProfile())));
        return map;
    }
}
