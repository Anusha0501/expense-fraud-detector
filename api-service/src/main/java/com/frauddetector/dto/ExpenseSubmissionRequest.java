package com.frauddetector.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ExpenseSubmissionRequest {

    @NotBlank(message = "Employee ID is required")
    @Size(max = 20, message = "Employee ID must be at most 20 characters")
    private String employeeId;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    @DecimalMax(value = "999999.99", message = "Amount must be less than 1,000,000")
    private BigDecimal amount;

    @NotBlank(message = "Category is required")
    @Pattern(regexp = "^(TRAVEL|FOOD|HOTEL|TRANSPORT|ENTERTAINMENT|OFFICE|OTHER)$", 
             message = "Category must be one of: TRAVEL, FOOD, HOTEL, TRANSPORT, ENTERTAINMENT, OFFICE, OTHER")
    private String category;

    @NotNull(message = "Timestamp is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime timestamp;

    @NotBlank(message = "Description is required")
    @Size(max = 500, message = "Description must be at most 500 characters")
    private String description;

    // Default constructor
    public ExpenseSubmissionRequest() {}

    // Constructor with validation
    public ExpenseSubmissionRequest(String employeeId, BigDecimal amount, String category, 
                                  LocalDateTime timestamp, String description) {
        this.employeeId = employeeId;
        this.amount = amount;
        this.category = category;
        this.timestamp = timestamp;
        this.description = description;
    }

    // Getters and Setters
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

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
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

    @Override
    public String toString() {
        return "ExpenseSubmissionRequest{" +
                "employeeId='" + employeeId + '\'' +
                ", amount=" + amount +
                ", category='" + category + '\'' +
                ", timestamp=" + timestamp +
                ", description='" + description + '\'' +
                '}';
    }
}
