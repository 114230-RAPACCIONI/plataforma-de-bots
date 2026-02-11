package com.tomirapaccioni.botplatform.runtime.config;

import com.tomirapaccioni.botplatform.runtime.application.service.ActionService;
import com.tomirapaccioni.botplatform.runtime.infrastructure.action.AIResponseAction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.PostConstruct;
import java.time.Duration;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class RuntimeConfig {

    private final ActionService actionService;
    private final AIResponseAction aiResponseAction;

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(15))
                .build();
    }

    @PostConstruct
    public void registerActions() {
        actionService.registerAction(aiResponseAction);
        log.info("Registrada acción: AI_RESPONSE");
    }
}
