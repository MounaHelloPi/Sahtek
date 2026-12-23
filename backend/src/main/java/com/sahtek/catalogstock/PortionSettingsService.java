package com.sahtek.catalogstock;

import com.sahtek.access.SessionUser;
import com.sahtek.catalogstock.CatalogProperties.PortionConfig;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Réglages par portion saisis en cuisine (ADR 0025) : stock en vitrine, seuil bas, taille de lot, délai de production,
 * durée max en vitrine. Chaque changement est un événement du journal en ajout seul ; le fichier reste la valeur par
 * défaut et le simulateur ne lit jamais ces réglages. Les bornes sont des garde-fous de saisie, pas des valeurs métier.
 */
@Service
public class PortionSettingsService {

    public static final String STOCK = "stock";
    public static final int MAX_REASON_LENGTH = 200;

    /** Champ saisissable : bornes ; {@code optional} = peut rester vide (durée max : réglage général). */
    public record Field(String key, int min, int max, boolean optional) {}

    public static final List<Field> FIELDS = List.of(
            new Field(STOCK, 0, 99, false), new Field(EffectiveCatalog.LOW, 0, 30, false),
            new Field(EffectiveCatalog.LOT, 1, 99, false), new Field(EffectiveCatalog.PREP, 1, 120, false),
            new Field(EffectiveCatalog.LIFE, 30, 240, true));

    /** Erreurs de saisie, par « portion.champ » (ou « portion » pour une règle entre champs). */
    public static class InvalidPortionSettingException extends RuntimeException {
        private final transient Map<String, String> errors;

        public InvalidPortionSettingException(String message, Map<String, String> errors) {
            super(message);
            this.errors = errors;
        }

        public Map<String, String> errors() {
            return errors;
        }
    }

    /** Valeurs en vigueur d'une portion ; {@code life} vaut {@code null} tant que le réglage général s'applique. */
    public record Values(int stock, int low, int lot, int prep, Integer life) {}

    private final EffectiveCatalog catalog;
    private final StockService stock;
    private final EventJournal journal;

    public PortionSettingsService(EffectiveCatalog catalog, StockService stock, EventJournal journal) {
        this.catalog = catalog;
        this.stock = stock;
        this.journal = journal;
    }

    public Values current(PortionConfig p, Map<String, Integer> ready, Integer lifeFile) {
        Integer life = catalog.lifeOverride(p.id());
        return new Values(ready.getOrDefault(p.id(), 0), p.alertThreshold(), p.maxBatch(), p.productionDelayMinutes(),
                life == null ? lifeFile : life == 0 ? null : life);
    }

