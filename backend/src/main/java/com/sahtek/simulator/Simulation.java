package com.sahtek.simulator;

import com.sahtek.catalogstock.CatalogProperties.PortionConfig;
import com.sahtek.engine.AlertRule;
import com.sahtek.catalogstock.PortionPlans;
import com.sahtek.engine.LaunchInput;
import com.sahtek.engine.LaunchPolicy;
import com.sahtek.engine.LinearTrendDemand;
import com.sahtek.engine.RateLaunchPolicy;
import com.sahtek.engine.Sale;
import com.sahtek.engine.TrendLaunchPolicy;
import com.sahtek.recommendation.AssistantRecommender;
import com.sahtek.recommendation.Proposal;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Une simulation reproductible : même graine et même scénario donnent exactement les mêmes métriques (NFR-5). */
public final class Simulation {

    private static final class PortionState {
        final PortionConfig config;
        int ready;
        boolean inRupture;
        final boolean sold;       // le scénario vend cette portion : seule elle compte pour le gaspillage
        final boolean onGrill;
        final int maxQuality;
        final java.util.ArrayDeque<int[]> showcase = new java.util.ArrayDeque<>(); // {minute de mise en vitrine, quantité}, le plus ancien d'abord
        final List<int[]> pending = new ArrayList<>(); // {minute de disponibilité, quantité} ; en file au grill comprises
        final List<Sale> sales = new ArrayList<>();

        PortionState(PortionConfig config, Scenario scenario) {
            this.config = config;
            this.ready = config.initialStock();
            var sim = scenario.simulator();
            this.sold = sim.popularity().getOrDefault(config.id(), 0.0) > 0;
            this.onGrill = sim.grillPortions() != null && sim.grillPortions().contains(config.id());
            this.maxQuality = scenario.quality().maxFor(config.id());
            if (ready > 0) {
                showcase.add(new int[] {0, ready});
            }
        }

        /** Vend une portion, la plus ancienne d'abord. */
        void sellOne() {
            int[] oldest = showcase.peekFirst();
            if (--oldest[1] == 0) {
                showcase.pollFirst();
            }
            ready--;
        }

        /**
         * Jette les portions dont la durée de qualité est dépassée ; renvoie leur nombre. Seules les portions vendues
         * par le scénario sont concernées : les autres ne servent qu'à garder le catalogue complet, sans demande.
         */
        int discardExpired(int minute) {
            if (!sold) {
                return 0;
            }
            int thrown = 0;
            while (!showcase.isEmpty() && minute - showcase.peekFirst()[0] >= maxQuality) {
                thrown += showcase.pollFirst()[1];
            }
            ready -= thrown;
            return thrown;
        }

        int pendingQuantity() {
            return pending.stream().mapToInt(b -> b[1]).sum();
        }
    }

    private Simulation() {}

    public static Metrics run(Scenario scenario, Mode mode, long seed) {
        var sim = scenario.simulator();
        var clock = new SimulationClock(sim.serviceStart());
        var random = new Random(seed);
        List<PortionState> portions = scenario.catalog().catalog().stream().map(c -> new PortionState(c, scenario)).toList();
        double[] cumulative = cumulativeWeights(portions, sim);

        int demanded = 0, sold = 0, unmet = 0, ruptureEvents = 0, ruptureMinutes = 0, batches = 0, produced = 0;
        int wasteExpired = 0, grillWait = 0, delayedBatches = 0, maxGrillWait = 0;
        int grillLimit = Math.max(0, sim.grillMaxConcurrentBatches());
        int[] grillFreeAt = new int[grillLimit];
        long stockMinutes = 0;
        LaunchPolicy policy = policyFor(mode, scenario);

        for (int minute = 0; minute < sim.durationMinutes(); minute++) {
            clock.set(sim.serviceStart().plus(Duration.ofMinutes(minute)));

            for (PortionState p : portions) {
                final int now = minute;
                p.pending.removeIf(b -> {
                    if (b[0] <= now) {
                        p.ready += b[1];
                        p.showcase.addLast(new int[] {now, b[1]});
                        return true;
                    }
                    return false;
                });
            }

            for (PortionState p : portions) {
                int thrown = p.discardExpired(minute);
                wasteExpired += thrown;
            }

            int orders = poisson(random, sim.ordersPerHourAt(minute) / 60.0);
            for (int o = 0; o < orders * sim.itemsPerOrder(); o++) {
                PortionState p = portions.get(pick(random, cumulative));
                demanded++;
                if (p.ready > 0) {
                    p.sellOne();
                    sold++;
                    p.sales.add(new Sale(clock.instant(), 1));
                } else {
                    unmet++;
                }
            }

            for (PortionState p : portions) {
                if (p.ready == 0) {
                    ruptureMinutes++;
                    if (!p.inRupture) {
                        ruptureEvents++;
                    }
                }
                p.inRupture = p.ready == 0;

                stockMinutes += p.ready;
                int quantity = decideBatch(mode, policy, p, clock, sim.serviceStart());
                if (quantity > 0) {
                    int eligible = minute + sim.kitchenReactionMinutes();
                    int start = eligible;
                    if (p.onGrill && grillLimit > 0) {
                        int slot = 0;
                        for (int i = 1; i < grillLimit; i++) {
                            if (grillFreeAt[i] < grillFreeAt[slot]) slot = i;
                        }
                        start = Math.max(eligible, grillFreeAt[slot]);
                        grillFreeAt[slot] = start + p.config.productionDelayMinutes();
                    }
                    int wait = start - eligible;
                    grillWait += wait;
                    maxGrillWait = Math.max(maxGrillWait, wait);
                    if (wait > 0) delayedBatches++;
                    p.pending.add(new int[] {start + p.config.productionDelayMinutes(), quantity});
                    batches++;
                    produced += quantity;
                }
            }
        }
        int surplus = portions.stream().mapToInt(p -> p.ready).sum();
        int leftover = portions.stream().filter(p -> p.sold).mapToInt(p -> p.ready).sum();
        return new Metrics(mode, seed, demanded, sold, unmet, ruptureEvents, ruptureMinutes, batches, produced, surplus,
                (double) stockMinutes / sim.durationMinutes(), wasteExpired, leftover, grillWait, delayedBatches,
                maxGrillWait);
    }

