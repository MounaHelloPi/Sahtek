package com.sahtek.recommendation;

import java.util.List;

/**
 * Proposition de Sami (FR-35) : des actions à appliquer après confirmation du client, et des messages.
 * Rien n'est écrit côté serveur : le plateau reste dans le navigateur (docs/sami-regles-proposition.md, point 5).
 */
public record SamiReply(List<Action> actions, List<String> messages) {

    /** NEW_BOXES : ajoute des boîtes ; ADD_ITEM / REMOVE_ITEM : une portion ; DELETE_BOX ; CLEAR : tout le plateau. */
    public enum Kind { NEW_BOXES, ADD_ITEM, REMOVE_ITEM, DELETE_BOX, CLEAR }

    /** Une portion et sa quantité. */
    public record Item(String portionId, int quantity) {}

    /** Une boîte à créer, avec ses portions. */
    public record Box(List<Item> items) {}

    /**
     * @param box numéro de boîte (1 = la première), {@code null} pour la boîte active
     * @param item portion concernée (ADD_ITEM, REMOVE_ITEM), sinon {@code null}
     * @param boxes boîtes à créer (NEW_BOXES), sinon vide
     */
    public record Action(Kind kind, Integer box, Item item, List<Box> boxes) {}
}
