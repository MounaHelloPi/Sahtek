package com.sahtek.journal;

/**
 * Publié (événement Spring) à chaque ajout au journal. Les écouteurs qui lisent le stock réagissent
 * après validation de la transaction, pour voir l'état écrit.
 */
public record JournalAppended(long id, String type) {}
