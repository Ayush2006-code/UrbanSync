package com.urbansync.simulation;

import com.urbansync.model.ScenarioType;
import com.urbansync.util.Json;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SnapshotImmutabilityTest {

    @Test
    void runningEveryScenarioLeavesTheSnapshotUnchanged() {
        CitySnapshot city = DemoCity.snapshot();
        String before = describe(city);
        SimulatorRegistry registry = new SimulatorRegistry();
        for (ScenarioType t : ScenarioType.values()) {
            ScenarioSimulator sim = registry.get(t);
            List<Long> targets = t.targetKind() == ScenarioType.TargetKind.ZONE
                    ? city.zones().stream().map(CitySnapshot.ZoneState::id).toList()
                    : city.roads().stream().filter(CitySnapshot.RoadState::isOpen).map(CitySnapshot.RoadState::id).toList();
            for (Long id : targets) {
                sim.simulate(city, ScenarioParameters.parse(Map.of(t.targetParameter(), id), sim.parameters(), city));
            }
        }
        assertEquals(before, describe(city));
    }

    @Test
    void snapshotCollectionsCannotBeModified() {
        CitySnapshot city = DemoCity.snapshot();
        assertThrows(UnsupportedOperationException.class, () -> city.roads().clear());
        assertThrows(UnsupportedOperationException.class, () -> city.zones().remove(0));
        assertThrows(UnsupportedOperationException.class, () -> city.resources().add(null));
    }

    @Test
    void resultsSerialiseToJson() {
        CitySnapshot city = DemoCity.snapshot();
        ScenarioSimulator sim = new SimulatorRegistry().get(ScenarioType.MAJOR_FIRE);
        String json = Json.stringify(sim.simulate(city, ScenarioParameters.parse(Map.of("zoneId", 5L), sim.parameters(), city)));
        assertEquals('{', json.charAt(0));
        com.urbansync.util.JsonParser.parseObject(json); // valid JSON
    }

    private static String describe(CitySnapshot c) {
        return c.zones() + "|" + c.roads() + "|" + c.activeIncidents() + "|" + c.resources() + "|" + c.openComplaints();
    }
}
