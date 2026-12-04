package com.urbansync.analytics;

import com.urbansync.analytics.CityHealthCalculator.HealthInputs;
import com.urbansync.analytics.CityHealthCalculator.HealthScore;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CityHealthCalculatorTest {

    static int component(HealthScore s, String key) {
        return s.components().stream().filter(c -> c.key().equals(key)).findFirst().orElseThrow().score();
    }

    @Test
    void calmCityScoresOneHundred() {
        HealthScore s = CityHealthCalculator.calculate(new HealthInputs(500_000, 0, 0.30, 0, 20, 20, 0, 0));
        assertEquals(100, s.score());
        assertEquals("Healthy", s.grade());
    }

    @Test
    void componentsFollowTheDocumentedFormulas() {
        // 10 weighted incidents for 200k residents = 5 per 100k -> 100 - 30 = 70
        // congestion 0.70 -> 50% of the 0.40-1.00 band -> 50, minus 2 closed roads x 5 -> 40
        // 15 of 20 resources -> 75
        // 20 open complaints per 200k = 1 per 10k -> -15; 5 of 20 overdue -> -10 -> 75
        HealthScore s = CityHealthCalculator.calculate(new HealthInputs(200_000, 10, 0.70, 2, 15, 20, 20, 5));
        assertEquals(70, component(s, "incidents"));
        assertEquals(40, component(s, "traffic"));
        assertEquals(75, component(s, "resources"));
        assertEquals(75, component(s, "complaints"));
        assertTrue(Math.abs(64.5 - s.score()) <= 0.5, "weighted sum 64.5 rounds to " + s.score());
        assertEquals("Stable", s.grade());
    }

    @Test
    void scoresAreClampedToTheValidRange() {
        HealthScore s = CityHealthCalculator.calculate(new HealthInputs(1_000, 500, 3.0, 50, 0, 10, 10_000, 10_000));
        assertEquals(0, s.score());
        assertEquals("Critical", s.grade());
        s.components().forEach(c -> assertTrue(c.score() >= 0 && c.score() <= 100));
    }

    @Test
    void areaWithoutOpenRoadsUsesOnlyClosures() {
        HealthScore s = CityHealthCalculator.calculate(new HealthInputs(10_000, 0, null, 1, 1, 1, 0, 0));
        assertEquals(95, component(s, "traffic"));
    }

    @Test
    void gradeBoundaries() {
        assertEquals("Healthy", CityHealthCalculator.grade(80));
        assertEquals("Stable", CityHealthCalculator.grade(79));
        assertEquals("Stable", CityHealthCalculator.grade(60));
        assertEquals("Strained", CityHealthCalculator.grade(40));
        assertEquals("Critical", CityHealthCalculator.grade(39));
    }
}
