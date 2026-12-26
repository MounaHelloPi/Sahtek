package com.sahtek.catalogstock;

import com.sahtek.access.SessionUser;
import com.sahtek.catalogstock.CatalogProperties.PortionConfig;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/**
 * La Carte : catégories (rayons), éléments et leur ordre, pour chaque boutique (« cuites » = portions cuites,
 * « frigo » = prêt à cuire, « gouters » = goûters healthy). Le fichier de configuration donne le départ ; chaque enregistrement est un événement
 * {@code CARTE_SAVED} du journal en ajout seul, le dernier de chaque boutique fait foi. Retirer un élément ne l'efface
 * jamais : il quitte la carte du client, les anciennes commandes et le journal le gardent.
 * Le simulateur lit la configuration seule, jamais ces réglages (règle 5).
 */
@Service
public class CarteService {

    public static final String CUITES = "cuites";
    public static final String FRIGO = "frigo";
    public static final String GOUTERS = "gouters";
    static final Map<String, String> BUILTIN_CATEGORIES = new LinkedHashMap<>();
    static {
        BUILTIN_CATEGORIES.put("PROTEIN", "Protéines");
        BUILTIN_CATEGORIES.put("VEGETABLE", "Légumes");
        BUILTIN_CATEGORIES.put("SAUCE", "Sauces");
        BUILTIN_CATEGORIES.put("SALAD", "Salades");
        BUILTIN_CATEGORIES.put("STARCH", "Féculents");
        BUILTIN_CATEGORIES.put("BREAD", "Pains");
    }
    private static final int NAME_MAX = 60;

    public record Category(String id, String name, boolean hidden, boolean custom) {}

    /** Élément de la carte. Pour « cuites », seuls nom, catégorie et état comptent ; le reste vient du catalogue. */
    public record Item(String id, String category, String name, boolean hidden, boolean retired, BigDecimal price,
                       boolean available, String description, String storage, int shelfLifeDays, int cookMinutes,
                       boolean custom, List<Variant> variants) {
        public Item {
            variants = variants == null ? List.of() : List.copyOf(variants);
        }

        public Item(String id, String category, String name, boolean hidden, boolean retired, BigDecimal price,
                    boolean available, String description, String storage, int shelfLifeDays, int cookMinutes,
                    boolean custom) {
            this(id, category, name, hidden, retired, price, available, description, storage, shelfLifeDays, cookMinutes,
                    custom, List.of());
        }
    }

    public static final String EN_VENTE = "EN_VENTE";
    public static final String SUR_COMMANDE = "SUR_COMMANDE";
    public static final String MASQUEE = "MASQUEE";

    /**
     * Version d'un produit que le client choisit (poids, marinade, nombre de pièces) : référence, format, prix, prix au
     * kilo quand il a un sens, allergènes, état. Valeurs SIMULÉES. Aucun stock (règle 8).
     */
    public record Variant(String id, String reference, String label, String format, BigDecimal price,
                          BigDecimal pricePerKg, String allergens, String state) {}

    public record Carte(String shop, List<Category> categories, List<Item> items) {}

    public static class InvalidCarteException extends RuntimeException {
        public InvalidCarteException(String message) {
            super(message);
        }
    }

    private final CatalogProperties file;
    private final ReadyMealProperties readyFile;
    private final GouterProperties gouterFile;
    private final ExampleVariants exampleVariants;
    private final EffectiveCatalog catalog;
    private final EventJournal journal;
    private final ObjectMapper mapper;
    private volatile String stamp;
    private volatile Map<String, Carte> layouts = Map.of();

    public CarteService(CatalogProperties file, ReadyMealProperties readyFile, GouterProperties gouterFile,
                        ExampleVariants exampleVariants, EffectiveCatalog catalog, EventJournal journal, ObjectMapper mapper) {
        this.file = file;
        this.readyFile = readyFile;
        this.gouterFile = gouterFile;
        this.exampleVariants = exampleVariants;
        this.catalog = catalog;
        this.journal = journal;
        this.mapper = mapper;
    }

    /** Carte en vigueur d'une boutique, éléments retirés ou masqués compris (pour le backoffice). */
    public Carte carte(String shop) {
        requireShop(shop);
        Carte saved = layouts().get(shop);
        Carte base = base(shop);
        return saved == null ? base : merge(base, saved);
    }

