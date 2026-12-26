package com.sahtek.recommendation;

import java.text.Normalizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Découpe ce que dit le client au téléphone (texte dicté ou tapé) : numéro de téléphone, mode (livraison ou à
 * emporter) et adresse, puis le reste, que {@link SamiParser} lit comme les plats. Fonction pure, par règles :
 * aucun appel externe, aucun LLM (ADR 0013, 0026). Ce qui n'est pas reconnu reste vide : Sami ne devine jamais
 * un numéro ni une adresse, la personne qui saisit les complète.
 *
 * @param phone    8 chiffres, sans indicatif, ou {@code null}
 * @param mode     {@code DELIVERY}, {@code PICKUP} ou {@code null} (non dit)
 * @param address  adresse telle qu'elle a été dite, ou chaîne vide
 * @param foodText le texte restant, à donner à {@link SamiParser}
 */
public record PhoneDictation(String phone, String mode, String address, String foodText) {

    private static final Pattern DIGIT_RUN = Pattern.compile("\\d(?:[ .\\-]?\\d)*");
    private static final Pattern DELIVERY = Pattern.compile(
            "\\b(?:(?:a|pour)\\s+)?(?:livraison|livrer|livre|livrez|livree|delivery)\\b(?!\\s+(?:a|au|aux|chez|dans|sur)\\b)");
    private static final Pattern DELIVERY_WORD = Pattern.compile("\\b(?:livraison|livrer|livre|livrez|livree|delivery)\\b");
    private static final Pattern PICKUP = Pattern.compile(
            "\\b(?:(?:a|pour)\\s+)?(?:emporter|emporte|retrait|retirer|sur place)\\b|\\bje (?:passe|passerai|viens)(?: (?:le )?(?:prendre|chercher|retirer))?\\b");
    private static final Pattern ADDRESS_AFTER = Pattern.compile(
            "\\b(?:adresse(?:\\s+est)?|livr(?:er|aison|e|ez)\\s+(?:a|au|aux|chez|dans|sur)\\b)\\s*[:,]?\\s*(?:(?:a|au|aux|chez)\\s+)?");
    private static final Pattern ADDRESS_FROM = Pattern.compile(
            "\\b(?:rue|avenue|av|boulevard|bd|cite|lotissement|residence|impasse|route|immeuble|quartier)\\b");
    private static final Pattern PHONE_WORD = Pattern.compile(
            "\\b(?:mon\\s+|le\\s+)?(?:numero|telephone|tel|portable|mobile)\\b(?:\\s*(?:est|c'est|:))?");
    private static final Pattern ADDRESS_END = Pattern.compile(
            "[.;!?\\n]|\\b(?:numero|num|tel|telephone|portable|mobile|nheb|zid)\\b");

    /** Normalise sans changer la longueur : mêmes positions que le texte d'origine. */
    static String fold(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            String d = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD);
            char base = d.isEmpty() ? c : d.charAt(0);
            sb.append(base == '’' ? '\'' : Character.toLowerCase(base));
        }
        return sb.toString();
    }

    public static PhoneDictation split(String raw) {
        String text = raw == null ? "" : raw;
        String folded = fold(text);
        boolean[] blank = new boolean[text.length()];

        String phone = findPhone(folded, blank);
        String address = findAddress(text, folded, blank);

        String mode = null;
        int best = -1;
        for (Matcher m = DELIVERY_WORD.matcher(folded); m.find(); ) {
            if (m.start() > best) { best = m.start(); mode = "DELIVERY"; }
        }
        for (Matcher m = PICKUP.matcher(folded); m.find(); ) {
            if (m.start() > best) { best = m.start(); mode = "PICKUP"; }
        }
        blankAll(DELIVERY, folded, blank);
        blankAll(PICKUP, folded, blank);
        blankAll(PHONE_WORD, folded, blank);
        if (!address.isEmpty() && mode == null) {
            mode = "DELIVERY"; // une adresse dite sans autre précision : c'est une livraison, à confirmer à l'écran
        }

        StringBuilder food = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            food.append(blank[i] ? ' ' : text.charAt(i));
        }
        return new PhoneDictation(phone, mode, address, food.toString().replaceAll("\\s+", " ")
                .replaceAll("(?:\\s*[.;])+", ".").replaceAll("^[\\s.;,]+", "").trim());
    }

    /** Dernière suite d'au moins 8 chiffres : ses 8 derniers chiffres sont le numéro (le reste peut être un indicatif). */
    private static String findPhone(String folded, boolean[] blank) {
        String phone = null;
        int from = -1;
        int to = -1;
        for (Matcher m = DIGIT_RUN.matcher(folded); m.find(); ) {
            String digits = m.group().replaceAll("\\D", "");
            if (digits.length() < 8) {
                continue;
            }
            phone = digits.substring(digits.length() - 8);
            String prefix = digits.substring(0, digits.length() - 8);
            from = m.start();
            to = m.end();
            if (!prefix.isEmpty() && !prefix.equals("216") && !prefix.equals("00216")) {
                // chiffres en trop (une quantité collée au numéro) : on ne retire que les 8 derniers chiffres
                int seen = 0;
                for (int i = m.end() - 1; i >= m.start(); i--) {
                    if (Character.isDigit(folded.charAt(i)) && ++seen == 8) {
                        from = i;
                        break;
                    }
                }
            } else if (from > 0 && folded.charAt(from - 1) == '+') {
                from--;
            }
        }
        if (phone != null) {
            for (int i = from; i < to; i++) {
                blank[i] = true;
            }
        }
        return phone;
    }

    private static String findAddress(String text, String folded, boolean[] blank) {
        int start = -1;
        Matcher after = ADDRESS_AFTER.matcher(folded);
        if (after.find()) {
            start = after.end();
            for (int i = after.start(); i < start; i++) {
                blank[i] = true;
            }
        } else {
            Matcher from = ADDRESS_FROM.matcher(folded);
            if (from.find()) {
                start = from.start();
            }
        }
        if (start < 0) {
            return "";
        }
        int end = folded.length();
        Matcher stop = ADDRESS_END.matcher(folded);
        if (stop.find(start)) {
            end = stop.start();
        }
        // Les chiffres du numéro ont déjà été retirés : ils ne se retrouvent pas dans l'adresse.
        StringBuilder kept = new StringBuilder();
        for (int i = start; i < end; i++) {
            if (!blank[i]) {
                kept.append(text.charAt(i));
            }
            blank[i] = true;
        }
        return kept.toString().replaceAll("\\s+", " ").replaceAll("[\\s,:]+$", "").replaceAll("^[\\s,:]+", "").strip();
    }

    private static void blankAll(Pattern p, String folded, boolean[] blank) {
        for (Matcher m = p.matcher(folded); m.find(); ) {
            for (int i = m.start(); i < m.end(); i++) {
                blank[i] = true;
            }
        }
    }
}
