package com.sahtek.simulator;

/**
 * Métriques d'une simulation (SPEC § 8). {@code ruptureMinutes} compte les minutes-portions où une portion
 * est à zéro en vitrine. {@code surplusAtEnd} est le stock prêt en fin de service et {@code averageStock} le
 * stock prêt moyen par minute, toutes portions confondues : des indicateurs de surproduction, pas du
 * gaspillage (la durée de qualité en vitrine n'est pas encore simulée).
 */
public record Metrics(Mode mode, long seed, int demanded, int sold, int unmet, int ruptureEvents,
                      int ruptureMinutes, int batches, int produced, int surplusAtEnd, double averageStock) {}
