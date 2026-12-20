package com.sahtek.recommendation;

import com.sahtek.recommendation.SamiLexicon.Alias;
import com.sahtek.recommendation.SamiReply.Action;
import com.sahtek.recommendation.SamiReply.Item;
import com.sahtek.recommendation.SamiReply.Kind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Interprète une phrase du client pour Sami (FR-35, FR-37, docs/sami-regles-proposition.md).
 * Fonction pure : texte + catalogue + état du plateau → actions proposées et messages. Aucune écriture,
 * aucun appel externe (ADR 0013). Une phrase qui ne se laisse pas lire n'ajoute rien et le dit.
 */
public final class SamiParser {

    static final String NOT_UNDERSTOOD = "Samahni, je n'ai pas bien compris. Dis-moi les portions par leur nom, "
            + "par exemple « 2 boîtes avec escalope et méchouia ». Pour changer : « enlève le riz de la boîte 1 ».";
    static final String EXCEPTION = "Pour une exception, reformule boîte par boîte, par exemple "
            + "« boîte 1 : escalope ; boîte 2 : escalope et pain complet ».";

    private static final Set<String> BOX_WORDS = Set.of("boite", "boites", "3elba", "elba");
    private static final Set<String> LAST = Set.of("derniere", "dernier");
    private static final Set<String> STOP = Set.of("de", "d", "du", "des", "la", "le", "les", "a", "au", "aux",
            "portion", "portions", "un", "une");
    private static final Set<String> REMOVE = Set.of("enleve", "enlever", "retire", "retirer");
    private static final Set<String> DELETE = Set.of("supprime", "supprimer");
    private static final Set<String> CLEAR = Set.of("vide", "vider");
    private static final Set<String> REPLACE = Set.of("remplace", "remplacer");
    private static final Set<String> ADD = Set.of("ajoute", "ajouter");
    private static final Set<String> VERBS = Set.of("enleve", "enlever", "retire", "retirer", "supprime",
            "supprimer", "vide", "vider", "remplace", "remplacer", "ajoute", "ajouter");
    private static final Pattern SEGMENT_SPLIT =
            Pattern.compile("\\s*(?:[.!?;]|\\bpuis\\b|\\bensuite\\b)\\s*");

    private final SamiProperties limits;

    public SamiParser(SamiProperties limits) {
        this.limits = limits;
    }

    /**
     * @param text        phrase du client
     * @param catalog     portions connues de Sami (id et nom)
     * @param unavailable ids des portions épuisées : jamais ajoutées, et Sami ne le dit qu'en « bientôt de retour »
     * @param ctx         état du plateau
     */
    public SamiReply parse(String text, List<SamiPortion> catalog, Set<String> unavailable, SamiContext ctx) {
        Run run = new Run(SamiLexicon.build(catalog), catalog, unavailable == null ? Set.of() : unavailable, ctx);
        for (String segment : SEGMENT_SPLIT.split(SamiText.normalize(text))) {
            List<String> tokens = SamiText.tokens(segment);
            if (!tokens.isEmpty()) {
                run.segment(tokens);
            }
        }
        if (run.actions.isEmpty() && run.messages.isEmpty()) {
            run.messages.add(NOT_UNDERSTOOD);
        }
        return new SamiReply(List.copyOf(run.actions), List.copyOf(new LinkedHashSet<>(run.messages)));
    }

    /** Une portion repérée dans la phrase : position, alias, quantité. */
    private record Mention(int start, int end, Alias alias, int qty) {
        List<String> ids() {
            return alias.ids();
        }
    }

    /** Référence à une boîte : nombre de boîtes à créer, ou numéro visé (null = boîte active). */
    private record BoxRef(boolean hasBox, Integer count, Integer index) {}

    /** Résultat de la résolution d'une référence : {@code ok} false si la boîte n'existe pas (message déjà posé). */
    private record Ref(boolean ok, Integer box) {}

    /** État d'une phrase en cours de lecture. */
    private final class Run {
        final List<SamiReply.Action> actions = new ArrayList<>();
        final List<String> messages = new ArrayList<>();
        private final List<Alias> aliases;
        private final Map<String, String> names = new HashMap<>();
        private final Set<String> unavailable;
        private final SamiContext ctx;

        Run(List<Alias> aliases, List<SamiPortion> catalog, Set<String> unavailable, SamiContext ctx) {
            this.aliases = aliases;
            catalog.forEach(p -> names.put(p.id(), p.name()));
            this.unavailable = unavailable;
            this.ctx = ctx;
        }

