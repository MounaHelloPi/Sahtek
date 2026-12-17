package com.sahtek.simulator;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.engine.EngineParams;

/** Tout ce qui, avec la graine, détermine un résultat : le catalogue, le moteur et la demande simulée. */
public record Scenario(CatalogProperties catalog, EngineParams engine, SimulatorProperties simulator) {}
