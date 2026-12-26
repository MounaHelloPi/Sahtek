package com.sahtek.orders;

import com.sahtek.access.RequiresRole;
import com.sahtek.access.Role;
import com.sahtek.catalogstock.CarteService;
import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.PublicAvailability;
import com.sahtek.learning.LexiconService;
import com.sahtek.recommendation.PhoneDictation;
import com.sahtek.recommendation.SamiContext;
import com.sahtek.recommendation.SamiLearningProperties;
import com.sahtek.recommendation.SamiParser;
import com.sahtek.recommendation.SamiPortion;
import com.sahtek.recommendation.SamiReply;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Commande prise par téléphone, saisie en cuisine (ADR 0026). Deux gestes :
 * <ol>
 *   <li>{@code /interpret} : Sami lit ce que le client a dit (texte dicté ou tapé) et propose un brouillon.
 *       Aucune écriture : c'est une proposition, comme le chat du site (règle 2) ;</li>
 *   <li>{@code /} : la personne valide le brouillon corrigé ; la commande suit le même chemin et les mêmes
 *       contrôles que celle du site, avec l'origine {@code PHONE}.</li>
 * </ol>
 * Par règles et lexique, sans LLM (règle 1). Rien du texte dicté n'est conservé côté serveur.
 */
@RestController
@RequestMapping("/api/phone-orders")
@RequiresRole(Role.CUISINE)
public class PhoneOrderController {

    /** Préfixe des identifiants d'articles du chariot dans le catalogue donné à Sami (les portions cuites n'en ont pas). */
    static final String CART = "cart:";

    public record InterpretRequest(@NotBlank @Size(max = 600) String text) {}

    public record Line(String id, String name, int quantity) {}

    public record BoxDraft(List<Line> items) {}

    /** {@code kind} : BOX (portion cuite) ou CART (prêt à cuisiner, goûter). */
    public record Option(String id, String name, String kind) {}

    public record Question(String word, List<Option> options) {}

    /**
     * Brouillon proposé. {@code unresolved} : mots que Sami n'a pas compris, jamais devinés. {@code phone}, {@code mode}
     * et {@code address} peuvent être vides : à compléter à l'écran.
     */
    public record Draft(List<BoxDraft> boxes, List<Line> cart, String phone, String mode, String address,
                        List<String> unresolved, List<Question> questions, List<String> messages) {}

    private final EffectiveCatalog catalog;
    private final PublicAvailability availability;
    private final CarteService carte;
    private final com.sahtek.recommendation.SamiProperties limits;
    private final SamiLearningSettings learning;
    private final LexiconService lexicon;
    private final OrderService orders;

    public PhoneOrderController(EffectiveCatalog catalog, PublicAvailability availability, CarteService carte,
                                com.sahtek.recommendation.SamiProperties limits, SamiLearningSettings learning,
                                LexiconService lexicon, OrderService orders) {
        this.catalog = catalog;
        this.availability = availability;
        this.carte = carte;
        this.limits = limits;
        this.learning = learning;
        this.lexicon = lexicon;
        this.orders = orders;
    }

