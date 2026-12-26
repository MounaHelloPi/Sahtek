package com.sahtek.recommendation;

import java.util.Set;

/**
 * Mots de structure de Sami : ni portions ni quantités à apprendre. Partagés par le parseur (pour ne pas les
 * prendre pour des portions inconnues) et par la validation des votes (pour ne jamais les ajouter au lexique,
 * docs/sami-auto-apprentissage.md § 4.4).
 */
public final class SamiVocabulary {

    static final Set<String> BOX_WORDS = Set.of("boite", "boites");
    static final Set<String> LAST = Set.of("derniere", "dernier");
    static final Set<String> STOP = Set.of("de", "d", "du", "des", "la", "le", "les", "a", "au", "aux",
            "portion", "portions", "un", "une");
    static final Set<String> REMOVE = Set.of("enleve", "enlever", "retire", "retirer");
    static final Set<String> DELETE = Set.of("supprime", "supprimer");
    static final Set<String> CLEAR = Set.of("vide", "vider");
    static final Set<String> REPLACE = Set.of("remplace", "remplacer");
    static final Set<String> ADD = Set.of("ajoute", "ajouter");
    static final Set<String> VERBS = Set.of("enleve", "enlever", "retire", "retirer", "supprime",
            "supprimer", "vide", "vider", "remplace", "remplacer", "ajoute", "ajouter");

    /** Mots qui introduisent une portion : « avec X », « et X », « par X »… */
    static final Set<String> MARKERS = Set.of("avec", "et", "plus", "par", "ou", "w", "zid", "nheb", "wela");

    /** Mots courants de la phrase qui ne sont jamais une portion. */
    private static final Set<String> FILLER = Set.of("avec", "et", "ou", "plus", "par", "pour", "dans", "sur", "sauf",
            "chacune", "chacun", "chaque", "celle", "celui", "ma", "mon", "mes", "moi", "je", "veux", "voudrais",
            "plateau", "tout", "toutes", "tous", "personnes", "personne", "fois", "svp", "stp", "merci", "bonjour",
            "salut", "salam", "ahla", "saha", "behi", "samahni", "s", "il", "vous", "te", "plait", "en", "ca",
            "ce", "cette", "ces", "est", "sont", "mets", "mettre", "met", "prends", "prendre", "donne", "donner",
            "quelque", "chose", "autre", "autres", "aussi", "encore", "seulement", "juste",
            // Dictée au téléphone (ADR 0026) : amorces du client, en français et en tunisien (lettres latines).
            "w", "zid", "zidni", "nheb", "nhebb", "wela", "allo", "alo", "alors", "voila", "euh", "ok", "oui", "accord");

    private SamiVocabulary() {}

    /** Vrai si le mot (déjà normalisé) est un mot de structure : nombre, verbe, mot de boîte, mot vide… */
    public static boolean isReserved(String word) {
        return STOP.contains(word) || VERBS.contains(word) || BOX_WORDS.contains(word) || LAST.contains(word)
                || FILLER.contains(word) || SamiText.cardinal(word) != null || SamiText.ordinal(word) != null
                || word.chars().anyMatch(Character::isDigit);
    }
}
