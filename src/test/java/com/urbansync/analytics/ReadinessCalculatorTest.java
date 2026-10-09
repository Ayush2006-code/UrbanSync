package com.urbansync.analytics;

import com.urbansync.analytics.ReadinessCalculator.ReadinessSummary;
import com.urbansync.analytics.ReadinessCalculator.TypeReadiness;
import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReadinessCalculatorTest {

    static Resource r(ResourceType t, ResourceStatus s) {
        Resource x = new Resource();
        x.setResourceType(t);
        x.setStatus(s);
        return x;
    }

    @Test
    void calculatesReadinessAndUtilisationPerType() {
        ReadinessSummary s = ReadinessCalculator.calculate(List.of(
                r(ResourceType.AMBULANCE, ResourceStatus.AVAILABLE),
                r(ResourceType.AMBULANCE, ResourceStatus.ASSIGNED),
                r(ResourceType.AMBULANCE, ResourceStatus.MAINTENANCE),
                r(ResourceType.AMBULANCE, ResourceStatus.AVAILABLE),
                r(ResourceType.FIRE_ENGINE, ResourceStatus.AVAILABLE)), 70);
        TypeReadiness amb = s.byType().stream().filter(t -> t.type() == ResourceType.AMBULANCE).findFirst().orElseThrow();
        assertEquals(50, amb.readinessPct());       // 2 of 4 available
        assertEquals(33, amb.utilisationPct());     // 1 of 3 deployable assigned
        assertTrue(amb.belowTarget());
        assertEquals(60, s.readinessPct());         // 3 of 5
        assertEquals(5, s.byType().size(), "every type is reported, even when empty");
        TypeReadiness police = s.byType().stream().filter(t -> t.type() == ResourceType.POLICE_UNIT).findFirst().orElseThrow();
        assertEquals(0, police.total());
        assertFalse(police.belowTarget(), "a type with no units is not flagged");
    }

    @Test
    void emptyFleetDoesNotDivideByZero() {
        ReadinessSummary s = ReadinessCalculator.calculate(List.of(), 70);
        assertEquals(0, s.readinessPct());
        assertEquals(0, s.utilisationPct());
    }
}
