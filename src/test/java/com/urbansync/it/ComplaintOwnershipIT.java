package com.urbansync.it;

import com.urbansync.config.AppContext;
import com.urbansync.dto.Filters.ComplaintFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.exception.AccessDeniedException;
import com.urbansync.exception.NotFoundException;
import com.urbansync.model.Complaint;
import com.urbansync.model.Records.ComplaintHistoryEntry;
import com.urbansync.service.ReportService.ReportType;
import com.urbansync.util.Input;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.urbansync.it.MySqlTestDatabase.ADMIN;
import static com.urbansync.it.MySqlTestDatabase.PLANNER;
import static com.urbansync.it.MySqlTestDatabase.RESIDENT;
import static com.urbansync.it.MySqlTestDatabase.RESIDENT_2;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Residents can only ever reach their own complaints — in lists, details and CSV exports. */
class ComplaintOwnershipIT {

    static AppContext app;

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

    static ComplaintFilter none() {
        return ComplaintFilter.from(Input.ofParams(Map.of()));
    }

    @Test
    void residentListContainsOnlyOwnComplaints() {
        PageResult<Complaint> page = app.complaints().search(RESIDENT, none(), PageRequest.of(1, 100));
        assertEquals(6, page.total());
        assertTrue(page.items().stream().allMatch(c -> c.getResidentId() == RESIDENT.id()));
    }

    @Test
    void residentCannotOpenAnotherResidentsComplaint() {
        assertThrows(NotFoundException.class, () -> app.complaints().detail(RESIDENT, 6)); // owned by resident 4
        app.complaints().detail(RESIDENT_2, 6); // the owner can
    }

    @SuppressWarnings("unchecked")
    @Test
    void residentSeesStaffActionsAnonymised() {
        List<ComplaintHistoryEntry> h = (List<ComplaintHistoryEntry>) app.complaints().detail(RESIDENT, 3).get("history");
        assertTrue(h.stream().anyMatch(e -> e.actorName().equals("City staff")));
        assertFalse(h.stream().anyMatch(e -> e.actorName().equals("Priya Sharma")));
    }

    @Test
    void residentExportIsRestrictedToOwnComplaints() {
        List<List<Object>> rows = app.reports().rows(RESIDENT, ReportType.COMPLAINTS, Input.ofParams(Map.of()));
        assertEquals(1 + 6, rows.size());
        assertTrue(rows.stream().skip(1).noneMatch(r -> "Ananya Iyer".equals(r.get(6))));
        assertThrows(AccessDeniedException.class, () -> app.reports().rows(RESIDENT, ReportType.INCIDENTS, Input.ofParams(Map.of())));
    }

    @Test
    void submittedComplaintIsVisibleToStaffAndOwnerOnly() {
        Complaint c = app.complaints().submit(RESIDENT_2, Input.of(Map.of("category", "ROADS", "title", "Missing manhole cover",
                "description", "Open manhole outside house 22.", "zoneId", 4L)));
        assertTrue(c.getReferenceCode().matches("CMP-\\d{5}"));
        app.complaints().detail(PLANNER, c.getId());
        assertThrows(NotFoundException.class, () -> app.complaints().detail(RESIDENT, c.getId()));
        assertThrows(AccessDeniedException.class, () -> app.complaints().submit(ADMIN, Input.of(Map.of())));
    }

    @Test
    void residentsCannotChangeComplaintStatus() {
        assertThrows(AccessDeniedException.class, () -> app.complaints().changeStatus(RESIDENT, 1,
                Input.of(Map.of("status", "RESOLVED", "resolutionNote", "self-resolved"))));
    }
}
