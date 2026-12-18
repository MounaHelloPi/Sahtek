package com.sahtek.engine;

import java.time.Instant;
import java.util.List;

/**
 * Ce qu'une politique de lancement sait d'une portion à un instant donné.
 *
 * @param historyStart début de l'observation des ventes (ouverture du service) : sert à ne pas confondre
 *                     « pas encore de ventes » et « ventes qui baissent »
 */
public record LaunchInput(String portionId, int ready, int inProgress, List<Sale> sales, Instant now,
                          Instant historyStart) {}
