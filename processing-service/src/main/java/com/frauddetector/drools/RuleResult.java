package com.frauddetector.drools;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class RuleResult {
    private List<String> flags;
    private BigDecimal score;
    private String reason;
    private int flagCount;

    public RuleResult() {
        this.flags = new ArrayList<>();
        this.score = BigDecimal.ZERO;
        this.flagCount = 0;
    }

    public void addFlag(String flag) {
        if (!this.flags.contains(flag)) {
            this.flags.add(flag);
            this.flagCount++;
        }
    }

    public void addScore(BigDecimal additionalScore) {
        this.score = this.score.add(additionalScore);
        // Cap the score at 1.0
        if (this.score.compareTo(BigDecimal.ONE) > 0) {
            this.score = BigDecimal.ONE;
        }
    }

    public void addScore(double additionalScore) {
        addScore(BigDecimal.valueOf(additionalScore));
    }

    // Getters and Setters
    public List<String> getFlags() {
        return flags;
    }

    public void setFlags(List<String> flags) {
        this.flags = flags;
        this.flagCount = flags != null ? flags.size() : 0;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public int getFlagCount() {
        return flagCount;
    }

    public void setFlagCount(int flagCount) {
        this.flagCount = flagCount;
    }

    public String getFlagsAsString() {
        return String.join(", ", flags);
    }

    @Override
    public String toString() {
        return "RuleResult{" +
                "flags=" + flags +
                ", score=" + score +
                ", reason='" + reason + '\'' +
                ", flagCount=" + flagCount +
                '}';
    }
}
