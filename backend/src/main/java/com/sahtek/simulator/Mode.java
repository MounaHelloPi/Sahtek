package com.sahtek.simulator;

/** Modes comparés (FR-22). Le mode « moteur + assistant à règles » arrive à la tranche 5. */
public enum Mode {
    /** Alerte naïve : à N portions restantes, lot de taille fixe. */
    BASELINE,
    /** Moteur : alerte au temps avant rupture calculé sur le rythme de vente récent, lot dimensionné. */
    ENGINE
}
