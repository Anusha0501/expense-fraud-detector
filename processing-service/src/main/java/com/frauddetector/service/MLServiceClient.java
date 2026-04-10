package com.frauddetector.service;

import com.frauddetector.drools.ExpenseFact;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

@Service
public class MLServiceClient {

    private static final Logger logger = LoggerFactory.getLogger(MLServiceClient.class);

    private final WebClient webClient;

    @Value("${app.fraud-detection.ml-service-url}")
    private String mlServiceUrl;

    @Value("${app.fraud-detection.processing-timeout-ms:30000}")
    private int timeoutMs;

    public MLServiceClient(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder
            .baseUrl(mlServiceUrl)
            .build();
    }

    /**
     * Get fraud prediction from ML service
     */
    public MLPredictionResult predictFraud(ExpenseFact expenseFact) {
        try {
            logger.info("Calling ML service for expense: {}", expenseFact.getExpenseId());

            // Prepare request payload
            Map<String, Object> request = Map.of(
                "employeeId", expenseFact.getEmployeeId(),
                "amount", expenseFact.getAmount().doubleValue(),
                "category", expenseFact.getCategory().name(),
                "timestamp", expenseFact.getTimestamp().toString(),
                "description", expenseFact.getDescription(),
                "totalDailyExpenses", expenseFact.getTotalDailyExpenses() != null ? 
                    expenseFact.getTotalDailyExpenses().doubleValue() : 0.0,
                "expenseCountToday", expenseFact.getExpenseCountToday(),
                "averageDailyExpense", expenseFact.getAverageDailyExpense() != null ? 
                    expenseFact.getAverageDailyExpense().doubleValue() : 0.0
            );

            // Make HTTP call with retry logic
            MLPredictionResult result = webClient.post()
                .uri("/predict")
                .bodyValue(request)
                .retrieve()
                .onStatus(HttpStatus::isError, response -> {
                    logger.error("ML service returned error status: {}", response.statusCode());
                    return Mono.error(new RuntimeException("ML service error: " + response.statusCode()));
                })
                .bodyToMono(MLPredictionResult.class)
                .timeout(Duration.ofMillis(timeoutMs))
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(1))
                    .maxBackoff(Duration.ofSeconds(5))
                    .doBeforeRetry(retrySignal -> 
                        logger.warn("Retrying ML service call, attempt: {}", 
                                   retrySignal.totalRetries() + 1)))
                .block();

            if (result == null) {
                logger.error("ML service returned null result for expense: {}", expenseFact.getExpenseId());
                return getDefaultPrediction();
            }

            logger.info("ML prediction received for expense: {} - probability: {}, risk: {}", 
                       expenseFact.getExpenseId(), result.getFraudProbability(), result.getRiskLabel());

            return result;

        } catch (WebClientResponseException e) {
            logger.error("ML service HTTP error for expense: {} - Status: {}, Body: {}", 
                        expenseFact.getExpenseId(), e.getStatusCode(), e.getResponseBodyAsString());
            return getDefaultPrediction();
        } catch (Exception e) {
            logger.error("Error calling ML service for expense: {}", expenseFact.getExpenseId(), e);
            return getDefaultPrediction();
        }
    }

    /**
     * Get default prediction when ML service is unavailable
     */
    private MLPredictionResult getDefaultPrediction() {
        logger.warn("Using default ML prediction due to service unavailability");
        return new MLPredictionResult(
            0.1, // Low fraud probability
            "LOW",
            0.5, // Medium confidence
            java.util.List.of("default_fallback"),
            "1.0.0"
        );
    }

    /**
     * Check ML service health
     */
    public boolean isHealthy() {
        try {
            return webClient.get()
                .uri("/health")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(5))
                .map(response -> response.contains("healthy"))
                .onErrorReturn(false)
                .block();
        } catch (Exception e) {
            logger.warn("ML service health check failed", e);
            return false;
        }
    }

    // Result class
    public static class MLPredictionResult {
        private double fraudProbability;
        private String riskLabel;
        private double confidence;
        private java.util.List<String> featuresUsed;
        private String modelVersion;

        // Default constructor for Jackson
        public MLPredictionResult() {}

        public MLPredictionResult(double fraudProbability, String riskLabel, double confidence,
                                 java.util.List<String> featuresUsed, String modelVersion) {
            this.fraudProbability = fraudProbability;
            this.riskLabel = riskLabel;
            this.confidence = confidence;
            this.featuresUsed = featuresUsed;
            this.modelVersion = modelVersion;
        }

        // Getters and setters
        public double getFraudProbability() { return fraudProbability; }
        public void setFraudProbability(double fraudProbability) { this.fraudProbability = fraudProbability; }

        public String getRiskLabel() { return riskLabel; }
        public void setRiskLabel(String riskLabel) { this.riskLabel = riskLabel; }

        public double getConfidence() { return confidence; }
        public void setConfidence(double confidence) { this.confidence = confidence; }

        public java.util.List<String> getFeaturesUsed() { return featuresUsed; }
        public void setFeaturesUsed(java.util.List<String> featuresUsed) { this.featuresUsed = featuresUsed; }

        public String getModelVersion() { return modelVersion; }
        public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }

        @Override
        public String toString() {
            return "MLPredictionResult{" +
                    "fraudProbability=" + fraudProbability +
                    ", riskLabel='" + riskLabel + '\'' +
                    ", confidence=" + confidence +
                    ", modelVersion='" + modelVersion + '\'' +
                    '}';
        }
    }
}
