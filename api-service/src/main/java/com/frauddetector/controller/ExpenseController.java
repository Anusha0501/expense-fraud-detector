package com.frauddetector.controller;

import com.frauddetector.dto.ExpenseSubmissionRequest;
import com.frauddetector.model.Expense;
import com.frauddetector.model.ExpenseCategory;
import com.frauddetector.service.ExpenseService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/expenses")
public class ExpenseController {

    private static final Logger logger = LoggerFactory.getLogger(ExpenseController.class);

    private final ExpenseService expenseService;

    @Autowired
    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    /**
     * Submit a new expense for fraud detection
     */
    @PostMapping
    public ResponseEntity<Expense> submitExpense(@Valid @RequestBody ExpenseSubmissionRequest request) {
        logger.info("Received expense submission request for employee: {}", request.getEmployeeId());
        
        try {
            Expense expense = expenseService.submitExpense(request);
            logger.info("Expense submitted successfully with ID: {}", expense.getId());
            return ResponseEntity.status(HttpStatus.CREATED).body(expense);
        } catch (Exception e) {
            logger.error("Error submitting expense: {}", e.getMessage(), e);
            throw e;
        }
    }

    /**
     * Get expense by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<Expense> getExpense(@PathVariable UUID id) {
        logger.info("Fetching expense with ID: {}", id);
        
        Expense expense = expenseService.getExpenseById(id);
        return ResponseEntity.ok(expense);
    }

    /**
     * Get expenses by employee ID
     */
    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<List<Expense>> getExpensesByEmployee(@PathVariable String employeeId) {
        logger.info("Fetching expenses for employee: {}", employeeId);
        
        List<Expense> expenses = expenseService.getExpensesByEmployee(employeeId);
        return ResponseEntity.ok(expenses);
    }

    /**
     * Get fraudulent expenses (those requiring review or rejected)
     */
    @GetMapping("/fraudulent")
    public ResponseEntity<Page<Expense>> getFraudulentExpenses(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "processedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        
        logger.info("Fetching fraudulent expenses - page: {}, size: {}", page, size);
        
        Sort sort = Sort.by(Sort.Direction.fromString(sortDir), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        
        Page<Expense> expenses = expenseService.getFraudulentExpenses(pageable);
        return ResponseEntity.ok(expenses);
    }

    /**
     * Get expenses by date range
     */
    @GetMapping("/date-range")
    public ResponseEntity<List<Expense>> getExpensesByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        
        logger.info("Fetching expenses between {} and {}", startDate, endDate);
        
        List<Expense> expenses = expenseService.getExpensesByDateRange(startDate, endDate);
        return ResponseEntity.ok(expenses);
    }

    /**
     * Get expenses by category
     */
    @GetMapping("/category/{category}")
    public ResponseEntity<List<Expense>> getExpensesByCategory(@PathVariable ExpenseCategory category) {
        logger.info("Fetching expenses for category: {}", category);
        
        List<Expense> expenses = expenseService.getExpensesByCategory(category);
        return ResponseEntity.ok(expenses);
    }

    /**
     * Get high amount expenses
     */
    @GetMapping("/high-amount")
    public ResponseEntity<List<Expense>> getHighAmountExpenses(@RequestParam BigDecimal threshold) {
        logger.info("Fetching expenses above threshold: {}", threshold);
        
        List<Expense> expenses = expenseService.getHighAmountExpenses(threshold);
        return ResponseEntity.ok(expenses);
    }

    /**
     * Get fraud statistics
     */
    @GetMapping("/statistics")
    public ResponseEntity<Object[]> getFraudStatistics(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        
        logger.info("Fetching fraud statistics between {} and {}", startDate, endDate);
        
        Object[] statistics = expenseService.getFraudStatistics(startDate, endDate);
        return ResponseEntity.ok(statistics);
    }

    /**
     * Get pending expenses
     */
    @GetMapping("/pending")
    public ResponseEntity<List<Expense>> getPendingExpenses() {
        logger.info("Fetching pending expenses");
        
        List<Expense> expenses = expenseService.getPendingExpenses();
        return ResponseEntity.ok(expenses);
    }

    /**
     * Get recently processed expenses
     */
    @GetMapping("/recently-processed")
    public ResponseEntity<List<Expense>> getRecentlyProcessed(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime since) {
        
        logger.info("Fetching recently processed expenses since: {}", since);
        
        List<Expense> expenses = expenseService.getRecentlyProcessed(since);
        return ResponseEntity.ok(expenses);
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Expense API is running");
    }
}
