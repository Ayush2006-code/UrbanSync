package com.urbansync.dao;

import com.urbansync.model.Zone;
import com.urbansync.model.ZoneType;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Read access to {@code city_zones}. */
public class ZoneDao {

    private static final String SELECT = """
            SELECT id, code, name, zone_type, population, area_sq_km, critical_facilities, drainage_index,
                   power_backup_index, water_storage_ml, water_demand_mld, grid_x, grid_y, grid_w, grid_h, created_at
            FROM city_zones
            """;

    public List<Zone> findAll(Connection c) throws SQLException {
        return Jdbc.query(c, SELECT + " ORDER BY code", ZoneDao::map);
    }

    public Optional<Zone> findById(Connection c, long id) throws SQLException {
        return Jdbc.queryOne(c, SELECT + " WHERE id = ?", ZoneDao::map, id);
    }

    public boolean exists(Connection c, long id) throws SQLException {
        return Jdbc.queryLong(c, "SELECT COUNT(*) FROM city_zones WHERE id = ?", id) > 0;
    }

    static Zone map(ResultSet rs) throws SQLException {
        Zone z = new Zone();
        z.setId(rs.getLong("id"));
        z.setCode(rs.getString("code"));
        z.setName(rs.getString("name"));
        z.setZoneType(Jdbc.enumValue(rs, "zone_type", ZoneType.class));
        z.setPopulation(rs.getInt("population"));
        z.setAreaSqKm(rs.getDouble("area_sq_km"));
        z.setCriticalFacilities(rs.getInt("critical_facilities"));
        z.setDrainageIndex(rs.getInt("drainage_index"));
        z.setPowerBackupIndex(rs.getInt("power_backup_index"));
        z.setWaterStorageMl(rs.getDouble("water_storage_ml"));
        z.setWaterDemandMld(rs.getDouble("water_demand_mld"));
        z.setGridX(rs.getInt("grid_x"));
        z.setGridY(rs.getInt("grid_y"));
        z.setGridW(rs.getInt("grid_w"));
        z.setGridH(rs.getInt("grid_h"));
        z.setCreatedAt(Jdbc.instant(rs, "created_at"));
        return z;
    }
}
