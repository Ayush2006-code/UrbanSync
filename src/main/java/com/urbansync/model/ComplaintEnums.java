package com.urbansync.model;

/** Holder for the small enums used by citizen complaints. */
public final class ComplaintEnums {

    private ComplaintEnums() {
    }

    public enum Category {
        ROADS, WATER, ELECTRICITY, SANITATION, NOISE, STREETLIGHT, PUBLIC_SAFETY, OTHER
    }

    public enum Priority {
        LOW, MEDIUM, HIGH
    }

    /** Complaint lifecycle with explicit allowed transitions. */
    public enum Status {
        SUBMITTED, UNDER_REVIEW, IN_PROGRESS, RESOLVED, REJECTED;

        public boolean isOpen() {
            return this == SUBMITTED || this == UNDER_REVIEW || this == IN_PROGRESS;
        }

        public boolean canMoveTo(Status next) {
            return switch (this) {
                case SUBMITTED -> next == UNDER_REVIEW || next == IN_PROGRESS || next == REJECTED;
                case UNDER_REVIEW -> next == IN_PROGRESS || next == RESOLVED || next == REJECTED;
                case IN_PROGRESS -> next == RESOLVED;
                // Staff may reopen a closed complaint for further review.
                case RESOLVED, REJECTED -> next == UNDER_REVIEW;
            };
        }
    }
}
