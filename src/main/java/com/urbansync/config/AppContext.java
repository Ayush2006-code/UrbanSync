package com.urbansync.config;

import com.urbansync.dao.ActivityDao;
import com.urbansync.dao.AlertDao;
import com.urbansync.dao.ComplaintDao;
import com.urbansync.dao.IncidentDao;
import com.urbansync.dao.ResourceDao;
import com.urbansync.dao.RoadDao;
import com.urbansync.dao.ScenarioDao;
import com.urbansync.dao.SettingsDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.UserDao;
import com.urbansync.dao.ZoneDao;
import com.urbansync.security.LoginAttemptTracker;
import com.urbansync.security.PasswordHasher;
import com.urbansync.service.ActivityService;
import com.urbansync.service.AlertService;
import com.urbansync.service.AuthService;
import com.urbansync.service.ComplaintService;
import com.urbansync.service.DashboardService;
import com.urbansync.service.DigitalTwinService;
import com.urbansync.service.IncidentService;
import com.urbansync.service.ReferenceService;
import com.urbansync.service.ReportService;
import com.urbansync.service.ResourceService;
import com.urbansync.service.SettingsService;
import com.urbansync.service.SimulationService;
import com.urbansync.service.TrafficService;
import com.urbansync.service.UserService;
import com.urbansync.simulation.SimulationExecutors;
import com.urbansync.simulation.SimulatorRegistry;
import com.urbansync.simulation.SweepRunner;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ExecutorService;

/**
 * Composition root: creates every DAO and service exactly once and wires them together
 * by constructor injection. One instance lives for the whole web application and is
 * shared by all servlets (all services are stateless or thread-safe).
 */
public final class AppContext implements AutoCloseable {

    private final AppConfig config;
    private final ExecutorService simulationPool;
    private final Runnable onClose;

    private final AuthService auth;
    private final UserService users;
    private final DashboardService dashboard;
    private final IncidentService incidents;
    private final ResourceService resources;
    private final TrafficService traffic;
    private final ComplaintService complaints;
    private final AlertService alerts;
    private final ActivityService activity;
    private final DigitalTwinService twin;
    private final SimulationService simulations;
    private final ReportService reports;
    private final SettingsService settings;
    private final ReferenceService reference;

    /** Production wiring: creates the connection pool from configuration. */
    public static AppContext create(AppConfig config) {
        var dataSource = DataSourceFactory.create(config);
        try {
            DataSourceFactory.verifySchema(dataSource);
            return new AppContext(config, dataSource, PasswordHasher.DEFAULT_COST, dataSource::close);
        } catch (RuntimeException e) {
            dataSource.close();
            throw e;
        }
    }

    public AppContext(AppConfig config, DataSource dataSource, int bcryptCost, Runnable onClose) {
        this.config = config;
        this.onClose = onClose;
        Clock clock = Clock.systemUTC();
        TransactionManager tx = new TransactionManager(dataSource);

        UserDao userDao = new UserDao();
        ZoneDao zoneDao = new ZoneDao();
        RoadDao roadDao = new RoadDao();
        IncidentDao incidentDao = new IncidentDao();
        ResourceDao resourceDao = new ResourceDao();
        ComplaintDao complaintDao = new ComplaintDao();
        AlertDao alertDao = new AlertDao();
        ActivityDao activityDao = new ActivityDao();
        ScenarioDao scenarioDao = new ScenarioDao();
        SettingsDao settingsDao = new SettingsDao();

        PasswordHasher hasher = new PasswordHasher(bcryptCost);
        this.activity = new ActivityService(activityDao, tx);
        this.settings = new SettingsService(settingsDao, activity, tx);
        this.alerts = new AlertService(alertDao, zoneDao, activity, tx);
        this.auth = new AuthService(userDao, hasher, new LoginAttemptTracker(), activity, tx,
                config.isProduction(), clock);
        this.users = new UserService(userDao, zoneDao, hasher, activity, tx);
        this.resources = new ResourceService(resourceDao, incidentDao, zoneDao, settings, activity, tx, clock);
        this.incidents = new IncidentService(incidentDao, zoneDao, roadDao, resourceDao, alertDao, resources, alerts,
                activity, tx, clock);
        this.traffic = new TrafficService(roadDao, zoneDao, alertDao, alerts, settings, activity, tx, clock);
        this.complaints = new ComplaintService(complaintDao, incidentDao, zoneDao, activity, tx, clock);
        this.dashboard = new DashboardService(zoneDao, roadDao, resourceDao, incidentDao, complaintDao, scenarioDao,
                alerts, activity, settings, tx, clock);
        this.twin = new DigitalTwinService(dashboard, alerts, tx);

        this.simulationPool = SimulationExecutors.newBoundedPool(config.simulationThreads());
        this.simulations = new SimulationService(new SimulatorRegistry(),
                new SweepRunner(simulationPool, Duration.ofSeconds(20)), scenarioDao, zoneDao, roadDao, incidentDao,
                resourceDao, complaintDao, settings, activity, tx, clock);
        this.reports = new ReportService(incidentDao, complaintDao, resourceDao, roadDao, activityDao, scenarioDao,
                activity, tx);
        this.reference = new ReferenceService(zoneDao, roadDao, tx);
    }

    public AppConfig config() {
        return config;
    }

    public AuthService auth() {
        return auth;
    }

    public UserService users() {
        return users;
    }

    public DashboardService dashboard() {
        return dashboard;
    }

    public IncidentService incidents() {
        return incidents;
    }

    public ResourceService resources() {
        return resources;
    }

    public TrafficService traffic() {
        return traffic;
    }

    public ComplaintService complaints() {
        return complaints;
    }

    public AlertService alerts() {
        return alerts;
    }

    public ActivityService activity() {
        return activity;
    }

    public DigitalTwinService twin() {
        return twin;
    }

    public SimulationService simulations() {
        return simulations;
    }

    public ReportService reports() {
        return reports;
    }

    public SettingsService settings() {
        return settings;
    }

    public ReferenceService reference() {
        return reference;
    }

    /** Stops the simulation pool, then closes the connection pool. */
    @Override
    public void close() {
        SimulationExecutors.shutdown(simulationPool, 10);
        if (onClose != null) {
            onClose.run();
        }
    }
}
