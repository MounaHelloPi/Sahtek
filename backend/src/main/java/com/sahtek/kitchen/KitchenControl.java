package com.sahtek.kitchen;

import com.sahtek.access.AccessDeniedException;
import com.sahtek.access.Role;
import com.sahtek.access.SessionUser;
import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.PortionClosures;
import com.sahtek.catalogstock.PortionClosures.Closure;
import com.sahtek.catalogstock.StockService;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Mode manuel de la cuisine (FR-20) : mode manuel ou assistant, rythme attendu, portions fermées, raison facultative
 * et annulation d'un geste. Tout est écrit dans le journal en ajout seul ; un geste annulé est suivi d'un événement
 * compensatoire, rien ne s'efface (ADR 0002). Les droits par rôle sont vérifiés ici, pas seulement sur les boutons.
 */
@Service
public class KitchenControl {

    public static final String MANUAL = "MANUAL";
    public static final String ASSISTANT = "ASSISTANT";
    public static final int MAX_REASON_LENGTH = 200;

    /** Rythme attendu en vigueur : {@code until} vaut {@code null} à ×1. */
    public record Demand(double multiplier, Instant until) {}

    /** Gestes qu'une raison facultative peut accompagner. */
    private static final Set<String> DECISIONS = Set.of(EventTypes.BATCH_STARTED, EventTypes.STOCK_DISCARDED,
            EventTypes.KITCHEN_MODE_CHANGED, EventTypes.DEMAND_ADJUSTED, EventTypes.PORTION_CLOSED,
            EventTypes.PORTION_REOPENED);

    private final EventJournal journal;
    private final StockService stock;
    private final CatalogProperties catalog;
    private final PortionClosures closures;
    private final KitchenControlProperties props;
    private final Clock clock;

    public KitchenControl(EventJournal journal, StockService stock, CatalogProperties catalog,
                          PortionClosures closures, KitchenControlProperties props, Clock clock) {
        this.journal = journal;
        this.stock = stock;
        this.catalog = catalog;
        this.closures = closures;
        this.props = props;
        this.clock = clock;
    }

    public KitchenControlProperties props() {
        return props;
    }

    /** Mode en vigueur : le dernier événement fait foi, manuel par défaut (pas d'assistant avant la tranche 5). */
    public String mode() {
        List<JournalEvent> all = journal.readByTypes(List.of(EventTypes.KITCHEN_MODE_CHANGED));
        return all.isEmpty() ? MANUAL : all.get(all.size() - 1).payload().get("mode").asText();
    }

    /** Rythme attendu en vigueur ; expiré, il vaut ×1 sans qu'aucun événement ne soit nécessaire (horloge injectée). */
    public Demand demand() {
        List<JournalEvent> all = journal.readByTypes(List.of(EventTypes.DEMAND_ADJUSTED));
        if (all.isEmpty()) {
            return new Demand(1.0, null);
        }
        var p = all.get(all.size() - 1).payload();
        double multiplier = p.get("multiplier").asDouble();
        Instant until = p.hasNonNull("until") && !p.get("until").asText().isEmpty()
                ? Instant.parse(p.get("until").asText()) : null;
        if (multiplier == 1.0 || until == null || !until.isAfter(clock.instant())) {
            return new Demand(1.0, null);
        }
        return new Demand(multiplier, until);
    }

    public Map<String, Closure> closed() {
        return closures.current();
    }

