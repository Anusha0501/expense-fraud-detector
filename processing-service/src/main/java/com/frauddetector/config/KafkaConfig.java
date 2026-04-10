package com.frauddetector.config;

import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultConsumerFactory;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableKafka
public class KafkaConfig {

    @Bean
    public ConsumerFactory<String, Object> consumerFactory(org.springframework.core.env.Environment env) {
        Map<String, Object> configProps = new HashMap<>();
        
        // Kafka broker configuration
        configProps.put(org.apache.kafka.clients.consumer.ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, 
                        env.getProperty("spring.kafka.bootstrap-servers"));
        
        // Consumer group configuration
        configProps.put(org.apache.kafka.clients.consumer.ConsumerConfig.GROUP_ID_CONFIG, 
                        env.getProperty("spring.kafka.consumer.group-id"));
        configProps.put(org.apache.kafka.clients.consumer.ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, 
                        env.getProperty("spring.kafka.consumer.auto-offset-reset", "earliest"));
        configProps.put(org.apache.kafka.clients.consumer.ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, 
                        env.getProperty("spring.kafka.consumer.enable-auto-commit", "false"));
        
        // Performance configuration
        configProps.put(org.apache.kafka.clients.consumer.ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 
                        env.getProperty("spring.kafka.consumer.max-poll-records", "100"));
        configProps.put(org.apache.kafka.clients.consumer.ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 
                        env.getProperty("spring.kafka.consumer.session-timeout-ms", "30000"));
        configProps.put(org.apache.kafka.clients.consumer.ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, 
                        env.getProperty("spring.kafka.consumer.heartbeat-interval-ms", "10000"));
        
        // Deserialization configuration
        configProps.put(org.apache.kafka.clients.consumer.ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, 
                        org.apache.kafka.common.serialization.StringDeserializer.class);
        configProps.put(org.apache.kafka.clients.consumer.ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, 
                        org.springframework.kafka.support.serializer.JsonDeserializer.class);
        
        // JSON deserializer configuration
        configProps.put(JsonDeserializer.TRUSTED_PACKAGES, 
                        "com.frauddetector.dto,java.util,java.lang");
        configProps.put(JsonDeserializer.VALUE_DEFAULT_TYPE, 
                        "java.util.HashMap");
        configProps.put(JsonDeserializer.USE_TYPE_INFO_HEADERS, 
                        "false");

        return new DefaultConsumerFactory<>(configProps);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, Object> kafkaListenerContainerFactory(
            ConsumerFactory<String, Object> consumerFactory) {
        
        ConcurrentKafkaListenerContainerFactory<String, Object> factory = 
            new ConcurrentKafkaListenerContainerFactory<>();
        
        factory.setConsumerFactory(consumerFactory);
        factory.getContainerProperties().setAckMode(org.springframework.kafka.listener.ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.setConcurrency(3); // Process messages in parallel
        factory.setBatchListener(false); // Process one message at a time
        
        return factory;
    }
}
