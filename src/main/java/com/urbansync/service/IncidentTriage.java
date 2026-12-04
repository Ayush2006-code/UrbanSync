package com.urbansync.service;

import com.urbansync.model.Incident;
import com.urbansync.util.JsonSerializable;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.function.Predicate;

/**
 * Priority-based incident selection using {@link PriorityQueue}.
 *
 * <p><b>Priority rules</b> (applied in this order; the first difference decides):</p>
 * <ol>
 *   <li>Higher severity first (CRITICAL &gt; HIGH &gt; MEDIUM &gt; LOW).</li>
 *   <li>Higher urgency first (5 down to 1).</li>
 *   <li>More affected people first.</li>
 *   <li>Older incident first (it has waited longer).</li>
 *   <li>Lower id first — a final, unique tie-breaker, so the order is fully deterministic.</li>
 * </ol>
 *
 * <p>The dispatch queue holds active incidents still awaiting dispatch (REPORTED or
 * ACKNOWLEDGED). The head of the queue ({@link PriorityQueue#peek()}) is the next incident a
 * dispatcher should handle; {@link #rank} drains a copy with {@link PriorityQueue#poll()} to
 * produce the full processing order.</p>
 */
public final class IncidentTriage {

    public static final Comparator<Incident> PRIORITY_ORDER = Comparator
            .comparingInt((Incident i) -> i.getSeverity().rank()).reversed()
            .thenComparing(Comparator.comparingInt(Incident::getUrgency).reversed())
            .thenComparing(Comparator.comparingInt(Incident::getAffectedPeople).reversed())
            .thenComparing(Incident::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparingLong(Incident::getId);

    public static final Predicate<Incident> AWAITING_DISPATCH = i -> i.getStatus().isAwaitingDispatch();
    public static final Predicate<Incident> ACTIVE = i -> i.getStatus().isActive();

    private IncidentTriage() {
    }

    /** One position in the processing order, with a human-readable reason. */
    public record TriageEntry(int position, Incident incident, String reason, long waitingMinutes)
            implements JsonSerializable {
        @Override
        public Map<String, Object> toJson() {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("position", position);
            json.put("incident", incident);
            json.put("reason", reason);
            json.put("waitingMinutes", waitingMinutes);
            return json;
        }
    }

    public static PriorityQueue<Incident> buildQueue(Collection<Incident> incidents, Predicate<Incident> filter) {
        PriorityQueue<Incident> queue = new PriorityQueue<>(Math.max(1, incidents.size()), PRIORITY_ORDER);
        for (Incident i : incidents) {
            if (filter.test(i)) {
                queue.offer(i);
            }
        }
        return queue;
    }

    /** The incident that should be processed next, if any. */
    public static Optional<Incident> next(Collection<Incident> incidents) {
        return Optional.ofNullable(buildQueue(incidents, AWAITING_DISPATCH).peek());
    }

    /** Full processing order: polls the queue until it is empty. */
    public static List<TriageEntry> rank(Collection<Incident> incidents, Predicate<Incident> filter, Instant now) {
        PriorityQueue<Incident> queue = buildQueue(incidents, filter);
        List<TriageEntry> order = new ArrayList<>(queue.size());
        int position = 1;
        while (!queue.isEmpty()) {
            Incident i = queue.poll();
            long waiting = i.getCreatedAt() == null ? 0
                    : Math.max(0, Duration.between(i.getCreatedAt(), now).toMinutes());
            order.add(new TriageEntry(position++, i, reason(i, waiting), waiting));
        }
        return order;
    }

    static String reason(Incident i, long waitingMinutes) {
        String waited = waitingMinutes >= 120 ? (waitingMinutes / 60) + " h" : waitingMinutes + " min";
        return i.getSeverity() + " severity, urgency " + i.getUrgency() + ", "
                + String.format("%,d", i.getAffectedPeople()) + " affected, waiting " + waited;
    }
}
