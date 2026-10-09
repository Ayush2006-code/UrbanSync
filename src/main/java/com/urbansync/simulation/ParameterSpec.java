package com.urbansync.simulation;

/**
 * Declares one scenario parameter. The frontend builds its forms from these specs, and
 * {@link ScenarioParameters#parse} validates input against them, so both always agree.
 *
 * @param kind INTEGER for a number, ZONE or ROAD for a reference to a zone/road id
 */
public record ParameterSpec(String name, String label, Kind kind, boolean required, int min, int max,
                            Integer defaultValue, String unit, String help) {

    public enum Kind { INTEGER, ZONE, ROAD }

    public static ParameterSpec integer(String name, String label, int min, int max, int defaultValue,
                                        String unit, String help) {
        return new ParameterSpec(name, label, Kind.INTEGER, true, min, max, defaultValue, unit, help);
    }

    public static ParameterSpec zone(String name, String label, boolean required, String help) {
        return new ParameterSpec(name, label, Kind.ZONE, required, 1, Integer.MAX_VALUE, null, null, help);
    }

    public static ParameterSpec road(String name, String label, String help) {
        return new ParameterSpec(name, label, Kind.ROAD, true, 1, Integer.MAX_VALUE, null, null, help);
    }
}
