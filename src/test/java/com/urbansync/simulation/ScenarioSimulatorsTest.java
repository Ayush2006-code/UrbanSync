package com.urbansync.simulation;

import com.urbansync.exception.ValidationException;
import com.urbansync.model.ResourceType;
import com.urbansync.model.ScenarioType;
import com.urbansync.simulation.SimulationResult.ResourceNeed;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScenarioSimulatorsTest {

    private final CitySnapshot city = DemoCity.snapshot();
    private final SimulatorRegistry registry = new SimulatorRegistry();

    private SimulationResult run(ScenarioType type, Map<String, Object> params) {
        ScenarioSimulator sim = registry.get(type);
        return sim.simulate(city, ScenarioParameters.parse(params, sim.parameters(), city));
    }

    static Map<String, Object> p(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    static double metric(SimulationResult r, String labelStart, boolean after) {
        return r.metrics().stream().filter(m -> m.label().startsWith(labelStart)).findFirst()
                .map(m -> after ? m.after() : m.before()).orElseThrow(() -> new AssertionError("metric " + labelStart));
    }

    static ResourceNeed need(SimulationResult r, ResourceType t) {
        return r.resourceNeeds().stream().filter(n -> n.type() == t).findFirst().orElseThrow();
    }

    @Test
    void everyScenarioIsRegisteredAndProducesAnExplainedResult() {
        Map<ScenarioType, Map<String, Object>> params = Map.of(
                ScenarioType.ROAD_CLOSURE, p("roadId", 3L),
                ScenarioType.HEAVY_RAIN, p(),
                ScenarioType.MAJOR_FIRE, p("zoneId", 5L),
                ScenarioType.POWER_FAILURE, p("zoneId", 7L),
                ScenarioType.WATER_SHORTAGE, p(),
                ScenarioType.MAJOR_ACCIDENT, p("roadId", 6L));
        for (ScenarioType t : ScenarioType.values()) {
            SimulationResult r = run(t, params.get(t));
            assertEquals(t, r.scenario());
            assertTrue(r.impactScore() >= 0 && r.impactScore() <= 100, t + " score in range");
            assertEquals(RiskLevel.fromScore(r.impactScore()), r.riskLevel());
            assertFalse(r.metrics().isEmpty(), t + " has before/after metrics");
            assertFalse(r.recommendations().isEmpty(), t + " has recommendations");
            assertFalse(r.assumptions().isEmpty(), t + " explains its assumptions");
            assertFalse(r.summary().isBlank());
        }
    }

    @Test
    void simulationsAreDeterministic() {
        for (ScenarioType t : new ScenarioType[]{ScenarioType.HEAVY_RAIN, ScenarioType.WATER_SHORTAGE}) {
            assertEquals(run(t, p()), run(t, p()), t + " gives identical results for identical input");
        }
        assertEquals(run(ScenarioType.ROAD_CLOSURE, p("roadId", 10L)), run(ScenarioType.ROAD_CLOSURE, p("roadId", 10L)));
    }

    @Test
    void roadClosureDivertsTheWholeVolumeToConnectedRoads() {
        SimulationResult r = run(ScenarioType.ROAD_CLOSURE, p("roadId", 3L, "durationHours", 4L));
        assertEquals(4860, metric(r, "Diverted traffic", true), 0.5);
        assertTrue(metric(r, "Average congestion on alternative routes", true)
                > metric(r, "Average congestion on alternative routes", false));
        assertTrue(r.affectedZones().stream().anyMatch(z -> z.zoneId() == 2));
        assertTrue(r.affectedZones().stream().anyMatch(z -> z.zoneId() == 5));
        assertTrue(r.roadImpacts().stream().noneMatch(i -> i.roadId() == 3), "the closed road is not an alternative");
    }

    @Test
    void closingAMinorRoadHasLessImpactThanAMajorArterial() {
        double minor = run(ScenarioType.ROAD_CLOSURE, p("roadId", 15L)).impactScore();
        double major = run(ScenarioType.ROAD_CLOSURE, p("roadId", 3L)).impactScore();
        assertTrue(major > minor, major + " > " + minor);
    }

    @Test
    void closingAnAlreadyClosedRoadIsAValidationError() {
        ValidationException e = assertThrows(ValidationException.class, () -> run(ScenarioType.ROAD_CLOSURE, p("roadId", 16L)));
        assertTrue(e.getFieldErrors().containsKey("roadId"));
    }

    @Test
    void heavierRainCausesHigherImpact() {
        double light = run(ScenarioType.HEAVY_RAIN, p("rainfallMm", 40L, "durationHours", 12L, "zoneId", 1L)).impactScore();
        double heavy = run(ScenarioType.HEAVY_RAIN, p("rainfallMm", 300L, "durationHours", 4L, "zoneId", 1L)).impactScore();
        assertTrue(heavy > light);
    }

    @Test
    void poorDrainageZonesFloodMoreThanWellDrainedOnes() {
        // Harbourfront drainage 35 vs Greenfield drainage 85
        double harbour = run(ScenarioType.HEAVY_RAIN, p("zoneId", 6L)).impactScore();
        double greenfield = run(ScenarioType.HEAVY_RAIN, p("zoneId", 9L)).impactScore();
        assertTrue(harbour > greenfield);
    }

    @Test
    void fireRequirementsScaleWithIntensityAndShowDeficits() {
        SimulationResult small = run(ScenarioType.MAJOR_FIRE, p("zoneId", 1L, "intensity", 1L));
        SimulationResult large = run(ScenarioType.MAJOR_FIRE, p("zoneId", 1L, "intensity", 5L));
        assertEquals(2, need(small, ResourceType.FIRE_ENGINE).required());
        assertEquals(6, need(large, ResourceType.FIRE_ENGINE).required());
        // only 3 fire engines are AVAILABLE in the demo city
        assertEquals(3, need(large, ResourceType.FIRE_ENGINE).available());
        assertEquals(3, need(large, ResourceType.FIRE_ENGINE).deficit());
        assertTrue(large.impactScore() > small.impactScore());
        assertTrue(large.recommendations().stream().anyMatch(s -> s.startsWith("Request mutual aid")));
    }

    @Test
    void powerFailureCountsFacilitiesWithoutBackup() {
        // Sunnyvale South: 5 critical facilities, backup index 40 -> round(5 x 0.6) = 3 without backup
        SimulationResult r = run(ScenarioType.POWER_FAILURE, p("zoneId", 7L, "durationHours", 2L));
        assertEquals(3, metric(r, "Critical facilities without power (start)", true), 0.01);
        // backup lasts 0.4 x 12 = 4.8 h; a 2 h outage stays within it
        assertEquals(3, metric(r, "Critical facilities without power (end)", true), 0.01);
        SimulationResult longer = run(ScenarioType.POWER_FAILURE, p("zoneId", 7L, "durationHours", 10L));
        assertEquals(5, metric(longer, "Critical facilities without power (end)", true), 0.01);
    }

    @Test
    void smallWaterCutIsCoveredByStorage() {
        SimulationResult r = run(ScenarioType.WATER_SHORTAGE, p("supplyReductionPct", 5L, "durationDays", 1L));
        assertEquals(0, metric(r, "Unmet demand", true), 0.001);
        assertEquals(100, metric(r, "Demand met", true), 0.001);
    }

    @Test
    void largeWaterCutLeavesUnmetDemand() {
        SimulationResult r = run(ScenarioType.WATER_SHORTAGE, p("supplyReductionPct", 60L, "durationDays", 10L, "zoneId", 1L));
        // Riverside: 26.5 x 0.6 x 10 = 159 ML deficit - 24 ML stored = 135 ML unmet
        assertEquals(135.0, metric(r, "Unmet demand", true), 0.05);
    }

    @Test
    void accidentValidatesLanesAgainstTheRoad() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> run(ScenarioType.MAJOR_ACCIDENT, p("roadId", 5L, "lanesBlocked", 4L))); // Riverside Drive has 2 lanes
        assertTrue(e.getFieldErrors().containsKey("lanesBlocked"));
        SimulationResult r = run(ScenarioType.MAJOR_ACCIDENT, p("roadId", 8L, "casualties", 12L, "lanesBlocked", 2L));
        assertEquals(6, need(r, ResourceType.AMBULANCE).required());
        assertEquals(3, need(r, ResourceType.POLICE_UNIT).required(), "highway accidents need a third police unit");
        assertTrue(r.resourceNeeds().stream().anyMatch(n -> n.type() == ResourceType.FIRE_ENGINE));
    }

    @Test
    void parametersAreValidatedAgainstTheirSpecs() {
        assertThrows(ValidationException.class, () -> run(ScenarioType.MAJOR_FIRE, p()));                          // zone required
        assertThrows(ValidationException.class, () -> run(ScenarioType.MAJOR_FIRE, p("zoneId", 99L)));             // unknown zone
        assertThrows(ValidationException.class, () -> run(ScenarioType.MAJOR_FIRE, p("zoneId", 1L, "intensity", 9L)));
        assertThrows(ValidationException.class, () -> run(ScenarioType.HEAVY_RAIN, p("rainfallMm", "lots")));
        ScenarioParameters defaults = ScenarioParameters.parse(p(), registry.get(ScenarioType.HEAVY_RAIN).parameters(), city);
        assertEquals(120, defaults.getInt("rainfallMm"));
        assertFalse(defaults.has("zoneId"));
    }
}
