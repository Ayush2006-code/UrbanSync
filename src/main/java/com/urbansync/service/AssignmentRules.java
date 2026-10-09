package com.urbansync.service;

import com.urbansync.exception.ConflictException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.Incident;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.Records.Assignment;
import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;

import java.util.Optional;

/**
 * Business rules for assigning resources, kept free of JDBC so they can be unit-tested.
 * The service applies them inside a transaction after locking the resource and incident
 * rows; the database's unique "active assignment" constraint is the final safety net.
 */
public final class AssignmentRules {

    private AssignmentRules() {
    }

    /** Throws when the resource cannot be assigned to the incident. */
    public static void checkAssignable(Resource resource, Incident incident, Optional<Assignment> openAssignment) {
        if (openAssignment.isPresent()) {
            throw new ConflictException(resource.getCode() + " is already assigned to "
                    + openAssignment.get().incidentRef() + ". Release it first.");
        }
        if (resource.getStatus() != ResourceStatus.AVAILABLE) {
            throw new ConflictException(resource.getCode() + " is " + resource.getStatus()
                    + " and cannot be assigned.");
        }
        if (!incident.getStatus().isActive()) {
            throw new ConflictException(incident.getReferenceCode() + " is " + incident.getStatus()
                    + "; resources can only be assigned to active incidents.");
        }
    }

    /** An incident waiting for dispatch becomes DISPATCHED when its first resource is assigned. */
    public static IncidentStatus statusAfterAssignment(IncidentStatus current) {
        return current.isAwaitingDispatch() ? IncidentStatus.DISPATCHED : current;
    }

    /** Validates a manual status change (ASSIGNED is managed only by the assignment workflow). */
    public static void checkManualStatusChange(Resource resource, ResourceStatus next) {
        if (next == ResourceStatus.ASSIGNED) {
            throw ValidationException.forField("status", "Use “Assign to incident” to assign a resource.");
        }
        if (resource.getStatus() == ResourceStatus.ASSIGNED) {
            throw new ConflictException(resource.getCode() + " is assigned to "
                    + resource.getCurrentIncidentRef() + ". Release it before changing its status.");
        }
    }
}
