package com.sahtek.recommendation;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Auto-apprentissage de Sami (ADR 0019, docs/sami-auto-apprentissage.md § 3 et 5). Toutes les valeurs viennent de
 * `sahtek.recommendation.sami.learning` dans application.yml (règle 4) ; ce sont des HYPOTHÈSES à régler avec le
 * simulateur, jamais des mesures.
 *
 * @param acceptThreshold        confiance à partir de laquelle Sami ne pose pas de question
 * @param confirmThreshold       confiance minimale pour poser une question ; en dessous, la mention n'est pas résolue
 * @param maxQuestionsPerSentence questions posées au plus pour une phrase
 * @param maxCandidatesOffered   portions proposées au plus dans une question
 * @param learnedAliasScore      confiance d'un alias appris et promu
 * @param distance1Score         confiance d'une faute à distance 1 d'un alias
 * @param distance2Score         confiance d'une faute à distance 2 (mots longs seulement)
 * @param fuzzyMinLength         longueur minimale d'un mot pour tolérer une faute
 * @param distance2MinLength     longueur minimale d'un mot pour tolérer deux fautes
 * @param minWordLength          longueur minimale d'un mot appris
 * @param maxWordLength          longueur maximale d'un mot appris
 * @param maxPhraseWords         nombre maximal de mots d'une entrée apprise
 * @param maxVotesPerSessionPerMinute plafond de votes par session et par minute
 * @param maxVotesPerMinute      plafond de votes, toutes sessions, par minute
 * @param promotion              politique de promotion
 */
@ConfigurationProperties(prefix = "sahtek.recommendation.sami.learning")
public record SamiLearningProperties(
        double acceptThreshold,
        double confirmThreshold,
        int maxQuestionsPerSentence,
        int maxCandidatesOffered,
        double learnedAliasScore,
        double distance1Score,
        double distance2Score,
        int fuzzyMinLength,
        int distance2MinLength,
        int minWordLength,
        int maxWordLength,
        int maxPhraseWords,
        int maxVotesPerSessionPerMinute,
        int maxVotesPerMinute,
        Promotion promotion) {

    /**
     * @param mode               REVIEW : relecture admin obligatoire (seul mode livré, ADR 0019)
     * @param minDistinctClients clients distincts qui font le même choix
     * @param minAgreement       taux d'accord minimal (votes pour / votes)
     * @param minAge             durée minimale depuis le premier vote
     * @param conflictShare      part de votes d'une portion rivale au-delà de laquelle la candidate est en conflit
     * @param candidateTtl       conservation d'une candidate non promue
     */
    public record Promotion(String mode, int minDistinctClients, double minAgreement, Duration minAge,
                            double conflictShare, Duration candidateTtl) {}

    public SamiLearningProperties {
        if (acceptThreshold <= 0 || acceptThreshold > 1 || confirmThreshold <= 0 || confirmThreshold >= acceptThreshold) {
            throw new IllegalArgumentException("Seuils de Sami : 0 < confirm-threshold < accept-threshold <= 1");
        }
        if (maxQuestionsPerSentence < 0 || maxCandidatesOffered <= 0 || minWordLength <= 0
                || maxWordLength < minWordLength || maxPhraseWords <= 0) {
            throw new IllegalArgumentException("Bornes de l'apprentissage de Sami invalides");
        }
        if (promotion == null) {
            throw new IllegalArgumentException("sahtek.recommendation.sami.learning.promotion est obligatoire");
        }
    }

    /** Copie avec les réglages à chaud (seuils, questions, promotion) ; le reste vient du fichier. */
    public SamiLearningProperties withHot(double accept, double confirm, int questions, int candidates,
                                          int minClients, double minAgreement) {
        Promotion p = new Promotion(promotion.mode(), minClients, minAgreement, promotion.minAge(),
                promotion.conflictShare(), promotion.candidateTtl());
        return new SamiLearningProperties(accept, confirm, questions, candidates, learnedAliasScore, distance1Score,
                distance2Score, fuzzyMinLength, distance2MinLength, minWordLength, maxWordLength, maxPhraseWords,
                maxVotesPerSessionPerMinute, maxVotesPerMinute, p);
    }

    /** Valeurs d'hypothèse du document de conception ; sert aux tests unitaires du parseur seul. */
    public static SamiLearningProperties defaults() {
        return new SamiLearningProperties(0.85, 0.55, 2, 4, 0.90, 0.80, 0.60, 4, 7, 2, 24, 3, 10, 60,
                new Promotion("REVIEW", 5, 0.8, Duration.ofDays(2), 0.25, Duration.ofDays(30)));
    }
}