    /** Carte visible par le client : sans éléments masqués ni retirés, sans catégories masquées ni vides. */
    public Carte publicCarte(String shop) {
        Carte c = carte(shop);
        Set<String> shown = new LinkedHashSet<>();
        for (Category k : c.categories()) {
            if (!k.hidden()) {
                shown.add(k.id());
            }
        }
        List<Item> items = c.items().stream().map(i -> view(shop, i)).filter(i -> !i.hidden() && !i.retired() && shown.contains(i.category())).toList();
        Set<String> used = new LinkedHashSet<>();
        items.forEach(i -> used.add(i.category()));
        return new Carte(shop, c.categories().stream().filter(k -> used.contains(k.id())).toList(), items);
    }

    /**
     * Article du chariot par identifiant, prêt à cuire ou goûter (même retiré : les anciennes commandes gardent son
     * nom), ou {@code null}. Les deux boutiques partagent le même chariot.
     */
    public ReadyMealProperties.Meal readyMeal(String id) {
        return carte(FRIGO).items().stream().filter(i -> i.id().equals(id)).findFirst().map(i -> view(FRIGO, i)).map(this::toMeal)
                .or(() -> carte(GOUTERS).items().stream().filter(i -> i.id().equals(id)).findFirst().map(i -> view(GOUTERS, i)).map(this::toMeal))
                .orElse(null);
    }

    /**
     * Une portion cuite est-elle en vente ? Réglé à la main dans le catalogue (état du produit ou de ses variantes) :
     * plus aucun lien avec le stock des lots. Absente, masquée ou retirée : non.
     */
    public boolean cuitesOrderable(String portionId) {
        return publicCarte(CUITES).items().stream().anyMatch(i -> i.id().equals(portionId) && i.available());
    }

    /** Un article est-il commandable aujourd'hui ? Faux s'il est retiré, masqué, dans une catégorie masquée ou indisponible. */
    public boolean orderable(String id) {
        return publicCarte(FRIGO).items().stream().anyMatch(i -> i.id().equals(id) && i.available())
                || publicCarte(GOUTERS).items().stream().anyMatch(i -> i.id().equals(id) && i.available());
    }

    /** Identifiant de la variante « pour demain » d'un plat prêt à cuire indisponible. */
    public static final String ON_DEMAND_ID = "sur-commande";

    /**
     * Ce que le client voit d'un produit : un plat prêt à cuire indisponible devient « sur commande » (une variante unique,
     * prête demain) au lieu de « Bientôt de retour » (Mouna, 26 déc.) ; puis les règles des variantes ({@link #effective}).
     */
    private static Item view(String shop, Item i) {
        if (FRIGO.equals(shop) && i.variants().isEmpty() && !i.available() && !i.retired()) {
            i = new Item(i.id(), i.category(), i.name(), i.hidden(), i.retired(), i.price(), true, i.description(), i.storage(),
                    i.shelfLifeDays(), i.cookMinutes(), i.custom(),
                    List.of(new Variant(ON_DEMAND_ID, "SUR-COMMANDE", "Pour demain", "", i.price(), null, "", SUR_COMMANDE)));
        }
        return effective(i);
    }

    /** Variante telle que le client la voit : sans référence, allergènes ni stock. */
    public record PublicVariant(String id, String label, String format, BigDecimal price, BigDecimal pricePerKg, boolean onDemand) {}

    /** Variantes visibles par le client (en vente ou sur commande), dans l'ordre du catalogue. */
    public static List<PublicVariant> publicVariants(Item i) {
        return i.variants().stream().filter(v -> !MASQUEE.equals(v.state()))
                .map(v -> new PublicVariant(v.id(), v.label() == null || v.label().isBlank() ? v.format() : v.label().strip(), v.format() == null ? "" : v.format().strip(), v.price(), v.pricePerKg(), SUR_COMMANDE.equals(v.state())))
                .toList();
    }

    /** Boutique d'un article du chariot (frigo ou goûters), {@code null} s'il est inconnu. */
    public String shopOfMeal(String id) {
        if (carte(FRIGO).items().stream().anyMatch(i -> i.id().equals(id))) {
            return FRIGO;
        }
        return carte(GOUTERS).items().stream().anyMatch(i -> i.id().equals(id)) ? GOUTERS : null;
    }

    /** Variante choisie pour une ligne de commande : prix et libellé à facturer ; {@code onDemand} = sur commande (prêt demain). */
    public record Chosen(String variantId, String label, BigDecimal price, boolean onDemand) {}

