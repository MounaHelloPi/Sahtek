package com.sahtek.simulator;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.engine.EngineParams;
import com.sahtek.engine.TrendParams;
import com.sahtek.recommendation.AssistantParams;

/** Tout ce qui, avec la graine, détermine un résultat : le catalogue, les moteurs, l'assistant et la demande simulée. */
public record Scenario(CatalogProperties catalog, EngineParams engine, TrendParams trend, AssistantParams assistant,
                       SimulatorProperties simulator, ShowcaseQuality quality) {}
