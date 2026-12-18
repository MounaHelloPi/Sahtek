package com.sahtek.engine;

public enum AlertLevel {
    /** Plus rien à vendre. */
    OUT("Épuisé"),
    /** Le lot arriverait après la rupture (temps avant rupture ≤ délai de production), ou moins de la moitié du seuil fixe (baseline). */
    URGENT("Urgent"),
    /** Rupture prévue dans le délai de production plus la marge, ou seuil fixe atteint (baseline). */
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