    /**
     * Résout le choix du client. Produit sans variante : le prix du produit (un {@code variantId} est alors refusé).
     * Produit à variantes : celle demandée, ou à défaut la première en vente. {@code null} si la variante est inconnue
     * ou masquée, ou si le produit n'a aucune variante commandable.
     */
    public Chosen choose(String shop, String itemId, String variantId) {
        Item item = carte(shop).items().stream().filter(i -> i.id().equals(itemId)).findFirst().map(i -> view(shop, i)).orElse(null);
        if (item == null) {
            return null;
        }
        boolean none = variantId == null || variantId.isBlank();
        if (item.variants().isEmpty()) {
            return none ? new Chosen(null, null, item.price(), false) : null;
        }
        Variant v = none
                ? item.variants().stream().filter(x -> EN_VENTE.equals(x.state())).findFirst()
                        .or(() -> item.variants().stream().filter(x -> !MASQUEE.equals(x.state())).findFirst()).orElse(null)
                : item.variants().stream().filter(x -> x.id().equals(variantId) && !MASQUEE.equals(x.state())).findFirst().orElse(null);
        return v == null ? null : new Chosen(v.id(), variantLabel(v), v.price(), SUR_COMMANDE.equals(v.state()));
    }

    /** Libellé court d'une variante : « Sachet 400 g » (libellé et format, sans doublon). */
    public static String variantLabel(Variant v) {
        String l = v.label() == null ? "" : v.label().strip();
        String f = v.format() == null ? "" : v.format().strip();
        if (l.isEmpty()) {
            return f;
        }
        return f.isEmpty() || l.contains(f) ? l : l + " " + f;
    }

    private Carte base(String shop) {
        return switch (shop) {
            case CUITES -> baseCuites();
            case GOUTERS -> baseGouters();
            default -> baseFrigo();
        };
    }

    public ReadyMealProperties.Meal toMeal(Item i) {
        return new ReadyMealProperties.Meal(i.id(), i.category(), i.name(), i.description(), i.price(), i.storage(),
                i.shelfLifeDays(), i.cookMinutes(), i.available());
    }

    /** Enregistre la carte d'une boutique. Renvoie la carte en vigueur après enregistrement. */
    public Carte save(SessionUser actor, Carte wanted, String reason) {
        requireShop(wanted.shop());
        Carte base = base(wanted.shop());
        Carte clean = validate(wanted, base);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("shop", clean.shop());
        payload.put("categories", clean.categories());
        payload.put("items", clean.items());
        payload.put("account", actor.name());
        payload.put("role", actor.role().id());
        if (reason != null && !reason.isBlank()) {
            payload.put("reason", reason.strip().substring(0, Math.min(200, reason.strip().length())));
        }
        journal.append(EventTypes.CARTE_SAVED, 1, payload);
        return carte(wanted.shop());
    }

