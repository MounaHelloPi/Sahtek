package com.sahtek.simulator;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.recommendation.LearnedEntry;
import com.sahtek.recommendation.LexiconPromotionPolicy;
import com.sahtek.recommendation.SamiContext;
import com.sahtek.recommendation.SamiLearningProperties;
import com.sahtek.recommendation.SamiLlmFallback;
import com.sahtek.recommendation.SamiLlmProperties;
import com.sahtek.recommendation.SamiLlmResolver;
import com.sahtek.recommendation.SamiParser;
import com.sahtek.recommendation.SamiPortion;
import com.sahtek.recommendation.SamiProperties;
import com.sahtek.recommendation.SamiReply;
import com.sahtek.recommendation.SamiVocabulary;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Simule des clients fictifs qui écrivent à Sami (ADR 0019, 0023) : même suite de phrases pour chaque variante
 * (même graine), horloge virtuelle, aucune base, aucun réseau. Compare les règles seules, les règles avec la boucle
 * d'apprentissage (questions, votes, promotion relue), et la même boucle avec le repli d'un faux fournisseur.
 */
final class SamiSimulation {

    enum Variant {
        RULES("Règles seules"),
        LEARNING("Règles + apprentissage (questions, votes, relecture)"),
        LEARNING_LLM("Règles + apprentissage + repli LLM (faux fournisseur)");

        final String label;

        Variant(String label) {
            this.label = label;
        }
    }

    /** Une phrase simulée : le mot écrit et la portion visée (vérité terrain connue du seul simulateur). */
    record Phrase(String word, String target, int client) {}

    /** Résultats d'une simulation. Les « quarts » servent à voir si le coût baisse avec l'usage. */
    record Result(int phrases, int withoutQuestion, int afterQuestion, int unresolved, int questions,
                  int correct, int llmCalls, int cacheHits, long inputTokens, long outputTokens,
                  int promoted, int wrongPromoted, int firstQuarterWithoutQuestion, int lastQuarterWithoutQuestion,
                  int firstQuarterPhrases, int llmWordsUsed) {}

    private final CatalogProperties catalog;
    private final SamiProperties limits;
    private final SamiLearningProperties learning;
    private final SamiLlmProperties llm;
    private final SamiSimProperties sim;
    private final int maxInputTokens;
    private final int dailyCallCap;
    private final Instant start;

    SamiSimulation(CatalogProperties catalog, SamiProperties limits, SamiLearningProperties learning,
                   SamiLlmProperties llm, SamiSimProperties sim, int maxInputTokens, int dailyCallCap, Instant start) {
        this.catalog = catalog;
        this.limits = limits;
        this.learning = learning;
        this.llm = llm;
        this.sim = sim;
        this.maxInputTokens = maxInputTokens;
        this.dailyCallCap = dailyCallCap;
        this.start = start;
    }

    private List<SamiPortion> portions() {
        return catalog.catalog().stream().map(p -> new SamiPortion(p.id(), p.name())).toList();
    }

    /** Portions qu'un mot unique désigne sans ambiguïté avec le lexique de base : seules cibles de la simulation. */
    private Map<String, String> targets(SamiParser parser) {
        Map<String, String> out = new LinkedHashMap<>();
        for (SamiPortion p : portions()) {
            for (String token : com.sahtek.recommendation.SamiWordRules.normalizedTokens(p.name())) {
                if (token.length() < 5 || SamiVocabulary.isReserved(token)) {
                    continue;
                }
                SamiReply r = parser.parse("2 boites avec " + token, portions(), Set.of(),
                        new SamiContext(0, 0, List.of(), List.of()));
                boolean exact = r.questions().isEmpty() && r.actions().size() == 1
                        && r.actions().get(0).boxes().get(0).items().size() == 1
                        && r.actions().get(0).boxes().get(0).items().get(0).portionId().equals(p.id());
                if (exact) {
                    out.put(p.id(), token);
                    break;
                }
            }
        }
        return out;
    }

