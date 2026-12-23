package com.sahtek.orders;

import tools.jackson.databind.JsonNode;
import com.sahtek.access.AccessInterceptor;
import com.sahtek.access.RequiresRole;
import com.sahtek.access.Role;
import com.sahtek.access.SessionUser;
import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import com.sahtek.learning.LexiconService;
import com.sahtek.recommendation.SamiExplainer;
import com.sahtek.recommendation.SamiLlmFallback;
import com.sahtek.recommendation.SamiPortion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Backoffice d'entraînement de Sami : réservé à l'administrateur (contrôle côté serveur). Lecture seule, sauf la
 * correction d'un mot appris. Les chiffres viennent du journal (règle 5) : compteurs seulement, jamais un texte de
 * client (ADR 0019). L'essai d'une phrase est à blanc : ni vote, ni journal, ni limite de chat, ni appel au fournisseur.
 */
@RestController
@RequestMapping("/api/admin/sami/training")
@RequiresRole(Role.ADMIN)
public class SamiTrainingController {

    public record ExplainRequest(@NotBlank @Size(max = 300) String text) {}

    public record CorrectRequest(@NotBlank @Size(max = 60) String word, @NotBlank @Size(max = 60) String oldPortionId,
                                 @NotBlank @Size(max = 60) String newPortionId) {}

    private final CatalogProperties catalog;
    private final LexiconService lexicon;
    private final SamiLearningSettings learning;
    private final SamiLlmFallback fallback;
    private final EventJournal journal;
    private final Clock clock;

    public SamiTrainingController(CatalogProperties catalog, LexiconService lexicon, SamiLearningSettings learning,
                                  SamiLlmFallback fallback, EventJournal journal, Clock clock) {
        this.catalog = catalog;
        this.lexicon = lexicon;
        this.learning = learning;
        this.fallback = fallback;
        this.journal = journal;
        this.clock = clock;
    }

    private List<SamiPortion> portions() {
        return catalog.catalog().stream().map(p -> new SamiPortion(p.id(), p.name())).toList();
    }

    // ---------------------------------------------------------------- mots darija

    public record Dictionary(List<SamiExplainer.Entry> base, List<Learned> learned) {}

    public record Learned(String word, String portionId, String portionName, long version, String reviewer, Instant reviewedAt) {}

    @GetMapping("/dictionary")
    public Dictionary dictionary() {
        Map<String, String> names = portions().stream().collect(Collectors.toMap(SamiPortion::id, SamiPortion::name));
        List<Learned> learned = lexicon.activeEntryDetails().stream()
                .map(e -> new Learned(e.word(), e.portionId(), names.getOrDefault(e.portionId(), e.portionId()),
                        e.version(), e.reviewer(), e.reviewedAt()))
                .toList();
        return new Dictionary(SamiExplainer.baseEntries(portions()), learned);
    }

    @PostMapping("/correct")
    public Map<String, String> correct(@Valid @RequestBody CorrectRequest r,
                                       @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser actor) {
        Set<String> ids = portions().stream().map(SamiPortion::id).collect(Collectors.toSet());
        lexicon.correct(actor.accountId(), r.word(), r.oldPortionId(), r.newPortionId(), ids);
        return Map.of("done", "correct");
    }

    @PostMapping("/explain")
    public SamiExplainer.Result explain(@Valid @RequestBody ExplainRequest r) {
        return new SamiExplainer(learning.current()).explain(r.text(), portions(), lexicon.activeEntries());
    }

    // ---------------------------------------------------------------- contexte

    public record ContextView(SamiLlmFallback.ContextPreview preview, int totalTokens, int maxInputTokens,
                              String providerKind) {}

    @GetMapping("/context")
    public ContextView context() {
        SamiLlmFallback.ContextPreview p = fallback.preview(portions(), List.of());
        return new ContextView(p, p.instructionTokens() + p.catalogTokens() + p.wordsTokens(),
                fallback.providerInfo().maxInputTokens(), fallback.providerInfo().kind());
    }

    // ---------------------------------------------------------------- consommation et étapes

    public record Day(String day, int calls, long inputTokens, long outputTokens, int cacheHits, int phrases) {}

    public record Consumption(String providerKind, boolean providerConfigured, int days, int calls, long inputTokens,
                              long outputTokens, int cacheHits, int words, int refusedBySession, int errors,
                              int callsToday, int dailyCallCap, int maxInputTokens, int maxOutputTokens,
                              int maxCallsPerSession, int maxWordsPerCall, int cacheSize, String cacheTtl,
                              Map<String, Integer> outcomes, List<Day> perDay, List<Recent> recent) {}

    public record Recent(Instant at, int words, int cacheHits, boolean provider, int inputTokens, int outputTokens,
                         String outcome) {}

