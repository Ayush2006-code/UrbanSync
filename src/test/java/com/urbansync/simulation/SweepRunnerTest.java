package com.urbansync.simulation;

import com.urbansync.exception.ServiceBusyException;
import com.urbansync.model.ScenarioType;
import com.urbansync.simulation.SweepRunner.SweepEntry;
import com.urbansync.simulation.SweepRunner.SweepResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SweepRunnerTest {

    private final CitySnapshot city = DemoCity.snapshot();
    private final SimulatorRegistry registry = new SimulatorRegistry();
    private final ExecutorService pool = SimulationExecutors.newBoundedPool(4);

    @AfterEach
    void shutdown() {
        SimulationExecutors.shutdown(pool, 5);
    }

    private List<Long> zoneIds() {
        return city.zones().stream().map(CitySnapshot.ZoneState::id).toList();
    }

    @Test
    void concurrentSweepMatchesSequentialResults() {
        ScenarioSimulator rain = registry.get(ScenarioType.HEAVY_RAIN);
        Map<String, Object> params = Map.of("rainfallMm", 180L, "durationHours", 6L);
        SweepResult sweep = new SweepRunner(pool, Duration.ofSeconds(10)).run(rain, city, params, zoneIds());

        assertEquals(9, sweep.ranking().size());
        assertTrue(sweep.skipped().isEmpty());
        for (SweepEntry e : sweep.ranking()) {
            double sequential = rain.simulate(city, ScenarioParameters.parse(
                    ScenarioParameters.with(params, "zoneId", e.targetId()), rain.parameters(), city)).impactScore();
            assertEquals(sequential, e.impactScore(), 0.0, e.targetName());
            assertTrue(e.thread().startsWith("urbansync-sim-"), "computed on a pool thread: " + e.thread());
        }
        List<Double> scores = sweep.ranking().stream().map(SweepEntry::impactScore).toList();
        assertEquals(scores.stream().sorted(Comparator.reverseOrder()).toList(), scores, "ranked by impact");
        assertFalse(sweep.workerThreads().isEmpty());
        assertFalse(sweep.baseParameters().containsKey("zoneId"));
    }

    @Test
    void aFailingTargetIsReportedWithoutBreakingTheSweep() {
        ScenarioSimulator closure = registry.get(ScenarioType.ROAD_CLOSURE);
        // Road 16 is already closed: that target fails validation, the others succeed.
        SweepResult sweep = new SweepRunner(pool, Duration.ofSeconds(10)).run(closure, city, Map.of(), List.of(1L, 16L, 3L));
        assertEquals(2, sweep.ranking().size());
        assertEquals(1, sweep.skipped().size());
        assertEquals(16L, sweep.skipped().get(0).targetId());
    }

    @Test
    void unexpectedTaskErrorsAreIsolated() {
        ScenarioSimulator broken = new AbstractScenarioSimulator(ScenarioType.HEAVY_RAIN, "Broken") {
            @Override
            public List<ParameterSpec> parameters() {
                return List.of(ParameterSpec.zone("zoneId", "Zone", true, ""));
            }

            @Override
            protected SimulationResult run(CitySnapshot s, ScenarioParameters p) {
                if (p.getLong("zoneId") == 2) {
                    throw new IllegalStateException("simulated bug");
                }
                return new HeavyRainProxy().simulate(s, ScenarioParameters.parse(Map.of("zoneId", p.getLong("zoneId")),
                        new HeavyRainProxy().parameters(), s));
            }
        };
        SweepResult sweep = new SweepRunner(pool, Duration.ofSeconds(10)).run(broken, city, Map.of(), List.of(1L, 2L, 3L));
        assertEquals(2, sweep.ranking().size());
        assertEquals("Calculation failed", sweep.skipped().get(0).reason());
    }

    @Test
    void rejectedWorkIsReportedAsBusy() {
        ExecutorService stopped = SimulationExecutors.newBoundedPool(1);
        stopped.shutdown();
        assertThrows(ServiceBusyException.class, () -> new SweepRunner(stopped, Duration.ofSeconds(1))
                .run(registry.get(ScenarioType.HEAVY_RAIN), city, Map.of(), zoneIds()));
    }

    @Test
    void poolShutsDownCleanly() {
        ExecutorService p = SimulationExecutors.newBoundedPool(2);
        p.submit(() -> 1);
        SimulationExecutors.shutdown(p, 5);
        assertTrue(p.isShutdown());
        assertTrue(p.isTerminated());
    }

    /** Delegates to the real heavy-rain simulator (used by the failure-isolation test). */
    static final class HeavyRainProxy extends com.urbansync.simulation.scenarios.HeavyRainSimulator {
    }
}