    @PostMapping("/interpret")
    public Draft interpret(@Valid @RequestBody InterpretRequest request) {
        PhoneDictation parts = PhoneDictation.split(request.text());

        List<SamiPortion> portions = new ArrayList<>();
        Map<String, String> names = new LinkedHashMap<>();
        catalog.catalog().forEach(p -> {
            portions.add(new SamiPortion(p.id(), p.name()));
            names.put(p.id(), p.name());
        });
        Set<String> unavailable = availability.current().stream().filter(a -> !a.available())
                .map(PublicAvailability.PortionAvailability::id).collect(Collectors.toCollection(java.util.HashSet::new));
        List<CarteService.Item> cartItems = new ArrayList<>();
        for (String shop : List.of(CarteService.FRIGO, CarteService.GOUTERS)) {
            cartItems.addAll(carte.publicCarte(shop).items());
        }
        Map<String, Integer> firstWords = new java.util.HashMap<>();
        catalog.catalog().forEach(p -> firstWords.merge(firstWord(p.name()), 1, Integer::sum));
        cartItems.forEach(i -> firstWords.merge(firstWord(i.name()), 1, Integer::sum));
        for (var item : cartItems) {
            portions.add(new SamiPortion(CART + item.id(), item.name(), aliasesOf(item.name(), firstWords)));
            names.put(CART + item.id(), item.name());
            if (!carte.orderable(item.id())) {
                unavailable.add(CART + item.id());
            }
        }

        SamiReply reply = SamiParser.forDictation(limits, learning.current()).parse(parts.foodText(), portions, unavailable,
                new SamiContext(0, 0, List.of(), List.of()), lexicon.activeEntries());

        List<List<Line>> boxes = new ArrayList<>();
        Map<String, Integer> cart = new LinkedHashMap<>();
        List<String> messages = new ArrayList<>(reply.messages());
        for (SamiReply.Action a : reply.actions()) {
            switch (a.kind()) {
                case NEW_BOXES -> a.boxes().forEach(b -> {
                    List<Line> items = new ArrayList<>();
                    b.items().forEach(it -> route(it, names, items, cart));
                    boxes.add(items);
                });
                case ADD_ITEM -> {
                    if (a.item().portionId().startsWith(CART)) {
                        cart.merge(a.item().portionId(), a.item().quantity(), Integer::sum);
                    } else {
                        if (boxes.isEmpty()) {
                            boxes.add(new ArrayList<>());
                        }
                        add(boxes.get(boxes.size() - 1), a.item().portionId(), names, a.item().quantity());
                    }
                }
                default -> messages.add("Pour corriger ou retirer un plat, utilise les boutons du brouillon.");
            }
        }
        List<Question> questions = reply.questions().stream().map(q -> new Question(q.word(),
                q.options().stream().map(o -> option(o.portionId(), o.name())).toList())).toList();

        return new Draft(boxes.stream().map(BoxDraft::new).toList(),
                cart.entrySet().stream().map(e -> new Line(e.getKey().substring(CART.length()),
                        names.getOrDefault(e.getKey(), e.getKey()), e.getValue())).toList(),
                parts.phone() == null ? "" : parts.phone(), parts.mode() == null ? "" : parts.mode(), parts.address(),
                reply.unresolved(), questions, messages.stream().distinct().toList());
    }

    /** Noms courts d'un plat du frigo : « Merguez crues (6) » se dit « merguez crues », « Hlalem, soupe aux pâtes » « hlalem ». */
    static List<String> aliasesOf(String name, Map<String, Integer> firstWords) {
        String base = name.split("[(,]", 2)[0].strip();
        List<String> out = new ArrayList<>();
        if (!base.isEmpty()) {
            out.add(base);
        }
        String[] words = base.split("\\s+");
        if (words.length > 2) {
            out.add(words[0] + " " + words[1]);
        }
        String first = firstWord(name);
        if (first.length() >= 5 && firstWords.getOrDefault(first, 0) == 1) {
            out.add(words[0]);
        }
        return out;
    }

    /** Premier mot en minuscules, sans accents (pour compter les mots qui ne désignent qu'un seul plat). */
    private static String firstWord(String name) {
        String n = java.text.Normalizer.normalize(name.strip(), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT);
        return n.split("[^a-z0-9]+")[0];
    }

    private static void route(SamiReply.Item it, Map<String, String> names, List<Line> box, Map<String, Integer> cart) {
        if (it.portionId().startsWith(CART)) {
            cart.merge(it.portionId(), it.quantity(), Integer::sum);
        } else {
            add(box, it.portionId(), names, it.quantity());
        }
    }

    private static void add(List<Line> box, String id, Map<String, String> names, int quantity) {
        for (int i = 0; i < box.size(); i++) {
            if (box.get(i).id().equals(id)) {
                box.set(i, new Line(id, box.get(i).name(), box.get(i).quantity() + quantity));
                return;
            }
        }
        box.add(new Line(id, names.getOrDefault(id, id), quantity));
    }

    private static Option option(String id, String name) {
        return id.startsWith(CART) ? new Option(id.substring(CART.length()), name, "CART") : new Option(id, name, "BOX");
    }

    /** Valide le brouillon : la commande entre dans la liste commune avec l'origine « téléphone ». */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderConfirmation place(@Valid @RequestBody OrderRequest request) {
        return orders.place(request, OrderService.SOURCE_PHONE);
    }
}