    private static LaunchPolicy policyFor(Mode mode, Scenario scenario) {
        return switch (mode) {
            case BASELINE -> null;
            case ENGINE -> new RateLaunchPolicy(scenario.engine(), PortionPlans.rate(scenario.catalog()));
            case ENGINE_TREND -> new TrendLaunchPolicy(scenario.trend(), PortionPlans.trend(scenario.catalog()),
                    new LinearTrendDemand(scenario.trend().slopeWeight()));
            case ENGINE_ASSISTANT -> {
                var assistant = new AssistantRecommender(scenario.assistant(), scenario.trend(),
                        PortionPlans.trend(scenario.catalog()), new LinearTrendDemand(scenario.trend().slopeWeight()));
                yield in -> assistant.propose(in).map(Proposal::launch);
            }
        };
    }

    /** Taille du lot à lancer maintenant, 0 si la cuisine n'a rien à lancer. Pas de 2e alerte tant qu'un lot couvre. */
    private static int decideBatch(Mode mode, LaunchPolicy policy, PortionState p, Clock clock,
                                   java.time.Instant serviceStart) {
        int pending = p.pendingQuantity();
        if (mode == Mode.BASELINE) {
            return pending == 0 && AlertRule.evaluate(p.ready, p.config.alertThreshold()).isPresent()
                    ? p.config.batchSize() : 0;
        }
        var input = new LaunchInput(p.config.id(), p.ready, pending, p.sales, clock.instant(), serviceStart);
        return policy.decide(input).map(l -> l.quantity()).orElse(0);
    }

    private static double[] cumulativeWeights(List<PortionState> portions, SimulatorProperties sim) {
        double total = 0;
        double[] cumulative = new double[portions.size()];
        for (int i = 0; i < portions.size(); i++) {
            Double weight = sim.popularity().get(portions.get(i).config.id());
            if (weight == null || weight < 0) {
                throw new IllegalArgumentException("Popularité manquante ou négative : " + portions.get(i).config.id());
            }
            total += weight;
            cumulative[i] = total;
        }
        if (total <= 0) {
            throw new IllegalArgumentException("La somme des popularités doit être positive");
        }
        for (int i = 0; i < cumulative.length; i++) {
            cumulative[i] /= total;
        }
        return cumulative;
    }

    private static int pick(Random random, double[] cumulative) {
        double u = random.nextDouble();
        for (int i = 0; i < cumulative.length; i++) {
            if (u < cumulative[i]) {
                return i;
            }
        }
        return cumulative.length - 1;
    }

    /** Loi de Poisson (méthode de Knuth), adaptée aux taux faibles par minute. */
    static int poisson(Random random, double lambda) {
        if (lambda <= 0) {
            return 0;
        }
        double limit = Math.exp(-lambda);
        double product = 1;
        int k = 0;
        do {
            k++;
            product *= random.nextDouble();
        } while (product > limit);
        return k - 1;
    }
}
