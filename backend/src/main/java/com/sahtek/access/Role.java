package com.sahtek.access;

import java.util.Arrays;
import java.util.Optional;

/** Rôles du backoffice, du plus limité au plus étendu. Les identifiants sont ceux de l'API et de la base. */
public enum Role {
    CUISINE("cuisine", "Cuisine"),
    OPERATEUR("operateur", "Opérateur"),
    ADMIN("admin", "Administrateur");

    private final String id;
    private final String label;

    Role(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public boolean atLeast(Role required) {
        return ordinal() >= required.ordinal();
    }

    public static Optional<Role> fromId(String id) {
        return Arrays.stream(values()).filter(r -> r.id.equals(id)).findFirst();
    }
}