    private Carte validate(Carte w, Carte base) {
        boolean cuites = CUITES.equals(w.shop());
        boolean gouters = GOUTERS.equals(w.shop());
        Map<String, Item> baseItems = new LinkedHashMap<>();
        base.items().forEach(i -> baseItems.put(i.id(), i));
        Set<String> catIds = new LinkedHashSet<>();
        List<Category> cats = new ArrayList<>();
        Map<String, String> remap = new LinkedHashMap<>();
        for (Category c : w.categories()) {
            String name = cleanName(c.name(), "catégorie");
            final String given = c.id();
            String id = given;
            boolean builtin = BUILTIN_CATEGORIES.containsKey(given) || base.categories().stream().anyMatch(b -> b.id().equals(given) && !b.custom());
            boolean custom = !builtin;
            if (id == null || id.isBlank() || (custom && id.startsWith("new"))) {
                id = "cat-" + java.util.UUID.randomUUID().toString().substring(0, 8);
            }
            remap.put(given, id);
            if (!catIds.add(id)) {
                throw new InvalidCarteException("Catégorie en double : " + name);
            }
            cats.add(new Category(id, name, c.hidden(), custom));
        }
        if (cats.isEmpty()) {
            throw new InvalidCarteException("Il faut au moins une catégorie.");
        }
        Set<String> ids = new LinkedHashSet<>();
        List<Item> items = new ArrayList<>();
        for (Item i : w.items()) {
            String name = cleanName(i.name(), "élément");
            Item known = baseItems.get(i.id());
            String id = i.id();
            if (known == null) {
                if (cuites) {
                    throw new InvalidCarteException("Ajouter une portion cuite n’est pas encore possible ici (« " + name + " »).");
                }
                if (gouters) {
                    throw new InvalidCarteException("Ajouter un goûter demande ses allergènes : pas encore possible ici (« " + name + " »).");
                }
                if (i.price() == null || i.price().signum() <= 0 || i.price().compareTo(new BigDecimal("999")) > 0) {
                    throw new InvalidCarteException("Prix à renseigner pour « " + name + " ».");
                }
                if (!List.of("FRAIS", "SURGELE").contains(i.storage())) {
                    throw new InvalidCarteException("Conservation à choisir (frais ou surgelé) pour « " + name + " ».");
                }
                if (i.shelfLifeDays() < 1 || i.shelfLifeDays() > 365 || i.cookMinutes() < 0 || i.cookMinutes() > 240) {
                    throw new InvalidCarteException("Durées à vérifier pour « " + name + " ».");
                }
                if (id == null || id.isBlank() || id.startsWith("new")) {
                    id = "plat-" + java.util.UUID.randomUUID().toString().substring(0, 8);
                }
            }
            String cat = remap.get(i.category());
            if (cat == null) {
                throw new InvalidCarteException("Catégorie inconnue pour « " + name + " ».");
            }
            if (!ids.add(id)) {
                throw new InvalidCarteException("Élément en double : " + name);
            }
            boolean retired = i.retired();
            List<Variant> variants = cleanVariants(i.variants(), name);
            items.add(cuites
                    ? new Item(id, cat, name, i.hidden(), retired, null, i.available(), null, null, 0, 0, false, variants)
                    : new Item(id, cat, name, i.hidden(), retired, known == null ? i.price() : i.price() == null ? known.price() : i.price(),
                    i.available(), i.description() == null ? "" : i.description().strip(),
                    known == null ? i.storage() : known.storage(), known == null ? i.shelfLifeDays() : known.shelfLifeDays(),
                    known == null ? i.cookMinutes() : known.cookMinutes(), known == null, variants));
        }
        for (String id : baseItems.keySet()) {
            if (!ids.contains(id)) {
                throw new InvalidCarteException("Un élément du fichier ne peut pas être supprimé : retire-le (il reste dans l'historique).");
            }
        }
        return new Carte(w.shop(), cats, items);
    }

    private static List<Variant> cleanVariants(List<Variant> given, String product) {
        List<Variant> out = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        Set<String> refs = new LinkedHashSet<>();
        for (Variant v : given) {
            String label = cleanName(v.label(), "variante de « " + product + " »");
            if (v.price() == null || v.price().signum() <= 0 || v.price().compareTo(new BigDecimal("999")) > 0) {
                throw new InvalidCarteException("Prix à renseigner pour la variante « " + label + " » de « " + product + " ».");
            }
            if (!List.of(EN_VENTE, SUR_COMMANDE, MASQUEE).contains(v.state())) {
                throw new InvalidCarteException("État de la variante « " + label + " » : en vente, sur commande ou masquée.");
            }
            String ref = v.reference() == null ? "" : v.reference().strip();
            if (ref.length() > 30 || (!ref.isEmpty() && !refs.add(ref.toLowerCase()))) {
                throw new InvalidCarteException("Référence en double ou trop longue : « " + ref + " ».");
            }
            String id = v.id() == null || v.id().isBlank() || v.id().startsWith("new")
                    ? "var-" + java.util.UUID.randomUUID().toString().substring(0, 8) : v.id();
            if (!ids.add(id)) {
                throw new InvalidCarteException("Variante en double : " + label);
            }
            out.add(new Variant(id, ref, label, v.format() == null ? "" : v.format().strip(), v.price(), v.pricePerKg(),
                    v.allergens() == null ? "" : v.allergens().strip(), v.state()));
        }
        return out;
    }

    /**
     * Ce que voit le client d'un produit à variantes : prix de la première variante en vente (sinon de la première
     * visible), commandable si une variante est visible (en vente ou sur commande) ; sans variante visible, le produit
     * n'est pas affiché.
     */
    private static Item effective(Item i) {
        if (i.variants().isEmpty()) {
            return i;
        }
        List<Variant> shown = i.variants().stream().filter(v -> !MASQUEE.equals(v.state())).toList();
        Variant main = shown.stream().filter(v -> EN_VENTE.equals(v.state())).findFirst()
                .orElse(shown.isEmpty() ? null : shown.get(0));
        if (main == null) {
            return new Item(i.id(), i.category(), i.name(), true, i.retired(), i.price(), false, i.description(),
                    i.storage(), i.shelfLifeDays(), i.cookMinutes(), i.custom(), i.variants());
        }
        return new Item(i.id(), i.category(), i.name(), i.hidden(), i.retired(), main.price(),
                true, i.description(), i.storage(), i.shelfLifeDays(),
                i.cookMinutes(), i.custom(), i.variants());
    }

