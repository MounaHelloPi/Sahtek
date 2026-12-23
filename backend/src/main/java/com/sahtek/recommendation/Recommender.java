package com.sahtek.recommendation;

import com.sahtek.engine.LaunchInput;
import java.util.Optional;

/**
 * Interface unique des propositions de lancement (FR-16, ADR 0003). Les écrans ne dépendent que d'elle : la
 * cuisine reçoit la même forme de proposition, qu'elle vienne des règles du moteur ou de l'assistant à règles.
 * Une implémentation propose ; le moteur valide (FR-18, {@code LaunchGuard}).
 */
public interface Recommender {
    Optional<Proposal> propose(LaunchInput input);
}
