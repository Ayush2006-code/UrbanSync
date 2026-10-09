package com.urbansync.security;

import com.urbansync.model.Role;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Which roles may open which HTML page under {@code /app/}. Page protection is a
 * usability measure — the data behind each page is protected separately by the API's
 * permission checks, so a user who bypasses a page still cannot read its data.
 */
public final class PageAccessRules {

    private static final Set<Role> STAFF = EnumSet.of(Role.ADMIN, Role.PLANNER);
    private static final Set<Role> ADMIN_ONLY = EnumSet.of(Role.ADMIN);
    private static final Set<Role> RESIDENT_ONLY = EnumSet.of(Role.RESIDENT);
    private static final Set<Role> EVERYONE = EnumSet.allOf(Role.class);

    private static final Map<String, Set<Role>> PAGES = new LinkedHashMap<>();

    static {
        PAGES.put("/app/dashboard.html", STAFF);
        PAGES.put("/app/incidents.html", STAFF);
        PAGES.put("/app/traffic.html", STAFF);
        PAGES.put("/app/resources.html", STAFF);
        PAGES.put("/app/complaints.html", STAFF);
        PAGES.put("/app/twin.html", STAFF);
        PAGES.put("/app/simulations.html", STAFF);
        PAGES.put("/app/alerts.html", EVERYONE);
        PAGES.put("/app/reports.html", STAFF);
        PAGES.put("/app/activity.html", STAFF);
        PAGES.put("/app/users.html", ADMIN_ONLY);
        PAGES.put("/app/settings.html", ADMIN_ONLY);
        PAGES.put("/app/profile.html", EVERYONE);
        PAGES.put("/app/resident/home.html", RESIDENT_ONLY);
        PAGES.put("/app/resident/complaints.html", RESIDENT_ONLY);
    }

    private PageAccessRules() {
    }

    /**
     * Roles allowed to open the page, or {@code null} when the path is not a known page
     * (the container then answers 404 for it).
     */
    public static Set<Role> allowedRoles(String path) {
        return PAGES.get(path);
    }

    public static boolean isKnownPage(String path) {
        return PAGES.containsKey(path);
    }

    public static boolean canOpen(Role role, String path) {
        Set<Role> roles = PAGES.get(path);
        return roles != null && roles.contains(role);
    }
}
