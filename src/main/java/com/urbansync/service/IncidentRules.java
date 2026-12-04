package com.urbansync.service;

import com.urbansync.model.Incident;
import com.urbansync.model.IncidentCategory;
import com.urbansync.model.Severity;
import com.urbansync.util.Input;

/** Field validation shared by incident creation and editing. */
public final class IncidentRules {

    public static final int MAX_AFFECTED = 10_000_000;

    private IncidentRules() {
    }

    /** Reads and validates incident fields into a new (unsaved) Incident. Throws ValidationException. */
    public static Incident read(Input in, boolean includePriority) {
        Incident i = new Incident();
        String title = in.text("title", "Title", true, 160);
        if (title != null && title.length() < 3) {
            in.validator().add("title", "Title must be at least 3 characters.");
        }
        i.setTitle(title);
        String description = in.text("description", "Description", true, 4000);
        if (description != null && description.length() < 5) {
            in.validator().add("description", "Description must be at least 5 characters.");
        }
        i.setDescription(description);
        i.setCategory(in.enumValue("category", "Category", IncidentCategory.class, true));
        Integer affected = in.integer("affectedPeople", "Affected people", false, 0, MAX_AFFECTED);
        i.setAffectedPeople(affected == null ? 0 : affected);
        Long zoneId = in.id("zoneId", "Zone", true);
        i.setZoneId(zoneId == null ? 0 : zoneId);
        i.setRoadId(in.id("roadId", "Road", false));
        i.setLocationNote(in.text("locationNote", "Location", false, 255));
        if (includePriority) {
            i.setSeverity(in.enumValue("severity", "Severity", Severity.class, true));
            Integer urgency = in.integer("urgency", "Urgency", true, 1, 5);
            i.setUrgency(urgency == null ? 0 : urgency);
        }
        in.validate();
        return i;
    }
}
