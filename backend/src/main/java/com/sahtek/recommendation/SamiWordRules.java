package com.sahtek.recommendation;

import java.util.List;
import java.util.Set;

/**
 * Validation de forme d'un mot proposé à l'apprentissage (docs/sami-auto-apprentissage.md § 5, point 1). Un client
 * ne peut influencer le lexique que par un vote sur un mot qui passe ces règles ; tout le reste est refusé avant
 * même de créer une candidate.
 */
public final class SamiWordRules {

    /** Résultat : le mot normalisé s'il est accepté, sinon la raison du refus. */
    public record Check(String word, String reason) {
        public boolean ok() {
            return word != null;
        }
    }

    private SamiWordRules() {}

    /**
     * @param raw       mot ou courte suite de mots, tel qu'envoyé
     * @param boxTokens mots des noms de boîtes du client : jamais appris
     */
    public static Check check(String raw, SamiLearningProperties props, Set<String> boxTokens) {
        if (raw == null || raw.isBlank()) {
            return refuse("Mot vide.");
        }
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            boolean latin = Character.isLetter(c) && Character.UnicodeScript.of(c) == Character.UnicodeScript.LATIN;
            if (!latin && c != ' ' && c != '\'' && c != '’' && c != '-') {
                return refuse(Character.isLetter(c)
                        ? "Lettres latines seulement : l'arabe n'est jamais appris."
                        : "Ni chiffre ni ponctuation.");
            }
        }
        String word = SamiText.normalizeWord(raw);
        List<String> tokens = SamiText.tokens(word);
        if (tokens.isEmpty() || tokens.size() > props.maxPhraseWords()) {
            return refuse("Trois mots au plus.");
        }
        if (word.length() < props.minWordLength() || word.length() > props.maxWordLength()) {
            return refuse("Longueur du mot hors des bornes.");
        }
        for (String t : tokens) {
            if (SamiVocabulary.isReserved(t)) {
                return refuse("Mot réservé : quantité, verbe, mot de boîte ou mot vide.");
            }
            if (boxTokens.contains(t)) {
                return refuse("Nom de boîte : jamais appris.");
            }
        }
        return new Check(word, null);
    }

    /** Mots d'un nom du catalogue, normalisés (minuscules, sans accents). */
    public static List<String> normalizedTokens(String text) {
        return SamiText.tokens(SamiText.normalize(text));
    }

    /** Mots des noms de boîtes du client, normalisés. */
    public static Set<String> boxTokens(List<String> boxNames) {
        Set<String> out = new java.util.HashSet<>();
        if (boxNames != null) {
            boxNames.forEach(n -> out.addAll(SamiText.tokens(SamiText.normalize(n))));
        }
        return out;
    }

    private static Check refuse(String reason) {
        return new Check(null, reason);
    }
}