        void segment(List<String> t) {
            if (t.contains("sauf")) {
                messages.add(EXCEPTION);
                return;
            }
            BoxRef br = boxRef(t);
            String verb = verbOf(t);
            List<Mention> mentions = mentions(t);

            if (verb != null && DELETE.contains(verb) && br.hasBox()) {
                if (br.index() == null) {
                    messages.add("Quelle boîte veux-tu supprimer ? Donne son numéro, son rang ou son nom.");
                    return;
                }
                Ref r = resolve(br);
                if (r.ok()) {
                    actions.add(new Action(Kind.DELETE_BOX, r.box(), null, List.of()));
                }
                return;
            }
            if (verb != null && CLEAR.contains(verb)) {
                if (t.contains("plateau") || t.contains("tout")) {
                    actions.add(new Action(Kind.CLEAR, null, null, List.of()));
                } else {
                    messages.add("Je vide le plateau entier seulement : dis « vide le plateau ».");
                }
                return;
            }
            if (verb != null && REPLACE.contains(verb)) {
                replace(t, br, mentions);
                return;
            }
            Ref r = resolve(br);
            if (!r.ok()) {
                return;
            }
            if (verb != null && (REMOVE.contains(verb) || DELETE.contains(verb))) {
                removeItems(r.box(), mentions);
                return;
            }
            if (verb == null && mentions.isEmpty() && !br.hasBox()) {
                return; // phrase sans portion ni boîte : la réponse de repli suffit
            }
            if (br.count() != null) {
                createBoxes(br.count(), mentions);
                return;
            }
            addItems(r.box(), mentions);
        }

        private void replace(List<String> t, BoxRef br, List<Mention> mentions) {
            int p = t.indexOf("par");
            if (p < 0) {
                messages.add("Remplace quoi par quoi ? Par exemple « remplace le riz par du boulgour dans la boîte 1 ».");
                return;
            }
            Ref r = resolve(br);
            if (!r.ok()) {
                return;
            }
            removeItems(r.box(), mentions.stream().filter(m -> m.end() <= p).toList());
            addItems(r.box(), mentions.stream().filter(m -> m.start() > p).toList());
        }

        private void removeItems(Integer box, List<Mention> ms) {
            if (ms.isEmpty()) {
                messages.add("Je retire quoi ?");
                return;
            }
            int shown = box != null ? box : ctx.activeBox();
            List<String> contents = contentsOf(box);
            for (Mention m : ms) {
                List<String> candidates = m.ids().stream()
                        .filter(id -> contents.isEmpty() || contents.contains(id)).toList();
                if (candidates.size() == 1) {
                    actions.add(new Action(Kind.REMOVE_ITEM, box, new Item(candidates.get(0), m.qty()), List.of()));
                } else if (candidates.isEmpty()) {
                    messages.add("Il n'y a pas de « " + m.alias().label() + " » dans la boîte " + shown + ".");
                } else {
                    messages.add(askWhich(m.alias().label(), candidates));
                }
            }
        }

        private void addItems(Integer box, List<Mention> ms) {
            if (ms.isEmpty()) {
                messages.add("Je mets quoi dans la boîte ?");
                return;
            }
            List<Item> items = addable(ms);
            if (items.isEmpty()) {
                return;
            }
            if (total(items, 1) > limits.maxItemsPerSentence()) {
                messages.add(tooMany());
                return;
            }
            items.forEach(it -> actions.add(new Action(Kind.ADD_ITEM, box, it, List.of())));
        }

        private void createBoxes(int count, List<Mention> ms) {
            if (count > limits.maxBoxes()) {
                messages.add("Je peux préparer jusqu'à " + limits.maxBoxes() + " boîtes à la fois.");
                return;
            }
            if (ms.isEmpty()) {
                messages.add("Je mets quoi dans les boîtes ?");
                return;
            }
            List<Item> items = addable(ms);
            if (items.isEmpty()) {
                return;
            }
            if (total(items, count) > limits.maxItemsPerSentence()) {
                messages.add(tooMany());
                return;
            }
            List<SamiReply.Box> boxes = IntStream.range(0, count).mapToObj(i -> new SamiReply.Box(items)).toList();
            actions.add(new Action(Kind.NEW_BOXES, null, null, boxes));
        }

        /** Portions ajoutables : épuisées écartées (avec message), mots ambigus soumis au client. */
        private List<Item> addable(List<Mention> ms) {
            List<Item> items = new ArrayList<>();
            for (Mention m : ms) {
                List<String> available = m.ids().stream().filter(id -> !unavailable.contains(id)).toList();
                if (m.ids().size() > 1) {
                    if (available.isEmpty()) {
                        messages.add("Je n'ai pas de « " + m.alias().label() + " » disponible pour le moment.");
                    } else if (available.size() == 1) {
                        items.add(new Item(available.get(0), m.qty()));
                    } else {
                        messages.add(askWhich(m.alias().label(), available));
                    }
                } else if (unavailable.contains(m.ids().get(0))) {
                    messages.add(names.getOrDefault(m.ids().get(0), m.alias().label())
                            + " est bientôt de retour, je ne l'ajoute pas.");
                } else {
                    items.add(new Item(m.ids().get(0), m.qty()));
                }
            }
            return items;
        }

