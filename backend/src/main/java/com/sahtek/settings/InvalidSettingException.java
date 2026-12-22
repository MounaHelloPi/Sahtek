package com.sahtek.settings;

import java.util.Map;

/** Changement refusé en bloc (rien n'est enregistré) : valeurs hors bornes ou raison manquante (HTTP 400). */
public class InvalidSettingException extends RuntimeException {
    private final Map<String, String> errors;

    public InvalidSettingException(String message, Map<String, String> errors) {
        super(message);
        this.errors = errors;
    }

    public Map<String, String> errors() {
        return errors;
    }
}
