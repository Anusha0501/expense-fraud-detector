package com.frauddetector.drools;

import com.frauddetector.model.ExpenseCategory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class ExpenseFact {
    private UUID expenseId;
    private String employeeId;
    private BigDecimal amount;
    private ExpenseCategory category;
    private LocalDateTime timestamp;
    private String description;
    private LocalDateTime createdAt;
    private BigDecimal totalDailyExpenses;
    private int expenseCountToday;
    private BigDecimal averageDailyExpense;
    private RuleResult ruleResult;

    public ExpenseFact() {
        this.ruleResult = new RuleResult();
    }

    public ExpenseFact(UUID expenseId, String employeeId, BigDecimal amount, 
                      ExpenseCategory category, LocalDateTime timestamp, String description,
                      LocalDateTime createdAt) {
        this.expenseId = expenseId;
        this.employeeId = employeeId;
        this.amount = amount;
        this.category = category;
        this.timestamp = timestamp;
        this.description = description;
        this.createdAt = createdAt;
        this.ruleResult = new RuleResult();
    }

    // Getters and Setters
    public UUID getExpenseId() {
        return expenseId;
    }

    public void setExpenseId(UUID expenseId) {
        this.expenseId = expenseId;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(String employeeId) {
        this.employeeId = employeeId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public ExpenseCategory getCategory() {
        return category;
    }

    public void setCategory(ExpenseCategory category) {
        this.category = category;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public BigDecimal getTotalDailyExpenses() {
        return totalDailyExpenses;
    }

    public void setTotalDailyExpenses(BigDecimal totalDailyExpenses) {
        this.totalDailyExpenses = totalDailyExpenses;
    }

    public int getExpenseCountToday() {
        return expenseCountToday;
    }

    public void setExpenseCountToday(int expenseCountToday) {
        this.expenseCountToday = expenseCountToday;
    }

    public BigDecimal getAverageDailyExpense() {
        return averageDailyExpense;
    }

    public void setAverageDailyExpense(BigDecimal averageDailyExpense) {
        this.averageDailyExpense = averageDailyExpense;
    }

    public RuleResult getRuleResult() {
        return ruleResult;
    }

    public void setRuleResult(RuleResult ruleResult) {
        this.ruleResult = ruleResult;
    }

    @Override
    public String toString() {
        return "ExpenseFact{" +
                "expenseId=" + expenseId +
                ", employeeId='" + employeeId + '\'' +
                ", amount=" + amount +
                ", category=" + category +
                ", timestamp=" + timestamp +
                ", description='" + description + '\'' +
                ", totalDailyExpenses=" + totalDailyExpenses +
                ", expenseCountToday=" + expenseCountToday +
                '}';
    }
}
