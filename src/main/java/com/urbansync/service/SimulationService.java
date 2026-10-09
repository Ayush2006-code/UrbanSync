package com.urbansync.service;

import com.urbansync.analytics.ZoneGeometry;
import com.urbansync.dao.ComplaintDao;
import com.urbansync.dao.IncidentDao;
import com.urbansync.dao.ResourceDao;
import com.urbansync.dao.RoadDao;
import com.urbansync.dao.ScenarioDao;
import com.urbansync.dao.ScenarioDao.StoredRun;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.ZoneDao;
import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.exception.ConflictException;
import com.urbansync.exception.NotFoundException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.Records.ScenarioDefinition;
import com.urbansync.model.Records.ScenarioRunSummary;
import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ScenarioType;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;
import com.urbansync.simulation.CitySnapshot;
import com.urbansync.simulation.CitySnapshot.IncidentState;
import com.urbansync.simulation.CitySnapshot.ResourceState;
import com.urbansync.simulation.CitySnapshot.RoadState;
import com.urbansync.simulation.CitySnapshot.ZoneState;
import com.urbansync.simulation.ScenarioParameters;
import com.urbansync.simulation.ScenarioSimulator;
import com.urbansync.simulation.SimulationResult;
import com.urbansync.simulation.SimulatorRegistry;
import com.urbansync.simulation.SweepRunner;
import com.urbansync.simulation.SweepRunner.SweepResult;
import com.urbansync.util.Json;
import com.urbansync.util.JsonParser;
import com.urbansync.util.Strings;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs hypothetical scenarios. The city state is read on a READ-ONLY connection into an
 * immutable {@link CitySnapshot}; the only rows ever written are the run record in
 * {@code scenario_runs} and an audit entry. Operational tables are never modified.
 */
public class SimulationService {

    private final SimulatorRegistry registry;
    private final SweepRunner sweepRunner;
    private final ScenarioDao scenarios;
    private final ZoneDao zones;
    private final RoadDao roads;
    private final IncidentDao incidents;
    private final ResourceDao resources;
    private final ComplaintDao complaints;
    private final SettingsService settings;
    private final ActivityService activity;
    private final TransactionManager tx;
    private final Clock clock;

    public SimulationService(SimulatorRegistry registry, SweepRunner sweepRunner, ScenarioDao scenarios, ZoneDao zones,
                             RoadDao roads, IncidentDao incidents, ResourceDao resources, ComplaintDao complaints,
                             SettingsService settings, ActivityService activity, TransactionManager tx, Clock clock) {
        this.registry = registry;
        this.sweepRunner = sweepRunner;
        this.scenarios = scenarios;
        this.zones = zones;
        this.roads = roads;
        this.incidents = incidents;
        this.resources = resources;
        this.complaints = complaints;
        this.settings = settings;
        this.activity = activity;
        this.tx = tx;
        this.clock = clock;
    }

    /** Scenario catalogue: stored metadata merged with each simulator's parameter specs. */
    public List<Map<String, Object>> definitions(SessionUser user) {
        AccessPolicy.require(user, Permission.SIMULATION_VIEW);
        List<ScenarioDefinition> defs = tx.read(scenarios::definitions);
        List<Map<String, Object>> list = new ArrayList<>();
        for (ScenarioDefinition d : defs) {
            ScenarioType type;
            try {
                type = ScenarioType.valueOf(d.code());
            } catch (IllegalArgumentException e) {
                continue; // a row without a Java implementation is not offered
            }
            ScenarioSimulator sim = registry.get(type);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", d.code());
            m.put("name", d.name());
            m.put("description", d.description());
            m.put("targetKind", type.targetKind());
            m.put("targetParameter", type.targetParameter());
            m.put("enabled", d.enabled());
            m.put("parameters", sim.parameters());
            list.add(m);
        }
        return list;
    }

    /** Builds the immutable snapshot of current operational data (read-only transaction). */
    public CitySnapshot snapshot() {
        return tx.read(c -> {
            List<ZoneState> zoneStates = zones.findAll(c).stream().map(z -> new ZoneState(z.getId(), z.getCode(),
                    z.getName(), z.getZoneType(), z.getPopulation(), z.getAreaSqKm(), z.getCriticalFacilities(),
                    z.getDrainageIndex(), z.getPowerBackupIndex(), z.getWaterStorageMl(), z.getWaterDemandMld(),
                    ZoneGeometry.centerX(z), ZoneGeometry.centerY(z))).toList();
            List<RoadState> roadStates = roads.findAll(c).stream().map(r -> new RoadState(r.getId(), r.getCode(),
                    r.getName(), r.getRoadType(), r.getFromZoneId(), r.getToZoneId(), r.getLanes(), r.getCapacityVph(),
                    r.getCurrentVolumeVph(), r.getStatus())).toList();
            List<IncidentState> incidentStates = incidents.findActive(c).stream().map(i -> new IncidentState(i.getId(),
                    i.getReferenceCode(), i.getSeverity(), i.getCategory(), i.getStatus(), i.getZoneId(),
                    i.getRoadId())).toList();
            List<ResourceState> resourceStates = new ArrayList<>();
            for (Resource r : resources.findAll(c)) {
                long location = r.getStatus() == ResourceStatus.ASSIGNED && r.getCurrentIncidentZoneId() != null
                        ? r.getCurrentIncidentZoneId() : r.getHomeZoneId();
                resourceStates.add(new ResourceState(r.getId(), r.getCode(), r.getResourceType(), r.getStatus(), location));
            }
            return new CitySnapshot(zoneStates, roadStates, incidentStates, resourceStates, complaints.countOpen(c),
                    settings.load(c).baseResponseMinutes(), clock.instant());
        });
    }

