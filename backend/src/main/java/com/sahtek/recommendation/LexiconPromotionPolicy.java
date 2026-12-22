package com.sahtek.recommendation;

import java.time.Instant;

/**
 * Politique de promotion d'une candidate du lexique (ADR 0019, § 5 points 3 et 4). Calcul pur : l'instant est un
 * argument (horloge injectée, règle 3) et les seuils viennent de la configuration (règle 4). Atteindre les seuils
 * rend la candidate « prête à relire », jamais active : la relecture admin reste obligatoire.
 */
public final class LexiconPromotionPolicy {

    /** Votes d'un couple (mot, portion). {@code distinctClients} compte les clients qui ont voté pour. */
    public record Votes(int votesFor, int votesAgainst, int distinctClients, Instant firstSeen) {
        public double agreement() {
            int total = votesFor + votesAgainst;
            return total == 0 ? 0 : (double) votesFor / total;
        }
    }

    public enum Verdict { TOO_FEW_CLIENTS, LOW_AGREEMENT, TOO_RECENT, READY }

    private LexiconPromotionPolicy() {}

    public static Verdict evaluate(Votes v, Instant now, SamiLearningProperties.Promotion p) {
        if (v.distinctClients() < p.minDistinctClients()) {
            return Verdict.TOO_FEW_CLIENTS;
        }
        if (v.agreement() < p.minAgreement()) {
            return Verdict.LOW_AGREEMENT;
        }
        if (v.firstSeen().plus(p.minAge()).isAfter(now)) {
            return Verdict.TOO_RECENT;
        }
        return Verdict.READY;
    }

    /**
     * Conflit : une autre portion reçoit plus de {@code conflictShare} des votes pour ce mot. L'administrateur choisit
     * alors une seule portion, « mot ambigu » (Sami demande lequel) ou refuse.
     */
    public static boolean inConflict(int pairVotesFor, int allVotesForWord, double conflictShare) {
        if (allVotesForWord <= 0) {
            return false;
        }
        return (double) (allVotesForWord - pairVotesFor) / allVotesForWord > conflictShare;
    }
}
