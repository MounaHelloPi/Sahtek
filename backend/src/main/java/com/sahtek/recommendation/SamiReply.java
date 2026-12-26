package com.sahtek.recommendation;

import java.util.List;

/**
 * Proposition de Sami (FR-35) : des actions à appliquer après confirmation du client, et des messages.
 * Rien n'est écrit côté serveur : le plateau reste dans le navigateur (docs/sami-regles-proposition.md, point 5).
 */
public record SamiReply(List<Action> actions, List<String> messages, List<Question> questions, Stats stats,
                        List<String> unresolved) {

    /** {@code unresolved} : mots lus que Sami n'a rattachés à aucune portion (signalés, jamais devinés). */
    public SamiReply {
        unresolved = unresolved == null ? List.of() : List.copyOf(unresolved);
    }

    public SamiReply(List<Action> actions, List<String> messages, List<Question> questions, Stats stats) {
        this(actions, messages, questions, stats, List.of());
    }

    public SamiReply(List<Action> actions, List<String> messages) {
        this(actions, messages, List.of(), new Stats(0, 0, 0, false, 0), List.of());
    }

    /** Portion proposée dans une question. {@code available} est la disponibilité publique : jamais un stock (règle 8). */
    public record Option(String portionId, String name, boolean available) {}

    /**
     * Question de confirmation (FR-47) : « boulgur : tu veux dire le boulgour ? ». Le client répond ; sa réponse est
     * un vote sur le lexique, jamais une écriture directe (ADR 0019).
     *
     * @param word       mot tel que Sami l'a lu (minuscules, sans accents)
     * @param options    portions possibles, de la plus proche à la plus lointaine
     * @param confidence confiance de la meilleure option (0 à 1)
     * @param source     RULES (faute proche d'un alias, alias appris) ou LLM (repli, ADR 0019 § 6)
     */
    public record Question(String word, List<Option> options, double confidence, String source) {}

    /** Comptes de la phrase, sans texte : alimentent le journal (docs/sami-auto-apprentissage.md § 4.3). */
    public record Stats(int resolved, int toConfirm, int unresolved, boolean learnedUsed, int llmWords) {}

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
