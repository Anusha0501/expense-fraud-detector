package com.frauddetector.service;

import com.frauddetector.dto.ExpenseSubmissionRequest;
import com.frauddetector.exception.ExpenseNotFoundException;
import com.frauddetector.exception.DuplicateExpenseException;
import com.frauddetector.model.Expense;
import com.frauddetector.model.ExpenseCategory;
import com.frauddetector.model.ExpenseStatus;
import com.frauddetector.model.FraudDecision;
import com.frauddetector.model.RiskLevel;
import com.frauddetector.repository.ExpenseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ExpenseServiceImpl implements ExpenseService {

    private static final Logger logger = LoggerFactory.getLogger(ExpenseServiceImpl.class);
    private static final BigDecimal DUPLICATE_TOLERANCE = new BigDecimal("100.00");

    private final ExpenseRepository expenseRepository;

    @Autowired
    public ExpenseServiceImpl(ExpenseRepository expenseRepository) {
        this.expenseRepository = expenseRepository;
    }

    @Override
    public Expense submitExpense(ExpenseSubmissionRequest request) {
        logger.info("Submitting expense for employee: {}", request.getEmployeeId());

        // Check for potential duplicates
        List<Expense> potentialDuplicates = checkForDuplicates(
            request.getEmployeeId(), 
            request.getAmount(), 
            request.getTimestamp()
        );

        if (!potentialDuplicates.isEmpty()) {
            logger.warn("Potential duplicate expense detected for employee: {}", request.getEmployeeId());
            throw new DuplicateExpenseException("Potential duplicate expense detected");
        }

        // Create new expense
        Expense expense = new Expense(
            request.getEmployeeId(),
            request.getAmount(),
            ExpenseCategory.valueOf(request.getCategory()),
            request.getTimestamp(),
            request.getDescription()
        );

        expense.setStatus(ExpenseStatus.PENDING);

        // Save expense
        Expense savedExpense = expenseRepository.save(expense);
        logger.info("Expense submitted successfully with ID: {}", savedExpense.getId());

        return savedExpense;
    }

    @Override
    @Transactional(readOnly = true)
    public Expense getExpenseById(UUID id) {
        return expenseRepository.findById(id)
            .orElseThrow(() -> new ExpenseNotFoundException("Expense not found with ID: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> getExpensesByEmployee(String employeeId) {
        logger.info("Fetching expenses for employee: {}", employeeId);
        return expenseRepository.findByEmployeeId(employeeId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Expense> getFraudulentExpenses(Pageable pageable) {
        logger.info("Fetching fraudulent expenses");
        return expenseRepository.findFraudulentExpenses(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> getExpensesByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        logger.info("Fetching expenses between {} and {}", startDate, endDate);
        return expenseRepository.findByTimestampBetween(startDate, endDate);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> getExpensesByCategory(ExpenseCategory category) {
        logger.info("Fetching expenses for category: {}", category);
        return expenseRepository.findByCategory(category);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> getHighAmountExpenses(BigDecimal threshold) {
        logger.info("Fetching expenses above threshold: {}", threshold);
        return expenseRepository.findExpensesWithAmountGreaterThan(threshold);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> checkForDuplicates(String employeeId, BigDecimal amount, LocalDateTime timestamp) {
        logger.debug("Checking for duplicates for employee: {}, amount: {}, timestamp: {}", 
                    employeeId, amount, timestamp);
        return expenseRepository.findPotentialDuplicates(
            employeeId, amount, DUPLICATE_TOLERANCE, timestamp);
    }

    @Override
    @Transactional(readOnly = true)
    public Object[] getFraudStatistics(LocalDateTime startDate, LocalDateTime endDate) {
        logger.info("Fetching fraud statistics between {} and {}", startDate, endDate);
        return expenseRepository.getFraudStatistics(startDate, endDate);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> getPendingExpenses() {
        logger.info("Fetching pending expenses");
        return expenseRepository.findPendingExpenses();
    }

    @Override
    public void updateFraudAnalysis(UUID expenseId, BigDecimal fraudScore, 
                                   String riskLevel, String decision, 
                                   String ruleFlags, BigDecimal mlConfidence) {
        logger.info("Updating fraud analysis for expense: {}", expenseId);

        Expense expense = getExpenseById(expenseId);
        
        expense.setFraudScore(fraudScore);
        expense.setRiskLevel(RiskLevel.valueOf(riskLevel));
        expense.setDecision(FraudDecision.valueOf(decision));
        expense.setRuleFlags(ruleFlags);
        expense.setMlConfidence(mlConfidence);
        expense.setProcessedAt(LocalDateTime.now());
        expense.setStatus(ExpenseStatus.PROCESSING);

        expenseRepository.save(expense);
        logger.info("Fraud analysis updated for expense: {}", expenseId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> getRecentlyProcessed(LocalDateTime since) {
        logger.info("Fetching recently processed expenses since: {}", since);
        return expenseRepository.findRecentlyProcessed(since);
    }
}
