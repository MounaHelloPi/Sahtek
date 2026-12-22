package com.sahtek.recommendation;

/** Une entrée du lexique appris, promue et relue : un mot (ou une courte suite de mots) vers une portion du catalogue. */
public record LearnedEntry(String word, String portionId) {}
