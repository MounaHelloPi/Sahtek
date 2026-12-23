package com.sahtek.recommendation;

import com.sahtek.recommendation.SamiLexicon.Alias;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Explication d'une phrase, mot par mot, pour l'administrateur (écran « Essayer une phrase »). Fonction pure : elle
 * lit la phrase avec le même lexique et les mêmes seuils que {@link SamiParser}, ne modifie rien, ne vote pas et
 * n'appelle jamais un fournisseur (règles 1 et 9 de CLAUDE.md). Ce n'est pas une traduction libre : seulement ce que
 * les règles reconnaissent, dit en français.
 */
public final class SamiExplainer {

    /** Un mot (ou une suite de mots d'un même alias) et ce que Sami en fait. */
    public record Word(String word, String role, String meaning, String why) {}

    public record Result(List<Word> words, int boxes, int recognized, int toConfirm, int unresolved) {}

    /** Une entrée du dictionnaire : mot du client, portions visées, origine. */
    public record Entry(String word, List<String> portionIds, List<String> portionNames, boolean learned) {}

    private final SamiLearningProperties learning;

    public SamiExplainer(SamiLearningProperties learning) {
        this.learning = learning;
    }

    /** Dictionnaire de base (code), sans les entrées apprises. */
    public static List<Entry> baseEntries(List<SamiPortion> catalog) {
        Map<String, String> names = names(catalog);
        return SamiLexicon.build(catalog).stream()
                .map(a -> new Entry(String.join(" ", a.words()), a.ids(),
                        a.ids().stream().map(id -> names.getOrDefault(id, id)).toList(), false))
                .distinct()
                .sorted(java.util.Comparator.comparing(Entry::word))
                .toList();
    }

    public Result explain(String text, List<SamiPortion> catalog, List<LearnedEntry> learned) {
        Map<String, String> names = names(catalog);
        List<Alias> aliases = SamiLexicon.build(catalog, learned == null ? List.of() : learned);
        List<String> tokens = SamiText.tokens(SamiText.normalize(text == null ? "" : text));
        List<Word> out = new ArrayList<>();
        int boxes = 0;
        int recognized = 0;
        int toConfirm = 0;
        int unresolved = 0;
        int i = 0;
        while (i < tokens.size()) {
            String w = tokens.get(i);
            Alias hit = match(aliases, tokens, i);
            if (hit != null) {
                String phrase = String.join(" ", hit.words());
                String score = fmt(hit.learned() ? learning.learnedAliasScore() : 1.0);
                String source = hit.learned() ? "Lexique appris et relu" : "Lexique de base";
                if (hit.ids().size() > 1) {
                    toConfirm++;
                    out.add(new Word(phrase, "Portion (plusieurs possibles)", namesOf(hit.ids(), names),
                            source + " : mot qui désigne plusieurs portions, Sami demande laquelle"));
                } else if ((hit.learned() ? learning.learnedAliasScore() : 1.0) >= learning.acceptThreshold()) {
                    recognized++;
                    out.add(new Word(phrase, "Portion", namesOf(hit.ids(), names), source + ", confiance " + score));
                } else {
                    toConfirm++;
                    out.add(new Word(phrase, "Portion", namesOf(hit.ids(), names),
                            source + ", confiance " + score + " : Sami pose une question au client"));
                }
                i += hit.words().size();
                continue;
            }
            out.add(structure(w));
            if (SamiVocabulary.BOX_WORDS.contains(w)) {
                boxes++;
            }
            Word last = out.get(out.size() - 1);
            if (last.role().equals("Mot inconnu")) {
                Word near = fuzzy(w, aliases, names);
                if (near != null) {
                    out.set(out.size() - 1, near);
                    if (near.why().contains("question")) {
                        toConfirm++;
                    } else {
                        unresolved++;
                    }
                } else {
                    unresolved++;
                }
            }
            i++;
        }
        return new Result(List.copyOf(out), boxes, recognized, toConfirm, unresolved);
    }

    private static Alias match(List<Alias> aliases, List<String> tokens, int at) {
        for (Alias a : aliases) { // triés du plus long au plus court
            int n = a.words().size();
            if (at + n <= tokens.size() && tokens.subList(at, at + n).equals(a.words())) {
                return a;
            }
        }
        return null;
    }

    private Word structure(String w) {
        Integer card = SamiText.cardinal(w);
        if (card != null) {
            return new Word(w, "Quantité", "× " + card, "Nombre lu tel quel (chiffres, français ou darija déjà connu)");
        }
        Integer ord = SamiText.ordinal(w);
        if (ord != null) {
            return new Word(w, "Numéro de boîte", "boîte " + ord, "Rang lu tel quel");
        }
        if (SamiVocabulary.BOX_WORDS.contains(w)) {
            return new Word(w, "Mot de boîte", "boîte", "Mot du vocabulaire de structure");
        }
        if (SamiVocabulary.VERBS.contains(w)) {
            return new Word(w, "Verbe d'action", "ajouter, retirer, remplacer, vider…", "Mot du vocabulaire de structure");
        }
        if (SamiVocabulary.isReserved(w)) {
            return new Word(w, "Mot de liaison ou politesse", "sans effet sur la commande", "Mot connu, jamais une portion");
        }
        return new Word(w, "Mot inconnu", "—", "Absent du lexique de base et du lexique appris");
    }

    /** Même tolérance que le parseur : distance 1, ou 2 pour les mots longs. */
    private Word fuzzy(String w, List<Alias> aliases, Map<String, String> names) {
        if (w.length() < learning.fuzzyMinLength()) {
            return null;
        }
        int max = w.length() >= learning.distance2MinLength() ? 2 : 1;
        Alias best = null;
        int bestD = max + 1;
        for (Alias a : aliases) {
            int d = SamiText.distance(w, a.words().get(0), max);
            if (d < bestD && d > 0) {
                best = a;
                bestD = d;
            }
        }
        if (best == null) {
            return null;
        }
        double score = bestD <= 1 ? learning.distance1Score() : learning.distance2Score();
        String near = "faute possible de « " + String.join(" ", best.words()) + " »";
        if (score >= learning.acceptThreshold()) {
            return new Word(w, "Portion (faute probable)", namesOf(best.ids(), names), near + ", confiance " + fmt(score));
        }
        if (score >= learning.confirmThreshold()) {
            return new Word(w, "Portion ?", namesOf(best.ids(), names),
                    near + ", confiance " + fmt(score) + " : Sami pose une question au client");
        }
        return new Word(w, "Mot inconnu", "—", near + ", confiance " + fmt(score) + " trop basse : non résolu");
    }

    private static String fmt(double d) {
        return String.format(Locale.FRANCE, "%.2f", d);
    }

    private static String namesOf(List<String> ids, Map<String, String> names) {
        return ids.stream().map(id -> names.getOrDefault(id, id)).collect(Collectors.joining(" ou "));
    }

    private static Map<String, String> names(List<SamiPortion> catalog) {
        return catalog.stream().collect(Collectors.toMap(SamiPortion::id, SamiPortion::name, (a, b) -> a));
    }
}
