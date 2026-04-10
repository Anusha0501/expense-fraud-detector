package com.frauddetector.model;

public enum ExpenseStatus {
    PENDING("Pending"),
    PROCESSING("Processing"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    UNDER_REVIEW("Under Review");

    private final String displayName;

    ExpenseStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
