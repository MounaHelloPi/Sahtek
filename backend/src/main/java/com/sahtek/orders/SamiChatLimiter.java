package com.sahtek.orders;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Compte les messages par session sur 24 h (en mémoire, horloge injectée). Au-delà du plafond : refus, rien n'est lu. */
@Component
public class SamiChatLimiter {

    private static final Duration DAY = Duration.ofHours(24);
    private static final int MAX_SESSIONS = 10_000;

    private final Clock clock;
    private final SamiChatProperties limits;
    private final Map<String, Deque<Instant>> seen = new ConcurrentHashMap<>();

    public SamiChatLimiter(Clock clock, SamiChatProperties limits) {
        this.clock = clock;
        this.limits = limits;
    }

    /** Vrai si ce message est permis (et le compte) ; faux si la session a atteint un plafond. */
    public boolean tryAcquire(String session) {
        Instant now = clock.instant();
        if (seen.size() > MAX_SESSIONS) {
            seen.values().removeIf(q -> q.isEmpty() || q.peekLast().isBefore(now.minus(DAY)));
        }
        Deque<Instant> q = seen.computeIfAbsent(session, k -> new ArrayDeque<>());
        synchronized (q) {
            for (Iterator<Instant> it = q.iterator(); it.hasNext() && it.next().isBefore(now.minus(DAY)); ) {
                it.remove();
            }
            long lastMinute = q.stream().filter(t -> t.isAfter(now.minus(Duration.ofMinutes(1)))).count();
            if (q.size() >= limits.maxMessagesPerDay() || lastMinute >= limits.maxMessagesPerMinute()) {
                return false;
            }
            q.addLast(now);
            return true;
        }
    }
}
