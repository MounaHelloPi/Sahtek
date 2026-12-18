package com.sahtek.engine;

import java.util.Optional;

/**
 * Décide s'il faut lancer un lot et de quelle taille. Interface remplaçable : la politique active se choisit
 * par configuration (`sahtek.engine.policy`), le reste de l'application ne change pas.
 */
public interface LaunchPolicy {
    Optional<Launch> decide(LaunchInput input);
}
