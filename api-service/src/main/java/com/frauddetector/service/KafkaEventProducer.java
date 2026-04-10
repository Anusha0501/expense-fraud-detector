package com.frauddetector.service;

import com.frauddetector.model.Expense;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class KafkaEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(KafkaEventProducer.class);
    private static final String EXPENSE_EVENTS_TOPIC = "expense-events";

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public KafkaEventProducer(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Publish expense event to Kafka for processing
     */
    public void publishExpenseEvent(Expense expense) {
        try {
            Map<String, Object> event = createExpenseEvent(expense);
            String key = expense.getEmployeeId();
            
            logger.info("Publishing expense event to Kafka for expense ID: {}, employee: {}", 
                       expense.getId(), expense.getEmployeeId());
            
            kafkaTemplate.send(EXPENSE_EVENTS_TOPIC, key, event)
                .addCallback(
                    result -> {
                        if (result != null) {
                            logger.info("Expense event published successfully to partition {} with offset {}", 
                                       result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
                        }
                    },
                    failure -> {
                        logger.error("Failed to publish expense event for expense ID: {}", expense.getId(), failure);
                        // Implement retry logic or DLQ handling here
                    }
                );
                
        } catch (Exception e) {
            logger.error("Error creating expense event for Kafka: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to publish expense event", e);
        }
    }

    /**
     * Create expense event payload
     */
    private Map<String, Object> createExpenseEvent(Expense expense) {
        Map<String, Object> event = new HashMap<>();
        
        event.put("eventId", expense.getId().toString());
        event.put("eventType", "EXPENSE_SUBMITTED");
        event.put("timestamp", System.currentTimeMillis());
        event.put("expenseData", Map.of(
            "id", expense.getId().toString(),
            "employeeId", expense.getEmployeeId(),
            "amount", expense.getAmount(),
            "category", expense.getCategory().name(),
            "timestamp", expense.getTimestamp(),
            "description", expense.getDescription(),
            "createdAt", expense.getCreatedAt()
        ));
        
        return event;
    }

    /**
     * Publish fraud analysis result event
     */
    public void publishFraudAnalysisEvent(Expense expense) {
        try {
            Map<String, Object> event = createFraudAnalysisEvent(expense);
            String key = expense.getEmployeeId();
            
            logger.info("Publishing fraud analysis event to Kafka for expense ID: {}", expense.getId());
            
            kafkaTemplate.send("fraud-analysis-events", key, event)
                .addCallback(
                    result -> logger.debug("Fraud analysis event published successfully"),
                    failure -> logger.error("Failed to publish fraud analysis event", failure)
                );
                
        } catch (Exception e) {
            logger.error("Error creating fraud analysis event for Kafka: {}", e.getMessage(), e);
        }
    }

    /**
     * Create fraud analysis event payload
     */
    private Map<String, Object> createFraudAnalysisEvent(Expense expense) {
        Map<String, Object> event = new HashMap<>();
        
        event.put("eventId", expense.getId().toString());
        event.put("eventType", "FRAUD_ANALYSIS_COMPLETED");
        event.put("timestamp", System.currentTimeMillis());
        event.put("analysisData", Map.of(
            "expenseId", expense.getId().toString(),
            "fraudScore", expense.getFraudScore(),
            "riskLevel", expense.getRiskLevel() != null ? expense.getRiskLevel().name() : null,
            "decision", expense.getDecision() != null ? expense.getDecision().name() : null,
            "ruleFlags", expense.getRuleFlags(),
            "mlConfidence", expense.getMlConfidence(),
            "processedAt", expense.getProcessedAt()
        ));
        
        return event;
    }
}
