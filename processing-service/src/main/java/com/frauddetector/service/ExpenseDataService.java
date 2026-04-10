package com.frauddetector.service;

import com.frauddetector.model.Expense;
import com.frauddetector.model.ExpenseStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class ExpenseDataService {

    private static final Logger logger = LoggerFactory.getLogger(ExpenseDataService.class);

    private final JdbcTemplate jdbcTemplate;

    @Autowired
    public ExpenseDataService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Get employee's expense statistics for a specific day
     */
    public EmployeeExpenseStats getEmployeeDailyStats(String employeeId, LocalDate date) {
        try {
            String sql = """
                SELECT 
                    COALESCE(SUM(amount), 0) as total_daily_expenses,
                    COUNT(*) as expense_count_today,
                    COALESCE(AVG(amount), 0) as average_daily_expense
                FROM expenses 
                WHERE employee_id = ? 
                AND DATE(timestamp) = ?
                """;

            return jdbcTemplate.queryForObject(sql, new Object[]{employeeId, date}, (rs, rowNum) -> 
                new EmployeeExpenseStats(
                    rs.getBigDecimal("total_daily_expenses"),
                    rs.getInt("expense_count_today"),
                    rs.getBigDecimal("average_daily_expense")
                ));

        } catch (Exception e) {
            logger.error("Error getting daily stats for employee: {}, date: {}", employeeId, date, e);
            // Return default stats if query fails
            return new EmployeeExpenseStats(BigDecimal.ZERO, 0, BigDecimal.ZERO);
        }
    }

    /**
     * Update expense with fraud analysis results
     */
    public void updateFraudAnalysis(UUID expenseId, BigDecimal fraudScore, 
                                   String riskLevel, String decision, 
                                   String ruleFlags, BigDecimal mlConfidence) {
        try {
            String sql = """
                UPDATE expenses 
                SET fraud_score = ?, 
                    risk_level = ?, 
                    decision = ?, 
                    rule_flags = ?, 
                    ml_confidence = ?, 
                    processed_at = ?,
                    status = ?,
                    updated_at = ?
                WHERE id = ?
                """;

            int updated = jdbcTemplate.update(sql, 
                fraudScore, riskLevel, decision, ruleFlags, mlConfidence,
                LocalDateTime.now(), ExpenseStatus.PROCESSING, LocalDateTime.now(),
                expenseId);

            if (updated == 0) {
                logger.warn("No expense found to update with ID: {}", expenseId);
            } else {
                logger.info("Updated fraud analysis for expense: {}", expenseId);
            }

        } catch (Exception e) {
            logger.error("Error updating fraud analysis for expense: {}", expenseId, e);
            throw new RuntimeException("Failed to update fraud analysis", e);
        }
    }

    /**
     * Get expense by ID
     */
    public Expense getExpenseById(UUID expenseId) {
        try {
            String sql = """
                SELECT id, employee_id, amount, category, timestamp, description, 
                       status, fraud_score, risk_level, decision, rule_flags, 
                       ml_confidence, processed_at, created_at, updated_at
                FROM expenses 
                WHERE id = ?
                """;

            return jdbcTemplate.queryForObject(sql, new Object[]{expenseId}, (rs, rowNum) -> {
                Expense expense = new Expense();
                expense.setId(UUID.fromString(rs.getString("id")));
                expense.setEmployeeId(rs.getString("employee_id"));
                expense.setAmount(rs.getBigDecimal("amount"));
                expense.setCategory(com.frauddetector.model.ExpenseCategory.valueOf(rs.getString("category")));
                expense.setTimestamp(rs.getTimestamp("timestamp").toLocalDateTime());
                expense.setDescription(rs.getString("description"));
                expense.setStatus(ExpenseStatus.valueOf(rs.getString("status")));
                
                // Fraud analysis fields
                BigDecimal fraudScore = rs.getBigDecimal("fraud_score");
                if (fraudScore != null) {
                    expense.setFraudScore(fraudScore);
                }
                
                String riskLevelStr = rs.getString("risk_level");
                if (riskLevelStr != null) {
                    expense.setRiskLevel(com.frauddetector.model.RiskLevel.valueOf(riskLevelStr));
                }
                
                String decisionStr = rs.getString("decision");
                if (decisionStr != null) {
                    expense.setDecision(com.frauddetector.model.FraudDecision.valueOf(decisionStr));
                }
                
                expense.setRuleFlags(rs.getString("rule_flags"));
                expense.setMlConfidence(rs.getBigDecimal("ml_confidence"));
                
                LocalDateTime processedAt = rs.getTimestamp("processed_at");
                if (processedAt != null) {
                    expense.setProcessedAt(processedAt.toLocalDateTime());
                }
                
                expense.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                expense.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
                
                return expense;
            });

        } catch (Exception e) {
            logger.error("Error getting expense by ID: {}", expenseId, e);
            throw new RuntimeException("Failed to get expense", e);
        }
    }

    // Statistics class
    public static class EmployeeExpenseStats {
        private final BigDecimal totalDailyExpenses;
        private final int expenseCountToday;
        private final BigDecimal averageDailyExpense;

        public EmployeeExpenseStats(BigDecimal totalDailyExpenses, int expenseCountToday, BigDecimal averageDailyExpense) {
            this.totalDailyExpenses = totalDailyExpenses;
            this.expenseCountToday = expenseCountToday;
            this.averageDailyExpense = averageDailyExpense;
        }

        public BigDecimal getTotalDailyExpenses() { return totalDailyExpenses; }
        public int getExpenseCountToday() { return expenseCountToday; }
        public BigDecimal getAverageDailyExpense() { return averageDailyExpense; }

        @Override
        public String toString() {
            return "EmployeeExpenseStats{" +
                    "totalDailyExpenses=" + totalDailyExpenses +
                    ", expenseCountToday=" + expenseCountToday +
                    ", averageDailyExpense=" + averageDailyExpense +
                    '}';
        }
    }
}
