package com.frauddetector.model;

public enum ExpenseCategory {
    TRAVEL("Travel"),
    FOOD("Food"),
    HOTEL("Hotel"),
    TRANSPORT("Transport"),
    ENTERTAINMENT("Entertainment"),
    OFFICE("Office Supplies"),
    OTHER("Other");

    private final String displayName;

    ExpenseCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