    public Map<String, Object> run(SessionUser user, ScenarioType type, Map<String, Object> rawParameters) {
        AccessPolicy.require(user, Permission.SIMULATION_RUN);
        ScenarioDefinition def = requireEnabled(type);
        ScenarioSimulator sim = registry.get(type);
        CitySnapshot snapshot = snapshot();
        ScenarioParameters params = ScenarioParameters.parse(rawParameters, sim.parameters(), snapshot);

        long start = System.nanoTime();
        SimulationResult result = sim.simulate(snapshot, params);
        int durationMs = (int) ((System.nanoTime() - start) / 1_000_000);

        long runId = tx.inTransaction(c -> {
            long id = scenarios.insertRun(c, type.name(), "SINGLE", user.id(), Json.stringify(params.asMap()),
                    Json.stringify(result), result.impactScore(), result.riskLevel().name(),
                    Strings.truncate(result.summary(), 500), durationMs);
            activity.record(c, user, "SIMULATION_RUN", ActivityService.SIMULATION, id,
                    def.name() + " on " + result.targetName() + ": impact " + result.impactScore());
            return id;
        });
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("runId", runId);
        json.put("runMode", "SINGLE");
        json.put("result", result);
        return json;
    }

    /** Runs the scenario for every zone (or every open road) concurrently and ranks them. */
    public Map<String, Object> sweep(SessionUser user, ScenarioType type, Map<String, Object> rawParameters) {
        AccessPolicy.require(user, Permission.SIMULATION_RUN);
        ScenarioDefinition def = requireEnabled(type);
        ScenarioSimulator sim = registry.get(type);
        CitySnapshot snapshot = snapshot();
        List<Long> targets = type.targetKind() == ScenarioType.TargetKind.ZONE
                ? snapshot.zones().stream().map(ZoneState::id).toList()
                : snapshot.roads().stream().filter(RoadState::isOpen).map(RoadState::id).toList();
        // Validate the shared parameters once (with the first target) so input errors are reported clearly.
        if (!targets.isEmpty()) {
            ScenarioParameters.parse(ScenarioParameters.with(rawParameters, type.targetParameter(), targets.get(0)),
                    sim.parameters(), snapshot);
        }
        SweepResult sweep = sweepRunner.run(sim, snapshot, rawParameters == null ? Map.of() : rawParameters, targets);
        if (sweep.ranking().isEmpty()) {
            throw new ValidationException("No target could be evaluated with these parameters.");
        }
        SweepRunner.SweepEntry top = sweep.ranking().get(0);
        String summary = Strings.truncate(String.format("Vulnerability sweep over %d %s: most affected is %s "
                        + "(impact %.1f, %s).", sweep.ranking().size(),
                type.targetKind() == ScenarioType.TargetKind.ZONE ? "zones" : "roads", top.targetName(),
                top.impactScore(), top.riskLevel()), 500);

        long runId = tx.inTransaction(c -> {
            long id = scenarios.insertRun(c, type.name(), "SWEEP", user.id(), Json.stringify(sweep.baseParameters()),
                    Json.stringify(sweep), top.impactScore(), top.riskLevel().name(), summary,
                    (int) Math.min(Integer.MAX_VALUE, sweep.elapsedMs()));
            activity.record(c, user, "SIMULATION_SWEEP", ActivityService.SIMULATION, id,
                    def.name() + " sweep: top " + top.targetName() + " " + top.impactScore());
            return id;
        });
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("runId", runId);
        json.put("runMode", "SWEEP");
        json.put("summary", summary);
        json.put("sweep", sweep);
        return json;
    }

    public PageResult<ScenarioRunSummary> history(SessionUser user, ScenarioType type, PageRequest page) {
        AccessPolicy.require(user, Permission.SIMULATION_VIEW);
        return tx.read(c -> scenarios.runs(c, type == null ? null : type.name(), page));
    }

    public Map<String, Object> runDetail(SessionUser user, long id) {
        AccessPolicy.require(user, Permission.SIMULATION_VIEW);
        StoredRun run = tx.read(c -> scenarios.findRun(c, id)).orElseThrow(() -> new NotFoundException("Run not found."));
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("run", run.summary());
        json.put("parameters", JsonParser.parse(run.parametersJson()));
        json.put(run.summary().runMode().equals("SWEEP") ? "sweep" : "result", JsonParser.parse(run.resultJson()));
        return json;
    }

    private ScenarioDefinition requireEnabled(ScenarioType type) {
        ScenarioDefinition def = tx.read(c -> scenarios.definition(c, type.name()))
                .orElseThrow(() -> new NotFoundException("Scenario not found."));
        if (!def.enabled()) {
            throw new ConflictException("The " + def.name() + " scenario is disabled.");
        }
        return def;
    }
}
