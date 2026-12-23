package com.sahtek.kitchen;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bornes du mode manuel (FR-20), en configuration (CLAUDE.md règle 4). Valeurs SIMULÉES, à valider.
 *
 * @param demandMin        rythme attendu minimal (facteur)
 * @param demandMax        rythme attendu maximal (facteur)
 * @param demandMaxMinutes durée maximale d'une correction du rythme, en minutes ; après, retour à ×1
 * @param undoSeconds      délai pendant lequel un geste de cuisine peut être annulé (la maquette dit 8 s ; marge
 *                         de 2 s pour le réseau)
 */
@ConfigurationProperties(prefix = "sahtek.kitchen-control")
public record KitchenControlProperties(double demandMin, double demandMax, int demandMaxMinutes, int undoSeconds) {}
