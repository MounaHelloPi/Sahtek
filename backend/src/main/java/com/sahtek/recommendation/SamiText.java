package com.sahtek.recommendation;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Normalisation du texte de Sami : minuscules, sans accents, mots séparés (« Boîte » → « boite »). */
final class SamiText {

    private static final Map<String, Integer> CARDINALS = Map.ofEntries(
            Map.entry("1", 1), Map.entry("un", 1), Map.entry("une", 1), Map.entry("wahed", 1), Map.entry("wehed", 1), Map.entry("wahda", 1), Map.entry("wehda", 1),
            Map.entry("2", 2), Map.entry("deux", 2), Map.entry("thnin", 2), Map.entry("zouz", 2),
            Map.entry("3", 3), Map.entry("trois", 3), Map.entry("tletha", 3), Map.entry("tleta", 3),
            Map.entry("4", 4), Map.entry("quatre", 4), Map.entry("arb3a", 4),
            Map.entry("5", 5), Map.entry("cinq", 5), Map.entry("khamsa", 5),
            Map.entry("6", 6), Map.entry("six", 6), Map.entry("setta", 6),
            Map.entry("sept", 7), Map.entry("sab3a", 7), Map.entry("huit", 8), Map.entry("tmanya", 8),
            Map.entry("neuf", 9), Map.entry("tes3a", 9), Map.entry("dix", 10), Map.entry("achra", 10),
            Map.entry("onze", 11), Map.entry("douze", 12));

    private static final Map<String, Integer> ORDINALS = Map.ofEntries(
            Map.entry("premiere", 1), Map.entry("premier", 1), Map.entry("1ere", 1),
            Map.entry("deuxieme", 2), Map.entry("2eme", 2), Map.entry("troisieme", 3), Map.entry("3eme", 3),
            Map.entry("quatrieme", 4), Map.entry("4eme", 4), Map.entry("cinquieme", 5), Map.entry("5eme", 5));

    private SamiText() {}

    static String normalize(String raw) {
        String s = Normalizer.normalize(raw, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return s.toLowerCase(Locale.ROOT).replace('’', '\'').replace("œ", "oe").replace("æ", "ae");
    }

    static List<String> tokens(String normalized) {
        return Arrays.stream(normalized.split("[^a-z0-9]+")).filter(w -> !w.isEmpty()).toList();
    }

    /** Distance d'édition (Levenshtein) entre deux mots ; s'arrête au-delà de {@code max} (renvoie alors max + 1). */
    static int distance(String a, String b, int max) {
        if (Math.abs(a.length() - b.length()) > max) {
            return max + 1;
        }
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            int rowMin = cur[0];
            for (int j = 1; j <= b.length(); j++) {
                int sub = prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                cur[j] = Math.min(sub, Math.min(prev[j] + 1, cur[j - 1] + 1));
                rowMin = Math.min(rowMin, cur[j]);
            }
            if (rowMin > max) {
                return max + 1;
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[b.length()];
    }

    /** Normalise un mot proposé par un client : minuscules, sans accents, mots séparés par une espace. */
    public static String normalizeWord(String raw) {
        return String.join(" ", tokens(normalize(raw)));
    }

    /** Valeur d'un nombre écrit en chiffres, en français ou en darija ; {@code null} sinon. */
    static Integer cardinal(String word) {
        Integer known = CARDINALS.get(word);
        if (known != null) {
            return known;
        }
        // Tout nombre écrit en chiffres (« 10 », « 99 ») : le plafond de la phrase, lui, est dans SamiProperties.
        if (word.matches("[0-9]{1,3}")) {
            int value = Integer.parseInt(word);
            return value >= 1 ? value : null;
        }
        return null;
    }

    /** Rang écrit (« deuxième »), {@code null} sinon. Le mot « dernière » est traité à part. */
    static Integer ordinal(String word) {
        return ORDINALS.get(word);
    }
}
