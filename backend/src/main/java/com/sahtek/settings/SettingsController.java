package com.sahtek.settings;

import com.sahtek.access.AccessInterceptor;
import com.sahtek.access.RequiresRole;
import com.sahtek.access.Role;
import com.sahtek.access.SessionUser;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Paramétrage à chaud et journal des changements du backoffice (ADR 0021). */
@RestController
@RequestMapping("/api")
public class SettingsController {

    public record ChangeRequest(Map<String, String> changes, String reason) {}

    public record ChoiceView(String value, String label) {}

    public record SettingItem(String key, String group, String label, String unit, String hint, String type,
                              String min, String max, String step, List<ChoiceView> choices, String minRole,
                              String minRoleLabel, String warning, String value, String fileValue,
                              boolean differsFromFile, boolean editable) {}

    public record LogEntry(long id, String at, String type, Map<String, Object> details) {}

    private static final int LOG_LIMIT = 200;

    private final SettingsService settings;
    private final EventJournal journal;

    public SettingsController(SettingsService settings, EventJournal journal) {
        this.settings = settings;
        this.journal = journal;
    }

    @GetMapping("/settings")
    @RequiresRole(Role.CUISINE)
    public List<SettingItem> list(@RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        return settings.view(user.role()).stream().map(v -> {
            var d = v.descriptor();
            return new SettingItem(d.key(), d.group(), d.label(), d.unit(), d.hint(), d.type().name(),
                    d.min() == null ? null : d.min().stripTrailingZeros().toPlainString(),
                    d.max() == null ? null : d.max().stripTrailingZeros().toPlainString(),
                    d.step() == null ? null : d.step().stripTrailingZeros().toPlainString(),
                    d.choices().stream().map(c -> new ChoiceView(c.value(), c.label())).toList(),
                    d.minRole().id(), d.minRole().label(), d.warning(), v.value(), v.fileValue(),
                    v.differsFromFile(), v.editable());
        }).toList();
    }

    /** Enregistre un ou plusieurs changements d'un coup, avec une raison facultative. */
    @PutMapping("/settings")
    @RequiresRole(Role.OPERATEUR)
    public Map<String, Object> change(@RequestBody ChangeRequest body,
                                      @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        List<String> applied = settings.change(user, body.changes(), body.reason());
        return Map.of("applied", applied);
    }

    /** Journal des changements : réglages, comptes, connexions et décisions de cuisine, du plus récent au plus ancien. */
    @GetMapping("/admin/journal")
    @RequiresRole(Role.OPERATEUR)
    public List<LogEntry> log() {
        List<JournalEvent> events = new ArrayList<>(journal.readByTypes(List.of(EventTypes.SETTING_CHANGED,
                EventTypes.ACCOUNT_CHANGED, EventTypes.LOGIN_SUCCEEDED, EventTypes.LOGIN_FAILED,
                EventTypes.KITCHEN_MODE_CHANGED, EventTypes.DEMAND_ADJUSTED, EventTypes.PORTION_CLOSED,
                EventTypes.PORTION_REOPENED, EventTypes.STOCK_DISCARDED, EventTypes.BATCH_STARTED,
                EventTypes.DECISION_REASON_ADDED, EventTypes.PORTION_SETTING_CHANGED, EventTypes.STOCK_ADJUSTED,
                EventTypes.PORTION_VALIDATED, EventTypes.CARTE_SAVED)));
        // Un lot lancé n'entre au journal des changements que s'il s'écarte de la proposition du moteur (FR-20).
        events.removeIf(e -> EventTypes.BATCH_STARTED.equals(e.type())
                && (!e.payload().hasNonNull("suggested") || e.payload().get("suggested").asInt()
                == e.payload().get("quantity").asInt()));
        events.sort(Comparator.comparingLong(JournalEvent::id).reversed());
        return events.stream().limit(LOG_LIMIT).map(e -> {
            Map<String, Object> details = new java.util.LinkedHashMap<>();
            // Listes (carte enregistrée : catégories, éléments) : on n'affiche que leur taille, pas leur contenu.
            e.payload().properties().forEach(en -> details.put(en.getKey(),
                    en.getValue().isContainer() ? String.valueOf(en.getValue().size()) : en.getValue().asText()));
            return new LogEntry(e.id(), e.occurredAt().toString(), e.type(), details);
        }).toList();
    }

    @ExceptionHandler(InvalidSettingException.class)
    ResponseEntity<Map<String, Object>> invalid(InvalidSettingException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage(), "errors", e.errors()));
    }
}
