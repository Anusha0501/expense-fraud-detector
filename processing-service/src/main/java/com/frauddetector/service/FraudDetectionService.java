package com.frauddetector.service;

import com.frauddetector.drools.DroolsRuleEngine;
import com.frauddetector.drools.ExpenseFact;
import com.frauddetector.model.ExpenseCategory;
import com.frauddetector.model.FraudDecision;
import com.frauddetector.model.RiskLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
public class FraudDetectionService {

    private static final Logger logger = LoggerFactory.getLogger(FraudDetectionService.class);

    private final DroolsRuleEngine droolsRuleEngine;
    private final MLServiceClient mlServiceClient;
    private final ExpenseDataService expenseDataService;

    @Value("${app.fraud-detection.high-risk-threshold:0.7}")
    private double highRiskThreshold;

    @Value("${app.fraud-detection.medium-risk-threshold:0.4}")
    private double mediumRiskThreshold;

    @Autowired
    public FraudDetectionService(DroolsRuleEngine droolsRuleEngine,
                               MLServiceClient mlServiceClient,
                               ExpenseDataService expenseDataService) {
        this.droolsRuleEngine = droolsRuleEngine;
        this.mlServiceClient = mlServiceClient;
        this.expenseDataService = expenseDataService;
    }

    /**
     * Process expense through fraud detection pipeline
     */
    public void processExpense(Map<String, Object> expenseData) {
        logger.info("Starting fraud detection for expense ID: {}", expenseData.get("id"));

        try {
            // Step 1: Extract expense data and create fact
            ExpenseFact expenseFact = createExpenseFact(expenseData);
            
            // Step 2: Enrich with historical data
            enrichExpenseFact(expenseFact);
            
            // Step 3: Apply Drools rules
            logger.info("Applying Drools rules to expense: {}", expenseFact.getExpenseId());
            droolsRuleEngine.applyRules(expenseFact);
            BigDecimal ruleScore = expenseFact.getRuleResult().getScore();
            logger.info("Drools rule score: {} for expense: {}", ruleScore, expenseFact.getExpenseId());
            
            // Step 4: Get ML prediction
            logger.info("Getting ML prediction for expense: {}", expenseFact.getExpenseId());
            MLPredictionResult mlResult = mlServiceClient.predictFraud(expenseFact);
            logger.info("ML prediction - probability: {}, risk: {} for expense: {}", 
                       mlResult.getFraudProbability(), mlResult.getRiskLabel(), expenseFact.getExpenseId());
            
            // Step 5: Combine results and make final decision
            FraudAnalysisResult result = combineResults(expenseFact, mlResult);
            logger.info("Final decision - score: {}, risk: {}, decision: {} for expense: {}", 
                       result.getFinalScore(), result.getRiskLevel(), result.getDecision(), expenseFact.getExpenseId());
            
            // Step 6: Update expense in database
            updateExpenseWithFraudAnalysis(expenseFact.getExpenseId(), result);
            
            logger.info("Fraud detection completed for expense: {}", expenseFact.getExpenseId());
            
        } catch (Exception e) {
            logger.error("Error during fraud detection for expense: {}", expenseData.get("id"), e);
            throw new RuntimeException("Fraud detection failed", e);
        }
    }

    /**
     * Create ExpenseFact from expense data
     */
    private ExpenseFact createExpenseFact(Map<String, Object> expenseData) {
        UUID expenseId = UUID.fromString((String) expenseData.get("id"));
        String employeeId = (String) expenseData.get("employeeId");
        BigDecimal amount = new BigDecimal(expenseData.get("amount").toString());
        ExpenseCategory category = ExpenseCategory.valueOf((String) expenseData.get("category"));
        LocalDateTime timestamp = LocalDateTime.parse((String) expenseData.get("timestamp"));
        String description = (String) expenseData.get("description");
        LocalDateTime createdAt = LocalDateTime.parse((String) expenseData.get("createdAt"));

        return new ExpenseFact(expenseId, employeeId, amount, category, timestamp, description, createdAt);
    }

