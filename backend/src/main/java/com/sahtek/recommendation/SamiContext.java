package com.sahtek.recommendation;

import java.util.List;

/**
 * État du plateau côté client, pour résoudre « la boîte 2 », « la dernière », « celle de Sami » et pour
 * savoir quelle portion enlever quand le mot est ambigu.
 *
 * @param boxCount nombre de boîtes sur le plateau
 * @param activeBox boîte active (1-based), 0 si aucune
 * @param boxNames noms des boîtes, dans l'ordre (peut être vide)
 * @param boxItems ids des portions de chaque boîte, dans l'ordre (peut être vide)
 */
public record SamiContext(int boxCount, int activeBox, List<String> boxNames, List<List<String>> boxItems) {

    public SamiContext {
        boxNames = boxNames == null ? List.of() : List.copyOf(boxNames);
        boxItems = boxItems == null ? List.of() : boxItems.stream().map(List::copyOf).toList();
    }
}
