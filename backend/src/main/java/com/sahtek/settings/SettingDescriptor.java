package com.sahtek.settings;

import com.sahtek.access.Role;
import java.math.BigDecimal;
import java.util.List;

/**
 * Un réglage modifiable à chaud : sa clé de configuration, ses bornes et le rôle minimal pour le changer.
 * La valeur du fichier {@code application.yml} reste la valeur par défaut ; un changement à chaud est une surcharge.
 *
 * @param warning avertissement affiché avant l'enregistrement (ex. l'heure limite agit tout de suite)
 */
public record SettingDescriptor(String key, String group, String label, String unit, String hint, SettingType type,
                                BigDecimal min, BigDecimal max, BigDecimal step, List<Choice> choices, Role minRole,
                                String warning) {

    public record Choice(String value, String label) {}
}
