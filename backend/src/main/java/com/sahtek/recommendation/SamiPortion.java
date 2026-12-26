package com.sahtek.recommendation;

import java.util.List;

/**
 * Une portion du catalogue, telle que Sami la connaît : identifiant et nom affiché. {@code aliases} : autres façons
 * de la nommer, déjà connues du serveur (la saisie par téléphone en donne aux plats du frigo, dont le nom est long).
 */
public record SamiPortion(String id, String name, List<String> aliases) {

    public SamiPortion {
        aliases = aliases == null ? List.of() : List.copyOf(aliases);
    }

    public SamiPortion(String id, String name) {
        this(id, name, List.of());
    }
}
