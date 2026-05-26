package com.tomirapaccioni.botplatform.subscription.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder,
                                     @Value("${app.http.connect-timeout-secs:5}") int connectTimeoutSecs,
                                     @Value("${app.http.read-timeout-secs:15}") int readTimeoutSecs) {
        return builder
                .connectTimeout(Duration.ofSeconds(connectTimeoutSecs))
                .readTimeout(Duration.ofSeconds(readTimeoutSecs))
                .build();
    }
}
