package com.sahtek.recommendation;

import com.sahtek.engine.Launch;
import com.sahtek.engine.LaunchInput;
import com.sahtek.engine.LaunchPolicy;
import java.util.Locale;
import java.util.Optional;

/**
 * Repli et défaut (ADR 0003, 0005) : la proposition de la politique du moteur en vigueur, avec une explication
 * tirée de ses chiffres. Calcul pur, aucun appel externe.
 */
public final class RulesRecommender implements Recommender {

    private final LaunchPolicy policy;

    public RulesRecommender(LaunchPolicy policy) {
        this.policy = policy;
    }

    @Override
    public Optional<Proposal> propose(LaunchInput input) {
        return policy.decide(input).map(l -> new Proposal(l, explain(l)));
    }

    static String explain(Launch l) {
        if (Double.isInfinite(l.minutesUntilRupture())) {
            return "Rien en vitrine ni en cuisson : lot de " + l.quantity() + " portions.";
        }
        return String.format(Locale.ROOT, "Au rythme de vente récent, rupture dans %.0f min : lot de %d portions.",
                l.minutesUntilRupture(), l.quantity());
    }
}