    /** Suite de phrases, déterministe pour une graine : la même pour toutes les variantes. */
    List<Phrase> phrases(long seed) {
        Random rnd = new Random(seed);
        SamiParser plain = new SamiParser(limits, learning);
        Map<String, String> words = targets(plain);
        List<String> ids = new ArrayList<>(words.keySet());
        // Fautes à distance 1 : un lot limité, pour qu'elles se répètent comme de vraies fautes courantes.
        List<Phrase> typoPool = new ArrayList<>();
        for (int i = 0; i < sim.typoPoolSize() * 4 && typoPool.size() < sim.typoPoolSize(); i++) {
            String id = ids.get(rnd.nextInt(ids.size()));
            String typo = typo(words.get(id), rnd);
            boolean known = typoPool.stream().anyMatch(p -> p.word().equals(typo));
            boolean exactAlias = !plain.parse("avec " + typo, portions(), Set.of(),
                    new SamiContext(0, 0, List.of(), List.of())).actions().isEmpty();
            if (!known && !exactAlias && !typo.equals(words.get(id))) {
                typoPool.add(new Phrase(typo, id, 0));
            }
        }
        // Formes éloignées : les consonnes du mot, que la tolérance de faute ne rattrape pas.
        List<Phrase> farPool = new ArrayList<>();
        for (String id : ids) {
            String far = words.get(id).charAt(0) + words.get(id).substring(1).replaceAll("[aeiouy]", "");
            if (far.length() >= 2 && !SamiVocabulary.isReserved(far) && !far.equals(words.get(id))
                    && farPool.stream().noneMatch(p -> p.word().equals(far))) {
                farPool.add(new Phrase(far, id, 0));
            }
        }
        List<Phrase> out = new ArrayList<>();
        for (int i = 0; i < sim.phrasesPerRun(); i++) {
            double x = rnd.nextDouble();
            int client = rnd.nextInt(sim.clients());
            if (x < sim.exactRate() || typoPool.isEmpty() || farPool.isEmpty()) {
                String id = ids.get(rnd.nextInt(ids.size()));
                out.add(new Phrase(words.get(id), id, client));
            } else if (x < sim.exactRate() + sim.typoRate()) {
                Phrase p = typoPool.get(rnd.nextInt(typoPool.size()));
                out.add(new Phrase(p.word(), p.target(), client));
            } else {
                Phrase p = farPool.get(rnd.nextInt(farPool.size()));
                out.add(new Phrase(p.word(), p.target(), client));
            }
        }
        return out;
    }

    private static String typo(String word, Random rnd) {
        int p = 1 + rnd.nextInt(word.length() - 1);
        char c = (char) ('a' + rnd.nextInt(26));
        return switch (rnd.nextInt(3)) {
            case 0 -> word.substring(0, p) + word.substring(p + 1);
            case 1 -> word.substring(0, p) + c + word.substring(p + 1);
            default -> word.substring(0, p) + c + word.substring(p);
        };
    }

