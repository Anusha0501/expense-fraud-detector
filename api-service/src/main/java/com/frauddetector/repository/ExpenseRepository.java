package com.frauddetector.repository;

import com.frauddetector.model.Expense;
import com.frauddetector.model.ExpenseCategory;
import com.frauddetector.model.ExpenseStatus;
import com.frauddetector.model.FraudDecision;
import com.frauddetector.model.RiskLevel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    // Find expenses by employee ID
    List<Expense> findByEmployeeId(String employeeId);

    // Find expenses by status
    List<Expense> findByStatus(ExpenseStatus status);

    // Find expenses by risk level
    List<Expense> findByRiskLevel(RiskLevel riskLevel);

    // Find expenses by decision
    List<Expense> findByDecision(FraudDecision decision);

    // Find expenses by category
    List<Expense> findByCategory(ExpenseCategory category);

    // Find fraudulent expenses (those requiring review or rejected)
    @Query("SELECT e FROM Expense e WHERE e.decision IN ('REVIEW', 'REJECT') OR e.riskLevel = 'HIGH'")
    Page<Expense> findFraudulentExpenses(Pageable pageable);

    // Find expenses by date range
    @Query("SELECT e FROM Expense e WHERE e.timestamp BETWEEN :startDate AND :endDate")
    List<Expense> findByTimestampBetween(@Param("startDate") LocalDateTime startDate, 
                                       @Param("endDate") LocalDateTime endDate);

    // Find expenses by employee and date range
    @Query("SELECT e FROM Expense e WHERE e.employeeId = :employeeId AND e.timestamp BETWEEN :startDate AND :endDate")
    List<Expense> findByEmployeeIdAndTimestampBetween(@Param("employeeId") String employeeId,
                                                      @Param("startDate") LocalDateTime startDate,
                                                      @Param("endDate") LocalDateTime endDate);

    // Find high amount expenses
    @Query("SELECT e FROM Expense e WHERE e.amount > :threshold")
    List<Expense> findExpensesWithAmountGreaterThan(@Param("threshold") BigDecimal threshold);

    // Find duplicate expenses (same employee, similar amount, close timestamp)
    @Query("SELECT e FROM Expense e WHERE e.employeeId = :employeeId " +
           "AND e.amount BETWEEN :amount - :tolerance AND :amount + :tolerance " +
           "AND e.timestamp BETWEEN :timestamp - INTERVAL '24 hours' AND :timestamp + INTERVAL '24 hours'")
    List<Expense> findPotentialDuplicates(@Param("employeeId") String employeeId,
                                         @Param("amount") BigDecimal amount,
                                         @Param("tolerance") BigDecimal tolerance,
                                         @Param("timestamp") LocalDateTime timestamp);

    // Count expenses by status
    @Query("SELECT COUNT(e) FROM Expense e WHERE e.status = :status")
    long countByStatus(@Param("status") ExpenseStatus status);

    // Count expenses by risk level
    @Query("SELECT COUNT(e) FROM Expense e WHERE e.riskLevel = :riskLevel")
    long countByRiskLevel(@Param("riskLevel") RiskLevel riskLevel);

    // Get fraud statistics
    @Query("SELECT " +
           "COUNT(e) as total, " +
           "COUNT(CASE WHEN e.decision = 'REVIEW' THEN 1 END) as reviewCount, " +
           "COUNT(CASE WHEN e.decision = 'REJECT' THEN 1 END) as rejectCount, " +
           "COUNT(CASE WHEN e.riskLevel = 'HIGH' THEN 1 END) as highRiskCount, " +
           "AVG(e.fraudScore) as avgFraudScore " +
           "FROM Expense e WHERE e.timestamp BETWEEN :startDate AND :endDate")
    Object[] getFraudStatistics(@Param("startDate") LocalDateTime startDate,
                               @Param("endDate") LocalDateTime endDate);

    // Find expenses requiring processing
    @Query("SELECT e FROM Expense e WHERE e.status = 'PENDING' ORDER BY e.createdAt ASC")
    List<Expense> findPendingExpenses();

    // Find recently processed expenses
    @Query("SELECT e FROM Expense e WHERE e.processedAt IS NOT NULL " +
           "AND e.processedAt > :since ORDER BY e.processedAt DESC")
    List<Expense> findRecentlyProcessed(@Param("since") LocalDateTime since);
}
