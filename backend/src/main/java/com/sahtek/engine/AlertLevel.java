package com.sahtek.engine;

public enum AlertLevel {
    /** Plus rien à vendre. */
    OUT("Épuisé"),
    /** Il reste moins de la moitié du seuil. */
    URGENT("Urgent"),
    /** Le seuil est atteint. */
    SOON("Bientôt");

    private final String label;

    AlertLevel(String label) {
        this.label = label;
    }

    /** Libellé affiché : l'urgence ne repose jamais sur la couleur seule (SPEC § 6b). */
    public String label() {
        return label;
    }
}
