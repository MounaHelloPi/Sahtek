package com.sahtek.recommendation;

import java.util.List;
import java.util.Map;

/**
 * Dernier maillon de la cascade de Sami (ADR 0019 § 6) : propose une portion du catalogue pour des mots que ni les
 * règles ni le lexique appris ne résolvent. Une proposition n'est jamais appliquée seule : elle devient une question
 * au client. Le parseur reste déterministe pour un résolveur donné.
 */
public interface SamiLlmResolver {

    /** Mot normalisé → identifiant d'une portion du catalogue. Les mots sans réponse sûre sont absents. */
    Map<String, String> resolve(List<String> words);

    /** Confiance donnée aux propositions de ce résolveur (0 à 1). */
    double confidence();
}
