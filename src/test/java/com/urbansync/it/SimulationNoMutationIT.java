package com.urbansync.it;

import com.urbansync.config.AppContext;
import com.urbansync.model.ScenarioType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.urbansync.it.MySqlTestDatabase.PLANNER;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Running simulations stores history but never changes operational tables. */
class SimulationNoMutationIT {

    static AppContext app;
    static final String[] OPERATIONAL = {"incidents", "incident_history", "resources", "resource_assignments", "roads",
            "traffic_readings", "complaints", "complaint_history", "alerts", "city_zones"};

    @BeforeAll
    static void setUp() throws Exception {
        MySqlTestDatabase.reset();
        app = MySqlTestDatabase.context(false);
    }

    @AfterAll
    static void tearDown() {
        if (app != null) {
            app.close();
        }
    }

    static Map<String, Long> checksums() throws Exception {
        Map<String, Long> sums = new LinkedHashMap<>();
        try (Connection c = MySqlTestDatabase.dataSource().getConnection(); Statement st = c.createStatement()) {
            for (String table : OPERATIONAL) {
                try (ResultSet rs = st.executeQuery("CHECKSUM TABLE " + table)) {
                    rs.next();
                    sums.put(table, rs.getLong(2));
                }
            }
        }
        return sums;
    }

    @Test
    void runsAndSweepsDoNotTouchOperationalData() throws Exception {
        Map<String, Long> before = checksums();
        long runsBefore = MySqlTestDatabase.count("SELECT COUNT(*) FROM scenario_runs");

        app.simulations().run(PLANNER, ScenarioType.ROAD_CLOSURE, Map.of("roadId", 3L));
        app.simulations().run(PLANNER, ScenarioType.MAJOR_FIRE, Map.of("zoneId", 5L, "intensity", 5L));
        app.simulations().sweep(PLANNER, ScenarioType.HEAVY_RAIN, Map.of("rainfallMm", 200L));

        assertEquals(before, checksums());
        assertEquals(runsBefore + 3, MySqlTestDatabase.count("SELECT COUNT(*) FROM scenario_runs"));
    }

    @Test
    void storedRunCanBeReadBack() {
        Map<String, Object> r = app.simulations().run(PLANNER, ScenarioType.WATER_SHORTAGE, Map.of());
        Map<String, Object> detail = app.simulations().runDetail(PLANNER, (Long) r.get("runId"));
        assertEquals("WATER_SHORTAGE", ((Map<?, ?>) detail.get("result")).get("scenario"));
    }
}