    /** Applique d'un coup les changements et les relectures : tout ou rien. Renvoie le nombre d'événements écrits. */
    @Transactional
    public int change(SessionUser actor, Map<String, Map<String, String>> changes, List<String> validate,
                      String reason, Function<String, Integer> lifeFromFile) {
        String why = reason == null ? "" : reason.trim();
        if (why.length() > MAX_REASON_LENGTH) {
            throw new InvalidPortionSettingException("Raison trop longue.", Map.of("reason", "200 caractères au plus."));
        }
        Map<String, Map<String, String>> wanted = changes == null ? Map.of() : changes;
        List<String> toValidate = validate == null ? List.of() : validate;
        if (wanted.isEmpty() && toValidate.isEmpty()) {
            throw new InvalidPortionSettingException("Aucun changement.", Map.of());
        }
        Map<String, String> errors = new LinkedHashMap<>();
        journal.lockForWrite();
        Map<String, Integer> ready = stock.currentStock();
        record Change(PortionConfig portion, String field, String from, String to) {}
        List<Change> clean = new ArrayList<>();
        for (var portionEntry : wanted.entrySet()) {
            String id = portionEntry.getKey();
            PortionConfig p;
            try {
                p = catalog.require(id);
            } catch (UnknownPortionException e) {
                errors.put(id, "Portion inconnue.");
                continue;
            }
            Values now = current(p, ready, lifeFromFile.apply(id));
            Map<String, Integer> next = new LinkedHashMap<>(Map.of(STOCK, now.stock(), EffectiveCatalog.LOW, now.low(),
                    EffectiveCatalog.LOT, now.lot(), EffectiveCatalog.PREP, now.prep()));
            boolean portionOk = true;
            for (var fieldEntry : portionEntry.getValue().entrySet()) {
                Field f = FIELDS.stream().filter(x -> x.key().equals(fieldEntry.getKey())).findFirst().orElse(null);
                String key = id + "." + fieldEntry.getKey();
                if (f == null) {
                    errors.put(key, "Réglage inconnu.");
                    portionOk = false;
                    continue;
                }
                String raw = fieldEntry.getValue() == null ? "" : fieldEntry.getValue().trim();
                if (raw.isEmpty()) {
                    if (!f.optional()) {
                        errors.put(key, "Valeur manquante.");
                        portionOk = false;
                    } else if (now.life() != null) {
                        clean.add(new Change(p, f.key(), String.valueOf(now.life()), ""));
                    }
                    continue;
                }
                if (!raw.matches("\\d{1,4}")) {
                    errors.put(key, "Nombre entier attendu.");
                    portionOk = false;
                    continue;
                }
                int n = Integer.parseInt(raw);
                if (n < f.min() || n > f.max()) {
                    errors.put(key, "Entre " + f.min() + " et " + f.max() + ".");
                    portionOk = false;
                    continue;
                }
                if (f.key().equals(EffectiveCatalog.LIFE)) {
                    Integer before = now.life();
                    if (before == null || before != n) {
                        clean.add(new Change(p, f.key(), before == null ? "" : String.valueOf(before), raw));
                    }
                    continue;
                }
                next.put(f.key(), n);
                if (n != now(now, f.key())) {
                    clean.add(new Change(p, f.key(), String.valueOf(now(now, f.key())), String.valueOf(n)));
                }
            }
            if (portionOk) {
                if (next.get(EffectiveCatalog.LOW) > next.get(EffectiveCatalog.LOT)) {
                    errors.put(id, "Le seuil bas ne peut pas dépasser la taille de lot.");
                } else if (next.get(EffectiveCatalog.LOT) < p.batchCapacity()) {
                    errors.put(id, "La taille de lot ne peut pas être sous la capacité du grill (" + p.batchCapacity()
                            + ").");
                }
            }
        }
        Set<String> known = new java.util.HashSet<>();
        catalog.catalog().forEach(p -> known.add(p.id()));
        for (String id : toValidate) {
            if (!known.contains(id)) {
                errors.put(id, "Portion inconnue.");
            }
        }
        if (!errors.isEmpty()) {
            throw new InvalidPortionSettingException("Valeurs refusées.", errors);
        }
        int written = 0;
        for (Change c : clean) {
            Map<String, Object> payload = actorPayload(actor, why);
            payload.put("portionId", c.portion().id());
            if (c.field().equals(STOCK)) {
                payload.put("from", Integer.parseInt(c.from()));
                payload.put("to", Integer.parseInt(c.to()));
                journal.append(EventTypes.STOCK_ADJUSTED, 1, payload);
            } else {
                payload.put("field", c.field());
                payload.put("from", c.from());
                payload.put("to", c.to());
                journal.append(EventTypes.PORTION_SETTING_CHANGED, 1, payload);
            }
            written++;
        }
        Set<String> touched = new java.util.HashSet<>();
        clean.forEach(c -> touched.add(c.portion().id()));
        for (String id : toValidate) {
            if (!touched.contains(id) && !catalog.validated().contains(id)) {
                Map<String, Object> payload = actorPayload(actor, why);
                payload.put("portionId", id);
                journal.append(EventTypes.PORTION_VALIDATED, 1, payload);
                written++;
            }
        }
        return written;
    }

    private static int now(Values v, String key) {
        return switch (key) {
            case STOCK -> v.stock();
            case EffectiveCatalog.LOW -> v.low();
            case EffectiveCatalog.LOT -> v.lot();
            default -> v.prep();
        };
    }

    private static Map<String, Object> actorPayload(SessionUser user, String why) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("account", user.accountId());
        m.put("role", user.role().id());
        m.put("reason", why);
        return m;
    }
}
