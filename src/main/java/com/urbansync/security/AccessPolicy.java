package com.urbansync.security;

import com.urbansync.exception.AccessDeniedException;
import com.urbansync.exception.AuthenticationException;
import com.urbansync.model.Role;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.urbansync.model.Role.ADMIN;
import static com.urbansync.model.Role.PLANNER;
import static com.urbansync.model.Role.RESIDENT;

/**
 * The single source of truth for "which role may do what". Every servlet checks
 * permissions through this class, so the rules cannot drift between endpoints.
 *
 * <pre>
 *                       ADMIN  PLANNER  RESIDENT
 *  Dashboard / twin       x       x
 *  Incidents: view        x       x
 *    create/edit/status   x       x
 *    priority             x       x
 *    delete               x
 *  Resources: view        x       x
 *    create/edit/assign   x
 *  Traffic: view/update   x       x
 *    create/edit roads    x
 *  Complaints: submit                       x
 *    view own                               x
 *    view all / review    x       x
 *    escalate to incident x
 *  Alerts: public         x       x         x
 *    staff                x       x
 *    create/deactivate    x
 *  Simulations            x       x
 *  Activity: all          x
 *    operational          x       x
 *  CSV export             x       x         x (own complaints only)
 *  Users / settings       x
 * </pre>
 */
public final class AccessPolicy {

    private static final Map<Permission, Set<Role>> MATRIX = new EnumMap<>(Permission.class);

    static {
        grant(Permission.DASHBOARD_VIEW, ADMIN, PLANNER);
        grant(Permission.PUBLIC_INFO_VIEW, ADMIN, PLANNER, RESIDENT);

        grant(Permission.INCIDENT_VIEW, ADMIN, PLANNER);
        grant(Permission.INCIDENT_CREATE, ADMIN, PLANNER);
        grant(Permission.INCIDENT_EDIT, ADMIN, PLANNER);
        grant(Permission.INCIDENT_STATUS, ADMIN, PLANNER);
        grant(Permission.INCIDENT_PRIORITY, ADMIN, PLANNER);
        grant(Permission.INCIDENT_DELETE, ADMIN);

        grant(Permission.RESOURCE_VIEW, ADMIN, PLANNER);
        grant(Permission.RESOURCE_MANAGE, ADMIN);
        grant(Permission.RESOURCE_ASSIGN, ADMIN);

        grant(Permission.TRAFFIC_VIEW, ADMIN, PLANNER);
        grant(Permission.TRAFFIC_UPDATE, ADMIN, PLANNER);
        grant(Permission.ROAD_MANAGE, ADMIN);

        grant(Permission.COMPLAINT_SUBMIT, RESIDENT);
        grant(Permission.COMPLAINT_VIEW_OWN, RESIDENT);
        grant(Permission.COMPLAINT_VIEW_ALL, ADMIN, PLANNER);
        grant(Permission.COMPLAINT_REVIEW, ADMIN, PLANNER);
        grant(Permission.COMPLAINT_ESCALATE, ADMIN);

        grant(Permission.ALERT_VIEW_PUBLIC, ADMIN, PLANNER, RESIDENT);
        grant(Permission.ALERT_VIEW_STAFF, ADMIN, PLANNER);
        grant(Permission.ALERT_MANAGE, ADMIN);

        grant(Permission.TWIN_VIEW, ADMIN, PLANNER);
        grant(Permission.SIMULATION_RUN, ADMIN, PLANNER);
        grant(Permission.SIMULATION_VIEW, ADMIN, PLANNER);

        grant(Permission.ACTIVITY_VIEW_ALL, ADMIN);
        grant(Permission.ACTIVITY_VIEW_OPERATIONAL, ADMIN, PLANNER);
        grant(Permission.REPORT_EXPORT, ADMIN, PLANNER, RESIDENT);
        grant(Permission.USER_MANAGE, ADMIN);
        grant(Permission.SETTINGS_MANAGE, ADMIN);
        grant(Permission.PROFILE_MANAGE, ADMIN, PLANNER, RESIDENT);

        for (Permission p : Permission.values()) {
            if (!MATRIX.containsKey(p)) {
                throw new ExceptionInInitializerError("Permission without a rule: " + p);
            }
        }
    }

    private AccessPolicy() {
    }

    private static void grant(Permission permission, Role... roles) {
        EnumSet<Role> set = EnumSet.noneOf(Role.class);
        Collections.addAll(set, roles);
        MATRIX.put(permission, Collections.unmodifiableSet(set));
    }

    public static boolean allows(Role role, Permission permission) {
        return role != null && permission != null && MATRIX.get(permission).contains(role);
    }

    /** Throws 401 when no user is logged in, 403 when the user's role lacks the permission. */
    public static SessionUser require(SessionUser user, Permission permission) {
        if (user == null) {
            throw new AuthenticationException("Please sign in to continue.");
        }
        if (!allows(user.role(), permission)) {
            throw new AccessDeniedException("You do not have permission to perform this action.");
        }
        return user;
    }

    /** All permissions of a role (sent to the frontend only to hide controls; the server still checks). */
    public static Set<Permission> permissionsOf(Role role) {
        EnumSet<Permission> result = EnumSet.noneOf(Permission.class);
        MATRIX.forEach((permission, roles) -> {
            if (roles.contains(role)) {
                result.add(permission);
            }
        });
        return result;
    }
}
