package com.urbansync.model;

/** Application roles. The role is loaded from the database and never accepted from the browser. */
public enum Role {
    ADMIN("Administrator", "app/dashboard.html"),
    PLANNER("City Planner", "app/dashboard.html"),
    RESIDENT("Resident", "app/resident/home.html");

    private final String label;
    private final String homePage;

    Role(String label, String homePage) {
        this.label = label;
        this.homePage = homePage;
    }

    public String label() {
        return label;
    }

    /** Context-relative landing page for this role. */
    public String homePage() {
        return homePage;
    }

    /** ADMIN and PLANNER are city staff; RESIDENT is a member of the public. */
    public boolean isStaff() {
        return this != RESIDENT;
    }
}
