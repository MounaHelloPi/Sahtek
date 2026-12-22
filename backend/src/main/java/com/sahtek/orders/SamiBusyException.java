package com.sahtek.orders;

/** Un visiteur a atteint son plafond de messages à Sami. */
public class SamiBusyException extends RuntimeException {
    public SamiBusyException() {
        super("Samahni, on a beaucoup discuté ! Reviens dans une minute ; la vitrine marche sans moi.");
    }
}
