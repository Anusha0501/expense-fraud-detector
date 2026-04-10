package com.frauddetector.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.frauddetector.service.FraudDetectionService;
import com.frauddetector.service.DeadLetterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ExpenseEventConsumer {

    private static final Logger logger = LoggerFactory.getLogger(ExpenseEventConsumer.class);

    private final FraudDetectionService fraudDetectionService;
    private final DeadLetterService deadLetterService;
    private final ObjectMapper objectMapper;

    public ExpenseEventConsumer(FraudDetectionService fraudDetectionService,
                               DeadLetterService deadLetterService,
                               ObjectMapper objectMapper) {
        this.fraudDetectionService = fraudDetectionService;
        this.deadLetterService = deadLetterService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
        topics = "${app.kafka.topics.expense-events}",
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeExpenseEvent(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION_ID) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            @Header(KafkaHeaders.RECEIVED_MESSAGE_KEY) String key,
            Acknowledgment acknowledgment) {

        logger.info("Received expense event from topic: {}, partition: {}, offset: {}, key: {}", 
                   topic, partition, offset, key);

        try {
            // Validate event structure
            if (!isValidExpenseEvent(event)) {
                logger.error("Invalid expense event structure: {}", event);
                deadLetterService.sendToDeadLetter(event, "Invalid event structure");
                acknowledgment.acknowledge();
                return;
            }

            // Extract expense data
            Map<String, Object> expenseData = (Map<String, Object>) event.get("expenseData");
            
            // Process fraud detection
            fraudDetectionService.processExpense(expenseData);

            logger.info("Successfully processed expense event for employee: {}", 
                       expenseData.get("employeeId"));
            
            // Acknowledge message
            acknowledgment.acknowledge();

        } catch (Exception e) {
            logger.error("Error processing expense event: {}", e.getMessage(), e);
            
            try {
                // Send to dead letter queue for retry
                deadLetterService.sendToDeadLetter(event, e.getMessage());
                acknowledgment.acknowledge();
            } catch (Exception dlqException) {
                logger.error("Failed to send message to dead letter queue: {}", dlqException.getMessage(), dlqException);
                // Acknowledge anyway to prevent infinite loop
                acknowledgment.acknowledge();
            }
        }
    }

    private boolean isValidExpenseEvent(Map<String, Object> event) {
        try {
            // Check required fields
            if (!event.containsKey("eventType") || !event.containsKey("expenseData")) {
                return false;
            }

            String eventType = (String) event.get("eventType");
            if (!"EXPENSE_SUBMITTED".equals(eventType)) {
                logger.warn("Unexpected event type: {}", eventType);
                return false;
            }

            Map<String, Object> expenseData = (Map<String, Object>) event.get("expenseData");
            String[] requiredFields = {"id", "employeeId", "amount", "category", "timestamp", "description"};
            
            for (String field : requiredFields) {
                if (!expenseData.containsKey(field) || expenseData.get(field) == null) {
                    logger.error("Missing required field in expense data: {}", field);
                    return false;
                }
            }

            return true;
        } catch (Exception e) {
            logger.error("Error validating expense event: {}", e.getMessage(), e);
            return false;
        }
    }
}