    private static String cleanName(String name, String what) {
        String s = name == null ? "" : name.strip();
        if (s.isEmpty() || s.length() > NAME_MAX) {
            throw new InvalidCarteException("Nom de " + what + " : 1 à " + NAME_MAX + " caractères.");
        }
        return s;
    }

    /** Ordre et états enregistrés, par-dessus la base : ce qui est nouveau dans le fichier arrive en fin de liste. */
    private static Carte merge(Carte base, Carte saved) {
        Map<String, Item> baseItems = new LinkedHashMap<>();
        base.items().forEach(i -> baseItems.put(i.id(), i));
        Map<String, Category> baseCats = new LinkedHashMap<>();
        base.categories().forEach(c -> baseCats.put(c.id(), c));
        List<Category> cats = new ArrayList<>(saved.categories());
        for (Category c : base.categories()) {
            if (cats.stream().noneMatch(k -> k.id().equals(c.id()))) {
                cats.add(c);
            }
        }
        List<Item> items = new ArrayList<>(saved.items());
        for (Item i : base.items()) {
            if (items.stream().noneMatch(k -> k.id().equals(i.id()))) {
                items.add(i);
            }
        }
        return new Carte(base.shop(), cats, items);
    }

    private Carte baseCuites() {
        List<Category> cats = new ArrayList<>();
        List<Item> items = new ArrayList<>();
        // Départ : catégories dans l'ordre de la maquette (protéines, légumes, sauces, salades, féculents, pains).
        List<String> order = new ArrayList<>(BUILTIN_CATEGORIES.keySet());
        List<PortionConfig> sorted = catalog.catalog().stream()
                .sorted(java.util.Comparator.comparingInt(p -> order.indexOf(p.category()) < 0 ? order.size() : order.indexOf(p.category())))
                .toList();
        for (PortionConfig p : sorted) {
            if (cats.stream().noneMatch(c -> c.id().equals(p.category()))) {
                cats.add(new Category(p.category(), BUILTIN_CATEGORIES.getOrDefault(p.category(), p.category()), false, false));
            }
            items.add(new Item(p.id(), p.category(), p.name(), false, false, p.price(), true, null, null, 0, 0, false,
                    exampleVariants.of(CUITES, p.id())));
        }
        return new Carte(CUITES, cats, items);
    }

    private Carte baseFrigo() {
        List<Category> cats = readyFile.aisles().stream().map(a -> new Category(a.id(), a.name(), false, false)).toList();
        List<Item> items = readyFile.meals().stream().map(m -> new Item(m.id(), m.aisle(), m.name(), false, false,
                m.price(), m.available(), m.description(), m.storage(), m.shelfLifeDays(), m.cookMinutes(), false,
                exampleVariants.of(FRIGO, m.id()))).toList();
        return new Carte(FRIGO, cats, items);
    }

    private Carte baseGouters() {
        List<Category> cats = gouterFile.aisles().stream().map(a -> new Category(a.id(), a.name(), false, false)).toList();
        List<Item> items = gouterFile.meals().stream().map(m -> new Item(m.id(), m.aisle(), m.name(), false, false,
                m.price(), m.available(), m.description(), "FRAIS", m.shelfLifeDays(), 0, false,
                exampleVariants.of(GOUTERS, m.id()))).toList();
        return new Carte(GOUTERS, cats, items);
    }

    private Map<String, Carte> layouts() {
        String now = journal.stamp(EventTypes.CARTE_SAVED);
        if (!now.equals(stamp)) {
            synchronized (this) {
                if (!now.equals(stamp)) {
                    Map<String, Carte> m = new LinkedHashMap<>();
                    for (JournalEvent e : journal.readByTypes(List.of(EventTypes.CARTE_SAVED))) {
                        m.put(e.payload().path("shop").asText(), new Carte(e.payload().path("shop").asText(),
                                read(e, "categories", Category.class), read(e, "items", Item.class)));
                    }
                    layouts = m;
                    stamp = now;
                }
            }
        }
        return layouts;
    }

    private <T> List<T> read(JournalEvent e, String field, Class<T> type) {
        List<T> out = new ArrayList<>();
        for (var node : e.payload().path(field)) {
            out.add(mapper.treeToValue(node, type));
        }
        return out;
    }

    private static void requireShop(String shop) {
        if (!CUITES.equals(shop) && !FRIGO.equals(shop) && !GOUTERS.equals(shop)) {
            throw new InvalidCarteException("Boutique inconnue : " + shop);
        }
    }
}