    Result run(long seed, Variant variant) {
        List<Phrase> phrases = phrases(seed);
        Random rnd = new Random(seed ^ 0x5A17L);
        SimulationClock clock = new SimulationClock(start);
        SamiParser parser = new SamiParser(limits, learning);
        List<SamiPortion> catalogList = portions();
        Map<String, String> truth = new HashMap<>(); // mot écrit → portion visée
        for (Phrase p : phrases) {
            truth.putIfAbsent(p.word(), p.target());
        }
        // Le faux fournisseur rattache la bonne portion à une part fixe des formes éloignées (hypothèse).
        Map<String, String> fake = new HashMap<>();
        Random llmRnd = new Random(seed ^ 0x11AAL);
        for (Map.Entry<String, String> e : new java.util.TreeMap<>(truth).entrySet()) {
            if (llmRnd.nextDouble() < sim.llmAccuracy()) {
                fake.put(e.getKey(), e.getValue());
            }
        }
        long[] tokens = new long[2];
        int[] llmCounts = new int[2]; // appels, coups de cache
        SamiLlmFallback fallback = variant == Variant.LEARNING_LLM
                ? SamiLlmFallback.withFake(fake, llm, maxInputTokens, dailyCallCap, clock) : null;
        if (fallback != null) {
            fallback.onCall(c -> {
                tokens[0] += c.inputTokens();
                tokens[1] += c.outputTokens();
                llmCounts[0] += c.provider() ? 1 : 0;
                llmCounts[1] += c.cacheHits();
            });
        }

        List<LearnedEntry> lexicon = new ArrayList<>();
        Map<String, Vote> votes = new LinkedHashMap<>(); // « mot|portion »
        Instant lastReview = start;
        Duration step = Duration.ofMinutes(24L * 60 / sim.phrasesPerDay());
        int withoutQuestion = 0, afterQuestion = 0, unresolved = 0, questions = 0, correct = 0, promoted = 0, wrong = 0;
        int firstQ = 0, lastQ = 0, firstN = Math.max(1, phrases.size() / 4), llmWords = 0;

        for (int i = 0; i < phrases.size(); i++) {
            Phrase ph = phrases.get(i);
            clock.set(start.plus(step.multipliedBy(i)));
            if (variant != Variant.RULES && Duration.between(lastReview, clock.instant()).toHours() >= sim.reviewIntervalHours()) {
                lastReview = clock.instant();
                for (Map.Entry<String, Vote> e : votes.entrySet()) {
                    Vote v = e.getValue();
                    if (v.status == 0 && LexiconPromotionPolicy.evaluate(v.asVotes(), clock.instant(), learning.promotion())
                            == LexiconPromotionPolicy.Verdict.READY) {
                        boolean right = truth.getOrDefault(v.word, "").equals(v.portion);
                        v.status = right ? 1 : 2; // l'administrateur relit : accepte ce qui est juste, refuse le reste
                        if (right) {
                            lexicon.add(new LearnedEntry(v.word, v.portion));
                            promoted++;
                        }
                    }
                }
            }
            SamiLlmResolver resolver = fallback == null ? null : fallback.forSession("c" + ph.client(), catalogList);
            SamiReply r = parser.parse("2 boites avec " + ph.word(), catalogList, Set.of(),
                    new SamiContext(0, 0, List.of(), List.of()), variant == Variant.RULES ? List.of() : lexicon, resolver);
            llmWords += r.stats().llmWords();
            String finalPortion = null;
            boolean asked = false;
            if (!r.questions().isEmpty()) {
                asked = true;
                questions++;
                SamiReply.Question q = r.questions().get(0);
                String proposed = q.options().get(0).portionId();
                boolean mistake = rnd.nextDouble() < sim.clientErrorRate();
                boolean yes = proposed.equals(ph.target()) != mistake;
                if (variant != Variant.RULES) {
                    vote(votes, ph.word(), proposed, yes, ph.client(), clock.instant());
                    if (!yes && !mistake) {
                        vote(votes, ph.word(), ph.target(), true, ph.client(), clock.instant());
                    }
                }
                finalPortion = yes ? proposed : (mistake ? null : ph.target());
            } else if (!r.actions().isEmpty()) {
                finalPortion = r.actions().get(0).boxes().get(0).items().get(0).portionId();
            }
            if (finalPortion == null) {
                unresolved++;
            } else if (asked) {
                afterQuestion++;
            } else {
                withoutQuestion++;
                if (i < firstN) firstQ++;
                if (i >= phrases.size() - firstN) lastQ++;
            }
            if (finalPortion != null && finalPortion.equals(ph.target())) {
                correct++;
            }
        }
        for (Vote v : votes.values()) {
            if (v.status == 1 && !truth.getOrDefault(v.word, "").equals(v.portion)) {
                wrong++;
            }
        }
        return new Result(phrases.size(), withoutQuestion, afterQuestion, unresolved, questions, correct,
                llmCounts[0], llmCounts[1], tokens[0], tokens[1], promoted, wrong, firstQ, lastQ, firstN, llmWords);
    }

    private static void vote(Map<String, Vote> votes, String word, String portion, boolean positive, int client, Instant now) {
        Vote v = votes.computeIfAbsent(word + "|" + portion, k -> new Vote(word, portion, now));
        if (v.voters.add(client)) { // un vote par client et par couple
            if (positive) v.pour++; else v.contre++;
            if (positive) v.positiveClients.add(client);
        }
    }

    /** Votes d'un couple (mot, portion), comme la table des candidates. status : 0 ouvert, 1 promu, 2 refusé. */
    private static final class Vote {
        final String word;
        final String portion;
        final Instant first;
        final Set<Integer> voters = new HashSet<>();
        final Set<Integer> positiveClients = new HashSet<>();
        int pour, contre, status;

        Vote(String word, String portion, Instant first) {
            this.word = word;
            this.portion = portion;
            this.first = first;
        }

        LexiconPromotionPolicy.Votes asVotes() {
            return new LexiconPromotionPolicy.Votes(pour, contre, positiveClients.size(), first);
        }
    }
}
