package com.sahtek.recommendation;

/** Réglages de Sami en vigueur à l'instant (fichier + réglages à chaud). Implémenté hors de ce module et de {@code learning}. */
@FunctionalInterface
public interface SamiLearningView {
    SamiLearningProperties current();
}
