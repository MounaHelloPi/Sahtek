package com.sahtek.engine;

import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Paramètres de la politique « profil horaire + tendance ». Aucune valeur en dur : tout vient de
 * `sahtek.engine.trend` (application.yml). Valeurs simulées, à valider.
 *
 * @param marginMinutes     marge ajoutée à la cuisson pour obtenir l'horizon T
 * @param rateWindowMinutes fenêtre de lissage de la vitesse de vente
 * @param observationWeight poids des ventes observées face au profil horaire (0 = profil seul, 1 = observé seul)
 * @param slopeWeight       poids de la pente (0 = ignorer la tendance)
 * @param neutralZone       zone neutre, en portions : une fois un lot lancé, on n'en relance pas tant que le
 *                          manque reste dans cette zone
 * @param batchSteps        paliers de lot autorisés, en portions
 * @param batchMin          lot minimal ; {@code batchMax} lot maximal (bornent les paliers)
 * @param profileScale      échelle appliquée aux profils horaires (1 = tels que configurés ; sert aux tests de robustesse)
 */
@ConfigurationProperties(prefix = "sahtek.engine.trend")
public record TrendParams(String timeZone, int marginMinutes, int rateWindowMinutes, double observationWeight,
                          double slopeWeight, int neutralZone, List<Integer> batchSteps, int batchMin,
                          int batchMax, double profileScale) {

    public TrendParams {
        if (timeZone == null || marginMinutes < 0 || rateWindowMinutes <= 0 || neutralZone < 0
                || observationWeight < 0 || observationWeight > 1 || slopeWeight < 0 || profileScale <= 0
                || batchSteps == null || batchMin <= 0 || batchMax < batchMin) {
            throw new IllegalArgumentException("Paramètres de la politique tendance invalides");
        }
        ZoneId.of(timeZone);
        batchSteps = batchSteps.stream().filter(s -> s >= batchMin && s <= batchMax).sorted().distinct().toList();
        if (batchSteps.isEmpty()) {
            throw new IllegalArgumentException("Aucun palier de lot entre le lot min et le lot max");
        }
    }

    public ZoneId zone() {
        return ZoneId.of(timeZone);
    }

    public TrendParams withObservationWeight(double weight) {
        return new TrendParams(timeZone, marginMinutes, rateWindowMinutes, weight, slopeWeight,
                neutralZone, batchSteps, batchMin, batchMax, profileScale);
    }

    public TrendParams withProfileScale(double scale) {
        return new TrendParams(timeZone, marginMinutes, rateWindowMinutes, observationWeight, slopeWeight,
                neutralZone, batchSteps, batchMin, batchMax, scale);
    }
}
