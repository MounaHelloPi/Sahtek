package com.sahtek.recommendation;

import com.sahtek.engine.Launch;

/** Proposition de lancement et son explication en langage clair (FR-17). Le moteur valide avant toute action. */
public record Proposal(Launch launch, String explanation) {}
