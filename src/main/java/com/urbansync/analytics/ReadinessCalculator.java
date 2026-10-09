package com.urbansync.analytics;

import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Resource readiness and utilisation.
 *
 * <pre>
 * readiness   = AVAILABLE / all units of the type                     (can we respond right now?)
 * utilisation = ASSIGNED / (all units - MAINTENANCE - OFFLINE)        (how busy is the deployable fleet?)
 * </pre>
 */
public final class ReadinessCalculator {

    private ReadinessCalculator() {
    }

    public record TypeReadiness(ResourceType type, String label, int total, int available, int assigned,
                                int maintenance, int offline, int readinessPct, int utilisationPct,
                                boolean belowTarget) {
    }

    public record ReadinessSummary(int total, int available, int assigned, int maintenance, int offline,
                                   int readinessPct, int utilisationPct, int targetPct, List<TypeReadiness> byType) {
    }

    public static ReadinessSummary calculate(Collection<Resource> resources, int targetPct) {
        Map<ResourceType, List<Resource>> byType = resources.stream()
                .collect(Collectors.groupingBy(Resource::getResourceType, () -> new EnumMap<>(ResourceType.class),
                        Collectors.toList()));

        List<TypeReadiness> rows = new ArrayList<>();
        for (ResourceType type : ResourceType.values()) {
            List<Resource> list = byType.getOrDefault(type, List.of());
            Map<ResourceStatus, Long> counts = countByStatus(list);
            int total = list.size();
            int available = counts.get(ResourceStatus.AVAILABLE).intValue();
            int assigned = counts.get(ResourceStatus.ASSIGNED).intValue();
            int maintenance = counts.get(ResourceStatus.MAINTENANCE).intValue();
            int offline = counts.get(ResourceStatus.OFFLINE).intValue();
            int readiness = pct(available, total);
            int utilisation = pct(assigned, total - maintenance - offline);
            rows.add(new TypeReadiness(type, type.label(), total, available, assigned, maintenance, offline,
                    readiness, utilisation, total > 0 && readiness < targetPct));
        }

        Map<ResourceStatus, Long> all = countByStatus(resources);
        int total = resources.size();
        int available = all.get(ResourceStatus.AVAILABLE).intValue();
        int assigned = all.get(ResourceStatus.ASSIGNED).intValue();
        int maintenance = all.get(ResourceStatus.MAINTENANCE).intValue();
        int offline = all.get(ResourceStatus.OFFLINE).intValue();
        return new ReadinessSummary(total, available, assigned, maintenance, offline, pct(available, total),
                pct(assigned, total - maintenance - offline), targetPct, rows);
    }

    private static Map<ResourceStatus, Long> countByStatus(Collection<Resource> resources) {
        Map<ResourceStatus, Long> counts = resources.stream()
                .collect(Collectors.groupingBy(Resource::getStatus, () -> new EnumMap<>(ResourceStatus.class),
                        Collectors.counting()));
        for (ResourceStatus s : ResourceStatus.values()) {
            counts.putIfAbsent(s, 0L);
        }
        return counts;
    }

    static int pct(int part, int whole) {
        return whole <= 0 ? 0 : (int) Math.round(100.0 * part / whole);
    }

    /** Groups resources by type (used for quick look-ups). */
    public static Map<ResourceType, List<Resource>> byType(Collection<Resource> resources) {
        return resources.stream().collect(Collectors.groupingBy(Resource::getResourceType,
                () -> new EnumMap<>(ResourceType.class), Collectors.mapping(Function.identity(), Collectors.toList())));
    }
}
