package com.sahtek.engine;

import java.time.Instant;
import java.util.List;

/**
 * Ce qu'une politique de lancement sait d'une portion à un instant donné.
 *
 * @param historyStart début de l'observation des ventes (ouverture du service) : sert à ne pas confondre
 *                     « pas encore de ventes » et « ventes qui baissent »
 * @param demandFactor correction du rythme attendu par un Opérateur (FR-20) : 1 = rythme observé, 1,5 = un rush
 *                     attendu. Multiplie le rythme estimé ; ne change pas les ventes observées.
 */
public record LaunchInput(String portionId, int ready, int inProgress, List<Sale> sales, Instant now,
                          Instant historyStart, double demandFactor) {

    public LaunchInput {
        if (!(demandFactor > 0)) {
            throw new IllegalArgumentException("Le facteur de demande doit être positif : " + demandFactor);
        }
    }

    /** Sans correction de rythme (facteur 1). */
    public LaunchInput(String portionId, int ready, int inProgress, List<Sale> sales, Instant now,
                       Instant historyStart) {
        this(portionId, ready, inProgress, sales, now, historyStart, 1.0);
    }
}
