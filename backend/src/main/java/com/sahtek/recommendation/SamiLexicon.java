package com.sahtek.recommendation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Table d'alias de Sami (docs/sami-regles-proposition.md, section 2.1). Les noms du catalogue sont ajoutés
 * automatiquement. Un mot générique (« salade », « pain »…) désigne plusieurs portions : Sami demande laquelle.
 */
final class SamiLexicon {

    private static final Map<String, List<String>> SPECIFIC = Map.ofEntries(
            Map.entry("escalope", List.of("escalope", "escalope grillee")),
            Map.entry("poulet", List.of("poulet mariné")),
            Map.entry("thon", List.of("thon", "thon grille")),
            Map.entry("saute", List.of("legumes sautes", "saute")),
            Map.entry("vapeur", List.of("legumes vapeur", "vapeur")),
            Map.entry("chak", List.of("chakchouka", "chak")),
            Map.entry("mechouia", List.of("mechouia", "salade mechouia", "meshouia")),
            Map.entry("quinoa", List.of("quinoa", "quinoa et herbes")),
            Map.entry("complet", List.of("pain complet", "complet", "khobz complet")),
            Map.entry("sans", List.of("pain sans gluten", "sans gluten")),
            Map.entry("riz", List.of("riz")),
            Map.entry("boulgour", List.of("boulgour")),
            Map.entry("merguez", List.of("merguez")),
            Map.entry("donut", List.of("chicken donut", "donut")),
            Map.entry("kefta", List.of("kefta")),
            Map.entry("dinde", List.of("dinde", "dinde grillee")),
            Map.entry("saumon", List.of("saumon")),
            Map.entry("crevettes", List.of("crevettes")),
            Map.entry("oeufs", List.of("oeufs", "oeuf", "oeufs durs")),
            Map.entry("poisson", List.of("poisson", "poisson blanc")),
            Map.entry("tofu", List.of("tofu")),
            Map.entry("falafel", List.of("falafel")),
            Map.entry("brochpoulet", List.of("brochette de poulet", "brochette poulet")),
            Map.entry("brochagneau", List.of("brochette d'agneau", "brochette agneau")),
            Map.entry("boulettes", List.of("boulettes", "boulettes de dinde")),
            Map.entry("grecque", List.of("salade grecque", "grecque")),
            Map.entry("houmous", List.of("houmous", "houmos")),
            Map.entry("tzatziki", List.of("tzatziki", "sauce yaourt")),
            Map.entry("lentilles", List.of("lentilles")),
            Map.entry("poischiches", List.of("pois chiches", "pois chiche")),
            Map.entry("harico", List.of("haricots verts", "harico")),
            Map.entry("saltun", List.of("salade tunisienne", "tunisienne")),
            Map.entry("salcarot", List.of("salade de carottes", "carottes")),
            Map.entry("salverte", List.of("salade verte", "verte")));

    /** Mots génériques : ids candidats, dans l'ordre de la maquette. */
    private static final Map<String, List<String>> GENERIC = Map.of(
            "salade", List.of("mechouia", "grecque", "saltun", "salcarot", "salverte"),
            "poulet", List.of("poulet", "brochpoulet"),
            "pain", List.of("complet", "sans"),
            "brochette", List.of("brochpoulet", "brochagneau"),
            "legumes", List.of("saute", "vapeur"),
            "sauce", List.of("tzatziki", "houmous", "chak"));

    /** Un alias : suite de mots normalisés, portions possibles, mot de l'utilisateur (pour la question). */
    record Alias(List<String> words, List<String> ids, String label, boolean learned) {}

    private SamiLexicon() {}

    static List<Alias> build(List<SamiPortion> catalog) {
        return build(catalog, List.of());
    }

    /**
     * Lexique de base puis lexique appris. Un alias appris ne remplace jamais un alias de base : s'il a les mêmes
     * mots, il est ignoré. Deux entrées apprises pour le même mot donnent un mot ambigu (Sami demande « lequel »).
     */
    static List<Alias> build(List<SamiPortion> catalog, List<LearnedEntry> learned) {
        Set<String> known = new java.util.HashSet<>();
        catalog.forEach(p -> known.add(p.id()));
        List<Alias> out = new ArrayList<>();
        for (SamiPortion p : catalog) {
            out.add(new Alias(SamiText.tokens(SamiText.normalize(p.name())), List.of(p.id()), p.name(), false));
            for (String alias : SPECIFIC.getOrDefault(p.id(), List.of())) {
                out.add(new Alias(SamiText.tokens(SamiText.normalize(alias)), List.of(p.id()), alias, false));
            }
        }
        GENERIC.forEach((word, ids) -> {
            List<String> present = ids.stream().filter(known::contains).toList();
            if (!present.isEmpty()) {
                out.add(new Alias(List.of(word), present, word, false));
            }
        });
        Set<List<String>> baseWords = new java.util.HashSet<>();
        out.forEach(a -> baseWords.add(a.words()));
        Map<List<String>, List<String>> byWord = new java.util.LinkedHashMap<>();
        for (LearnedEntry e : learned) {
            List<String> words = SamiText.tokens(SamiText.normalize(e.word()));
            if (!words.isEmpty() && !baseWords.contains(words) && known.contains(e.portionId())) {
                List<String> ids = byWord.computeIfAbsent(words, w -> new ArrayList<>());
                if (!ids.contains(e.portionId())) {
                    ids.add(e.portionId());
                }
            }
        }
        byWord.forEach((words, ids) -> out.add(new Alias(words, List.copyOf(ids), String.join(" ", words), true)));
        out.removeIf(a -> a.words().isEmpty());
        out.sort(Comparator.comparingInt((Alias a) -> a.words().size()).reversed());
        return out;
    }
}
