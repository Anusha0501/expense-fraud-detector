package com.frauddetector.service;

import com.frauddetector.dto.ExpenseSubmissionRequest;
import com.frauddetector.exception.DuplicateExpenseException;
import com.frauddetector.exception.ExpenseNotFoundException;
import com.frauddetector.model.Expense;
import com.frauddetector.model.ExpenseCategory;
import com.frauddetector.model.ExpenseStatus;
import com.frauddetector.repository.ExpenseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private KafkaEventProducer kafkaEventProducer;

    @InjectMocks
    private ExpenseServiceImpl expenseService;

    private ExpenseSubmissionRequest sampleRequest;
    private Expense sampleExpense;

    @BeforeEach
    void setUp() {
        LocalDateTime now = LocalDateTime.now();
        sampleRequest = new ExpenseSubmissionRequest(
            "EMP001",
            new BigDecimal("25000.00"),
            "TRAVEL",
            now,
            "Business trip to Mumbai"
        );

        sampleExpense = new Expense(
            "EMP001",
            new BigDecimal("25000.00"),
            ExpenseCategory.TRAVEL,
            now,
            "Business trip to Mumbai"
        );
        sampleExpense.setId(UUID.randomUUID());
        sampleExpense.setStatus(ExpenseStatus.PENDING);
    }

    @Test
    void submitExpense_Success() {
        // Given
        when(expenseRepository.findPotentialDuplicates(anyString(), any(BigDecimal.class), any(BigDecimal.class), any()))
            .thenReturn(Arrays.asList());
        when(expenseRepository.save(any(Expense.class))).thenReturn(sampleExpense);

        // When
        Expense result = expenseService.submitExpense(sampleRequest);

        // Then
        assertNotNull(result);
        assertEquals("EMP001", result.getEmployeeId());
        assertEquals(new BigDecimal("25000.00"), result.getAmount());
        assertEquals(ExpenseCategory.TRAVEL, result.getCategory());
        assertEquals(ExpenseStatus.PENDING, result.getStatus());

        verify(expenseRepository).save(any(Expense.class));
        verify(kafkaEventProducer).publishExpenseEvent(any(Expense.class));
    }

    @Test
    void submitExpense_Duplicate_ThrowsException() {
        // Given
        Expense duplicateExpense = new Expense();
        duplicateExpense.setId(UUID.randomUUID());
        when(expenseRepository.findPotentialDuplicates(anyString(), any(BigDecimal.class), any(BigDecimal.class), any()))
            .thenReturn(Arrays.asList(duplicateExpense));

        // When & Then
        assertThrows(DuplicateExpenseException.class, () -> expenseService.submitExpense(sampleRequest));
        verify(expenseRepository, never()).save(any(Expense.class));
        verify(kafkaEventProducer, never()).publishExpenseEvent(any(Expense.class));
    }

    @Test
    void getExpenseById_Success() {
        // Given
        UUID expenseId = sampleExpense.getId();
        when(expenseRepository.findById(expenseId)).thenReturn(Optional.of(sampleExpense));

        // When
        Expense result = expenseService.getExpenseById(expenseId);

        // Then
        assertNotNull(result);
        assertEquals(expenseId, result.getId());
        assertEquals("EMP001", result.getEmployeeId());
        verify(expenseRepository).findById(expenseId);
    }

    @Test
    void getExpenseById_NotFound_ThrowsException() {
        // Given
        UUID expenseId = UUID.randomUUID();
        when(expenseRepository.findById(expenseId)).thenReturn(Optional.empty());

        // When & Then
        assertThrows(ExpenseNotFoundException.class, () -> expenseService.getExpenseById(expenseId));
        verify(expenseRepository).findById(expenseId);
    }

    @Test
    void getExpensesByEmployee_Success() {
        // Given
        String employeeId = "EMP001";
        List<Expense> expenses = Arrays.asList(sampleExpense);
        when(expenseRepository.findByEmployeeId(employeeId)).thenReturn(expenses);

        // When
        List<Expense> result = expenseService.getExpensesByEmployee(employeeId);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(employeeId, result.get(0).getEmployeeId());
        verify(expenseRepository).findByEmployeeId(employeeId);
    }

    @Test
    void getFraudulentExpenses_Success() {
        // Given
        Pageable pageable = PageRequest.of(0, 20);
        List<Expense> expenses = Arrays.asList(sampleExpense);
        Page<Expense> expensePage = new PageImpl<>(expenses, pageable, 1);
        when(expenseRepository.findFraudulentExpenses(pageable)).thenReturn(expensePage);

        // When
        Page<Expense> result = expenseService.getFraudulentExpenses(pageable);

        // Then
        assertNotNull(result);
        assertEquals(1, result.getContent().size());
        verify(expenseRepository).findFraudulentExpenses(pageable);
    }

    @Test
    void getExpensesByDateRange_Success() {
        // Given
        LocalDateTime startDate = LocalDateTime.now().minusDays(7);
        LocalDateTime endDate = LocalDateTime.now();
        List<Expense> expenses = Arrays.asList(sampleExpense);
        when(expenseRepository.findByTimestampBetween(startDate, endDate)).thenReturn(expenses);

        // When
        List<Expense> result = expenseService.getExpensesByDateRange(startDate, endDate);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(expenseRepository).findByTimestampBetween(startDate, endDate);
    }

    @Test
    void getExpensesByCategory_Success() {
        // Given
        ExpenseCategory category = ExpenseCategory.TRAVEL;
        List<Expense> expenses = Arrays.asList(sampleExpense);
        when(expenseRepository.findByCategory(category)).thenReturn(expenses);

        // When
        List<Expense> result = expenseService.getExpensesByCategory(category);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(category, result.get(0).getCategory());
        verify(expenseRepository).findByCategory(category);
    }

    @Test
    void getHighAmountExpenses_Success() {
        // Given
        BigDecimal threshold = new BigDecimal("50000.00");
        List<Expense> expenses = Arrays.asList(sampleExpense);
        when(expenseRepository.findExpensesWithAmountGreaterThan(threshold)).thenReturn(expenses);

        // When
        List<Expense> result = expenseService.getHighAmountExpenses(threshold);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(expenseRepository).findExpensesWithAmountGreaterThan(threshold);
    }

    @Test
    void checkForDuplicates_Success() {
        // Given
        String employeeId = "EMP001";
        BigDecimal amount = new BigDecimal("25000.00");
        LocalDateTime timestamp = LocalDateTime.now();
        List<Expense> duplicates = Arrays.asList(sampleExpense);
        when(expenseRepository.findPotentialDuplicates(eq(employeeId), eq(amount), any(BigDecimal.class), eq(timestamp)))
            .thenReturn(duplicates);

        // When
        List<Expense> result = expenseService.checkForDuplicates(employeeId, amount, timestamp);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(expenseRepository).findPotentialDuplicates(eq(employeeId), eq(amount), any(BigDecimal.class), eq(timestamp));
    }

    @Test
    void getFraudStatistics_Success() {
        // Given
        LocalDateTime startDate = LocalDateTime.now().minusDays(30);
        LocalDateTime endDate = LocalDateTime.now();
        Object[] stats = new Object[]{100L, 15L, 5L, 10L, 0.25};
        when(expenseRepository.getFraudStatistics(startDate, endDate)).thenReturn(stats);

        // When
        Object[] result = expenseService.getFraudStatistics(startDate, endDate);

        // Then
        assertNotNull(result);
        assertArrayEquals(stats, result);
        verify(expenseRepository).getFraudStatistics(startDate, endDate);
    }

    @Test
    void getPendingExpenses_Success() {
        // Given
        List<Expense> expenses = Arrays.asList(sampleExpense);
        when(expenseRepository.findPendingExpenses()).thenReturn(expenses);

        // When
        List<Expense> result = expenseService.getPendingExpenses();

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(expenseRepository).findPendingExpenses();
    }

    @Test
    void updateFraudAnalysis_Success() {
        // Given
        UUID expenseId = sampleExpense.getId();
        BigDecimal fraudScore = new BigDecimal("0.75");
        String riskLevel = "HIGH";
        String decision = "REJECT";
        String ruleFlags = "HIGH_AMOUNT, WEEKEND_SUBMISSION";
        BigDecimal mlConfidence = new BigDecimal("0.85");

        when(expenseRepository.findById(expenseId)).thenReturn(Optional.of(sampleExpense));
        when(expenseRepository.save(any(Expense.class))).thenReturn(sampleExpense);

        // When
        expenseService.updateFraudAnalysis(expenseId, fraudScore, riskLevel, decision, ruleFlags, mlConfidence);

        // Then
        verify(expenseRepository).findById(expenseId);
        verify(expenseRepository).save(any(Expense.class));
        verify(kafkaEventProducer).publishFraudAnalysisEvent(any(Expense.class));
    }

    @Test
    void getRecentlyProcessed_Success() {
        // Given
        LocalDateTime since = LocalDateTime.now().minusHours(1);
        List<Expense> expenses = Arrays.asList(sampleExpense);
        when(expenseRepository.findRecentlyProcessed(since)).thenReturn(expenses);

        // When
        List<Expense> result = expenseService.getRecentlyProcessed(since);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(expenseRepository).findRecentlyProcessed(since);
    }
}
