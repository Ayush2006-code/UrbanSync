package com.urbansync.dao;

import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.model.Records.ScenarioDefinition;
import com.urbansync.model.Records.ScenarioRunSummary;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Persistence for scenario definitions and stored simulation runs. */
public class ScenarioDao {

    private static final String SELECT_RUN = """
            SELECT r.id, r.scenario_code, d.name AS scenario_name, r.run_mode, u.full_name AS run_by_name,
                   r.impact_score, r.risk_level, r.summary, r.duration_ms, r.created_at
            FROM scenario_runs r
            JOIN scenario_definitions d ON d.code = r.scenario_code
            LEFT JOIN users u ON u.id = r.run_by
            """;

    /** Stored run including its JSON documents. */
    public record StoredRun(ScenarioRunSummary summary, String parametersJson, String resultJson) {
    }

    public List<ScenarioDefinition> definitions(Connection c) throws SQLException {
        return Jdbc.query(c, "SELECT code, name, description, target_kind, default_parameters, enabled "
                + "FROM scenario_definitions ORDER BY name", ScenarioDao::mapDefinition);
    }

    public Optional<ScenarioDefinition> definition(Connection c, String code) throws SQLException {
        return Jdbc.queryOne(c, "SELECT code, name, description, target_kind, default_parameters, enabled "
                + "FROM scenario_definitions WHERE code = ?", ScenarioDao::mapDefinition, code);
    }

    public long insertRun(Connection c, String scenarioCode, String runMode, Long runBy, String parametersJson,
                          String resultJson, double impactScore, String riskLevel, String summary, int durationMs)
            throws SQLException {
        return Jdbc.insert(c, """
                INSERT INTO scenario_runs (scenario_code, run_mode, run_by, parameters_json, result_json, impact_score,
                                           risk_level, summary, duration_ms)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, scenarioCode, runMode, runBy, parametersJson, resultJson, impactScore, riskLevel, summary,
                durationMs);
    }

    public PageResult<ScenarioRunSummary> runs(Connection c, String scenarioCode, PageRequest page) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = "";
        if (scenarioCode != null) {
            where = " WHERE r.scenario_code = ?";
            params.add(scenarioCode);
        }
        long total = Jdbc.queryLong(c, "SELECT COUNT(*) FROM scenario_runs r" + where, params.toArray());
        params.add(page.size());
        params.add(page.offset());
        List<ScenarioRunSummary> items = Jdbc.query(c, SELECT_RUN + where
                + " ORDER BY r.created_at DESC, r.id DESC LIMIT ? OFFSET ?", ScenarioDao::mapRun, params.toArray());
        return new PageResult<>(items, total, page.page(), page.size());
    }

    public Optional<StoredRun> findRun(Connection c, long id) throws SQLException {
        return Jdbc.queryOne(c, """
                        SELECT r.id, r.scenario_code, d.name AS scenario_name, r.run_mode, u.full_name AS run_by_name,
                               r.impact_score, r.risk_level, r.summary, r.duration_ms, r.created_at,
                               r.parameters_json, r.result_json
                        FROM scenario_runs r
                        JOIN scenario_definitions d ON d.code = r.scenario_code
                        LEFT JOIN users u ON u.id = r.run_by
                        WHERE r.id = ?
                        """,
                rs -> new StoredRun(mapRun(rs), rs.getString("parameters_json"), rs.getString("result_json")), id);
    }

    static ScenarioDefinition mapDefinition(ResultSet rs) throws SQLException {
        return new ScenarioDefinition(rs.getString("code"), rs.getString("name"), rs.getString("description"),
                rs.getString("target_kind"), rs.getString("default_parameters"), rs.getBoolean("enabled"));
    }

    static ScenarioRunSummary mapRun(ResultSet rs) throws SQLException {
        return new ScenarioRunSummary(rs.getLong("id"), rs.getString("scenario_code"), rs.getString("scenario_name"),
                rs.getString("run_mode"), rs.getString("run_by_name") == null ? "System" : rs.getString("run_by_name"),
                rs.getDouble("impact_score"), rs.getString("risk_level"), rs.getString("summary"),
                rs.getInt("duration_ms"), Jdbc.instant(rs, "created_at"));
    }
}
