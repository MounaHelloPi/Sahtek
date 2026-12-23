package com.sahtek.catalogstock;

import com.sahtek.catalogstock.CatalogProperties.PortionConfig;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Catalogue en vigueur : celui du fichier (valeurs par défaut) avec, par-dessus, les réglages de portion saisis à chaud
 * en cuisine (ADR 0025), rejoués depuis le journal en ajout seul. Les modules qui servent le restaurant (cuisine, caisse,
 * vitrine, moteur) passent par ici ; le simulateur lit {@link CatalogProperties} seul, jamais le journal (règle 5).
 */
@Service
public class EffectiveCatalog {

    public static final String LOW = "low";
    public static final String LOT = "lot";
    public static final String PREP = "prep";
    public static final String LIFE = "life";

    /** Réglages rejoués : champ → valeur par portion, durée max (0 = « réglage général »), portions relues. */
    record Overrides(Map<String, Map<String, Integer>> fields, Map<String, Integer> life, Set<String> validated) {}

    private final CatalogProperties file;
    private final EventJournal journal;
    private volatile String cachedStamp;
    private volatile Overrides cachedOverrides = new Overrides(Map.of(), Map.of(), Set.of());
    private volatile List<PortionConfig> cachedCatalog = List.of();

    public EffectiveCatalog(CatalogProperties file, EventJournal journal) {
        this.file = file;
        this.journal = journal;
    }

    /** Portions avec leurs réglages en vigueur, dans l'ordre du fichier. */
    public List<PortionConfig> catalog() {
        refresh();
        return cachedCatalog;
    }

    public PortionConfig require(String portionId) {
        return catalog().stream().filter(p -> p.id().equals(portionId)).findFirst()
                .orElseThrow(() -> new UnknownPortionException(portionId));
    }

    /** Valeur du fichier, sans les réglages saisis à chaud (pour « Rétablir »). */
    public PortionConfig fileValue(String portionId) {
        return file.require(portionId);
    }

    /**
     * Durée max en vitrine saisie pour cette portion : {@code null} si personne n'y a touché (le fichier fait foi),
     * {@code 0} si la cuisine est revenue au réglage général, sinon le nombre de minutes.
     */
    public Integer lifeOverride(String portionId) {
        refresh();
        return cachedOverrides.life().get(portionId);
    }

    /** Portions dont les valeurs ont été relues par un opérateur (changées ou acceptées telles quelles). */
    public Set<String> validated() {
        refresh();
        return cachedOverrides.validated();
    }

    /** Change dès qu'un réglage de portion change : sert à reconstruire la politique de lancement. */
    public String version() {
        refresh();
        return cachedStamp;
    }

    private void refresh() {
        String stamp = journal.stamp(EventTypes.PORTION_SETTING_CHANGED) + '/' + journal.stamp(EventTypes.PORTION_VALIDATED)
                + '/' + journal.stamp(EventTypes.STOCK_ADJUSTED);
        if (stamp.equals(cachedStamp)) {
            return;
        }
        synchronized (this) {
            if (stamp.equals(cachedStamp)) {
                return;
            }
            Overrides o = replay(journal.readByTypes(List.of(EventTypes.PORTION_SETTING_CHANGED,
                    EventTypes.PORTION_VALIDATED, EventTypes.STOCK_ADJUSTED)));
            cachedCatalog = file.catalog().stream().map(p -> apply(p, o)).toList();
            cachedOverrides = o;
            cachedStamp = stamp;
        }
    }

    static Overrides replay(List<JournalEvent> events) {
        Map<String, Map<String, Integer>> fields = new LinkedHashMap<>();
        Map<String, Integer> life = new LinkedHashMap<>();
        Set<String> validated = new LinkedHashSet<>();
        for (JournalEvent e : events) {
            String id = e.payload().path("portionId").asText();
            if (EventTypes.PORTION_SETTING_CHANGED.equals(e.type())) {
                String field = e.payload().path("field").asText();
                String to = e.payload().path("to").asText();
                if (LIFE.equals(field)) {
                    life.put(id, to.isEmpty() ? 0 : Integer.parseInt(to));
                } else if (!to.isEmpty()) {
                    fields.computeIfAbsent(id, k -> new LinkedHashMap<>()).put(field, Integer.parseInt(to));
                }
            }
            validated.add(id); // un changement de stock ou de réglage vaut relecture
        }
        return new Overrides(fields, life, validated);
    }

    private static PortionConfig apply(PortionConfig p, Overrides o) {
        Map<String, Integer> f = o.fields().get(p.id());
        if (f == null) {
            return p;
        }
        return new PortionConfig(p.id(), p.name(), p.category(), p.price(), p.initialStock(),
                f.getOrDefault(LOW, p.alertThreshold()), p.batchSize(),
                f.getOrDefault(PREP, p.productionDelayMinutes()), p.batchCapacity(), f.getOrDefault(LOT, p.maxBatch()),
                p.minStock(), p.hourlyProfile(), p.unit(), p.quantity(), p.proteinGrams(), p.glycemicIndex());
    }
}
