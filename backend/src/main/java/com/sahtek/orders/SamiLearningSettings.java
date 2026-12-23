package com.sahtek.orders;

import com.sahtek.recommendation.SamiLearningProperties;
import com.sahtek.recommendation.SamiLearningView;
import com.sahtek.settings.SettingKeys;
import com.sahtek.settings.SettingsService;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Réglages de Sami en vigueur (valeur du fichier, surchargée à chaud par le Paramétrage, ADR 0021). Les seuils de
 * confiance, le nombre de questions et la politique de relecture se lisent ici à chaque requête ; le reste de
 * {@link SamiLearningProperties} reste dans le fichier. Une combinaison invalide retombe sur le fichier.
 */
@Component
public class SamiLearningSettings implements SamiLearningView {

    private final SamiLearningProperties file;
    private final SettingsService settings;

    public SamiLearningSettings(SamiLearningProperties file, SettingsService settings) {
        this.file = file;
        this.settings = settings;
    }

    @Override
    public SamiLearningProperties current() {
        try {
            return file.withHot(new BigDecimal(settings.value(SettingKeys.SAMI_ACCEPT)).doubleValue(),
                    new BigDecimal(settings.value(SettingKeys.SAMI_CONFIRM)).doubleValue(),
                    settings.intValue(SettingKeys.SAMI_MAX_QUESTIONS), settings.intValue(SettingKeys.SAMI_MAX_CANDIDATES),
                    settings.intValue(SettingKeys.SAMI_MIN_CLIENTS),
                    new BigDecimal(settings.value(SettingKeys.SAMI_MIN_AGREEMENT)).doubleValue());
        } catch (IllegalArgumentException e) {
            return file;
        }
    }
}
