package com.urbansync.simulation;

import com.urbansync.model.ScenarioType;
import com.urbansync.simulation.SweepRunner.SweepEntry;
import com.urbansync.simulation.SweepRunner.SweepResult;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * Stand-alone, reproducible demonstration of the multithreaded simulation sweep.
 * Needs no database, no Tomcat and no extra libraries.
 *
 * <p>Run after {@code mvn compile} (Windows):</p>
 * <pre>
 *   java -cp target\classes com.urbansync.simulation.ConcurrencyDemo
 * </pre>
 *
 * <p>It runs a heavy-rain vulnerability sweep over all nine demo zones on a bounded pool
 * of four threads, prints which worker thread evaluated which zone, repeats the work
 * sequentially to show that the results are identical, and shuts the pool down.</p>
 */
public final class ConcurrencyDemo {

    private ConcurrencyDemo() {
    }

    public static void main(String[] args) {
        CitySnapshot city = DemoCity.snapshot();
        SimulatorRegistry registry = new SimulatorRegistry();
        ScenarioSimulator rain = registry.get(ScenarioType.HEAVY_RAIN);
        List<Long> zoneIds = city.zones().stream().map(CitySnapshot.ZoneState::id).toList();
        Map<String, Object> params = Map.of("rainfallMm", 180, "durationHours", 6);

        ExecutorService pool = SimulationExecutors.newBoundedPool(4);
        try {
            System.out.println("== Concurrent sweep: HEAVY_RAIN (180 mm / 6 h) over " + zoneIds.size()
                    + " zones on a 4-thread pool ==");
            SweepResult concurrent = new SweepRunner(pool, Duration.ofSeconds(10)).run(rain, city, params, zoneIds);
            for (SweepEntry e : concurrent.ranking()) {
                System.out.printf("  %-27s impact %5.1f  %-8s  computed by %s%n",
                        e.targetName(), e.impactScore(), e.riskLevel(), e.thread());
            }
            System.out.println("  worker threads used: " + concurrent.workerThreads()
                    + ", elapsed " + concurrent.elapsedMs() + " ms");

            System.out.println("== Same sweep, sequential, on the calling thread ==");
            List<Double> sequential = zoneIds.stream()
                    .map(id -> rain.simulate(city, ScenarioParameters.parse(
                            ScenarioParameters.with(params, "zoneId", id), rain.parameters(), city)))
                    .map(SimulationResult::impactScore)
                    .sorted((a, b) -> Double.compare(b, a))
                    .toList();
            List<Double> concurrentScores = concurrent.ranking().stream().map(SweepEntry::impactScore).toList();
            System.out.println("  sequential scores: " + sequential);
            System.out.println("  identical to concurrent results: " + sequential.equals(concurrentScores));
            System.out.println("  snapshot unchanged (immutable): roads=" + city.roads().size()
                    + ", resources=" + city.resources().size());
        } finally {
            SimulationExecutors.shutdown(pool, 5);
            System.out.println("Pool shut down: " + pool.isShutdown() + ", terminated: " + pool.isTerminated());
        }
    }
}
