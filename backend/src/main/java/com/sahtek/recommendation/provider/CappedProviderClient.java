package com.sahtek.recommendation.provider;

import com.sahtek.recommendation.provider.ProviderException.Kind;
import java.time.Clock;
import java.time.LocalDate;

/**
 * Enveloppe de tout fournisseur externe (ADR 0015, CLAUDE.md) : refuse une demande au-delà du budget
 * d'entrée, et au-delà du plafond quotidien d'appels (tentatives comprises, jour UTC selon l'horloge injectée).
 * Rien n'est envoyé dans ces deux cas.
 */
public final class CappedProviderClient implements ProviderClient {

    /** Approximation tant qu'aucun comptage exact n'est branché : le fournisseur rapporte la vraie consommation. */
    static final int CHARS_PER_TOKEN = 4;

    private final ProviderClient delegate;
    private final int maxInputTokens;
    private final int dailyCallCap;
    private final Clock clock;
    private LocalDate day;
    private int calls;

    public CappedProviderClient(ProviderClient delegate, int maxInputTokens, int dailyCallCap, Clock clock) {
        this.delegate = delegate;
        this.maxInputTokens = maxInputTokens;
        this.dailyCallCap = dailyCallCap;
        this.clock = clock;
    }

    @Override
    public synchronized ProviderResponse complete(ProviderRequest request) {
        int estimated = (request.instructions().length() + request.context().length()) / CHARS_PER_TOKEN + 1;
        if (estimated > maxInputTokens) {
            throw new ProviderException(Kind.BUDGET_EXCEEDED,
                    "Demande de ~" + estimated + " tokens, budget d'entrée de " + maxInputTokens);
        }
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(day)) {
            day = today;
            calls = 0;
        }
        if (calls >= dailyCallCap) {
            throw new ProviderException(Kind.QUOTA, "Plafond quotidien d'appels atteint");
        }
        calls++;
        return delegate.complete(request);
    }

    /** Appels comptés aujourd'hui (tentatives comprises), pour le rapport du simulateur. */
    public synchronized int callsToday() {
        return LocalDate.now(clock).equals(day) ? calls : 0;
    }
}
