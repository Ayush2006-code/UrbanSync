package com.urbansync.simulation;

import com.urbansync.model.ScenarioType;

import java.util.List;

/**
 * A deterministic what-if model for one scenario type.
 *
 * <p>Contract: {@link #simulate} reads only the immutable snapshot, never changes it,
 * never touches the database, and returns the same result for the same inputs. That
 * makes implementations safe to run concurrently (see {@link SweepRunner}).</p>
 */
public interface ScenarioSimulator {

    ScenarioType type();

    String title();

    List<ParameterSpec> parameters();

    SimulationResult simulate(CitySnapshot snapshot, ScenarioParameters parameters);
}