        private int total(List<Item> items, int times) {
            return items.stream().mapToInt(Item::quantity).sum() * times;
        }

        private String tooMany() {
            return "Une phrase peut contenir au plus " + limits.maxItemsPerSentence()
                    + " portions. Découpe ta commande.";
        }

        private String askWhich(String label, List<String> ids) {
            String options = ids.stream().map(id -> names.getOrDefault(id, id)).reduce((a, b) -> a + ", " + b)
                    .orElse("");
            return "Tu veux lequel pour « " + label + " » : " + options + " ?";
        }

        private List<String> contentsOf(Integer box) {
            int idx = (box != null ? box : ctx.activeBox()) - 1;
            return idx >= 0 && idx < ctx.boxItems().size() ? ctx.boxItems().get(idx) : List.of();
        }

        private Ref resolve(BoxRef br) {
            if (br.index() == null) {
                return new Ref(true, null);
            }
            int i = br.index();
            if (i < 1 || i > ctx.boxCount()) {
                messages.add(ctx.boxCount() == 0
                        ? "Tu n'as pas encore de boîte."
                        : "Je ne trouve pas la boîte " + i + ". Tu en as " + ctx.boxCount() + ".");
                return new Ref(false, null);
            }
            return new Ref(true, i);
        }

        private BoxRef boxRef(List<String> t) {
            int n = t.size();
            for (int k = 0; k < n; k++) {
                if (!BOX_WORDS.contains(t.get(k))) {
                    continue;
                }
                String prev = k > 0 ? t.get(k - 1) : null;
                String next = k + 1 < n ? t.get(k + 1) : null;
                if (prev != null && SamiText.cardinal(prev) != null) {
                    return new BoxRef(true, SamiText.cardinal(prev), null);
                }
                if (prev != null && SamiText.ordinal(prev) != null) {
                    return new BoxRef(true, null, SamiText.ordinal(prev));
                }
                if ((prev != null && LAST.contains(prev)) || (next != null && LAST.contains(next))) {
                    return new BoxRef(true, null, ctx.boxCount());
                }
                if (next != null && SamiText.cardinal(next) != null) {
                    return new BoxRef(true, null, SamiText.cardinal(next));
                }
                if (next != null) {
                    int idx = nameIndex(next);
                    if (idx > 0) {
                        return new BoxRef(true, null, idx);
                    }
                }
                return new BoxRef(true, null, null);
            }
            return new BoxRef(false, null, null);
        }

        private int nameIndex(String word) {
            List<String> boxNames = ctx.boxNames();
            for (int i = 0; i < boxNames.size(); i++) {
                List<String> nameTokens = SamiText.tokens(SamiText.normalize(boxNames.get(i)));
                if (!nameTokens.isEmpty() && nameTokens.get(0).equals(word)) {
                    return i + 1;
                }
            }
            return -1;
        }

        private String verbOf(List<String> t) {
            return t.stream().filter(VERBS::contains).findFirst().orElse(null);
        }

        /** Repère les portions : alias les plus longs d'abord, quantité écrite juste avant. */
        private List<Mention> mentions(List<String> t) {
            List<Mention> out = new ArrayList<>();
            int i = 0;
            while (i < t.size()) {
                boolean hit = false;
                for (Alias a : aliases) {
                    int len = a.words().size();
                    if (i + len <= t.size() && matches(t, i, a.words())) {
                        out.add(new Mention(i, i + len, a, qtyBefore(t, i)));
                        i += len;
                        hit = true;
                        break;
                    }
                }
                if (!hit) {
                    i++;
                }
            }
            return out;
        }

        private boolean matches(List<String> t, int from, List<String> words) {
            for (int j = 0; j < words.size(); j++) {
                String w = t.get(from + j);
                String a = words.get(j);
                if (!(w.equals(a) || w.equals(a + "s") || w.equals(a + "x"))) {
                    return false;
                }
            }
            return true;
        }

        private int qtyBefore(List<String> t, int start) {
            int j = start - 1;
            while (j >= 0 && STOP.contains(t.get(j))) {
                j--;
            }
            if (j >= 0 && SamiText.cardinal(t.get(j)) != null) {
                return SamiText.cardinal(t.get(j));
            }
            return 1;
        }
    }
}
