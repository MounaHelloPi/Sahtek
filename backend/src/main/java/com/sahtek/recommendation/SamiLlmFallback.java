package com.sahtek.recommendation;

import com.sahtek.recommendation.provider.FakeProviderClient;
import com.sahtek.recommendation.provider.ProviderClient;
import com.sahtek.recommendation.provider.ProviderException;
import com.sahtek.recommendation.provider.ProviderProperties;
import com.sahtek.recommendation.provider.ProviderRequest;
import com.sahtek.recommendation.provider.ProviderResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Repli LLM borné de Sami (ADR 0019 § 6, ADR 0023). Seul code qui appelle un {@link ProviderClient} pour Sami
 * (règle 1 de CLAUDE.md : le client LLM reste dans {@code recommendation}).
 *
 * <p>Conditions d'un appel, toutes requises : un fournisseur est configuré (sinon zéro appel) ; la session n'a pas
 * atteint son plafond ; le mot n'est pas déjà en cache ; le plafond quotidien et le budget d'entrée du fournisseur
 * (ADR 0015) ne sont pas dépassés. Le contexte envoyé est réduit au nécessaire : les mots inconnus et le catalogue,
 * jamais la phrase, le stock ni une donnée personnelle. La sortie, d'une ligne par mot, est validée contre le
 * catalogue : une portion inconnue est ignorée. Toute erreur du fournisseur laisse les règles seules (repli).
 */
@Component
public class SamiLlmFallback {

    /** Consigne fixe et courte, en tête de la demande. La version est dans la clé du cache. */
    static final String INSTRUCTIONS = "Tu associes des mots écrits par un client à une portion du catalogue. "
            + "Réponds uniquement par une ligne « mot=identifiant » par mot, ou « mot=aucune » si tu n'es pas sûr. "
            + "Aucune explication.";

    /** Un passage par le repli : ce qui est compté pour le journal et le simulateur, sans aucun texte du client. */
    public record Call(int words, int cacheHits, boolean provider, int inputTokens, int outputTokens, String outcome) {}

    @FunctionalInterface
    public interface Listener {
        void onCall(Call call);
    }

    private static final String NONE_ANSWER = "";
    private static final Duration DAY = Duration.ofHours(24);

    private final ProviderClient client;
    private final boolean enabled;
    private final ProviderInfo info;
    private final SamiLlmProperties props;
    private final Clock clock;
    private final Map<String, Deque<Instant>> sessionCalls = new ConcurrentHashMap<>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final Map<String, CacheEntry> cache;

    private record CacheEntry(String portionId, Instant at) {}

    @org.springframework.beans.factory.annotation.Autowired
    public SamiLlmFallback(ProviderClient client, ProviderProperties provider, SamiLlmProperties props, Clock clock) {
        this(client, provider.kind() != ProviderProperties.Kind.NONE, props, clock,
                new ProviderInfo(provider.kind().name(), provider.kind() != ProviderProperties.Kind.NONE,
                        provider.maxInputTokens(), provider.maxOutputTokens(), provider.dailyCallCap()));
    }

    /** Fournisseur actif et ses plafonds, pour l'écran d'administration (sans clé ni adresse). */
    public record ProviderInfo(String kind, boolean configured, int maxInputTokens, int maxOutputTokens,
                               int dailyCallCap) {}

    public ProviderInfo providerInfo() {
        return info;
    }