    @Transactional
    public long setMode(SessionUser user, String mode) {
        if (!MANUAL.equals(mode) && !ASSISTANT.equals(mode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mode inconnu : " + mode);
        }
        journal.lockForWrite();
        String previous = mode();
        return journal.append(EventTypes.KITCHEN_MODE_CHANGED, 1, actor(user, Map.of("mode", mode, "previous", previous)));
    }

    /** Corrige le rythme attendu pour {@code minutes} minutes ; ×1 le rétablit tout de suite. */
    @Transactional
    public long setDemand(SessionUser user, double multiplier, int minutes) {
        boolean reset = multiplier == 1.0;
        if (!reset && (multiplier < props.demandMin() || multiplier > props.demandMax())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le rythme doit rester entre ×"
                    + props.demandMin() + " et ×" + props.demandMax() + ".");
        }
        if (!reset && (minutes < 1 || minutes > props.demandMaxMinutes())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La durée doit rester entre 1 et "
                    + props.demandMaxMinutes() + " minutes.");
        }
        journal.lockForWrite();
        Demand previous = demand();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("multiplier", multiplier);
        payload.put("until", reset ? "" : clock.instant().plusSeconds(60L * minutes).toString());
        payload.put("minutes", reset ? 0 : minutes);
        payload.put("previousMultiplier", previous.multiplier());
        payload.put("previousUntil", previous.until() == null ? "" : previous.until().toString());
        return journal.append(EventTypes.DEMAND_ADJUSTED, 1, actor(user, payload));
    }

    /** Ferme la portion en vitrine (le client voit « Bientôt de retour »), éventuellement remplacée par une autre. */
    @Transactional
    public long close(SessionUser user, String portionId, String substituteId) {
        catalog.require(portionId);
        journal.lockForWrite();
        Map<String, Closure> closed = closures.current();
        if (closed.containsKey(portionId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette portion est déjà fermée.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("portionId", portionId);
        if (substituteId != null && !substituteId.isBlank()) {
            catalog.require(substituteId);
            if (substituteId.equals(portionId) || closed.containsKey(substituteId)
                    || stock.currentStock().getOrDefault(substituteId, 0) <= 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "La portion de remplacement doit être différente, ouverte et en vitrine.");
            }
            payload.put("substituteId", substituteId);
        }
        return journal.append(EventTypes.PORTION_CLOSED, 1, actor(user, payload));
    }

    @Transactional
    public long reopen(SessionUser user, String portionId) {
        catalog.require(portionId);
        journal.lockForWrite();
        Closure closure = closures.current().get(portionId);
        if (closure == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette portion n'est pas fermée.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("portionId", portionId);
        payload.put("previousSubstituteId", closure.substituteId() == null ? "" : closure.substituteId());
        return journal.append(EventTypes.PORTION_REOPENED, 1, actor(user, payload));
    }

    /** Ajoute (ou remplace) la raison facultative d'un geste de cuisine. Jamais obligatoire. */
    @Transactional
    public void addReason(SessionUser user, long eventId, String reason) {
        String why = reason == null ? "" : reason.trim();
        if (why.isEmpty() || why.length() > MAX_REASON_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La raison tient en 1 à " + MAX_REASON_LENGTH + " caractères.");
        }
        JournalEvent ev = find(journal.readAll(), eventId);
        if (!DECISIONS.contains(ev.type())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ce geste ne prend pas de raison.");
        }
        journal.append(EventTypes.DECISION_REASON_ADDED, 1, actor(user, Map.of("eventId", eventId, "reason", why)));
    }

    /**
     * Annule un geste dans le délai configuré, par un événement compensatoire. « Prête » ne s'annule que si les
     * portions du lot ne sont pas déjà vendues ni retirées. Un geste ne s'annule qu'une fois.
     */
    @Transactional
    public void undo(SessionUser user, long eventId) {
        journal.lockForWrite();
        List<JournalEvent> all = journal.readAll();
        JournalEvent ev = find(all, eventId);
        if (!ev.occurredAt().plusSeconds(props.undoSeconds()).isAfter(clock.instant())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Trop tard pour annuler ce geste.");
        }
        boolean already = all.stream().anyMatch(e -> e.payload().hasNonNull("undoes")
                && e.payload().get("undoes").asLong() == eventId);
        if (already) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce geste est déjà annulé.");
        }
        var p = ev.payload();
        switch (ev.type()) {
            case EventTypes.BATCH_STARTED -> {
                requireRole(user, Role.CUISINE);
                String batchId = p.get("batchId").asText();
                if (stock.snapshot().openBatches().stream().noneMatch(b -> b.batchId().equals(batchId))) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce lot est déjà prêt.");
                }
                journal.append(EventTypes.BATCH_CANCELLED, 1, actor(user, Map.of("batchId", batchId,
                        "portionId", p.get("portionId").asText(), "undoes", eventId)));
            }
            case EventTypes.BATCH_READY -> {
                requireRole(user, Role.CUISINE);
                String batchId = p.get("batchId").asText();
                int quantity = p.get("quantity").asInt();
                boolean intact = stock.snapshot().bacs().stream()
                        .anyMatch(b -> b.bacId().equals(batchId) && b.remaining() == quantity);
                if (!intact) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Des portions de ce lot sont déjà vendues ou retirées : impossible d'annuler.");
                }
                journal.append(EventTypes.BATCH_REOPENED, 1, actor(user, Map.of("batchId", batchId,
                        "portionId", p.get("portionId").asText(), "undoes", eventId)));
            }
            case EventTypes.STOCK_DISCARDED -> {
                requireRole(user, Role.CUISINE);
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("portionId", p.get("portionId").asText());
                payload.put("quantity", p.get("quantity").asInt());
                if (p.hasNonNull("bacId")) {
                    payload.put("bacId", p.get("bacId").asText());
                }
                payload.put("undoes", eventId);
                journal.append(EventTypes.STOCK_RESTORED, 1, actor(user, payload));
            }
            case EventTypes.PORTION_CLOSED -> {
                requireRole(user, Role.OPERATEUR);
                journal.append(EventTypes.PORTION_REOPENED, 1, actor(user, Map.of("portionId",
                        p.get("portionId").asText(), "previousSubstituteId",
                        p.hasNonNull("substituteId") ? p.get("substituteId").asText() : "", "undoes", eventId)));
            }
            case EventTypes.PORTION_REOPENED -> {
                requireRole(user, Role.OPERATEUR);
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("portionId", p.get("portionId").asText());
                String substitute = p.hasNonNull("previousSubstituteId") ? p.get("previousSubstituteId").asText() : "";
                if (!substitute.isEmpty()) {
                    payload.put("substituteId", substitute);
                }
                payload.put("undoes", eventId);
                journal.append(EventTypes.PORTION_CLOSED, 1, actor(user, payload));
            }
            case EventTypes.KITCHEN_MODE_CHANGED -> {
                requireRole(user, Role.OPERATEUR);
                journal.append(EventTypes.KITCHEN_MODE_CHANGED, 1, actor(user, Map.of("mode",
                        p.get("previous").asText(), "previous", p.get("mode").asText(), "undoes", eventId)));
            }
            case EventTypes.DEMAND_ADJUSTED -> {
                requireRole(user, Role.OPERATEUR);
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("multiplier", p.get("previousMultiplier").asDouble());
                payload.put("until", p.get("previousUntil").asText());
                payload.put("minutes", 0);
                payload.put("previousMultiplier", p.get("multiplier").asDouble());
                payload.put("previousUntil", p.get("until").asText());
                payload.put("undoes", eventId);
                journal.append(EventTypes.DEMAND_ADJUSTED, 1, actor(user, payload));
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ce geste ne s'annule pas.");
        }
    }

    private static void requireRole(SessionUser user, Role required) {
        if (!user.role().atLeast(required)) {
            throw new AccessDeniedException("Ce geste est réservé au rôle " + required.label() + ".");
        }
    }

    private static JournalEvent find(List<JournalEvent> all, long eventId) {
        return all.stream().filter(e -> e.id() == eventId).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Geste inconnu"));
    }

    /** Ajoute qui a fait le geste : compte et rôle, pour le journal (jamais de code ni de secret). */
    static Map<String, Object> actor(SessionUser user, Map<String, ?> payload) {
        Map<String, Object> all = new LinkedHashMap<>(payload);
        all.put("account", user.accountId());
        all.put("role", user.role().id());
        return all;
    }
}
