package com.sahtek.simulator;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.engine.EngineParams;
import com.sahtek.engine.TrendParams;

/** Tout ce qui, avec la graine, détermine un résultat : le catalogue, les moteurs et la demande simulée. */
public record Scenario(CatalogProperties catalog, EngineParams engine, TrendParams trend,
                       SimulatorProperties simulator) {}
