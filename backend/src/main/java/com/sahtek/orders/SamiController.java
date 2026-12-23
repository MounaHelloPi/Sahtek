package com.sahtek.orders;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.PublicAvailability;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.learning.LexiconService;
import com.sahtek.recommendation.SamiContext;
import com.sahtek.recommendation.SamiLearningProperties;
import com.sahtek.recommendation.SamiLlmFallback;
import com.sahtek.recommendation.SamiWordRules;
import com.sahtek.recommendation.SamiParser;
import com.sahtek.recommendation.SamiPortion;
import com.sahtek.recommendation.SamiReply;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chat de Sami (FR-35, FR-37) : lit une phrase et renvoie une proposition. Aucune écriture : le navigateur
 * n'applique la proposition qu'après confirmation du client. Ne révèle jamais le stock (règle 8).
 */
@RestController
@RequestMapping("/api/assistant")
public class SamiController {

    /**
     * @param text     phrase du client
     * @param boxCount nombre de boîtes sur le plateau
     * @param activeBox boîte active (1-based), 0 si aucune
     * @param boxNames noms des boîtes, dans l'ordre
     * @param boxItems ids des portions de chaque boîte, dans l'ordre
     */
    public record SamiRequest(@NotBlank @Size(max = 300) String text,
                              @Min(0) @Max(100) int boxCount,
                              @Min(0) @Max(100) int activeBox,
                              @Size(max = 100) List<@Size(max = 18) String> boxNames,
                              @Size(max = 100) List<@Size(max = 50) List<@Size(max = 40) String>> boxItems) {}

    /**
     * Réponse d'un client à une question de Sami (FR-47) : un vote sur le lexique, jamais une écriture directe.
     *
     * @param word      mot lu par Sami (jamais la phrase entière)
     * @param answer    YES, NO, OTHER (non, c'est {@code chosenPortionId}) ou NONE (aucune des portions {@code offered})
     * @param portionId portion proposée par la question
     * @param boxNames  noms des boîtes du client : jamais appris
     */
    public record AnswerRequest(@NotBlank @Size(max = 60) String word,
                                @jakarta.validation.constraints.NotNull LexiconService.Answer answer,
                                @Size(max = 60) String portionId,
                                @Size(max = 60) String chosenPortionId,
                                @Size(max = 10) List<@Size(max = 60) String> offered,
                                @Size(max = 100) List<@Size(max = 18) String> boxNames) {}

    private final CatalogProperties catalog;
    private final PublicAvailability availability;
    private final com.sahtek.recommendation.SamiProperties limits;
    private final SamiLearningSettings learning;
    private final LexiconService lexicon;
    private final SamiChatLimiter limiter;
    private final SamiLlmFallback fallback;
    private final EventJournal journal;

    public SamiController(CatalogProperties catalog, PublicAvailability availability,
                          com.sahtek.recommendation.SamiProperties limits, SamiLearningSettings learning,
                          LexiconService lexicon, SamiChatLimiter limiter,
                          SamiLlmFallback fallback, EventJournal journal) {
        this.catalog = catalog;
        this.availability = availability;
        this.limits = limits;
        this.learning = learning;
        this.lexicon = lexicon;
        this.limiter = limiter;
        this.fallback = fallback;
        this.journal = journal;
        fallback.onCall(call -> journal.append(EventTypes.SAMI_LLM_CALLED, 1, java.util.Map.of(
                "words", call.words(), "cacheHits", call.cacheHits(), "provider", call.provider(),
                "inputTokens", call.inputTokens(), "outputTokens", call.outputTokens(), "outcome", call.outcome())));
    }

    @PostMapping("/answer")
    public java.util.Map<String, Integer> answer(@Valid @RequestBody AnswerRequest request, HttpServletRequest http) {
        Set<String> ids = catalog.catalog().stream().map(p -> p.id()).collect(Collectors.toSet());
        Set<String> boxTokens = SamiWordRules.boxTokens(request.boxNames());
        int counted = lexicon.answer(http.getSession(true).getId(), request.word(), request.answer(),
                request.portionId(), request.chosenPortionId(), request.offered(), ids, boxTokens);
        return java.util.Map.of("counted", counted);
    }

    @PostMapping("/parse")
    public SamiReply parse(@Valid @RequestBody SamiRequest request, HttpServletRequest http) {
        if (!limiter.tryAcquire(http.getSession(true).getId())) {
            throw new SamiBusyException();
        }
        List<SamiPortion> portions = catalog.catalog().stream()
                .map(p -> new SamiPortion(p.id(), p.name()))
                .toList();
        Set<String> unavailable = availability.current().stream()
                .filter(a -> !a.available())
                .map(PublicAvailability.PortionAvailability::id)
                .collect(Collectors.toSet());
        SamiContext context = new SamiContext(request.boxCount(), request.activeBox(),
                request.boxNames(), request.boxItems());
        String session = http.getSession(true).getId();
        SamiReply reply = new SamiParser(limits, learning.current()).parse(request.text(), portions, unavailable, context, lexicon.activeEntries(),
                fallback.forSession(session, portions));
        SamiReply.Stats stats = reply.stats();
        journal.append(EventTypes.SAMI_PHRASE_INTERPRETED, 1, java.util.Map.of(
                "resolved", stats.resolved(), "toConfirm", stats.toConfirm(), "unresolved", stats.unresolved(),
                "llmWords", stats.llmWords(), "source", stats.llmWords() > 0 ? "LLM" : stats.learnedUsed() ? "LEARNED" : "RULES",
                "lexiconVersion", lexicon.version()));
        return reply;
    }
}