    @GetMapping("/consumption")
    public Consumption consumption(@RequestParam(defaultValue = "7") int days) {
        int d = Math.max(1, Math.min(days, 30));
        Instant now = clock.instant();
        Instant since = now.minusSeconds(d * 86_400L);
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        TreeMap<String, long[]> perDay = new TreeMap<>(); // appels, entrée, sortie, cache, phrases
        for (int i = d - 1; i >= 0; i--) {
            perDay.put(today.minusDays(i).toString(), new long[5]);
        }
        Map<String, Integer> outcomes = new LinkedHashMap<>();
        int calls = 0, cache = 0, words = 0, refused = 0, errors = 0, callsToday = 0;
        long in = 0, out = 0;
        List<Recent> recent = new java.util.ArrayList<>();
        for (JournalEvent e : journal.readByTypes(List.of(EventTypes.SAMI_LLM_CALLED, EventTypes.SAMI_PHRASE_INTERPRETED))) {
            if (e.occurredAt().isBefore(since)) {
                continue;
            }
            long[] row = perDay.get(LocalDate.ofInstant(e.occurredAt(), ZoneOffset.UTC).toString());
            if (e.type().equals(EventTypes.SAMI_PHRASE_INTERPRETED)) {
                if (row != null) {
                    row[4]++;
                }
                continue;
            }
            JsonNode p = e.payload();
            String outcome = p.path("outcome").asText();
            outcomes.merge(outcome, 1, Integer::sum);
            words += p.path("words").asInt();
            cache += p.path("cacheHits").asInt();
            if (p.path("provider").asBoolean()) {
                calls++;
                in += p.path("inputTokens").asInt();
                out += p.path("outputTokens").asInt();
                if (LocalDate.ofInstant(e.occurredAt(), ZoneOffset.UTC).equals(today)) {
                    callsToday++;
                }
            } else if (outcome.equals("SESSION_CAP")) {
                refused++;
            } else if (!outcome.equals("CACHE")) {
                errors++;
            }
            if (row != null) {
                row[0] += p.path("provider").asBoolean() ? 1 : 0;
                row[1] += p.path("inputTokens").asInt();
                row[2] += p.path("outputTokens").asInt();
                row[3] += p.path("cacheHits").asInt();
            }
            recent.add(new Recent(e.occurredAt(), p.path("words").asInt(), p.path("cacheHits").asInt(),
                    p.path("provider").asBoolean(), p.path("inputTokens").asInt(), p.path("outputTokens").asInt(), outcome));
        }
        List<Day> rows = perDay.entrySet().stream().map(en -> new Day(en.getKey(), (int) en.getValue()[0],
                en.getValue()[1], en.getValue()[2], (int) en.getValue()[3], (int) en.getValue()[4])).toList();
        java.util.Collections.reverse(recent);
        var lim = fallback.limits();
        return new Consumption(fallback.providerInfo().kind(), fallback.providerInfo().configured(), d, calls, in, out,
                cache, words, refused, errors, callsToday, fallback.providerInfo().dailyCallCap(), fallback.providerInfo().maxInputTokens(),
                fallback.providerInfo().maxOutputTokens(), lim.maxCallsPerSession(), lim.maxWordsPerCall(), lim.cacheSize(),
                lim.cacheTtl().toString(), outcomes, rows, recent.stream().limit(10).toList());
    }

    public record Steps(int days, int phrases, int resolved, int toConfirm, int unresolved, int llmWords,
                        Map<String, Integer> bySource, Map<String, Integer> answers, int learnedEntries,
                        boolean providerConfigured, Map<String, Integer> llmOutcomes) {}

    @GetMapping("/steps")
    public Steps steps(@RequestParam(defaultValue = "7") int days) {
        int d = Math.max(1, Math.min(days, 30));
        Instant since = clock.instant().minusSeconds(d * 86_400L);
        int phrases = 0, resolved = 0, toConfirm = 0, unresolved = 0, llmWords = 0;
        Map<String, Integer> bySource = new LinkedHashMap<>();
        Map<String, Integer> answers = new LinkedHashMap<>();
        Map<String, Integer> llm = new LinkedHashMap<>();
        for (JournalEvent e : journal.readByTypes(List.of(EventTypes.SAMI_PHRASE_INTERPRETED,
                EventTypes.SAMI_QUESTION_ANSWERED, EventTypes.SAMI_LLM_CALLED))) {
            if (e.occurredAt().isBefore(since)) {
                continue;
            }
            JsonNode p = e.payload();
            switch (e.type()) {
                case EventTypes.SAMI_PHRASE_INTERPRETED -> {
                    phrases++;
                    resolved += p.path("resolved").asInt();
                    toConfirm += p.path("toConfirm").asInt();
                    unresolved += p.path("unresolved").asInt();
                    llmWords += p.path("llmWords").asInt();
                    bySource.merge(p.path("source").asText(), 1, Integer::sum);
                }
                case EventTypes.SAMI_QUESTION_ANSWERED -> answers.merge(p.path("answer").asText(), 1, Integer::sum);
                default -> llm.merge(p.path("outcome").asText(), 1, Integer::sum);
            }
        }
        return new Steps(d, phrases, resolved, toConfirm, unresolved, llmWords, bySource, answers,
                lexicon.activeEntryDetails().size(), fallback.providerInfo().configured(), llm);
    }
}
