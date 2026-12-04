package com.urbansync.model;

import java.util.Map;

/**
 * A city zone. Grid fields position the zone on the illustrative schematic used by the
 * digital twin; they are not geographic coordinates.
 */
public class Zone extends BaseEntity {

    private String code;
    private String name;
    private ZoneType zoneType;
    private int population;
    private double areaSqKm;
    private int criticalFacilities;
    private int drainageIndex;
    private int powerBackupIndex;
    private double waterStorageMl;
    private double waterDemandMld;
    private int gridX;
    private int gridY;
    private int gridW;
    private int gridH;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ZoneType getZoneType() {
        return zoneType;
    }

    public void setZoneType(ZoneType zoneType) {
        this.zoneType = zoneType;
    }

    public int getPopulation() {
        return population;
    }

    public void setPopulation(int population) {
        this.population = population;
    }

    public double getAreaSqKm() {
        return areaSqKm;
    }

    public void setAreaSqKm(double areaSqKm) {
        this.areaSqKm = areaSqKm;
    }

    public int getCriticalFacilities() {
        return criticalFacilities;
    }

    public void setCriticalFacilities(int criticalFacilities) {
        this.criticalFacilities = criticalFacilities;
    }

    public int getDrainageIndex() {
        return drainageIndex;
    }

    public void setDrainageIndex(int drainageIndex) {
        this.drainageIndex = drainageIndex;
    }

    public int getPowerBackupIndex() {
        return powerBackupIndex;
    }

    public void setPowerBackupIndex(int powerBackupIndex) {
        this.powerBackupIndex = powerBackupIndex;
    }

    public double getWaterStorageMl() {
        return waterStorageMl;
    }

    public void setWaterStorageMl(double waterStorageMl) {
        this.waterStorageMl = waterStorageMl;
    }

    public double getWaterDemandMld() {
        return waterDemandMld;
    }

    public void setWaterDemandMld(double waterDemandMld) {
        this.waterDemandMld = waterDemandMld;
    }

    public int getGridX() {
        return gridX;
    }

    public void setGridX(int gridX) {
        this.gridX = gridX;
    }

    public int getGridY() {
        return gridY;
    }

    public void setGridY(int gridY) {
        this.gridY = gridY;
    }

    public int getGridW() {
        return gridW;
    }

    public void setGridW(int gridW) {
        this.gridW = gridW;
    }

    public int getGridH() {
        return gridH;
    }

    public void setGridH(int gridH) {
        this.gridH = gridH;
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = super.toJson();
        json.put("code", code);
        json.put("name", name);
        json.put("zoneType", zoneType);
        json.put("population", population);
        json.put("areaSqKm", areaSqKm);
        json.put("criticalFacilities", criticalFacilities);
        json.put("drainageIndex", drainageIndex);
        json.put("powerBackupIndex", powerBackupIndex);
        json.put("waterStorageMl", waterStorageMl);
        json.put("waterDemandMld", waterDemandMld);
        json.put("grid", Map.of("x", gridX, "y", gridY, "w", gridW, "h", gridH));
        return json;
    }
}
