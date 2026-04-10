package com.frauddetector.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;

@Configuration
public class WebClientConfig {

    @Bean
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder()
            .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(1024 * 1024)) // 1MB
            .defaultHeaders(headers -> {
                headers.set("Content-Type", "application/json");
                headers.set("Accept", "application/json");
            });
    }

    @Bean
    public WebClient webClient(WebClient.Builder builder) {
        return builder
            .build();
    }
}
