package com.sahtek.simulator;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Scénario du simulateur de Sami (ADR 0019, 0023). Tout est HYPOTHÈSE simulée, rapportée avec chaque résultat :
 * des clients fictifs écrivent des mots fictifs, un faux fournisseur répond avec une exactitude fixée à la main.
 * Les chiffres mesurent la mécanique (cascade, questions, votes, promotion, cache, plafonds), pas la qualité d'un
 * vrai modèle ni la façon dont de vrais clients écrivent.
 *
 * @param phrasesPerRun        phrases simulées par simulation
 * @param phrasesPerDay        phrases par jour simulé (fait avancer l'horloge virtuelle)
 * @param clients              clients distincts (sessions) qui écrivent
 * @param exactRate            part des phrases dont le mot est écrit correctement
 * @param typoRate             part des phrases avec une faute à distance 1
 * @param farRate              part des phrases avec une forme écrite que la tolérance de faute ne rattrape pas
 * @param typoPoolSize         fautes distinctes possibles : plus il est petit, plus les fautes se répètent
 * @param clientErrorRate      part des réponses de clients qui se trompent
 * @param llmAccuracy          part des formes éloignées que le faux fournisseur rattache à la bonne portion
 * @param reviewIntervalHours  intervalle entre deux relectures de l'administrateur (supposé toujours juste)
 * @param runs                 simulations par défaut
 * @param seed                 graine par défaut
 */
@ConfigurationProperties(prefix = "sahtek.simulator.sami")
public record SamiSimProperties(int phrasesPerRun, int phrasesPerDay, int clients, double exactRate, double typoRate,
                                double farRate, int typoPoolSize, double clientErrorRate, double llmAccuracy,
                                int reviewIntervalHours, int runs, long seed, Map<String, String> notes) {

    public SamiSimProperties {
        if (Math.abs(exactRate + typoRate + farRate - 1.0) > 1e-9) {
            throw new IllegalArgumentException("exact-rate + typo-rate + far-rate doivent faire 1");
        }
        notes = notes == null ? Map.of() : notes;
    }
}
