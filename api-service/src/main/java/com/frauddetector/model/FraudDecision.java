package com.frauddetector.model;

public enum FraudDecision {
    APPROVE("Approve"),
    REVIEW("Review"),
    REJECT("Reject");

    private final String displayName;

    FraudDecision(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
