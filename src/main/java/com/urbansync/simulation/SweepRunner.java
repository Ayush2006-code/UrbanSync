package com.urbansync.simulation;

import com.urbansync.exception.ServiceBusyException;
import com.urbansync.exception.UrbanSyncException;
import com.urbansync.model.ScenarioType;
import com.urbansync.util.JsonSerializable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs one scenario against many targets (every zone, or every open road) concurrently
 * and ranks the targets by impact — a "vulnerability sweep".
 *
 * <p>Why concurrency is safe here: every task reads the same immutable {@link CitySnapshot}
 * and builds its own private {@link TrafficModel}; tasks share no mutable state and
 * write nothing to the database. Results are collected through {@link Future}s on the
 * calling thread. A task failure or timeout affects only that target.</p>
 */
public final class SweepRunner {

    private static final Logger LOG = Logger.getLogger(SweepRunner.class.getName());

    private final ExecutorService executor;
    private final Duration timeout;

    public SweepRunner(ExecutorService executor, Duration timeout) {
        this.executor = executor;
        this.timeout = timeout;
    }

    /** One ranked target. {@code thread} records which worker computed it (for the demonstration). */
    public record SweepEntry(long targetId, String targetName, double impactScore, RiskLevel riskLevel,
                             String summary, String thread) {
    }

    public record SkippedTarget(long targetId, String reason) {
    }

    public record SweepResult(ScenarioType scenario, String targetKind, List<SweepEntry> ranking,
                              List<SkippedTarget> skipped, List<String> workerThreads, long elapsedMs,
                              Map<String, Object> baseParameters) implements JsonSerializable {

        public SweepResult {
            ranking = List.copyOf(ranking);
            skipped = List.copyOf(skipped);
            workerThreads = List.copyOf(workerThreads);
            baseParameters = Map.copyOf(baseParameters);
        }

        public double topImpact() {
            return ranking.isEmpty() ? 0 : ranking.get(0).impactScore();
        }

        @Override
        public Map<String, Object> toJson() {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("scenario", scenario);
            json.put("targetKind", targetKind);
            json.put("ranking", ranking);
            json.put("skipped", skipped);
            json.put("workerThreads", workerThreads);
            json.put("elapsedMs", elapsedMs);
            json.put("baseParameters", new LinkedHashMap<>(baseParameters));
            json.put("disclaimer", SimulationResult.DISCLAIMER);
            return json;
        }
    }

    public SweepResult run(ScenarioSimulator simulator, CitySnapshot snapshot, Map<String, ?> baseParameters,
                           List<Long> targetIds) {
        String targetParam = simulator.type().targetParameter();
        long start = System.nanoTime();

        List<Callable<SweepEntry>> tasks = new ArrayList<>();
        for (Long targetId : targetIds) {
            tasks.add(() -> {
                Map<String, Object> raw = ScenarioParameters.with(baseParameters, targetParam, targetId);
                ScenarioParameters params = ScenarioParameters.parse(raw, simulator.parameters(), snapshot);
                SimulationResult r = simulator.simulate(snapshot, params);
                return new SweepEntry(targetId, r.targetName(), r.impactScore(), r.riskLevel(), r.summary(),
                        Thread.currentThread().getName());
            });
        }

        List<Future<SweepEntry>> futures;
        try {
            futures = executor.invokeAll(tasks, timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            throw new ServiceBusyException("The simulation engine is busy. Please try again in a moment.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceBusyException("The simulation was interrupted.", e);
        }

        List<SweepEntry> ranking = new ArrayList<>();
        List<SkippedTarget> skipped = new ArrayList<>();
        for (int i = 0; i < futures.size(); i++) {
            long targetId = targetIds.get(i);
            Future<SweepEntry> future = futures.get(i);
            try {
                ranking.add(future.get());
            } catch (CancellationException e) {
                skipped.add(new SkippedTarget(targetId, "Timed out"));
            } catch (ExecutionException e) {
                Throwable cause = e.getCause();
                if (cause instanceof UrbanSyncException ue) {
                    skipped.add(new SkippedTarget(targetId, ue.getMessage()));
                } else {
                    LOG.log(Level.SEVERE, "Sweep task failed for target " + targetId, cause);
                    skipped.add(new SkippedTarget(targetId, "Calculation failed"));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                skipped.add(new SkippedTarget(targetId, "Interrupted"));
            }
        }
        ranking.sort(Comparator.comparingDouble(SweepEntry::impactScore).reversed()
                .thenComparing(SweepEntry::targetName));
        List<String> threads = new ArrayList<>(new TreeSet<>(ranking.stream().map(SweepEntry::thread).toList()));
        long elapsed = (System.nanoTime() - start) / 1_000_000;

        Map<String, Object> base = new LinkedHashMap<>();
        if (baseParameters != null) {
            baseParameters.forEach((k, v) -> {
                if (v != null && !k.equals(targetParam)) {
                    base.put(k, v);
                }
            });
        }
        return new SweepResult(simulator.type(), simulator.type().targetKind().name(), ranking, skipped, threads,
                elapsed, base);
    }
}
