package com.frauddetector.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
public class DeadLetterService {

    private static final Logger logger = LoggerFactory.getLogger(DeadLetterService.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public DeadLetterService(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Send failed message to dead letter queue
     */
    public void sendToDeadLetter(Object originalMessage, String errorMessage) {
        try {
            Map<String, Object> deadLetterMessage = createDeadLetterMessage(originalMessage, errorMessage);
            
            logger.info("Sending message to dead letter queue: {}", deadLetterMessage.get("originalMessageId"));
            
            kafkaTemplate.send("expense-dlq", deadLetterMessage)
                .addCallback(
                    result -> logger.info("Message sent to dead letter queue successfully"),
                    failure -> logger.error("Failed to send message to dead letter queue", failure)
                );
                
        } catch (Exception e) {
            logger.error("Error creating dead letter message: {}", e.getMessage(), e);
        }
    }

    /**
     * Create dead letter message with metadata
     */
    private Map<String, Object> createDeadLetterMessage(Object originalMessage, String errorMessage) {
        Map<String, Object> deadLetterMessage = new HashMap<>();
        
        deadLetterMessage.put("originalMessage", originalMessage);
        deadLetterMessage.put("errorMessage", errorMessage);
        deadLetterMessage.put("timestamp", LocalDateTime.now().toString());
        deadLetterMessage.put("service", "expense-processing-service");
        deadLetterMessage.put("retryCount", 0);
        
        // Generate unique ID for tracking
        deadLetterMessage.put("originalMessageId", java.util.UUID.randomUUID().toString());
        
        return deadLetterMessage;
    }
}