    private SamiLlmFallback(ProviderClient client, boolean enabled, SamiLlmProperties props, Clock clock,
                            ProviderInfo info) {
        this.info = info;
        this.client = client;
        this.enabled = enabled;
        this.props = props;
        this.clock = clock;
        int max = props.cacheSize();
        this.cache = java.util.Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, CacheEntry> eldest) {
                return size() > max;
            }
        });
    }

    /**
     * Repli avec un faux fournisseur déterministe, pour le simulateur : il passe par la même cascade, le même cache et
     * les mêmes plafonds que le vrai, sans réseau. Ne dit rien de la qualité d'un vrai modèle.
     */
    public static SamiLlmFallback withFake(Map<String, String> answers, SamiLlmProperties props, int maxInputTokens,
                                           int dailyCallCap, Clock clock) {
        ProviderClient capped = new com.sahtek.recommendation.provider.CappedProviderClient(
                new FakeProviderClient(answers), maxInputTokens, dailyCallCap, clock);
        return new SamiLlmFallback(capped, true, props, clock,
                new ProviderInfo("FAKE", true, maxInputTokens, 0, dailyCallCap));
    }

    public void onCall(Listener listener) {
        listeners.add(listener);
    }

    /** Résolveur pour une session et un catalogue donnés. */
    public SamiLlmResolver forSession(String session, List<SamiPortion> catalog) {
        return new SamiLlmResolver() {
            @Override
            public Map<String, String> resolve(List<String> words) {
                return SamiLlmFallback.this.resolve(session, words, catalog);
            }

            @Override
            public double confidence() {
                return props.confidence();
            }
        };
    }

    Map<String, String> resolve(String session, List<String> words, List<SamiPortion> catalog) {
        if (!enabled || words.isEmpty() || catalog.isEmpty()) {
            return Map.of();
        }
        List<String> wanted = words.stream().limit(props.maxWordsPerCall()).toList();
        String catalogVersion = Integer.toHexString(catalog.hashCode());
        Map<String, String> out = new LinkedHashMap<>();
        List<String> toAsk = new ArrayList<>();
        int hits = 0;
        Instant now = clock.instant();
        for (String w : wanted) {
            CacheEntry hit = cache.get(key(w, catalogVersion));
            if (hit != null && hit.at().plus(props.cacheTtl()).isAfter(now)) {
                hits++;
                if (!hit.portionId().equals(NONE_ANSWER)) {
                    out.put(w, hit.portionId());
                }
            } else {
                toAsk.add(w);
            }
        }
        if (toAsk.isEmpty()) {
            notify(new Call(wanted.size(), hits, false, 0, 0, "CACHE"));
            return out;
        }
        if (!sessionAllows(session, now)) {
            notify(new Call(wanted.size(), hits, false, 0, 0, "SESSION_CAP"));
            return out;
        }
        ProviderResponse response;
        try {
            response = client.complete(request(toAsk, catalog));
        } catch (ProviderException e) {
            notify(new Call(wanted.size(), hits, false, 0, 0, e.kind().name()));
            return out;
        }
        Set<String> ids = catalog.stream().map(SamiPortion::id).collect(Collectors.toSet());
        Map<String, String> answers = parse(response.text(), toAsk, ids);
        answers.forEach((word, id) -> {
            cache.put(key(word, catalogVersion), new CacheEntry(id == null ? NONE_ANSWER : id, now));
            if (id != null) {
                out.put(word, id);
            }
        });
        notify(new Call(wanted.size(), hits, true, response.inputTokens(), response.outputTokens(), "OK"));
        return out;
    }

    private String key(String word, String catalogVersion) {
        return word + "|" + catalogVersion + "|" + props.promptVersion();
    }

    private boolean sessionAllows(String session, Instant now) {
        Deque<Instant> q = sessionCalls.computeIfAbsent(session, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst().isBefore(now.minus(DAY))) {
                q.removeFirst();
            }
            if (q.size() >= props.maxCallsPerSession()) {
                return false;
            }
            q.addLast(now);
            return true;
        }
    }

    /** Demande minimale : catalogue (id=nom) et mots inconnus. Ni phrase, ni stock, ni historique. */
    static ProviderRequest request(List<String> words, List<SamiPortion> catalog) {
        String names = catalog.stream().map(p -> p.id() + "=" + p.name()).collect(Collectors.joining(" ; "));
        return new ProviderRequest(INSTRUCTIONS, "Catalogue : " + names + "\nMots : " + String.join(", ", words));
    }

    /** Lignes « mot=identifiant ». {@code null} = « aucune » ou portion hors catalogue ; un mot absent de la réponse n'est pas retenu. */
    static Map<String, String> parse(String text, List<String> asked, Set<String> catalogIds) {
        Map<String, String> out = new LinkedHashMap<>();
        if (text == null) {
            return out;
        }
        for (String line : text.split("\\R")) {
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String word = SamiText.normalizeWord(line.substring(0, eq));
            String answer = SamiText.normalizeWord(line.substring(eq + 1));
            if (!asked.contains(word) || out.containsKey(word)) {
                continue;
            }
            // Une portion hors catalogue vaut « aucune » : rejetée, et mise en cache pour ne pas repayer le même mot.
            out.put(word, catalogIds.contains(answer) ? answer : null);
        }
        return out;
    }

    /** Contexte tel qu'il serait envoyé, découpé en parties, pour l'écran d'administration. Estimation : 4 caractères par token. */
    public record ContextPreview(String instructions, String catalog, String words, int instructionTokens,
                                 int catalogTokens, int wordsTokens, int promptVersion, boolean providerConfigured) {}

    public ContextPreview preview(List<SamiPortion> catalog, List<String> words) {
        String names = catalog.stream().map(p -> p.id() + "=" + p.name()).collect(Collectors.joining(" ; "));
        String w = String.join(", ", words.stream().limit(props.maxWordsPerCall()).toList());
        return new ContextPreview(INSTRUCTIONS, "Catalogue : " + names, "Mots : " + w, estimate(INSTRUCTIONS),
                estimate("Catalogue : " + names), estimate("Mots : " + w), props.promptVersion(), enabled);
    }

    private static int estimate(String text) {
        return (text.length() + 3) / 4;
    }

    public SamiLlmProperties limits() {
        return props;
    }

    private void notify(Call call) {
        listeners.forEach(l -> l.onCall(call));
    }
}
