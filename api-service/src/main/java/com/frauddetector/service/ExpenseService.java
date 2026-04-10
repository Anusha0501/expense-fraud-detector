package com.frauddetector.service;

import com.frauddetector.dto.ExpenseSubmissionRequest;
import com.frauddetector.exception.ExpenseNotFoundException;
import com.frauddetector.exception.DuplicateExpenseException;
import com.frauddetector.model.Expense;
import com.frauddetector.model.ExpenseCategory;
import com.frauddetector.model.ExpenseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface ExpenseService {

    /**
     * Submit a new expense for processing
     * @param request The expense submission request
     * @return The created expense with generated ID
     * @throws DuplicateExpenseException if duplicate expense is detected
     */
    Expense submitExpense(ExpenseSubmissionRequest request);

    /**
     * Get expense by ID
     * @param id The expense ID
     * @return The expense
     * @throws ExpenseNotFoundException if expense not found
     */
    Expense getExpenseById(UUID id);

    /**
     * Get expenses by employee ID
     * @param employeeId The employee ID
     * @return List of expenses for the employee
     */
    List<Expense> getExpensesByEmployee(String employeeId);

    /**
     * Get fraudulent expenses (those requiring review or rejected)
     * @param pageable Pagination information
     * @return Page of fraudulent expenses
     */
    Page<Expense> getFraudulentExpenses(Pageable pageable);

    /**
     * Get expenses by date range
     * @param startDate Start date
     * @param endDate End date
     * @return List of expenses in the date range
     */
    List<Expense> getExpensesByDateRange(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Get expenses by category
     * @param category The expense category
     * @return List of expenses in the category
     */
    List<Expense> getExpensesByCategory(ExpenseCategory category);

    /**
     * Get high amount expenses
     * @param threshold The amount threshold
     * @return List of expenses above the threshold
     */
    List<Expense> getHighAmountExpenses(BigDecimal threshold);

    /**
     * Check for duplicate expenses
     * @param employeeId Employee ID
     * @param amount Expense amount
     * @param timestamp Expense timestamp
     * @return List of potential duplicates
     */
    List<Expense> checkForDuplicates(String employeeId, BigDecimal amount, LocalDateTime timestamp);

    /**
     * Get fraud statistics
     * @param startDate Start date for statistics
     * @param endDate End date for statistics
     * @return Array containing statistics data
     */
    Object[] getFraudStatistics(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Get expenses pending processing
     * @return List of pending expenses
     */
    List<Expense> getPendingExpenses();

    /**
     * Update expense fraud analysis results
     * @param expenseId The expense ID
     * @param fraudScore The calculated fraud score
     * @param riskLevel The risk level
     * @param decision The fraud decision
     * @param ruleFlags The triggered rule flags
     * @param mlConfidence The ML model confidence
     */
    void updateFraudAnalysis(UUID expenseId, BigDecimal fraudScore, 
                           String riskLevel, String decision, 
                           String ruleFlags, BigDecimal mlConfidence);

    /**
     * Get recently processed expenses
     * @param since Time threshold
     * @return List of recently processed expenses
     */
    List<Expense> getRecentlyProcessed(LocalDateTime since);
}
