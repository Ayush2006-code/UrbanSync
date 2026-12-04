package com.urbansync.simulation;

import com.urbansync.exception.NotFoundException;
import com.urbansync.model.ScenarioType;
import com.urbansync.simulation.scenarios.HeavyRainSimulator;
import com.urbansync.simulation.scenarios.MajorAccidentSimulator;
import com.urbansync.simulation.scenarios.MajorFireSimulator;
import com.urbansync.simulation.scenarios.PowerFailureSimulator;
import com.urbansync.simulation.scenarios.RoadClosureSimulator;
import com.urbansync.simulation.scenarios.WaterShortageSimulator;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Maps each {@link ScenarioType} to its simulator implementation. */
public final class SimulatorRegistry {

    private final Map<ScenarioType, ScenarioSimulator> simulators;

    public SimulatorRegistry() {
        this(List.of(new RoadClosureSimulator(), new HeavyRainSimulator(), new MajorFireSimulator(),
                new PowerFailureSimulator(), new WaterShortageSimulator(), new MajorAccidentSimulator()));
    }

    public SimulatorRegistry(Collection<ScenarioSimulator> list) {
        Map<ScenarioType, ScenarioSimulator> map = new EnumMap<>(ScenarioType.class);
        for (ScenarioSimulator sim : list) {
            if (map.put(sim.type(), sim) != null) {
                throw new IllegalArgumentException("Duplicate simulator for " + sim.type());
            }
        }
        for (ScenarioType type : ScenarioType.values()) {
            if (!map.containsKey(type)) {
                throw new IllegalArgumentException("No simulator registered for " + type);
            }
        }
        this.simulators = Collections.unmodifiableMap(map);
    }

    public ScenarioSimulator get(ScenarioType type) {
        ScenarioSimulator sim = simulators.get(type);
        if (sim == null) {
            throw new NotFoundException("Unknown scenario: " + type);
        }
        return sim;
    }

    public Collection<ScenarioSimulator> all() {
        return simulators.values();
    }
}