    /**
     * Enrich expense fact with historical data
     */
    private void enrichExpenseFact(ExpenseFact expenseFact) {
        // Get employee's expense statistics for the day
        EmployeeExpenseStats stats = expenseDataService.getEmployeeDailyStats(
            expenseFact.getEmployeeId(), expenseFact.getTimestamp().toLocalDate()
        );

        expenseFact.setTotalDailyExpenses(stats.getTotalDailyExpenses());
        expenseFact.setExpenseCountToday(stats.getExpenseCountToday());
        expenseFact.setAverageDailyExpense(stats.getAverageDailyExpense());
    }

    /**
     * Combine rule engine and ML results
     */
    private FraudAnalysisResult combineResults(ExpenseFact expenseFact, MLPredictionResult mlResult) {
        BigDecimal ruleScore = expenseFact.getRuleResult().getScore();
        BigDecimal mlProbability = mlResult.getFraudProbability();
        
        // Weighted combination (60% rules, 40% ML for explainability)
        BigDecimal finalScore = ruleScore.multiply(new BigDecimal("0.6"))
                                     .add(mlProbability.multiply(new BigDecimal("0.4")));
        
        // Round to 4 decimal places
        finalScore = finalScore.setScale(4, RoundingMode.HALF_UP);
        
        // Determine risk level
        RiskLevel riskLevel;
        FraudDecision decision;
        
        if (finalScore.compareTo(BigDecimal.valueOf(highRiskThreshold)) >= 0) {
            riskLevel = RiskLevel.HIGH;
            decision = FraudDecision.REJECT;
        } else if (finalScore.compareTo(BigDecimal.valueOf(mediumRiskThreshold)) >= 0) {
            riskLevel = RiskLevel.MEDIUM;
            decision = FraudDecision.REVIEW;
        } else {
            riskLevel = RiskLevel.LOW;
            decision = FraudDecision.APPROVE;
        }
        
        return new FraudAnalysisResult(
            finalScore,
            riskLevel,
            decision,
            expenseFact.getRuleResult().getFlags(),
            expenseFact.getRuleResult().getReason(),
            mlResult.getFraudProbability(),
            mlResult.getConfidence()
        );
    }

    /**
     * Update expense with fraud analysis results
     */
    private void updateExpenseWithFraudAnalysis(UUID expenseId, FraudAnalysisResult result) {
        expenseDataService.updateFraudAnalysis(
            expenseId,
            result.getFinalScore(),
            result.getRiskLevel().name(),
            result.getDecision().name(),
            String.join(", ", result.getRuleFlags()),
            result.getMlConfidence()
        );
    }

    // Inner classes for results
    public static class FraudAnalysisResult {
        private final BigDecimal finalScore;
        private final RiskLevel riskLevel;
        private final FraudDecision decision;
        private final java.util.List<String> ruleFlags;
        private final String ruleReason;
        private final BigDecimal mlProbability;
        private final BigDecimal mlConfidence;

        public FraudAnalysisResult(BigDecimal finalScore, RiskLevel riskLevel, FraudDecision decision,
                                 java.util.List<String> ruleFlags, String ruleReason,
                                 BigDecimal mlProbability, BigDecimal mlConfidence) {
            this.finalScore = finalScore;
            this.riskLevel = riskLevel;
            this.decision = decision;
            this.ruleFlags = ruleFlags;
            this.ruleReason = ruleReason;
            this.mlProbability = mlProbability;
            this.mlConfidence = mlConfidence;
        }

        // Getters
        public BigDecimal getFinalScore() { return finalScore; }
        public RiskLevel getRiskLevel() { return riskLevel; }
        public FraudDecision getDecision() { return decision; }
        public java.util.List<String> getRuleFlags() { return ruleFlags; }
        public String getRuleReason() { return ruleReason; }
        public BigDecimal getMlProbability() { return mlProbability; }
        public BigDecimal getMlConfidence() { return mlConfidence; }
    }
}
